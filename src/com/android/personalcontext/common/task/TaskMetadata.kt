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
import java.time.Duration
import java.time.Instant

/** The metadata of a task. */
data class TaskMetadata(
    val sessionId: Long,
    val sessionMetadata: SessionMetadata,
    val taskId: String,
    val taskName: TaskName,
    val taskConfig: TaskConfig,
    val submitTime: Instant,
) {
    private var state: TaskState = TaskState.PENDING

    private val stateChangeHistory: MutableList<TaskChangeHistory> =
        mutableListOf(TaskChangeHistory(state, submitTime))

    // TODO: icerain - make it internal after the migration.
    fun updateState(newState: TaskState, currentTime: Instant) {
        Log.i(
            TAG,
            String.format("Set the state of TaskRunner[%s] from %s as %s.", taskId, state, newState),
        )
        state = newState
        stateChangeHistory.add(TaskChangeHistory(newState, currentTime))
    }

    // TODO: icerain - make it internal after the migration.
    fun isScheduled(): Boolean = SCHEDULED_STATES.contains(state)

    // TODO: icerain - make it internal after the migration.
    fun isPending(): Boolean = state == TaskState.PENDING

    // Returns the running time after the task is started. If the task is not started or the task is
    // not completed, returns Duration.ZERO.
    fun getRunningTime(): Duration {
        val startTime = getStartTime()
        val endTime = getEndTime()
        if (startTime == Instant.EPOCH || endTime == Instant.EPOCH) {
            return Duration.ZERO
        }

        return Duration.between(startTime, endTime)
    }

    fun getStartTime(): Instant =
        stateChangeHistory.lastOrNull { it.state == TaskState.STARTED }?.timestamp ?: Instant.EPOCH

    fun getEndTime(): Instant =
        stateChangeHistory.lastOrNull { COMPLETED_STATES.contains(it.state) }?.timestamp
            ?: Instant.EPOCH

    val useLegion: Boolean
        get() =
            sessionMetadata.sessionType == SessionType.MEMORY_GENERATION_LEGION ||
                sessionMetadata.sessionType == SessionType.MEMORY_GENERATION_LEGION_MANUAL

    private companion object {
        val SCHEDULED_STATES = setOf(TaskState.IN_QUEUE, TaskState.STARTED)
        val COMPLETED_STATES = setOf(TaskState.COMPLETED, TaskState.SKIPPED)
        val TAG = "TaskMetadata"
    }
}

data class TaskChangeHistory(val state: TaskState, val timestamp: Instant)

enum class TaskState {
    // Missing required events and pending to be scheduled.
    PENDING,
    // This TaskRunner is in queue waiting for execution.
    IN_QUEUE,
    // This TaskRunner has started execution.
    STARTED,
    // Should be skipped for scheduling.
    SKIPPED,
    // The task is completed.
    COMPLETED,
}
