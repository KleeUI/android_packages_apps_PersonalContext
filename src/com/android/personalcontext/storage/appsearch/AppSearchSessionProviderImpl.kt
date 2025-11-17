/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.storage.appsearch

import android.content.Context
import android.util.Log
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.platformstorage.PlatformStorage
import com.android.personalcontext.dagger.BackgroundExecutor
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/** Provides search sessions for production. Unit test needs [LocalStorage]. */
@Singleton
class AppSearchSessionProviderImpl
@Inject
internal constructor(
  @ApplicationContext private val context: Context,
  @BackgroundExecutor private val executor: Executor,
) : AppSearchSessionProvider {

  private val createGlobalSearchSessionMutex = Mutex()
  private var globalSearchSession: GlobalSearchSession? = null

  override suspend fun getGlobalSearchSession(): GlobalSearchSession {
    createGlobalSearchSessionMutex.withLock {
      if (globalSearchSession == null) {
        Log.i(LOG_TAG, "Creating GlobalSearchSession.")
        try {
          withTimeout(CREATE_SESSION_TIMEOUT) { globalSearchSession = createGlobalSearchSession() }
        } catch (e: Exception) {
          Log.e(LOG_TAG, "Failed to create GlobalSearchSession", e)
          throw e
        }
        Log.i(LOG_TAG, "Created GlobalSearchSession.")
      }
    }
    return requireNotNull(globalSearchSession) { "globalSearchSession is null" }
  }

  private suspend fun createGlobalSearchSession(): GlobalSearchSession =
    PlatformStorage.createGlobalSearchSessionAsync(
        PlatformStorage.GlobalSearchContext.Builder(context).setWorkerExecutor(executor).build()
      )
      .await()

  private companion object {
    val CREATE_SESSION_TIMEOUT = 30.seconds
    const val LOG_TAG = "AppSearchSessionProviderImpl"
  }
}