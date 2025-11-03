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

import java.time.Instant
import kotlin.time.Duration

/** The interface for generating [SessionEvent.SessionCompleteEvent]. */
interface SessionCompleteEventProvider {

    /**
     * Generates a [SessionEvent.SessionCompleteEvent] based on the given [SessionMetadata] and the
     * current time.
     *
     * @param sessionMetadata The [SessionMetadata] of the session.
     * @param now The current time.
     * @param sessionTTL The TTL of the session.
     * @param lifeCycleCompleted Whether the life cycle job completed. If the life cycle job not
     *   completed, it means the session is destroyed normally, otherwise it is destroyed by timeout
     *   or parent coroutine cancellation.
     * @return The generated [SessionEvent.SessionCompleteEvent].
     */
    fun generateSessionCompleteEvent(
        sessionMetadata: SessionMetadata,
        now: Instant,
        sessionTTL: Duration,
        lifeCycleCompleted: Boolean,
    ): SessionEvent.SessionCompleteEvent

    /**
     * Generates a [SessionEvent.SessionCompleteEvent] based on the given [SessionMetadata]. It is
     * used when the session is destroyed before the session becomes active.
     *
     * @param sessionMetadata The [SessionMetadata] of the session.
     * @return The generated [SessionEvent.SessionCompleteEvent].
     */
    fun generateSessionCompleteEvent(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
    ): SessionEvent.SessionCompleteEvent
}
