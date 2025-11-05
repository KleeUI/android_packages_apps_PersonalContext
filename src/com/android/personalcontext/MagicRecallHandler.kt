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
package com.android.personalcontext

import android.util.Log
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.task.TaskManager
import com.android.personalcontext.common.task.TaskName
import com.android.personalcontext.common.task.waitUntilCompleted
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationRequest
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponse
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.currentCoroutineContext

class MagicRecallHandler @Inject internal constructor(private val taskManager: TaskManager) {
    suspend fun handleRequest(chatMessagesToSubmit: ChatMessages) {
        val magicActionSessionView =
            taskManager.createSession(
                ttl = 5.minutes,
                sessionType = SessionType.AMBIENT_CUE,
                coroutineContext = currentCoroutineContext(),
            )
        taskManager.submitTask(
            magicActionSessionView.sessionId,
            AMBIENT_CUE_ACTION_INTENT_CLASSIFICATION_TASK_NAME,
            onTaskCreate = { ChatIntentClassificationRequest(chatMessagesToSubmit) },
        )
        taskManager.sealSession(magicActionSessionView.sessionId)

        val sessionResults = magicActionSessionView.waitUntilCompleted()
        val sessionStatus = magicActionSessionView.sessionMetadata
        val magicActionsTaskResponse =
            sessionResults.getTaskResponseOrNull<ChatIntentClassificationResponse>(
                AMBIENT_CUE_ACTION_INTENT_CLASSIFICATION_TASK_NAME
            )
        Log.i(TAG, "sessionResults: $sessionResults")
        Log.i(TAG, "sessionStatus: $sessionStatus")
        Log.i(TAG, "magicActionsTaskResponse: $magicActionsTaskResponse")
    }

    private companion object {
        val TAG = "MagicRecallHandler"
        val AMBIENT_CUE_ACTION_INTENT_CLASSIFICATION_TASK_NAME =
            TaskName("AmbientCueActionIntentClassificationTask")
    }
}
