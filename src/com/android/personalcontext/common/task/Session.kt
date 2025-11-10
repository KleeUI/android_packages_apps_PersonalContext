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
import com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile

/**
 * A session is a group of tasks that are bound to a CUJ. Tasks within a session are under the same
 * scope.
 */
data class Session(
    val sessionId: Long,
    val sessionMetadata: SessionMetadata,
    val scope: CoroutineScope,
    val timeSource: TimeSource,
    val ttl: Duration,
    // A function to determine if the session data should be recorded to storage.
    val generateSessionResultsTag: (SessionResults) -> SessionResultsTag,
) {
    // The map of taskId to its [TaskRunner].
    private val taskRunnerMap = ConcurrentHashMap<String, TaskRunner>()
    private val sessionEvents: MutableList<SessionEvent> = mutableListOf()
    private val sessionEventsCountFlow = MutableStateFlow<Int>(0)
    val sessionState: SessionState = SessionState(sessionMetadata, timeSource)

    var sessionCompleteEvent: SessionEvent.SessionCompleteEvent? = null
        private set

    val sessionStartTime: Instant?
        get() =
            sessionState.stateHistory
                .firstOrNull { it.state == SessionOperationalState.ACTIVE }
                ?.timestamp

    val sessionCompleteTime: Instant?
        get() =
            sessionState.stateHistory
                .firstOrNull { it.state == SessionOperationalState.COMPLETED }
                ?.timestamp

    @Synchronized
    fun activate() {
        sessionState.activate()
    }

    @Synchronized
    fun seal() {
        sessionState.seal()
    }

    /**
     * Returns true if the session is sealed and all the tasks are completed which means this
     * session is ready to be destroyed.
     */
    fun isSealedAndAllTasksFinished(): Boolean {
        return sessionState.isSealed && taskRunnerMap.isEmpty()
    }

    @Synchronized
    fun addTaskRunner(taskId: String, taskRunner: TaskRunner) {
        if (!sessionState.acceptingTasks) {
            Log.i(
                TAG,
                String.format(
                    "Session[%s(%s) %s] task not accepting new tasks: %s. Current state: %s",
                    sessionId,
                    sessionState.toString(),
                    sessionMetadata.sessionType,
                    taskId,
                    sessionState.toString(),
                ),
            )
            return
        }
        taskRunnerMap[taskId] = taskRunner
    }

    @Synchronized
    fun removeTaskRunner(taskId: String) {
        taskRunnerMap.remove(taskId)
    }

    @Synchronized
    fun addSessionEvent(event: SessionEvent) {
        if (!sessionState.acceptingSessionEvents) { // Use the public query property
            Log.i(
                TAG,
                String.format(
                    "Session[%s(%s) %s] event not accepting new session events: %s. Current state: %s",
                    sessionId,
                    sessionState.toString(),
                    sessionMetadata.sessionType,
                    event,
                    sessionState.toString(),
                ),
            )
            return
        }

        sessionEvents.add(event)
        sessionEventsCountFlow.value = sessionEvents.size
    }

    @Synchronized fun getSessionResults(): SessionResults = SessionResults(sessionEvents.toList())

    fun getSessionEventsFlow(): Flow<SessionEvent> = flow {
        var newSessionEventIndex = 0
        sessionEventsCountFlow
            .transformWhile {
                // Emit all the new events since the last time the flow is collected.
                val newSessionEvents =
                    synchronized(this@Session) {
                        sessionEvents.subList(newSessionEventIndex, sessionEvents.size).toList()
                    }

                newSessionEventIndex += newSessionEvents.size
                for (event in newSessionEvents) {
                    emit(event)
                }
                // End the flow when the session is destroyed.
                it != SESSION_DESTROYED_EVENT_KEY
            }
            .collect { emit(it) }
    }

    /**
     * Destroys the session and cancels all the tasks within the session.
     *
     * @return the events of the session.
     */
    @Synchronized
    fun destroy(
        sessionCompleteEventProvider: SessionCompleteEventProvider,
        lifeCycleCompleted: Boolean,
    ): List<SessionEvent> {
        // Cancel all the scheduled tasks under this scope.
        scope.cancel()
        // Release all the non-scheduled tasks. For the scheduled tasks, they will be scheduled
        // normally
        // but since the coroutine scope is cancelled, the task will complete immediately once it is
        // started running.
        if (sessionState.eligibleForScheduling) {
            for (taskRunner in taskRunnerMap.values) {
                taskRunner.release()
            }
        }

        sessionState.markCompleted()
        taskRunnerMap.clear()

        sessionMetadata.sessionResultsTag = generateSessionResultsTag(getSessionResults())

        // Generate the session complete event.
        sessionCompleteEvent =
            sessionCompleteEventProvider.generateSessionCompleteEvent(
                sessionMetadata,
                timeSource.instant(),
                ttl,
                lifeCycleCompleted,
            )
        sessionCompleteEvent?.let { sessionEvents.add(it) }
        // Reset the sessionEventsCountFlow to SESSION_DESTROYED_EVENT_KEY to indicate the session
        // is
        // destroyed.
        sessionEventsCountFlow.value = SESSION_DESTROYED_EVENT_KEY
        Log.i(
            TAG,
            String.format("Session[%s %s] destroyed.", sessionId, sessionMetadata.sessionType),
        )
        return sessionEvents.toList()
    }

    /**
     * Gets all the taskRunners that are ready to be scheduled in the session. That means the
     * taskRunner is PENDING and all its required events are available.
     */
    @Synchronized
    fun getReadyTaskRunners(existingSessionEventsKeys: List<SessionEventKey>): Set<TaskRunner> {
        val readyTaskRunners = mutableSetOf<TaskRunner>()

        for (taskRunner in taskRunnerMap.values) {
            if (taskRunner.isPending() && taskRunner.isReadyToSchedule(existingSessionEventsKeys)) {
                readyTaskRunners.add(taskRunner)
            }
        }
        return readyTaskRunners
    }

    /**
     * Checks all the PENDING taskRunners in the session. Return those missed all the chances to get
     * required events available.
     */
    @Synchronized
    fun getSkippableTaskRunners(existingSessionEventsKeys: List<SessionEventKey>): Set<TaskRunner> {
        val skippableTaskRunners = mutableSetOf<TaskRunner>()

        for (taskRunner in taskRunnerMap.values) {
            if (taskRunner.isPending() && taskRunner.isSkippable(existingSessionEventsKeys)) {
                skippableTaskRunners.add(taskRunner)
            }
        }
        return skippableTaskRunners
    }

    @Synchronized
    fun getTaskRunnersByLabel(taskLabel: TaskLabel): Set<TaskRunner> {
        return taskRunnerMap.values
            .filter { it.taskMetadata.taskConfig.taskLabel == taskLabel }
            .toSet()
    }

    override fun toString(): String =
        "Session[$sessionId($sessionState) ${sessionMetadata.sessionType}]"

    private companion object {
        val TAG = "Session"

        const val SESSION_DESTROYED_EVENT_KEY = -1
    }
}

/** Represents the operational state of a session. */
enum class SessionOperationalState {
    /**
     * Session is created, eligibility and sys health check pending. Cannot be scheduled, can accept
     * events.
     */
    PENDING,
    /**
     * Session is created, eligibility and sys health check passed. Can be scheduled, can accept
     * events.
     */
    ACTIVE,
    /** Session is completed or destroyed. Cannot be scheduled, cannot accept events. Sealed. */
    COMPLETED;

    companion object {

        /**
         * Defines valid transitions between session states. The key is the current state, and the
         * value is a set of permissible next states.
         */
        private val validTransitions: Map<SessionOperationalState, Set<SessionOperationalState>> =
            mapOf(
                PENDING to setOf(ACTIVE, COMPLETED),
                ACTIVE to setOf(COMPLETED),
                COMPLETED to emptySet(),
            )

        /**
         * Checks if transitioning from one state to another is valid.
         *
         * @param from The current state.
         * @param to The desired next state.
         * @return True if the transition is valid, false otherwise.
         */
        fun isValidTransition(from: SessionOperationalState, to: SessionOperationalState): Boolean {
            return validTransitions[from]?.contains(to) ?: false
        }
    }
}

/** The state of the session. */
class SessionState(
    private val sessionMetadata: SessionMetadata,
    private val timeSource: TimeSource,
) {
    var currentState: SessionOperationalState = SessionOperationalState.PENDING
        private set

    var stateHistory: MutableList<SessionOperationalStateTransition> =
        mutableListOf(
            SessionOperationalStateTransition(currentState, sessionMetadata.sessionCreationTime)
        )

    var isSealed: Boolean = false
        private set

    /** True if the session is active. */
    val eligibleForScheduling: Boolean
        get() = currentState == SessionOperationalState.ACTIVE

    /** True if the session can currently accept new tasks. */
    val acceptingTasks: Boolean
        get() = !isSealed

    /** True if the session can currently accept new session events. */
    val acceptingSessionEvents: Boolean
        get() =
            currentState == SessionOperationalState.PENDING ||
                currentState == SessionOperationalState.ACTIVE

    /** True if the session is completed. */
    val isCompleted: Boolean
        get() = currentState == SessionOperationalState.COMPLETED

    /**
     * Transitions the session state from PENDING to ACTIVE. This typically happens after
     * eligibility check passes.
     */
    fun activate() {
        updateState(SessionOperationalState.ACTIVE, timeSource.instant())
    }

    /** Seals the session, preventing new tasks from being submitted. */
    fun seal() {
        if (isSealed) {
            Log.i(TAG, "Session already sealed.")
            return
        }
        if (currentState == SessionOperationalState.COMPLETED) {
            Log.w(TAG, "Attempted to seal a COMPLETED session; it is already implicitly sealed.")
            return
        }
        isSealed = true
        Log.i(TAG, String.format("Session sealed. Current state: %s", currentState))
    }

    /**
     * Transitions the session state to COMPLETED. Once completed, the session is also implicitly
     * sealed.
     */
    fun markCompleted() {
        if (!isSealed) {
            Log.i(TAG, "Session not sealed before marking completed. Sealing now.")
            seal()
        }
        updateState(SessionOperationalState.COMPLETED, timeSource.instant())
    }

    /** Provides a symbolic string representation of the current state for logging and debugging. */
    fun getSymbolicRepresentation(): String {
        return when (currentState) {
            SessionOperationalState.PENDING -> if (isSealed) "PENDING & SEALED" else "PENDING"
            SessionOperationalState.ACTIVE -> if (isSealed) "ACTIVE & SEALED" else "ACTIVE"
            SessionOperationalState.COMPLETED -> "COMPLETED"
        }
    }

    private fun updateState(targetState: SessionOperationalState, currentTime: Instant) {
        if (currentState == targetState) {
            return
        }

        if (SessionOperationalState.isValidTransition(currentState, targetState)) {
            Log.i(
                TAG,
                String.format("Session state changed from %s to %s.", currentState, targetState),
            )
            currentState = targetState
            stateHistory.add(SessionOperationalStateTransition(targetState, currentTime))
        } else {
            Log.i(
                TAG,
                String.format(
                    "Cannot change from %s to %s: Invalid transition.",
                    currentState,
                    targetState,
                ),
            )
        }
    }

    override fun toString(): String = getSymbolicRepresentation()

    private companion object {
        val TAG = "SessionState"
    }
}

data class SessionOperationalStateTransition(
    val state: SessionOperationalState,
    val timestamp: Instant,
)
