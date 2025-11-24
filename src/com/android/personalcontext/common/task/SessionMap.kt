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

package com.android.personalcontext.common.task

import android.util.Log
import com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
import com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.dagger.BackgroundContext
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SessionMap
@Inject
internal constructor(
    private val lifecycleObserver: LifecycleObserver,
    private val timeSource: TimeSource,
    @BackgroundContext private val backgroundContext: CoroutineContext,
) {
    private val sessions = ConcurrentHashMap<Long, Session>()
    private val sessionLifecycleJobs = ConcurrentHashMap<Long, Job>()

    private val mutex = Mutex()

    suspend fun addSession(
        sessionId: Long,
        ttl: Duration,
        sessionType: SessionType,
        sessionTag: SessionTag,
        coroutineContext: CoroutineContext?,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag,
        sessionCreationTime: Instant,
    ): Pair<Session, Job?> {
        mutex.withLock {
            Log.i(TAG, "addSession: $sessionId")

            val sessionMetadata =
                SessionMetadata(sessionId, sessionType, sessionCreationTime, sessionTag)
            Log.i(TAG, "sessionMetadata: $sessionMetadata")

            lifecycleObserver.onSessionStart(sessionId, sessionMetadata)

            val session =
                Session(
                    sessionId,
                    sessionMetadata,
                    CoroutineScope(
                        (coroutineContext ?: backgroundContext) +
                            SupervisorJob() +
                            CoroutineName("$sessionId")
                    ),
                    timeSource,
                    ttl,
                    generateSessionResultsTag,
                )

            return Pair(
                session,
                registerSessionAndTTL(
                    session,
                    ttl,
                    coroutineContext ?: backgroundContext,
                    generateSessionResultsTag,
                ),
            )
        }
    }

    suspend fun removeSession(sessionId: Long, ttlMs: Long) {
        // Delaying session removal improves the possibility of finding the session directly in
        // memory for quick retrieval, avoiding the need to query the database.
        if (ttlMs > 0) {
            Log.i(TAG, "delaying session removal for $ttlMs ms, sessionId: $sessionId")
            delay(ttlMs.milliseconds)
        }

        mutex.withLock {
            Log.i(TAG, "removeSession: $sessionId")
            sessions.remove(sessionId)
        }
    }

    suspend fun removeAllSessions() {
        mutex.withLock {
            Log.i(TAG, "removeAllSessions")

            sessions.clear()
        }
    }

    fun getSession(sessionId: Long): Session? {
        return sessions[sessionId]
    }

    fun getAllSessions(): Sequence<Session> {
        return sessions.values.asSequence()
    }

    fun getSessionLifecycleJob(sessionId: Long): Job? {
        return sessionLifecycleJobs[sessionId]
    }

    fun removeSessionLifecycleJob(sessionId: Long): Job? = sessionLifecycleJobs.remove(sessionId)

    private fun registerSessionAndTTL(
        session: Session,
        ttl: Duration,
        sessionContext: CoroutineContext,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag,
    ): Job {
        val sessionId = session.sessionId
        // Create a job to manage the session life cycle. The job will be cancelled when the session
        // is
        // destroyed or the session timeout or the parent coroutine is cancelled.
        val lifecycleJob =
            CoroutineScope(sessionContext + CoroutineName("$sessionId")).launch(
                start = CoroutineStart.LAZY
            ) {
                delay(ttl)
                Log.i(TAG, "Session timeout $sessionId")
            }

        sessionLifecycleJobs[sessionId] = lifecycleJob
        sessions[sessionId] = session

        Log.i(TAG, "created session: $session")
        return lifecycleJob
    }

    private companion object {
        const val TAG = "SessionMap"
    }
}
