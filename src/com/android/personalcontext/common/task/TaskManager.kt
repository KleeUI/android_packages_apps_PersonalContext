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

import com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
import com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag
import java.time.Instant
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

/** TaskManager manages the scheduling and dependency of tasks. */
interface TaskManager {
    val debugInfo: String

    // ============================== Session Manipulation API
    // =======================================
    // These APIs will modify session data or session internal states.
    /**
     * Creates a session with given ttl. The session will be automatically closed after the ttl.
     * Session will be created successfully under the following conditions:
     * 1. It passes the SessionEligibility check. The eligibility check result is stored in the
     *    session data.
     * 2. It passes the System Health check. The system health check result is stored in the session
     *    data.
     *
     * Note:
     * 1. If the session data is not created successfully, a SessionView with empty session data
     *    will be returned.
     * 2. All the session creation will be logged even if the session data is not created
     *    successfully due to eligibility or system health check failures.
     *
     * @param ttl the ttl of the session.
     * @param sessionType the type of the session.
     * @param sessionTag The tag will be saved along with the session data, which can be used to
     *   filter the session when use [getSessionView] to get the session or
     *   [referToSessionOrCreateNewSession] to refer to the session.
     * @param coroutineContext the coroutine context of the session and its tasks. If null
     *   background context will be used to run the session and its tasks.
     * @param generateSessionResultsTag the function to generate [SessionResultsTag] after session
     *   is completed . It includes the information of the session data referenceable and searchable
     *   TTLs and other user customized information to identify the session.
     * @return the id of the session.
     */
    suspend fun createSession(
        ttl: Duration,
        sessionType: SessionType,
        sessionTag: SessionTag = SessionTag.newBuilder().build(),
        coroutineContext: CoroutineContext? = null,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag = { _ ->
            SessionResultsTag.newBuilder().build()
        },
    ): SessionView

    /**
     * Tries to refer to the most recent matched session or creates a new session if no matched
     * session is found with the given taskSubmitFn.
     *
     * Note:
     * 1. Regardless of referred or not, eligibility will be checked and return empty session data
     *    if the eligibility check fails.
     * 2. System health check is not performed when referring to a session, but will be checked when
     *    creating a new session.
     * 3. All the session creation will be logged even if the session data is not created
     *    successfully due to eligibility or system health check failures.
     *
     * @param ttl the ttl of the session.
     * @param sessionType the type of the session to refer to.
     * @param sessionTag The tag will be saved along with the session data, which can be used to
     *   filter the session when use [getSessionView] to get the session or
     *   [referToSessionOrCreateNewSession] to refer to the session.
     * @param coroutineContext the coroutine context of the session and its tasks. If null
     *   background context will be used to run the session and its tasks.
     * @param generateSessionResultsTag the function to generate [SessionResultsTag] after session
     *   is completed . It includes the information of the session data referenceable and searchable
     *   TTLs and other user customized information to identify the session.
     * @param predicateFn the function to check if the session should be referred to.
     * @param taskSubmitFn the function to submit tasks to the session.
     * @return the [SessionView] that refers to the most recent matched session or creates a new
     *   session if no matched session is found.
     */
    suspend fun referToSessionOrCreateNewSession(
        ttl: Duration,
        sessionType: SessionType,
        sessionTag: SessionTag,
        coroutineContext: CoroutineContext? = null,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag = { _ ->
            SessionResultsTag.newBuilder().build()
        },
        predicateFn: (SessionMetadata) -> Boolean,
        taskSubmitFn: (SessionView) -> Unit,
    ): SessionView

    /**
     * Seals the session. After invoking this method, no new tasks can be submitted to this session.
     * The session will be auto destroyed after all the tasks are completed.
     */
    fun sealSession(sessionId: Long)

    /**
     * Submits a task within a session.
     *
     * @param sessionId the id of the session that the task belongs to.
     * @param taskName the name of the task.
     * @param taskConfig the config of the task. If not provided, task config will be created on the
     *   fly based on the sessionConfig.
     * @param requiredEvents the event names that the task depends on.
     * @param taskCancellationKey the cancellation key of the task. If not null, previous tasks with
     *   the same [TaskType] and [TaskCancellationKey] will be cancelled when the current task is
     *   enqueued.
     * @param onTaskCreate the function to create a TaskRequest based on its dependencies. If when
     *   the dependencies are all met and find the task should not be run , the function should
     *   return a [SkippingTaskRequest].
     * @param onTaskEvent the function to invoke on a task event.
     * @param onTaskResponse the function to invoke on the task response.
     * @return the id of the task. If the session is not existing, returns null.
     */
    fun submitTask(
        sessionId: Long,
        taskName: TaskName,
        taskConfig: TaskConfig? = null,
        requiredEvents: Set<SessionEventKey> = emptySet(),
        taskCancellationKey: TaskCancellationKey? = null,
        onTaskCreate: ((SessionResults) -> TaskRequest) = {
            SkippingTaskRequest(SkippingReason.INPUT_NOT_READY)
        },
        onTaskEvent: ((TaskEvent) -> Unit) = {},
        onTaskResponse: ((ResponseCode, TaskResponse?) -> Unit) = { _, _ -> },
    ): String?

    /** Emits an event to a session. */
    fun emitSessionExternalEvent(sessionId: Long, event: TaskEvent)

    /** Destroys all the sessions and tasks. */
    suspend fun destroy()

    // ============================== Session Query API
    // ==============================================
    // Read-only APIs to query session data.
    /** Checks if the session is active. */
    fun isSessionActive(sessionId: Long): Boolean

    /** Gets [SessionView] of a given [sessionId]. If the session is destroyed, returns null. */
    fun getActiveSession(sessionId: Long): SessionView?

    /**
     * Gets the most recent [SessionView] session that the [predicateFn] returns true.
     *
     * @param sessionType the type of the session to get.
     * @param predicateFn the function to check if should return the session.
     * @return the [SessionView] of the most recent matching session.
     */
    suspend fun getSessionView(
        sessionType: SessionType,
        predicateFn: (SessionMetadata) -> Boolean,
    ): SessionView?

    // ============================== Pixel Screenshots Only API
    // =====================================
    // Please do not use this API in PSI without consulting the task infra team to avoid unexpected
    // behavior.
    /**
     * Cancels tasks of the given [TaskLabel] submitted before the [cutoff] time. If
     * [cancellationKey] is not null, only tasks with the same [cancellationKey] will be cancelled.
     *
     * @param taskLabel the [TaskLabel] of the tasks to cancel.
     * @param cutoff the cutoff time. Only tasks submitted before the cutoff time will be cancelled.
     * @param cancellationKey the cancellation key of a task. If not null, only tasks with the same
     *   [cancellationKey] will be cancelled.
     */
    suspend fun cancelTasksByLabel(
        taskLabel: TaskLabel,
        cutoff: Instant,
        cancellationKey: TaskCancellationKey? = null,
    )

    /** Destroys a session and cancels all the tasks within the session. */
    suspend fun destroySession(sessionId: Long): SessionResults?
}
