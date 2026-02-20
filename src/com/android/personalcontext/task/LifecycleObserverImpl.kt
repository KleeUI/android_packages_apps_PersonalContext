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

package com.android.personalcontext.task

import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorType
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.task.LifecycleObserver
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.SessionEvent
import com.android.personalcontext.common.task.SessionMetadata
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskMetadata
import com.android.personalcontext.common.task.TaskRequest
import com.android.personalcontext.common.task.TaskResponse
import com.android.personalcontext.task.logger.TaskLogDispatcher
import java.time.Instant
import javax.inject.Inject

/** The default implementation of [LifecycleObserver]. */
class LifecycleObserverImpl
@Inject
internal constructor(private val taskLogDispatcher: TaskLogDispatcher) : LifecycleObserver {

    override fun onSessionStart(sessionId: Long, sessionMetadata: SessionMetadata) {
        super.onSessionStart(sessionId, sessionMetadata)

        taskLogDispatcher.logSessionStart(sessionId, sessionMetadata)
    }

    override fun onSessionComplete(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
        sessionStartTime: Instant?,
        sessionCompleteTime: Instant?,
        sessionCompleteEvent: SessionEvent.SessionCompleteEvent?,
        isFirstSession: Boolean,
    ) {
        super.onSessionComplete(
            sessionId,
            sessionMetadata,
            sessionStartTime,
            sessionCompleteTime,
            sessionCompleteEvent,
            isFirstSession,
        )

        taskLogDispatcher.logSessionComplete(
            sessionId,
            sessionMetadata,
            sessionStartTime,
            sessionCompleteTime,
            sessionCompleteEvent,
            isFirstSession,
        )
    }

    override fun onTaskStart(
        taskRequest: TaskRequest,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType?,
    ) {
        super.onTaskStart(taskRequest, taskMetadata, processorType)

        taskLogDispatcher.logTaskStart(taskRequest, taskMetadata, processorType)
    }

    override fun onTaskComplete(
        taskResponse: TaskResponse?,
        responseCode: ResponseCode,
        processorErrorReason: ProcessorErrorReason?,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType?,
    ) {
        super.onTaskComplete(
            taskResponse,
            responseCode,
            processorErrorReason,
            taskMetadata,
            processorType,
        )

        taskLogDispatcher.logTaskComplete(
            taskResponse,
            responseCode,
            processorErrorReason,
            taskMetadata,
            processorType,
        )
    }

    override fun onTaskEvent(taskEvent: TaskEvent, taskMetadata: TaskMetadata) {
        super.onTaskEvent(taskEvent, taskMetadata)

        taskLogDispatcher.logTaskEvent(taskEvent, taskMetadata)
    }

    override fun onNodeStart(
        nodeName: NodeName,
        producerInput: ProducerInput,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
    ) {
        super.onNodeStart(nodeName, producerInput, taskMetadata, processorType)

        taskLogDispatcher.logNodeStart(nodeName, producerInput, taskMetadata, processorType)
    }

    override fun onNodeComplete(
        nodeName: NodeName,
        producerOutput: ProducerOutput,
        producerMetadata: ProducerMetadata,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
    ) {
        super.onNodeComplete(
            nodeName,
            producerOutput,
            producerMetadata,
            taskMetadata,
            processorType,
        )

        taskLogDispatcher.logNodeComplete(
            nodeName,
            producerOutput,
            producerMetadata,
            taskMetadata,
            processorType,
        )
    }

    override fun onExternalEvent(externalEvent: TaskEvent, sessionMetadata: SessionMetadata) {
        super.onExternalEvent(externalEvent, sessionMetadata)

        taskLogDispatcher.logExternalEvent(externalEvent, sessionMetadata.referencedSessionId)
    }
}
