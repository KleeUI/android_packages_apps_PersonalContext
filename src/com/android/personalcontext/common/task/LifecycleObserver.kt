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
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorType
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import java.time.Instant

/** An observer interface for monitoring the complete lifecycle of sessions, tasks, and nodes. */
interface LifecycleObserver {
    // Session Lifecycle
    fun onSessionStart(sessionId: Long, sessionMetadata: SessionMetadata) {
        Log.i(
            TAG,
            String.format("onSessionStart: Session(%s-%s)", sessionId, sessionMetadata.sessionType),
        )
    }

    fun onSessionComplete(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
        sessionStartTime: Instant?,
        sessionCompleteTime: Instant?,
        sessionCompleteEvent: SessionEvent.SessionCompleteEvent?,
        isFirstSession: Boolean,
    ) {
        Log.i(
            TAG,
            String.format(
                "onSessionComplete: Session(%s-%s) %s",
                sessionId,
                sessionMetadata.sessionType,
                sessionCompleteEvent?.sessionStatus,
            ),
        )
    }

    // Task Lifecycle
    fun onTaskStart(
        taskRequest: TaskRequest,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType?,
    ) {
        Log.i(
            TAG,
            String.format(
                "onTaskStart: Task(%s-%s-%s), Session(%s-%s)",
                taskMetadata.taskId,
                taskMetadata.taskName,
                processorType,
                taskMetadata.sessionId,
                taskMetadata.sessionMetadata.sessionType,
            ),
        )
    }

    fun onTaskComplete(
        taskResponse: TaskResponse?,
        responseCode: ResponseCode,
        processorErrorReason: ProcessorErrorReason?,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType?,
    ) {
        Log.i(
            TAG,
            String.format(
                "onTaskComplete: Task(%s-%s-%s-%s-%s), Session(%s-%s)",
                taskMetadata.taskId,
                taskMetadata.taskName,
                processorType,
                responseCode,
                processorErrorReason,
                taskMetadata.sessionId,
                taskMetadata.sessionMetadata.sessionType,
            ),
        )
    }

    fun onTaskEvent(taskEvent: TaskEvent, taskMetadata: TaskMetadata) {
        Log.i(
            TAG,
            String.format(
                "onTaskEvent: TaskEvent(%s), Task(%s-%s), Session(%s-%s)",
                taskEvent::class.java.simpleName,
                taskMetadata.taskId,
                taskMetadata.taskName,
                taskMetadata.sessionId,
                taskMetadata.sessionMetadata.sessionType,
            ),
        )
    }

    // Node Lifecycle
    fun onNodeStart(
        nodeName: NodeName,
        producerInput: ProducerInput,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
    ) {
        Log.i(
            TAG,
            String.format(
                "onNodeStart:  Node(%s), Task(%s-%s-%s), Session(%s-%s)",
                nodeName.value,
                taskMetadata.taskId,
                taskMetadata.taskName,
                processorType,
                taskMetadata.sessionId,
                taskMetadata.sessionMetadata.sessionType,
            ),
        )
    }

    fun onNodeComplete(
        nodeName: NodeName,
        producerOutput: ProducerOutput,
        producerMetadata: ProducerMetadata,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
    ) {
        Log.i(
            TAG,
            String.format(
                "onNodeComplete: Node(%s), Task(%s-%s-%s), Session(%s-%s)",
                nodeName.value,
                taskMetadata.taskId,
                taskMetadata.taskName,
                processorType,
                taskMetadata.sessionId,
                taskMetadata.sessionMetadata.sessionType,
            ),
        )
    }

    // External Event
    fun onExternalEvent(externalEvent: TaskEvent, sessionMetadata: SessionMetadata) {
        Log.i(
            TAG,
            String.format(
                "onExternalEvent: ExternalEvent(%s), Session(%s-%s)",
                externalEvent::class.java.simpleName,
                sessionMetadata.referencedSessionId,
                sessionMetadata.sessionType,
            ),
        )
    }

    private companion object {
        val TAG = "LifecycleObserver"
    }
}
