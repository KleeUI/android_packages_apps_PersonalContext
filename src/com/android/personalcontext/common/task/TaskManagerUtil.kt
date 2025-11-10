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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.takeWhile

data class SessionResultsWithMetadata(
    val sessionResults: SessionResults,
    val sessionMetadata: SessionMetadata,
)

/**
 * Runs a task with a given [TaskRequest] and returns the [TaskResponse] when the task is completed.
 *
 * @param ttl the ttl of this task.
 * @param sessionType the [SessionType] of the task.
 * @param taskConfig the [TaskConfig] of the task.
 * @param taskRequest the [TaskRequest] to run the task.
 * @param onTaskEvent the callback function to handle the [TaskEvent]s.
 * @param taskNamePrefix the prefix of the task name.
 * @return the SessionResults and SessionMetadata of the session containing the task.
 */
suspend fun TaskManager.runOneTask(
    ttl: Duration = 5.minutes,
    sessionType: SessionType,
    taskRequest: TaskRequest,
    taskConfig: TaskConfig? = null,
    onTaskEvent: ((TaskEvent) -> Unit) = {},
    taskNamePrefix: String = "Task",
): SessionResultsWithMetadata =
    runTasksSequentially(
        ttl,
        sessionType,
        listOf(taskRequest),
        taskConfig,
        onTaskEvent,
        taskNamePrefix,
    )

/**
 * Runs a list of tasks sequentially.
 *
 * @param ttl the ttl of tasks.
 * @param sessionType the [SessionType] of the tasks.
 * @param taskConfig the [TaskConfig] of the tasks.
 * @param taskRequests the [TaskRequest]s to run the tasks.
 * @param onTaskEvent the callback function to handle the [TaskEvent]s.
 * @param taskNamePrefix the prefix of the task name.
 * @return the SessionResults and SessionMetadata of the session containing the tasks.
 */
suspend fun TaskManager.runTasksSequentially(
    ttl: Duration = 5.minutes,
    sessionType: SessionType,
    taskRequests: List<TaskRequest>,
    taskConfig: TaskConfig? = null,
    onTaskEvent: ((TaskEvent) -> Unit) = {},
    taskNamePrefix: String = "Task",
): SessionResultsWithMetadata {
    return coroutineScope {
        val session = createSession(ttl, sessionType, coroutineContext = currentCoroutineContext())

        for (index in taskRequests.indices) {
            submitTask(
                session.sessionId,
                TaskName("${taskNamePrefix}${index}"),
                taskConfig,
                requiredEvents =
                    if (index > 0) {
                        setOf(
                            SessionEventKey.SessionTaskCompleteEventKey(
                                taskName = TaskName("Task${index - 1}")
                            )
                        )
                    } else {
                        emptySet()
                    },
                onTaskCreate = { taskRequests[index] },
                onTaskEvent = onTaskEvent,
            )
        }
        sealSession(session.sessionId)
        val sessionResults = session.waitUntilCompleted()
        val sessionMetadata = session.sessionMetadata
        SessionResultsWithMetadata(sessionResults, sessionMetadata)
    }
}

/**
 * Creates and seals an empty session for the given [SessionType]. This is useful for scenarios like
 * deducting UI battery quota without running any tasks.
 *
 * @param sessionType The type of the session to create.
 */
suspend fun TaskManager.createAndSealEmptySession(sessionType: SessionType) {
    val session = createSession(5.minutes, sessionType)
    sealSession(session.sessionId)
}

/**
 * Waits for the session to emit the [SessionEventKey.SessionTaskEventKey].
 *
 * @param sessionEventKey the [SessionEventKey] to wait for.
 * @return the [SessionEvent] that matches the [sessionEventKey].
 */
suspend fun SessionView.waitUntilTaskEventOccurred(
    sessionEventKey: SessionEventKey.SessionTaskEventKey
): TaskEvent? =
    (runCatching { sessionEventFlow.firstOrNull { it.sessionEventKey == sessionEventKey } }
            .getOrNull() as? SessionEvent.SessionTaskEvent)
        ?.taskEvent

/**
 * Wait for the session to emit the [SessionEventKey.SessionTaskEventKey] or throw an exception.
 *
 * Example usage:
 * ```
 *  val session = taskManager.createSession(...)
 *  val taskEvent = try { session.waitUntilTaskEventOccurredOrThrow(taskEventKey) }
 *                 catch (e: TaskManagerException.SessionEventNotFoundException) {
 *                           // Handle the exception.
 *                 }
 * }
 * ```
 *
 * @param sessionEventKey the [SessionEventKey] to wait for.
 * @throws TaskManagerException.SessionEventNotFoundException if the session does not emit the
 *   [SessionEventKey.SessionTaskEventKey] or the session is completed.
 * @throws CancellationException if the coroutine is cancelled
 */
suspend fun SessionView.waitUntilTaskEventOccurredOrThrow(
    sessionEventKey: SessionEventKey.SessionTaskEventKey
): TaskEvent {
    val sessionEvent =
        sessionEventFlow.firstOrNull {
            it.sessionEventKey == sessionEventKey || it is SessionEvent.SessionCompleteEvent
        }
    if (sessionEvent is SessionEvent.SessionTaskEvent) {
        return sessionEvent.taskEvent
    }
    throw TaskManagerException.SessionEventNotFoundException(
        (sessionEvent as? SessionEvent.SessionCompleteEvent)?.sessionStatus
    )
}

/**
 * Wait for the session to emit all the [SessionEventKey] or throw an exception.
 *
 * Example usage:
 * ```
 *  val session = taskManager.createSession(...)
 *  val sessionResults = try { session.waitUntilSessionEventsOccurredOrThrow(sessionEventKeys) }
 *                 catch (e: TaskManagerException.SessionEventNotFoundException) {
 *                           // Handle the exception.
 *                 }
 * }
 * ```
 *
 * @param sessionEventKeys the [SessionEventKey] to wait for.
 * @throws TaskManagerException.SessionEventNotFoundException if the session does not emit the
 *   [SessionEventKey] or the session is completed.
 * @throws CancellationException if the coroutine is cancelled
 */
suspend fun SessionView.waitUntilSessionEventsOccurredOrThrow(
    sessionEventKeys: Set<SessionEventKey>
): SessionResults {
    val sessionEvents = mutableListOf<SessionEvent>()
    val requiredEventKeys = sessionEventKeys.toMutableSet()
    var sessionCompleteEvent: SessionEvent.SessionCompleteEvent? = null

    sessionEventFlow
        .takeWhile {
            sessionEvents.add(it)
            requiredEventKeys.remove(it.sessionEventKey)
            if (it is SessionEvent.SessionCompleteEvent) {
                sessionCompleteEvent = it
            }

            !requiredEventKeys.isEmpty()
        }
        .collect()

    if (requiredEventKeys.size == sessionEventKeys.size) {
        throw TaskManagerException.SessionEventNotFoundException(
            sessionCompleteEvent?.sessionStatus
        )
    }

    return SessionResults(sessionEvents)
}

/**
 * Waits for the session to emit the [SessionEventKey.SessionTaskCompleteEventKey].
 *
 * @param sessionEventKey the [SessionEventKey] to wait for.
 * @return the [TaskResponse] of the task.
 */
suspend fun SessionView.waitUntilTaskResponseOccurred(
    sessionEventKey: SessionEventKey.SessionTaskCompleteEventKey
): TaskResponse? =
    (runCatching { sessionEventFlow.firstOrNull { it.sessionEventKey == sessionEventKey } }
            .getOrNull() as? SessionEvent.SessionTaskCompleteEvent)
        ?.taskResponse

suspend fun SessionView.waitUntilCompleted(): SessionResults {
    val sessionEvents = mutableListOf<SessionEvent>()

    runCatching { sessionEventFlow.collect { sessionEvents.add(it) } }

    return SessionResults(sessionEvents)
}
