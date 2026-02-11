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

package com.android.personalcontext.common.logger

import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorType
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.SessionEvent
import com.android.personalcontext.common.task.SessionMetadata
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskMetadata
import com.android.personalcontext.common.task.TaskRequest
import com.android.personalcontext.common.task.TaskResponse
import java.time.Instant

/** Interface for logging task related events. */
interface TaskLogDispatcher {
    /** Logs the task event. */
    fun logTaskEvent(taskEvent: TaskEvent, taskMetadata: TaskMetadata)

    /** Logs the task start event. For SkippingTaskRequest, the processorType will be null. */
    fun logTaskStart(
        taskRequest: TaskRequest,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType?,
    )

    /** Logs the task completed event. For SkippingTaskRequest, the processorType will be null. */
    fun logTaskComplete(
        taskResponse: TaskResponse?,
        responseCode: ResponseCode,
        processorErrorReason: ProcessorErrorReason?,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType?,
    )

    /** Logs the external event. */
    fun logExternalEvent(externalEvent: TaskEvent, sessionId: Long)

    /** Logs the session start event. */
    fun logSessionStart(sessionId: Long, sessionMetadata: SessionMetadata)

    /** Logs the session completed event. */
    fun logSessionComplete(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
        sessionStartTime: Instant?,
        sessionCompleteTime: Instant?,
        sessionCompleteEvent: SessionEvent.SessionCompleteEvent?,
        isFirstSession: Boolean,
    )

    /** Logs the processor node start event. */
    fun logNodeStart(
        nodeName: NodeName,
        producerInput: ProducerInput,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
    )

    /** Logs the processor node completed event. */
    fun logNodeComplete(
        nodeName: NodeName,
        producerOutput: ProducerOutput,
        producerMetadata: ProducerMetadata,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
    )
}
