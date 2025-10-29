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

import com.android.personalcontext.common.task.proto.SessionStatusProto.SessionStatus
import java.time.Instant
import javax.inject.Inject
import kotlin.time.Duration

/** The implementation of [ISessionCompleteEventProvider]. */
class SessionCompleteEventProviderImpl @Inject internal constructor() :
    SessionCompleteEventProvider {
    override fun generateSessionCompleteEvent(
        sessionMetadata: SessionMetadata,
        now: Instant,
        sessionTTL: Duration,
        lifeCycleCompleted: Boolean,
    ): SessionEvent.SessionCompleteEvent {
        return SessionEvent.SessionCompleteEvent(
            getSessionStatus(sessionMetadata, now, sessionTTL, lifeCycleCompleted),
            sessionMetadata.sessionResultsTag,
        )
    }

    override fun generateSessionCompleteEvent(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
    ): SessionEvent.SessionCompleteEvent {
        if (sessionId != sessionMetadata.referencedSessionId) {
            return SessionEvent.SessionCompleteEvent(
                SessionStatus.SESSION_STATUS_SESSION_REFERRED_TO_OTHER,
                sessionMetadata.sessionResultsTag,
            )
        }
        return SessionEvent.SessionCompleteEvent(
            getSessionStatus(sessionMetadata, Instant.MIN, Duration.ZERO, true),
            sessionMetadata.sessionResultsTag,
        )
    }

    /** Returns the session complete status for the given [SessionMetadata]. */
    private fun getSessionStatus(
        sessionMetadata: SessionMetadata,
        now: Instant,
        sessionTTL: Duration,
        lifeCycleCompleted: Boolean,
    ): SessionStatus {
        if (lifeCycleCompleted) {
            if (
                sessionMetadata.sessionCreationTime
                    .plusMillis(sessionTTL.inWholeMilliseconds)
                    .isBefore(now)
            ) {
                return SessionStatus.SESSION_STATUS_SESSION_TIMEOUT
            } else {
                return SessionStatus.SESSION_STATUS_SESSION_COROUTINE_CANCELLED
            }
        }
        return SessionStatus.SESSION_STATUS_SESSION_SUCCEEDED
    }
}
