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
import android.os.Trace
import android.util.Log
import androidx.appsearch.app.AppSearchSession
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.app.SetSchemaRequest
import androidx.appsearch.platformstorage.PlatformStorage
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.storage.appsearch.documents.l1.PropertyMetadata
import com.android.personalcontext.storage.appsearch.documents.l1.Reservation
import com.android.personalcontext.storage.appsearch.documents.l1.Transportation
import com.android.personalcontext.systrace.SysTraceConstants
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
    @param:ApplicationContext private val context: Context,
    @BackgroundExecutor private val executor: Executor,
) : AppSearchSessionProvider {

    private val createGlobalSearchSessionMutex = Mutex()
    private var globalSearchSession: GlobalSearchSession? = null
    private val createAppSearchSessionMutex = Mutex()
    private var appSearchSession: AppSearchSession? = null

    override suspend fun getGlobalSearchSession(): GlobalSearchSession {
        createGlobalSearchSessionMutex.withLock {
            if (globalSearchSession == null) {
                Log.i(LOG_TAG, "Creating GlobalSearchSession.")
                try {
                    withTimeout(CREATE_SESSION_TIMEOUT) {
                        globalSearchSession = createGlobalSearchSession()
                    }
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
                PlatformStorage.GlobalSearchContext.Builder(context)
                    .setWorkerExecutor(executor)
                    .build()
            )
            .await()

    override suspend fun getAppSearchSession(): AppSearchSession {
        createAppSearchSessionMutex.withLock {
            if (appSearchSession == null) {
                Log.i(LOG_TAG, "Creating AppSearchSession.")
                try {
                    withTimeout(CREATE_SESSION_TIMEOUT) {
                        appSearchSession = createAppSearchSession()
                    }
                } catch (e: Exception) {
                    Log.e(LOG_TAG, "Failed to create AppSearchSession", e)
                    throw e
                }
                Log.i(LOG_TAG, "Created AppSearchSession.")
            }
        }
        return requireNotNull(appSearchSession) { "appSearchSession is null" }
    }

    private suspend fun createAppSearchSession(): AppSearchSession {
        Trace.beginAsyncSection(
            SysTraceConstants.APPSEARCH_SESSION_INIT_LABEL,
            SysTraceConstants.APPSEARCH_SESSION_INIT_COOKIE,
        )
        val searchSession =
            PlatformStorage.createSearchSessionAsync(
                    PlatformStorage.SearchContext.Builder(
                            context,
                            Constants.PERSONAL_CONTEXT_APPSEARCH_DB_NAME,
                        )
                        .setWorkerExecutor(executor)
                        .build()
                )
                .await()

        val documentClasses =
            listOf(
                PropertyMetadata::class.java,
                MemoryDocument::class.java,
                MemoryEntityDocument::class.java,
                Person::class.java,
                Reservation::class.java,
                Transportation::class.java,
            )
        val setSchemaRequestBuilder =
            SetSchemaRequest.Builder()
                // If setForceOverride=true, when found backward incompatible changes, during the
                // setSchema
                // operation, all documents that are incompatible with the new schema will be
                // deleted.
                // See
                // https://developer.android.com/reference/android/app/appsearch/SetSchemaRequest.Builder#setForceOverride(boolean)
                // If add backward imcompatible changes, please bump the version and add Migrator
                // here.
                // See https://developer.android.com/reference/android/app/appsearch/Migrator
                .setVersion(SCHEMA_VERSION)
                .setForceOverride(true)
        for (clazz in documentClasses) {
            setSchemaRequestBuilder.addDocumentClasses(clazz)
            // Disable the system from reading these Documents.
            setSchemaRequestBuilder.setDocumentClassDisplayedBySystem(clazz, false)
        }
        val setSchemaRequest = setSchemaRequestBuilder.build()
        searchSession.setSchemaAsync(setSchemaRequest).await()
        Trace.endAsyncSection(
            SysTraceConstants.APPSEARCH_SESSION_INIT_LABEL,
            SysTraceConstants.APPSEARCH_SESSION_INIT_COOKIE,
        )
        return searchSession
    }

    private companion object {
        val CREATE_SESSION_TIMEOUT = 30.seconds
        const val LOG_TAG = "AppSearchSessionProviderImpl"
        const val SCHEMA_VERSION = 1
    }
}
