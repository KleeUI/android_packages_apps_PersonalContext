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

package com.android.personalcontext.task.database

import android.util.Log
import com.android.personalcontext.common.cache.CacheConverterProvider
import com.android.personalcontext.common.cache.Cacheable
import com.android.personalcontext.common.cache.SessionCacheConverter
import com.android.personalcontext.common.config.ConfigProvider
import com.android.personalcontext.common.proto.SessionResultsProto.SessionEvent as SessionEventProto
import com.android.personalcontext.common.proto.SessionResultsProto.SessionResults as SessionResultsProto
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.SessionEvent
import com.android.personalcontext.common.task.SessionEventKey
import com.android.personalcontext.common.task.SessionMetadata
import com.android.personalcontext.common.task.SessionResults
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.task.TaskDatabaseAgent
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskName
import com.android.personalcontext.common.task.TaskResponse
import com.android.personalcontext.common.task.proto.SessionStatusProto
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.dagger.BackgroundExecutor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Implementation of [TaskDatabaseAgent]. */
@Singleton
class TaskDatabaseAgentImpl
@Inject
internal constructor(
    private val sessionDataDao: SessionDataDao,
    private val producerCacheDao: ProducerCacheDao,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
    private val cacheConverterProvider: CacheConverterProvider,
    private val configProvider: ConfigProvider,
    private val timeSource: TimeSource,
) : TaskDatabaseAgent {

    private val sessionTableMutex = Mutex()
    private val sessionCacheMaxTtl: Duration = configProvider.config.sessionFlag.sessionCacheMaxTtl

    override suspend fun insertSessionMetadata(sessionId: Long, sessionMetadata: SessionMetadata) {
        val searchableTtlMs = sessionMetadata.sessionResultsTag?.searchableTtlMs ?: 0L
        val referenceableTtlMs = sessionMetadata.sessionResultsTag?.referenceableTtlMs ?: 0L
        require(
            searchableTtlMs >= referenceableTtlMs &&
                searchableTtlMs <= sessionCacheMaxTtl.inWholeMilliseconds
        ) {
            "Searchable TTL must be larger than referenceable TTL. And both TTLs must be less than 1 day."
        }
        if (searchableTtlMs == 0L) {
            Log.i(TAG, "Not recording session data for session: $sessionMetadata")
            return
        }
        val sessionMetadataEntity =
            SessionMetadataEntity(
                sessionId = sessionId,
                referencedSessionId = sessionMetadata.referencedSessionId,
                sessionType = sessionMetadata.sessionType,
                sessionCreationTime = sessionMetadata.sessionCreationTime,
                sessionTag = sessionMetadata.sessionTag,
                sessionResultsTag = sessionMetadata.sessionResultsTag,
                sessionReferenceableExpirationTime =
                    sessionMetadata.sessionCreationTime.plusMillis(referenceableTtlMs),
                sessionSearchableExpirationTime =
                    sessionMetadata.sessionCreationTime.plusMillis(searchableTtlMs),
            )
        sessionTableMutex.withLock {
            val unused = sessionDataDao.insertSessionMetadata(sessionMetadataEntity)
        }
    }

    override suspend fun insertSessionData(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
        sessionEvents: List<SessionEvent>,
    ) {
        Log.d(TAG, "insertSessionData: $sessionMetadata, $sessionEvents")

        val sessionResultsEntity =
            SessionResultsEntity(
                sessionId = sessionId,
                sessionResults =
                    SessionResultsProto.newBuilder()
                        .apply {
                            val builtSessionEvents =
                                sessionEvents.mapNotNull {
                                    when (it) {
                                        is SessionEvent.SessionExternalEvent -> {
                                            val externalEvent = it.externalEvent
                                            if (externalEvent is Cacheable) {
                                                val sessionData =
                                                    (cacheConverterProvider.getCacheConverter(
                                                            externalEvent.cacheConverterType
                                                        ) as? SessionCacheConverter)
                                                        ?.toSessionData(externalEvent)

                                                SessionEventProto.newBuilder()
                                                    .apply {
                                                        converterType =
                                                            externalEvent.cacheConverterType
                                                        if (sessionData != null) {
                                                            this.sessionData = sessionData
                                                        }
                                                    }
                                                    .build()
                                            } else {
                                                null
                                            }
                                        }
                                        is SessionEvent.SessionTaskEvent -> {
                                            val taskEvent = it.taskEvent
                                            if (taskEvent is Cacheable) {
                                                val sessionData =
                                                    (cacheConverterProvider.getCacheConverter(
                                                            taskEvent.cacheConverterType
                                                        ) as? SessionCacheConverter)
                                                        ?.toSessionData(taskEvent)

                                                SessionEventProto.newBuilder()
                                                    .apply {
                                                        taskName =
                                                            it.sessionTaskEventKey.taskName.name
                                                        converterType = taskEvent.cacheConverterType
                                                        if (sessionData != null) {
                                                            this.sessionData = sessionData
                                                        }
                                                    }
                                                    .build()
                                            } else {
                                                null
                                            }
                                        }
                                        is SessionEvent.SessionTaskCompleteEvent -> {
                                            val taskResponse = it.taskResponse
                                            if (taskResponse is Cacheable) {
                                                val sessionData =
                                                    (cacheConverterProvider.getCacheConverter(
                                                            taskResponse.cacheConverterType
                                                        ) as? SessionCacheConverter)
                                                        ?.toSessionData(taskResponse)

                                                SessionEventProto.newBuilder()
                                                    .apply {
                                                        taskName =
                                                            it.sessionTaskCompleteEventKey.taskName
                                                                .name
                                                        converterType =
                                                            taskResponse.cacheConverterType
                                                        if (sessionData != null) {
                                                            this.sessionData = sessionData
                                                        }
                                                    }
                                                    .build()
                                            } else {
                                                null
                                            }
                                        }
                                        is SessionEvent.SessionCompleteEvent -> {
                                            SessionEventProto.newBuilder()
                                                .apply {
                                                    this.sessionStatus = it.sessionStatus
                                                    it.sessionResultsTag?.let { value ->
                                                        this.sessionResultsTag = value
                                                    }
                                                }
                                                .build()
                                        }
                                        else -> null
                                    }
                                }
                            addAllSessionEvents(builtSessionEvents)
                        }
                        .build(),
            )

        sessionTableMutex.withLock {
            // Insert session results first to avoid the case that session metadata is inserted but
            // session results insertion fails.
            val unused = sessionDataDao.insertSessionResults(sessionResultsEntity)
        }

        insertSessionMetadata(sessionId, sessionMetadata)
    }

    override fun getAllSessionMetadatasByTypeFlow(type: SessionType): Flow<List<SessionMetadata>> {
        return sessionDataDao.getAllSessionMetadatasByTypeFlow(type, timeSource.instant())
    }

    override suspend fun getAllReferenceableSessionMetadatasByType(
        type: SessionType
    ): List<SessionMetadata> {
        return sessionDataDao
            .getAllReferenceableSessionMetadatasByType(type, timeSource.instant())
            .filter {
                // Only return session data that referenceableTtlMs is larger than 5 minutes. This
                // logic is
                // to avoid the case hit the cache after app force stop.
                // It can be removed after PendingIntent and RemoteAction can be stored in the
                // session
                // cache.
                (it.sessionResultsTag?.referenceableTtlMs ?: 0L) > 300000L
            }
    }

    override suspend fun getSessionResultsBySessionId(sessionId: Long): SessionResults? {
        val session = sessionDataDao.getSessionResultsById(sessionId)
        if (session == null) {
            return null
        }
        val eventData = mutableListOf<SessionEvent>()
        for (sessionEvent in session.sessionResults.sessionEventsList) {
            // Equivalent to check if sessionEvent.hasSessionStatus()
            if (
                sessionEvent.sessionStatus !=
                    SessionStatusProto.SessionStatus.SESSION_STATUS_ELIGIBILITY_FAILED_UNKNOWN
            ) {
                eventData.add(
                    SessionEvent.SessionCompleteEvent(
                        sessionEvent.sessionStatus,
                        sessionEvent.sessionResultsTag,
                    )
                )
                continue
            }
            val event =
                (cacheConverterProvider.getCacheConverter(sessionEvent.converterType)
                        as? SessionCacheConverter)
                    ?.fromSessionData(sessionEvent.sessionData)

            if (event == null) continue

            if (sessionEvent.taskName.isEmpty() && event is TaskEvent) {
                eventData.add(
                    SessionEvent.SessionExternalEvent(
                        SessionEventKey.SessionExternalEventKey(event::class.java),
                        event,
                    )
                )
            } else if (sessionEvent.taskName.isNotEmpty() && event is TaskEvent) {
                eventData.add(
                    SessionEvent.SessionTaskEvent(
                        SessionEventKey.SessionTaskEventKey(
                            TaskName(sessionEvent.taskName),
                            event::class.java,
                        ),
                        event,
                    )
                )
            } else if (sessionEvent.taskName.isNotEmpty() && event is TaskResponse) {
                eventData.add(
                    SessionEvent.SessionTaskCompleteEvent(
                        SessionEventKey.SessionTaskCompleteEventKey(
                            TaskName(sessionEvent.taskName)
                        ),
                        ResponseCode.CODE_SUCCESS,
                        event,
                    )
                )
            }
        }

        return SessionResults(eventData)
    }

    override fun getAllSessionMetadatasFlow(): Flow<List<SessionMetadata>> {
        return sessionDataDao.getAllSessionMetadatasFlow(timeSource.instant())
    }

    override suspend fun deleteAllExpiredSessions() {
        sessionTableMutex.withLock {
            sessionDataDao.deleteAllExpiredSessionMetadata(timeSource.instant())
            sessionDataDao.deleteAllExpiredSessionResults()
        }
    }

    override suspend fun deleteAllSessions() {
        sessionTableMutex.withLock {
            sessionDataDao.deleteAllSessionMetadata()
            sessionDataDao.deleteAllSessionResults()
        }
    }

    override suspend fun deleteAllProducers() {
        producerCacheDao.deleteAll()
    }

    override suspend fun deleteAll() {
        sessionTableMutex.withLock {
            sessionDataDao.deleteAllSessionMetadata()
            sessionDataDao.deleteAllSessionResults()
        }
        Log.i(TAG, "Deleted all session cache")
        producerCacheDao.deleteAll()
        Log.i(TAG, "Deleted all producer cache")
    }

    private companion object {
        private const val TAG = "TaskDatabaseAgentImpl"
    }
}
