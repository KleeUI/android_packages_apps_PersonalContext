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

package com.android.personalcontext.task.logger

import android.os.Trace
import android.util.Log
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorErrorReason as IProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorType as IProcessorType
import com.android.personalcontext.common.producer.CommonProducerOutput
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
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.evaluation.common.EvaluationLogger
import com.android.personalcontext.evaluation.common.EvaluationUtils
import com.android.personalcontext.evaluation.proto.EvaluationProto.EvaluationEventType
import java.time.Instant
import java.util.Optional
import javax.inject.Inject

/** Base class for all PSI task events. */
class TaskLogDispatcherImpl
@Inject
internal constructor(
    private val evaluationLogger: Optional<EvaluationLogger>,
    private val timeSource: TimeSource,
) : TaskLogDispatcher {

    override fun logTaskEvent(taskEvent: TaskEvent, taskMetadata: TaskMetadata) {
        // TODO
    }

    override fun logExternalEvent(externalEvent: TaskEvent, sessionId: Long) {
        // TODO
    }

    override fun logTaskStart(
        taskRequest: TaskRequest,
        taskMetadata: TaskMetadata,
        processorType: IProcessorType?,
    ) {
        Trace.beginAsyncSection(
            "TASK_" + taskMetadata.taskName.name,
            taskMetadata.submitTime.toEpochMilli().toInt(),
        )

        if (taskRequest !is Loggable) return

        evaluationLogger.ifPresent { logger ->
            if (processorType != null) {
                logger.logEvaluationEvent(
                    EvaluationUtils.run { taskMetadata.toEvaluationEvent() }
                        .toBuilder()
                        .apply {
                            setType(EvaluationEventType.TASK_START)
                            setProcessorType(processorType.name)
                            setTimestampMs(timeSource.instant().toEpochMilli())

                            EvaluationUtils.toEvaluationPayload(taskRequest)?.let { setPayload(it) }
                        }
                        .build()
                )
            }
        }
    }

    override fun logTaskComplete(
        taskResponse: TaskResponse?,
        responseCode: ResponseCode,
        processorErrorReason: IProcessorErrorReason?,
        taskMetadata: TaskMetadata,
        processorType: IProcessorType?,
    ) {
        Trace.endAsyncSection(
            "TASK_" + taskMetadata.taskName.name,
            taskMetadata.submitTime.toEpochMilli().toInt(),
        )

        if (taskResponse !is Loggable) return
        val timestampMs = timeSource.instant().toEpochMilli()

        evaluationLogger.ifPresent { logger ->
            if (processorType != null) {
                val event =
                    EvaluationUtils.run { taskMetadata.toEvaluationEvent() }
                        .toBuilder()
                        .apply {
                            setType(EvaluationEventType.TASK_END)
                            setProcessorType(processorType.name)
                            setTimestampMs(timestampMs)
                            setDurationMs(taskMetadata.getRunningTime().toMillis())

                            EvaluationUtils.toEvaluationPayload(taskResponse)?.let {
                                setPayload(it)
                            }
                        }
                        .build()
                logger.logEvaluationEvent(event)
            }
        }
    }

    override fun logSessionStart(sessionId: Long, sessionMetadata: SessionMetadata) {
        Trace.beginAsyncSection("SESSION_${sessionMetadata.sessionType}", sessionId.toInt())
    }

    override fun logSessionComplete(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
        sessionStartTime: Instant?,
        sessionCompleteTime: Instant?,
        sessionCompleteEvent: SessionEvent.SessionCompleteEvent?,
        isFirstSession: Boolean,
    ) {
        Log.i(
            TAG,
            "Session $sessionId: sessionCreationTime=${sessionMetadata.sessionCreationTime} sessionStartTime=$sessionStartTime sessionCompleteTime=$sessionCompleteTime sessionCompleteEvent=$sessionCompleteEvent",
        )
        Trace.endAsyncSection("SESSION_${sessionMetadata.sessionType}", sessionId.toInt())
    }

    override fun logNodeStart(
        nodeName: NodeName,
        producerInput: ProducerInput,
        taskMetadata: TaskMetadata,
        processorType: IProcessorType,
    ) {
        Trace.beginAsyncSection(
            "NODE_" + nodeName.value,
            taskMetadata.submitTime.toEpochMilli().toInt(),
        )

        if (producerInput !is Loggable) return

        evaluationLogger.ifPresent { logger ->
            logger.logEvaluationEvent(
                EvaluationUtils.run { taskMetadata.toEvaluationEvent() }
                    .toBuilder()
                    .apply {
                        setType(EvaluationEventType.PRODUCER_START)
                        setProcessorType(processorType.name)
                        setNodeName(nodeName.value)
                        setTimestampMs(timeSource.instant().toEpochMilli())

                        EvaluationUtils.toEvaluationPayload(producerInput)?.let { setPayload(it) }
                    }
                    .build()
            )
        }
    }

    override fun logNodeComplete(
        nodeName: NodeName,
        producerOutput: ProducerOutput,
        producerMetadata: ProducerMetadata,
        taskMetadata: TaskMetadata,
        processorType: IProcessorType,
    ) {
        Trace.endAsyncSection(
            "NODE_" + nodeName.value,
            taskMetadata.submitTime.toEpochMilli().toInt(),
        )

        if (producerOutput !is Loggable && producerOutput !is CommonProducerOutput) return

        if (producerOutput is Loggable) {
            evaluationLogger.ifPresent { logger ->
                val eventBuilder =
                    EvaluationUtils.run { taskMetadata.toEvaluationEvent() }.toBuilder()
                eventBuilder.apply {
                    setType(EvaluationEventType.PRODUCER_END)
                    setProcessorType(processorType.name)
                    setNodeName(nodeName.value)
                    setTimestampMs(timeSource.instant().toEpochMilli())
                    setDurationMs(
                        producerMetadata.endTime.toEpochMilli() -
                            producerMetadata.startTime.toEpochMilli()
                    )

                    EvaluationUtils.toEvaluationPayload(producerOutput)?.let { setPayload(it) }
                }
                logger.logEvaluationEvent(eventBuilder.build())
            }
        }
    }

    private companion object {
        const val TAG = "TaskLogDispatcherImpl"
    }
}
