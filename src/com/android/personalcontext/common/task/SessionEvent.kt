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

import com.android.personalcontext.common.processor.ProcessorType
import com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
import com.android.personalcontext.common.task.proto.SessionStatusProto.SessionStatus

/** The key of a session event. */
sealed interface SessionEventKey {
    val debugString: String
        get() = "[unknown event key]"

    object SessionCompleteEventKey : SessionEventKey {
        override val debugString: String
            get() = "[SessionComplete]"
    }

    /** The key of a session task complete. */
    data class SessionTaskCompleteEventKey(val taskName: TaskName) : SessionEventKey {
        override val debugString: String
            get() = "[${taskName.name}_TaskComplete]"
    }

    /** The key of a session external event. */
    data class SessionExternalEventKey(val externalEventType: Class<out TaskEvent>) :
        SessionEventKey {
        override val debugString: String
            get() = "[External_${externalEventType.name}]"
    }

    /** The key of a session task event. */
    data class SessionTaskEventKey(
        val taskName: TaskName,
        val taskEventType: Class<out TaskEvent>,
    ) : SessionEventKey {
        override val debugString: String
            get() = "[${taskName.name}]_${taskEventType.name}"
    }
}

/** All of the session events. */
sealed interface SessionEvent {
    val sessionEventKey: SessionEventKey

    val debugString: String
        get() = "[unknown event]"

    data class SessionTaskEvent(
        val sessionTaskEventKey: SessionEventKey.SessionTaskEventKey,
        val taskEvent: TaskEvent,
    ) : SessionEvent {
        override val sessionEventKey: SessionEventKey
            get() = sessionTaskEventKey

        override val debugString: String
            get() = "[$sessionEventKey]: $taskEvent"
    }

    data class SessionTaskCompleteEvent(
        val sessionTaskCompleteEventKey: SessionEventKey.SessionTaskCompleteEventKey,
        val responseCode: ResponseCode,
        val taskResponse: TaskResponse? = null,
        val processorType: ProcessorType? = null,
    ) : SessionEvent {

        override val sessionEventKey: SessionEventKey
            get() = sessionTaskCompleteEventKey

        override val debugString: String
            get() = "[$sessionEventKey]-$responseCode: $taskResponse"
    }

    data class SessionExternalEvent(
        val sessionExternalEventKey: SessionEventKey.SessionExternalEventKey,
        val externalEvent: TaskEvent,
    ) : SessionEvent {

        override val sessionEventKey: SessionEventKey
            get() = sessionExternalEventKey

        override val debugString: String
            get() = "[$sessionEventKey]-$externalEvent"
    }

    data class SessionCompleteEvent(
        val sessionStatus: SessionStatus,
        val sessionResultsTag: SessionResultsTag?,
    ) : SessionEvent {
        override val sessionEventKey: SessionEventKey
            get() = SessionEventKey.SessionCompleteEventKey

        override val debugString: String
            get() = "${sessionEventKey.debugString}-${sessionStatus.name}"
    }
}

/** The results of a session thhat contains all the session event data. */
data class SessionResults(val eventData: List<SessionEvent>) {

    inline fun <reified T : TaskResponse> getTaskResponseOrNull(taskName: TaskName): T? =
        ((eventData.firstOrNull {
                it.sessionEventKey == SessionEventKey.SessionTaskCompleteEventKey(taskName)
            } as? SessionEvent.SessionTaskCompleteEvent)
            ?.taskResponse)
            as? T

    inline fun <reified T : TaskResponse> getTaskResponseAndCodeOrNull(
        taskName: TaskName
    ): Pair<T?, ResponseCode>? =
        (eventData.firstOrNull {
                it.sessionEventKey == SessionEventKey.SessionTaskCompleteEventKey(taskName)
            } as? SessionEvent.SessionTaskCompleteEvent)
            ?.let { it.taskResponse as? T to it.responseCode }

    inline fun <reified T : TaskEvent> getExternalEventOrNull(): T? =
        ((eventData.firstOrNull {
                it.sessionEventKey == SessionEventKey.SessionExternalEventKey(T::class.java)
            } as? SessionEvent.SessionExternalEvent)
            ?.externalEvent)
            as? T

    inline fun <reified T : TaskEvent> getTaskEventOrNull(taskName: TaskName): T? =
        ((eventData.firstOrNull {
                it.sessionEventKey == SessionEventKey.SessionTaskEventKey(taskName, T::class.java)
            } as? SessionEvent.SessionTaskEvent)
            ?.taskEvent)
            as? T

    fun getSessionCompleteEvent(): SessionEvent.SessionCompleteEvent? =
        eventData.firstOrNull { it is SessionEvent.SessionCompleteEvent }
            as? SessionEvent.SessionCompleteEvent
}
