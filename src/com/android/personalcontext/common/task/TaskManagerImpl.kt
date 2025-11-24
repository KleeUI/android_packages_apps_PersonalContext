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
import com.android.personalcontext.common.config.ConfigProvider
import com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
import com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.dagger.BackgroundContext
import com.android.personalcontext.dagger.BackgroundExecutor
import java.time.Instant
import java.util.Optional
import java.util.PriorityQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class TaskManagerImpl
@Inject
internal constructor(
    @BackgroundContext private val backgroundContext: CoroutineContext,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
    private val taskRunnerFactory: TaskRunner.Factory,
    private val longIdGenerator: UuidGenerator<Long>,
    private val timeSource: TimeSource,
    private val taskDatabaseAgent: Optional<TaskDatabaseAgent>,
    private val sessionCompleteEventProvider: SessionCompleteEventProvider,
    private val configProvider: ConfigProvider,
    private val sessionConfigMap: Map<SessionType, @JvmSuppressWildcards SessionConfig>,
    private val sessionMap: SessionMap,
    private val lifecycleObserver: LifecycleObserver,
) : TaskManager {
    override val debugInfo: String
        get() =
            "Queued tasks: ${tasksQueue.size}, " +
                "ids: ${tasksQueue.map { it.taskMetadata.taskId }}\n " +
                "Running tasks: ${runningTasksMap.values.sumOf { it.size }}, " +
                "ids: ${runningTasksMap.values.flatMap { runningTasksSet -> runningTasksSet.map { it.taskRunner.taskMetadata.taskId } }}"

    private val sessionFlag
        get() = configProvider.config.sessionFlag

    // Sort tasks by priority descending. Tasks with the same priority will be sorted FIFO.
    private val tasksQueue: PriorityQueue<TaskRunner> =
        PriorityQueue(
            DEFAULT_INITIAL_CAPACITY,
            compareByDescending<TaskRunner> { it.taskMetadata.taskConfig.priority }
                .thenBy { it.taskMetadata.submitTime },
        )

    // The state flow to trigger task scheduling. The value is the round of the task scheduling.
    private val taskScheduleFlow = MutableStateFlow<Long>(0L)
    // The session ids that need to be scheduled.
    private val sessionScheduleFlow =
        MutableSharedFlow<Long>(100, extraBufferCapacity = Int.MAX_VALUE)

    private var firstSessionId: AtomicLong = AtomicLong(0L)

    private val scheduleMutex = Mutex()

    init {
        backgroundScope.launch {
            taskScheduleFlow.collect {
                runCatching { scheduleMutex.withLock { runTasks() } }
                    .onFailure { e -> Log.wtf(TAG, "Failed to run tasks: %s", e) }
            }
        }
        backgroundScope.launch {
            sessionScheduleFlow.collect {
                runCatching {
                        scheduleMutex.withLock { scheduleTasks(it) }
                        taskScheduleFlow.update { value -> value + 1 }
                    }
                    .onFailure { e -> Log.wtf(TAG, "Failed to schedule session: %s", e) }
            }
        }
    }

    data class RunningTask(val job: Job, val taskRunner: TaskRunner)

    private val runningTasksMap = ConcurrentHashMap<TaskLabel, MutableSet<RunningTask>>()

    override suspend fun createSession(
        ttl: Duration,
        sessionType: SessionType,
        sessionTag: SessionTag,
        coroutineContext: CoroutineContext?,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag,
    ): SessionView {
        val sessionId = longIdGenerator.randomUUID()
        val sessionCreationTime = timeSource.instant()
        firstSessionId.compareAndSet(0L, sessionId)

        return scheduleMutex.withLock {
            createSessionInternal(
                sessionId,
                ttl,
                sessionType,
                sessionTag,
                coroutineContext,
                generateSessionResultsTag,
                sessionCreationTime,
            )
        }
    }

    override fun submitTask(
        sessionId: Long,
        taskName: TaskName,
        taskConfig: TaskConfig?,
        requiredEvents: Set<SessionEventKey>,
        taskCancellationKey: TaskCancellationKey?,
        onTaskCreate: ((SessionResults) -> TaskRequest),
        onTaskEvent: ((TaskEvent) -> Unit),
        onTaskResponse: ((ResponseCode, TaskResponse?) -> Unit),
    ): String? {
        val session = sessionMap.getSession(sessionId) ?: return null
        if (!session.sessionState.acceptingTasks) {
            Log.w(TAG, "Add Task to ${session.sessionId} failed.")
            return null
        }
        val taskId = longIdGenerator.randomUUID().toString()
        val internalTaskConfig =
            getTaskConfigOrCreateFromSessionConfig(taskConfig, session.sessionMetadata.sessionType)
        val taskMetadata =
            TaskMetadata(
                sessionId = sessionId,
                sessionMetadata = session.sessionMetadata,
                taskId = taskId,
                taskName = taskName,
                taskConfig = internalTaskConfig,
                submitTime = timeSource.instant(),
            )

        val taskRunner =
            taskRunnerFactory.create(
                scope = session.scope,
                taskMetadata = taskMetadata,
                requiredEvents = requiredEvents,
                taskCancellationKey = taskCancellationKey,
                onTaskCreate = { sessionResults ->
                    runCatching { onTaskCreate(sessionResults) }
                        .getOrDefault(SkippingTaskRequest(SkippingReason.CREATE_INPUT_EXCEPTION))
                },
                onTaskEvent = { event ->
                    runCatching {
                            lifecycleObserver.onTaskEvent(event, taskMetadata)
                            session.addSessionEvent(
                                SessionEvent.SessionTaskEvent(
                                    SessionEventKey.SessionTaskEventKey(
                                        taskName,
                                        event::class.java,
                                    ),
                                    event,
                                )
                            )
                            onTaskEvent(event)
                            val unused = sessionScheduleFlow.tryEmit(sessionId)
                        }
                        .onFailure {
                            Log.w(
                                TAG,
                                "Task[$taskId($taskName)]: Failed to invoke onTaskEvent: $it",
                            )
                        }
                },
                onTaskResponse = { responseCode, response, processorType ->
                    Log.i(TAG, "Task[$taskId($taskName)]: onTaskResponse: $responseCode")

                    runCatching { onTaskResponse(responseCode, response) }
                        .onFailure {
                            Log.w(
                                TAG,
                                "Task[$taskId($taskName)]: Failed to invoke onTaskResponse: $it",
                            )
                        }

                    // Ensures the task runner is removed from the session after the onResponse
                    // callback and
                    // add the SessionTaskCompleteEventKey.

                    session.addSessionEvent(
                        SessionEvent.SessionTaskCompleteEvent(
                            SessionEventKey.SessionTaskCompleteEventKey(taskName),
                            responseCode,
                            response,
                            processorType,
                        )
                    )
                    session.removeTaskRunner(taskId)
                    val unused = sessionScheduleFlow.tryEmit(sessionId)
                },
            )

        session.addTaskRunner(taskId, taskRunner)

        Log.i(TAG, "submitted Task[$taskId($taskName)][$internalTaskConfig] to $session")

        val unused = sessionScheduleFlow.tryEmit(sessionId)
        return taskId
    }

    override suspend fun destroy() {
        scheduleMutex.withLock {
            Log.i(TAG, "destroying all sessions")
            for (session in sessionMap.getAllSessions()) {
                val unused = destroySession(session.sessionId)
            }
            sessionMap.removeAllSessions()
        }
    }

    override fun emitSessionExternalEvent(sessionId: Long, event: TaskEvent) {
        // Check if there are any pending tasks that are ready to run. If so, add them to the queue.
        val session = sessionMap.getSession(sessionId) ?: return

        // Save the event to the specified session.
        session.addSessionEvent(
            SessionEvent.SessionExternalEvent(
                SessionEventKey.SessionExternalEventKey(event::class.java),
                event,
            )
        )

        lifecycleObserver.onExternalEvent(event, session.sessionMetadata)

        val unused = sessionScheduleFlow.tryEmit(sessionId)
    }

    override fun isSessionActive(sessionId: Long): Boolean =
        sessionMap.getSession(sessionId) != null

    override suspend fun destroySession(sessionId: Long): SessionResults? {
        val session = sessionMap.getSession(sessionId)
        // If the session doesn't exist or is already completed, return.
        if (session == null || session.sessionState.isCompleted) {
            return null
        }
        // Seal the session first if it's not sealed yet to ensure there are no more tasks added to
        // the
        // session.
        session.seal()
        val events =
            session.destroy(
                sessionCompleteEventProvider,
                lifeCycleCompleted =
                    sessionMap.getSessionLifecycleJob(sessionId)?.isCompleted ?: true,
            )

        sessionMap.removeSessionLifecycleJob(sessionId)?.cancel()

        // Log the session complete event.
        lifecycleObserver.onSessionComplete(
            sessionId,
            session.sessionMetadata,
            session.sessionStartTime,
            session.sessionCompleteTime,
            session.sessionCompleteEvent,
            sessionId == firstSessionId.get(),
        )

        val sessionResultsTag =
            session.sessionMetadata.sessionResultsTag ?: SessionResultsTag.newBuilder().build()
        val overallTTL =
            minOf(
                maxOf(sessionResultsTag.searchableTtlMs, sessionResultsTag.referenceableTtlMs),
                sessionFlag.sessionCacheMaxTtl.inWholeMilliseconds,
            )
        Log.i(
            TAG,
            "Check whether should delay session removal," +
                " searchableTtlMs: ${sessionResultsTag.searchableTtlMs}, referenceableTtlMs: ${sessionResultsTag.referenceableTtlMs}, sessionCacheMaxTtlMs: ${sessionFlag.sessionCacheMaxTtl.inWholeMilliseconds}, overallTTL: $overallTTL",
        )
        val job =
            backgroundScope.launch {
                runCatching {
                    if (overallTTL > 0L) {
                        // Save session data to the database if the ttl is not zero.
                        if (taskDatabaseAgent.isPresent()) {
                            taskDatabaseAgent
                                .get()
                                .insertSessionData(sessionId, session.sessionMetadata, events)
                        }
                    }
                }

                // Remove the session from the in-memory sessions after the session data is saved to
                // the
                // db.
                sessionMap.removeSession(
                    sessionId,
                    minOf(overallTTL, MAX_DURATION_OF_RAM_CACHE.inWholeMilliseconds),
                )
                Log.i(TAG, "destroyed session: $session")
            }

        return SessionResults(events)
    }

    /**
     * Runs the tasks from the front of the [tasksQueue], until the queue is empty or the front task
     * hits its rate limit.
     */
    private suspend fun runTasks() {
        Log.i(TAG, "runTasks, tasksQueue size[${tasksQueue.size}]")

        // Run all the tasks whose scope is inactive. This is to return the response of these tasks
        // ASAP to unblock client-side operations.
        for (taskRunner in tasksQueue.filter { !it.scope.isActive }) {
            tasksQueue.remove(taskRunner)
            val unused = taskRunner.run(null)
        }
        while (tasksQueue.isNotEmpty()) {
            val taskRunner = tasksQueue.peek() ?: break
            val taskMetadata = taskRunner.taskMetadata
            // Break if the front task has reached its rate limit.
            val curRunning = runningTasksMap.get(taskMetadata.taskConfig.taskLabel)?.size ?: 0
            if (curRunning >= taskMetadata.taskConfig.taskLabel.rateLimit) {
                Log.i(TAG, "runTasks: stop due to rate limit hit")
                break
            }

            // Break if there are running tasks with higher priority.
            if (
                runningTasksMap.values.any { runningTasksSet ->
                    runningTasksSet.any {
                        it.taskRunner.taskMetadata.taskConfig.priority >
                            taskMetadata.taskConfig.priority
                    }
                }
            ) {
                Log.i(TAG, "runTasks: stop due to higher priority task running")
                break
            }

            tasksQueue.poll()
            val runningTask: RunningTask
            val job =
                taskRunner
                    .run(sessionMap.getSession(taskMetadata.sessionId)?.getSessionResults())
                    .also {
                        runningTask = RunningTask(it, taskRunner)
                        runningTasksMap
                            .getOrPut(taskMetadata.taskConfig.taskLabel) { mutableSetOf() }
                            .add(runningTask)
                    }
            job.invokeOnCompletion {
                backgroundScope.launch {
                    scheduleMutex.withLock {
                        runningTasksMap.get(taskMetadata.taskConfig.taskLabel)?.remove(runningTask)
                        // Trigger other tasks if there are any ready. It's required since some
                        // tasks may be
                        // blocked by the rate limit.
                        taskScheduleFlow.update { value -> value + 1 }
                    }
                }
            }
        }
    }

    override suspend fun referToSessionOrCreateNewSession(
        ttl: Duration,
        sessionType: SessionType,
        sessionTag: SessionTag,
        coroutineContext: CoroutineContext?,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag,
        predicateFn: (SessionMetadata) -> Boolean,
        taskSubmitFn: (SessionView) -> Unit,
    ): SessionView {
        val sessionCreationTime = timeSource.instant()
        // First check eligibility. If it's not eligible, return an empty session.
        val sessionId = longIdGenerator.randomUUID()
        firstSessionId.compareAndSet(0L, sessionId)

        // Then try to refer to an existing session. If found, return the referred session.
        // Note: System health check is not performed here as referred sessions are considered as
        // very lightweight.

        var referredSession: ReferredSession? = null
        var createdSession: SessionView? = null

        val referenceableCompletedSessions =
            if (taskDatabaseAgent.isPresent()) {
                taskDatabaseAgent.get().getAllReferenceableSessionMetadatasByType(sessionType)
            } else {
                emptyList()
            }

        // Synchronize the access to the referredSession and createdSession.
        scheduleMutex.withLock {
            referredSession =
                referToSessionInternal(
                    sessionType,
                    sessionTag,
                    referenceableCompletedSessions,
                    predicateFn,
                )
            if (referredSession == null) {
                createdSession =
                    createSessionInternal(
                        sessionId,
                        ttl,
                        sessionType,
                        sessionTag,
                        coroutineContext,
                        generateSessionResultsTag,
                        sessionCreationTime,
                    )
            }
        }

        if (createdSession != null) {
            taskSubmitFn(createdSession)
            sealSession(createdSession.sessionId)
            return createdSession
        }
        checkNotNull(referredSession) { "referredSession should not be null" }

        var newSessionResultsTag: SessionResultsTag?

        val sessionView =
            when (referredSession) {
                is ReferredSession.ReferredInMemorySession -> {
                    newSessionResultsTag =
                        SessionResultsTag.newBuilder()
                            .setReferenceableTtlMs(0L)
                            .setSearchableTtlMs(
                                referredSession.session.sessionMetadata.sessionResultsTag
                                    ?.searchableTtlMs ?: 1.days.inWholeMilliseconds
                            )
                            .build()
                    SessionView(
                        sessionId,
                        SessionMetadata(
                            referredSession.session.sessionMetadata.referencedSessionId,
                            sessionType,
                            sessionCreationTime,
                            sessionTag,
                            newSessionResultsTag,
                        ),
                        referredSession.session.getSessionEventsFlow(),
                    )
                }
                is ReferredSession.ReferredCachedSession -> {
                    newSessionResultsTag =
                        SessionResultsTag.newBuilder()
                            .setReferenceableTtlMs(0L)
                            .setSearchableTtlMs(
                                referredSession.sessionResultsTag?.searchableTtlMs
                                    ?: 1.days.inWholeMilliseconds
                            )
                            .build()
                    SessionView(
                        sessionId,
                        SessionMetadata(
                            referredSession.referencedSessionId,
                            sessionType,
                            sessionCreationTime,
                            sessionTag,
                            newSessionResultsTag,
                        ),
                        (taskDatabaseAgent
                                .get()
                                .getSessionResultsBySessionId(referredSession.referencedSessionId)
                                ?.eventData ?: emptyList())
                            .asFlow(),
                    )
                }
            }

        // Logs the session start and complete events.
        lifecycleObserver.onSessionStart(sessionId, sessionView.sessionMetadata)
        lifecycleObserver.onSessionComplete(
            sessionId,
            sessionView.sessionMetadata,
            null,
            timeSource.instant(),
            sessionCompleteEventProvider.generateSessionCompleteEvent(
                sessionId,
                sessionView.sessionMetadata,
            ),
            sessionId == firstSessionId.get(),
        )

        // Saves the session metadata to the database.
        if (taskDatabaseAgent.isPresent()) {
            taskDatabaseAgent.get().insertSessionMetadata(sessionId, sessionView.sessionMetadata)
        }

        return sessionView
    }

    private suspend fun createSessionInternal(
        sessionId: Long,
        ttl: Duration,
        sessionType: SessionType,
        sessionTag: SessionTag,
        coroutineContext: CoroutineContext?,
        generateSessionResultsTag: (SessionResults) -> SessionResultsTag,
        sessionCreationTime: Instant,
    ): SessionView {
        val (session, lifecycleJob) =
            sessionMap.addSession(
                sessionId,
                ttl,
                sessionType,
                sessionTag,
                coroutineContext,
                generateSessionResultsTag,
                sessionCreationTime,
            )
        val unused = sessionScheduleFlow.tryEmit(sessionId)
        if (lifecycleJob == null) {
            val sessionCompleteEvent =
                sessionCompleteEventProvider.generateSessionCompleteEvent(
                    sessionId,
                    session.sessionMetadata,
                )
            lifecycleObserver.onSessionComplete(
                sessionId,
                session.sessionMetadata,
                null,
                timeSource.instant(),
                sessionCompleteEvent,
                sessionId == firstSessionId.get(),
            )
            return SessionView(sessionId, session.sessionMetadata, flowOf(sessionCompleteEvent))
        } else {
            lifecycleJob.invokeOnCompletion {
                Log.i(TAG, "Session life cycle job completed $sessionId")
                // Use sessionScheduleFlow to destroy the session upon expiration for single-filed
                // session &
                // life cycle jobmanagement.
                val unused2 = sessionScheduleFlow.tryEmit(session.sessionId)
            }
            lifecycleJob.start()

            Log.i(TAG, "Activating session: $session")
            session.activate()
            return SessionView(sessionId, session.sessionMetadata, session.getSessionEventsFlow())
        }
    }

    override suspend fun getSessionView(
        sessionType: SessionType,
        predicateFn: (SessionMetadata) -> Boolean,
    ): SessionView? {

        Log.i(TAG, "getSessionView: $sessionType")

        // Get all in memory sessions of the given session type.
        val targetActiveSessions: List<Session> =
            sessionMap
                .getAllSessions()
                .filter { it.sessionMetadata.sessionType == sessionType }
                .toList()
                .sortedByDescending { it.sessionMetadata.sessionCreationTime }

        // Check the in memory sessions first. If found, return the session view.
        for (session in targetActiveSessions) {
            if (
                session.sessionMetadata.sessionType == sessionType &&
                    predicateFn(session.sessionMetadata)
            ) {
                Log.i(TAG, "get in memory session: $session")
                return SessionView(
                    session.sessionId,
                    session.sessionMetadata,
                    session.getSessionEventsFlow(),
                )
            }
        }

        // If not found, get the session from database.
        if (taskDatabaseAgent.isPresent()) {
            val sessionMetadata =
                taskDatabaseAgent
                    .get()
                    .getAllSessionMetadatasByTypeFlow(sessionType)
                    .first()
                    .firstOrNull { predicateFn(it) }
            if (sessionMetadata == null) {
                Log.i(TAG, "No session found, return null.")
                return null
            }

            val referencedSessionId = sessionMetadata.referencedSessionId
            // If the referenced session is an in memory session, get the session events from the in
            // memory session. Otherwise, get the session events from the database.
            val sessionFlow =
                if (targetActiveSessions.any { it.sessionId == referencedSessionId }) {
                    val targetActiveSession =
                        targetActiveSessions.first { it.sessionId == referencedSessionId }
                    targetActiveSession.getSessionEventsFlow()
                } else {
                    val sessionResult =
                        taskDatabaseAgent
                            .get()
                            .getSessionResultsBySessionId(sessionMetadata.referencedSessionId)

                    Log.i(TAG, "get completed session: ${sessionMetadata.referencedSessionId}")
                    sessionResult?.eventData?.asFlow()
                }

            if (sessionFlow == null) {
                Log.i(TAG, "No session found, return null.")
                return null
            }

            return SessionView(sessionMetadata.referencedSessionId, sessionMetadata, sessionFlow)
        }

        Log.i(TAG, "No session found, return null.")
        return null
    }

    internal sealed interface ReferredSession {
        data class ReferredCachedSession(
            val referencedSessionId: Long,
            val sessionResultsTag: SessionResultsTag?,
        ) : ReferredSession

        data class ReferredInMemorySession(val session: Session) : ReferredSession
    }

    private fun referToSessionInternal(
        sessionType: SessionType,
        sessionTag: SessionTag,
        referenceableCompletedSessions: List<SessionMetadata>,
        predicateFn: (SessionMetadata) -> Boolean,
    ): ReferredSession? {
        val now = timeSource.instant()
        val targetActiveSessions =
            sessionMap
                .getAllSessions()
                .filter {
                    if (it.sessionMetadata.sessionType != sessionType) {
                        return@filter false
                    }
                    val sessionResultsTag = it.sessionMetadata.sessionResultsTag
                    if (
                        // If the session results tag is not null, it means the session is completed
                        // and
                        // sessionResultTag is generated. If the session is not completed, it should
                        // be always
                        // referencable.
                        sessionResultsTag != null &&
                            it.sessionMetadata.sessionCreationTime
                                .plusMillis(sessionResultsTag.referenceableTtlMs ?: 0L)
                                .isBefore(now)
                    ) {
                        return@filter false
                    }
                    return@filter true
                }
                .toList()
                .sortedByDescending { it.sessionMetadata.sessionCreationTime }

        // Refer to running sessions. Only refer to the session if it meets the following
        // conditions:
        // 1. The session type is the same as the target session type.
        // 2. The session eligibility is the same as the target session eligibility.
        // 3. The predicateFn returns true.
        for (session in targetActiveSessions) {
            Log.i(
                TAG,
                "Compare to in memory session: $session ${session.sessionMetadata.sessionTag} $sessionTag",
            )

            if (predicateFn(session.sessionMetadata)) {
                Log.i(TAG, "refer to in memory session: $session")
                return ReferredSession.ReferredInMemorySession(session)
            }
        }

        // Refer to completed sessions.
        for (sessionMetadata in referenceableCompletedSessions) {
            if (predicateFn(sessionMetadata)) {
                Log.i(TAG, "refer to cached session: ${sessionMetadata.referencedSessionId}")
                return ReferredSession.ReferredCachedSession(
                    sessionMetadata.referencedSessionId,
                    sessionMetadata.sessionResultsTag,
                )
            }
        }
        Log.i(TAG, "No session found, cannot refer to any session.")
        return null
    }

    override fun sealSession(sessionId: Long) {
        val session = sessionMap.getSession(sessionId) ?: return
        Log.i(TAG, "sealed session: $session")
        session.seal()
        val unused = sessionScheduleFlow.tryEmit(sessionId)
    }

    override fun getActiveSession(sessionId: Long): SessionView? {
        return sessionMap.getSession(sessionId)?.let {
            SessionView(it.sessionId, it.sessionMetadata, it.getSessionEventsFlow())
        }
    }

    override suspend fun cancelTasksByLabel(
        taskLabel: TaskLabel,
        cutoff: Instant,
        cancellationKey: TaskCancellationKey?,
    ) {
        scheduleMutex.withLock { cancelTasksByLabelInternal(taskLabel, cutoff, cancellationKey) }
    }

    /**
     * Cancels the tasks of the [TaskLabel] that are submitted before the [cutoff] time.
     *
     * @param taskLabel The [TaskLabel] of the tasks to cancel.
     * @param cutoff The cutoff time. Tasks submitted before this time will be cancelled.
     * @param cancellationKey The [TaskCancellationKey] of the tasks to cancel. If specified, only
     *   tasks with the same cancellation key will be cancelled.
     * @param excludeSessionId The session id to exclude from the cancellation.
     */
    private fun cancelTasksByLabelInternal(
        taskLabel: TaskLabel,
        cutoff: Instant,
        cancellationKey: TaskCancellationKey? = null,
        excludeSessionId: Long? = null,
    ) {
        // Cancel running tasks of the same type. Do the indicator check if specified.
        for (runningTask in runningTasksMap.get(taskLabel) ?: emptySet()) {
            if (
                runningTask.taskRunner.taskMetadata.submitTime < cutoff &&
                    (cancellationKey == null ||
                        runningTask.taskRunner.taskCancellationKey == cancellationKey) &&
                    runningTask.taskRunner.taskMetadata.sessionId != excludeSessionId
            ) {
                Log.i(
                    TAG,
                    "Running task is cancelled, taskId: ${runningTask.taskRunner.taskMetadata.taskId}",
                )
                runningTask.job.cancel()
            }
        }

        // Mark queued tasks of the same [TaskLabel] as skipped. Do the dedeup check if specified.
        for (taskRunner in
            tasksQueue.filter {
                it.taskMetadata.taskConfig.taskLabel == taskLabel &&
                    it.taskMetadata.submitTime < cutoff &&
                    (cancellationKey == null || it.taskCancellationKey == cancellationKey) &&
                    it.taskMetadata.sessionId != excludeSessionId
            }) {
            tasksQueue.remove(taskRunner)
            taskRunner.setToSkipped()
            taskRunner.release()
            Log.i(TAG, "Queued task is cancelled, taskId: ${taskRunner.taskMetadata.taskId}")
        }

        // Mark all pending tasks of the same [TaskLabel] that haven't been scheduled as skipped.
        // Check
        // the cancellationKey if specified.
        for (session in sessionMap.getAllSessions().filter { it.sessionId != excludeSessionId }) {
            for (taskRunner in session.getTaskRunnersByLabel(taskLabel)) {
                if (
                    taskRunner.isPending() &&
                        taskRunner.taskMetadata.submitTime < cutoff &&
                        (cancellationKey == null ||
                            taskRunner.taskCancellationKey == cancellationKey)
                ) {
                    taskRunner.setToSkipped()
                    taskRunner.release()
                    Log.i(
                        TAG,
                        "Pending task from session is cancelled, taskId: ${taskRunner.taskMetadata.taskId}",
                    )
                }
            }
        }
    }

    /** Schedules tasks with the given [session]. */
    private suspend fun scheduleTasks(sessionId: Long) {
        val session = sessionMap.getSession(sessionId) ?: return
        if (!session.sessionState.eligibleForScheduling) {
            Log.i(TAG, "Session $session is not in the state to schedule tasks.")
            return
        }

        if (sessionMap.getSessionLifecycleJob(sessionId)?.isCompleted == true) {
            Log.i(TAG, "Session $session life cycle job is completed and it should be destroyed.")
            val unused = destroySession(sessionId)
            return
        }
        if (session.isSealedAndAllTasksFinished()) {
            Log.i(TAG, "Schedule $session and it should be destroyed.")
            val unused = destroySession(sessionId)
            return
        }
        Log.i(TAG, "Schedule $session.")

        val sessionResults = session.getSessionResults()
        val existingSessionEventsKeys = sessionResults.eventData.map { it.sessionEventKey }
        for (taskRunner in session.getReadyTaskRunners(existingSessionEventsKeys)) {
            val taskMetadata = taskRunner.taskMetadata
            Log.i(
                TAG,
                "Schedule task - id: ${taskMetadata.taskId}, taskLabel: ${taskMetadata.taskConfig.taskLabel}",
            )
            // Cancel previous tasks of the same [TaskLabel] if the current task is interactive.
            if (taskMetadata.taskConfig.taskLabel.interactive) {
                // If a later submitted task is already scheduled, skip the current task.
                if (laterTaskWithSameTypeAlreadyScheduled(taskRunner)) {
                    taskRunner.setToSkipped()
                    taskRunner.release()
                    continue
                }
                // The interactive is on the session level, so avoid cancelling tasks from the
                // same session.
                cancelTasksByLabelInternal(
                    taskMetadata.taskConfig.taskLabel,
                    cutoff = taskMetadata.submitTime,
                    excludeSessionId = taskMetadata.sessionId,
                )
            }

            if (taskRunner.taskCancellationKey != null) {
                // Cancel previous tasks of the same [TaskLabel] and cancellationKey.
                cancelTasksByLabelInternal(
                    taskMetadata.taskConfig.taskLabel,
                    cutoff = taskMetadata.submitTime,
                    cancellationKey = taskRunner.taskCancellationKey,
                )
            }
            // The current taskRunner might have already been scheduled (triggered by the release of
            // the
            // previous taskRunner). Avoid scheduling it twice.
            if (taskRunner.isPending()) {
                taskRunner.setToInQueue()
                tasksQueue.add(taskRunner)
            }
        }
        for (taskRunner in session.getSkippableTaskRunners(existingSessionEventsKeys)) {
            taskRunner.setToSkipped()
            taskRunner.release()
        }
    }

    /**
     * Checks if there is any later submitted task of the same [TaskLabel] already scheduled.
     * Excluding the tasks within the same session.
     */
    private fun laterTaskWithSameTypeAlreadyScheduled(curTaskRunner: TaskRunner): Boolean {
        val curTaskMetadata = curTaskRunner.taskMetadata
        val curSessionId = curTaskMetadata.sessionId

        for (runningTask in
            runningTasksMap.get(curTaskMetadata.taskConfig.taskLabel) ?: emptySet()) {
            if (
                runningTask.taskRunner.taskMetadata.submitTime > curTaskMetadata.submitTime &&
                    runningTask.taskRunner.taskMetadata.sessionId != curSessionId
            ) {
                return true
            }
        }

        for (taskRunner in tasksQueue) {
            if (
                taskRunner.taskMetadata.taskConfig.taskLabel ==
                    curTaskMetadata.taskConfig.taskLabel &&
                    taskRunner.taskMetadata.submitTime > curTaskMetadata.submitTime &&
                    taskRunner.taskMetadata.sessionId != curSessionId
            ) {
                return true
            }
        }

        return false
    }

    private fun getTaskConfigOrCreateFromSessionConfig(
        taskConfig: TaskConfig?,
        sessionType: SessionType,
    ): TaskConfig {
        if (taskConfig != null) {
            return taskConfig
        }
        val sessionConfig =
            sessionConfigMap[sessionType]
                ?: return InternalTaskConfig(
                    priority = DEFAULT_PRIORITY,
                    taskLabel = DEFAULT_TASK_LABEL.copy(sessionType = sessionType),
                )
        return InternalTaskConfig(
            priority = sessionConfig.sessionSchedulingConfig.priority,
            taskLabel =
                InternalTaskLabel(
                    sessionConfig.sessionSchedulingConfig.isInteractive,
                    sessionType = sessionType,
                ),
        )
    }

    data class InternalTaskConfig(
        override val priority: Int,
        override val taskLabel: InternalTaskLabel,
    ) : TaskConfig

    data class InternalTaskLabel(
        override val interactive: Boolean,
        override val rateLimit: Int = Int.MAX_VALUE,
        val sessionType: SessionType,
    ) : TaskLabel

    companion object {

        private val TAG = "TaskManagerImpl"

        // As elements are added to a priority queue, its capacity grows automatically.
        const val DEFAULT_INITIAL_CAPACITY = 11
        const val DEFAULT_PRIORITY: Int = 0

        val MAX_DURATION_OF_RAM_CACHE: Duration = 5.minutes

        val DEFAULT_TASK_LABEL: InternalTaskLabel =
            InternalTaskLabel(interactive = false, rateLimit = 1, sessionType = SessionType.UNKNOWN)
    }
}
