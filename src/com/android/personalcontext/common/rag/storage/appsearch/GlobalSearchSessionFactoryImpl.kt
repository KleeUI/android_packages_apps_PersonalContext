/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.common.rag.storage.appsearch

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.platformstorage.PlatformStorage
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.dagger.ApplicationContext
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import javax.inject.Inject

class GlobalSearchSessionFactoryImpl
@Inject
internal constructor(
  @ApplicationContext private val context: Context,
  @BackgroundExecutor private val backgroundExecutor: ListeningExecutorService,
) : GlobalSearchSessionFactory {
  override fun create(): GlobalSearchSessionProvider {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      return GlobalSearchSessionProviderImpl(context, backgroundExecutor)
    } else {
      throw UnsupportedOperationException("PlatformStorage is not supported in this version.")
    }
  }

  /** Provides [GlobalSearchSession] with Platform Storage. */
  @RequiresApi(Build.VERSION_CODES.S)
  class GlobalSearchSessionProviderImpl(
    private val context: Context,
    @BackgroundExecutor private val executor: ListeningExecutorService,
  ) : GlobalSearchSessionProvider {
    override val searchSessionFuture = createGlobalSearchSession()

    private fun createGlobalSearchSession(): ListenableFuture<GlobalSearchSession> =
      PlatformStorage.createGlobalSearchSessionAsync(
        PlatformStorage.GlobalSearchContext.Builder(context).setWorkerExecutor(executor).build()
      )
  }
}
