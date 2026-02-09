/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.evaluation.common

import com.android.personalcontext.evaluation.proto.EvaluationProto.EvaluationCuj
import com.android.personalcontext.evaluation.proto.EvaluationProto.EvaluationEvent
import com.android.personalcontext.evaluation.proto.EvaluationProto.EvaluationPayload

/** The logger to log evaluation events to db. */
interface EvaluationLogger {
    /**
     * Start a cuj with the global information for the evaluation. Returns true and log a cuj start
     * event if the global information is set successfully. If there is a cuj running, the global
     * information will not be set, false will be returned and a cuj exception event will be logged.
     */
    suspend fun startCuj(evaluationId: String, cuj: EvaluationCuj): Boolean

    /**
     * Log the evaluation event to db. The event will be logged in the background.
     *
     * If the event cuj and evaluation id is not set, the current cuj and evaluation id will be
     * used.
     *
     * Do not log the event if the event type is CUJ_END or CUJ_EXCEPTION. Use endCuj() or
     * endCujWithException() instead.
     */
    fun logEvaluationEvent(evaluationEvent: EvaluationEvent)

    /**
     * Wait until all the log events are completed and then end the current cuj with the given
     * payload.
     *
     * This method should be called after all the log events are logged.
     */
    suspend fun endCuj(payload: EvaluationPayload? = null)

    /**
     * Wait until all the log events are completed and then end the current cuj with the exception
     * message.
     *
     * This method should be called after all the log events are logged.
     */
    suspend fun endCujWithException(exceptionMessage: String)

    // Clear all the evaluation logs.
    suspend fun clearLog()
}
