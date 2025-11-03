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
import com.android.personalcontext.common.TimeSource
import com.android.personalcontext.common.processor.ProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorFactory
import com.android.personalcontext.common.processor.ProcessorType
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A task runner holds the information of a task and runs the task when polled by the TaskManager.
 */
class TaskRunner
@AssistedInject
constructor(
    @Assisted val scope: CoroutineScope,
    @Assisted val taskMetadata: TaskMetadata,
    @Assisted val requiredEvents: Set<SessionEventKey>,
    @Assisted val taskCancellationKey: TaskCancellationKey?,
    @Assisted val onTaskCreate: ((SessionResults) -> TaskRequest),
    @Assisted val onTaskEvent: ((TaskEvent) -> Unit),
    @Assisted val onTaskResponse: ((ResponseCode, TaskResponse?, ProcessorType?) -> Unit),
    private val lifecycleObserver: LifecycleObserver,
    private val processorFactory: ProcessorFactory,
    private val timeSource: TimeSource,
    private val processorExecutor: ProcessorExecutor,
) {

    /**
     * Runs the task.
     *
     * @return a [Job] that represents the task execution.
     */
    fun run(sessionResults: SessionResults?): Job {
        var taskResponseWrapper: TaskResponseWrapper? = null
        val taskRequest =
            if (sessionResults == null) {
                SkippingTaskRequest(SkippingReason.INPUT_NOT_READY)
            } else {
                onTaskCreate(sessionResults)
            }
        taskMetadata.updateState(TaskState.STARTED, timeSource.instant())

        // Get the processor of the task. Each processor should be registered in a ProcessorFactory.
        val (processorType, processor) =
            processorFactory.getProcessor(taskRequest) ?: Pair(null, null)

        Log.i(
            TAG,
            String.format(
                "Starting task [%s] with processor type: %s",
                taskMetadata.taskId,
                processorType,
            ),
        )
        lifecycleObserver.onTaskStart(taskRequest, taskMetadata, processorType)

        val job =
            scope.launch {
                runCatching {
                        taskResponseWrapper =
                            processorExecutor.execute(
                                taskRequest,
                                processor,
                                processorType,
                                taskMetadata,
                                onTaskEvent,
                            )
                    }
                    .onFailure {
                        Log.w(
                            TAG,
                            String.format("Exception in running task [%s]", taskMetadata.taskId),
                            it,
                        )
                    }
            }

        job.invokeOnCompletion {
            taskMetadata.updateState(TaskState.COMPLETED, timeSource.instant())
            val responseCode = taskResponseWrapper?.responseCode ?: ResponseCode.CODE_CANCELLED
            val response = taskResponseWrapper?.response
            val processorErrorReason = taskResponseWrapper?.processorErrorReason
            Log.i(
                TAG,
                String.format(
                    "Task [%s] completed with responseCode: %s, processorErrorReason: %s, running time: %s ms",
                    taskMetadata.taskId,
                    responseCode,
                    processorErrorReason,
                    taskMetadata.getRunningTime().toMillis(),
                ),
            )

            lifecycleObserver.onTaskComplete(
                response,
                responseCode,
                processorErrorReason,
                taskMetadata,
                processorType,
            )
            onTaskResponse(responseCode, response, processorType)
        }
        return job
    }

    fun isPending(): Boolean = taskMetadata.isPending()

    /**
     * Releases the task if the task has not been scheduled, by invoking the [onTaskResponse] with a
     * cancelled response code.
     */
    fun release() {
        if (!taskMetadata.isScheduled()) {
            lifecycleObserver.onTaskStart(
                SkippingTaskRequest(SkippingReason.INPUT_NOT_READY),
                taskMetadata,
                processorType = null,
            )
            lifecycleObserver.onTaskComplete(
                null,
                ResponseCode.CODE_CANCELLED,
                processorErrorReason = null,
                taskMetadata,
                processorType = null,
            )
            onTaskResponse(ResponseCode.CODE_CANCELLED, null, null)
        }
    }

    fun setToInQueue() {
        taskMetadata.updateState(TaskState.IN_QUEUE, timeSource.instant())
    }

    fun isReadyToSchedule(existingSessionEventsKeys: List<SessionEventKey>): Boolean =
        requiredEvents.all { existingSessionEventsKeys.contains(it) }

    fun setToSkipped() {
        taskMetadata.updateState(TaskState.SKIPPED, timeSource.instant())
    }

    fun isSkippable(existingSessionEventsKeys: List<SessionEventKey>): Boolean =
        requiredEvents.any {
            it is SessionEventKey.SessionTaskEventKey &&
                !existingSessionEventsKeys.contains(it) &&
                existingSessionEventsKeys.contains(
                    SessionEventKey.SessionTaskCompleteEventKey(it.taskName)
                )
        }

    /** Dagger-assisted factory that creates [TaskRunner] instances. */
    @AssistedFactory
    internal interface Factory {

        fun create(
            scope: CoroutineScope,
            taskMetadata: TaskMetadata,
            requiredEvents: Set<SessionEventKey> = emptySet(),
            taskCancellationKey: TaskCancellationKey? = null,
            onTaskCreate: ((SessionResults) -> TaskRequest),
            onTaskEvent: ((TaskEvent) -> Unit) = {},
            onTaskResponse: ((ResponseCode, TaskResponse?, ProcessorType?) -> Unit) = { _, _, _ -> },
        ): TaskRunner
    }

    data class TaskResponseWrapper(
        val response: TaskResponse?,
        val responseCode: ResponseCode,
        val processorErrorReason: ProcessorErrorReason? = null,
    )

    private companion object {
        val TAG = "TaskRunner"
    }
}
