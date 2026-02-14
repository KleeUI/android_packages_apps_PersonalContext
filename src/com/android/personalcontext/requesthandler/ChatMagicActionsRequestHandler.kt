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

package com.android.personalcontext.requesthandler

import android.util.Log
import com.android.personalcontext.common.task.SessionEventKey
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.task.SkippingTaskRequest
import com.android.personalcontext.common.task.TaskManager
import com.android.personalcontext.common.task.TaskName
import com.android.personalcontext.common.task.waitUntilCompleted
import com.android.personalcontext.config.magicactions.MagicActionsConfig
import com.android.personalcontext.magicactions.util.MagicActionsUtils.getActionsSkipReason
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.shared.ProtoUtils.toActionTypes
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationRequest
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponse
import com.android.personalcontext.task.processor.magicactions.MagicActionsRequestInput
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskResponse
import com.android.personalcontext.task.processor.magicactions.Surface
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.currentCoroutineContext

class ChatMagicActionsRequestHandler
@Inject
internal constructor(
    private val taskManager: TaskManager,
    private val magicActionsConfig: MagicActionsConfig,
) {
    suspend fun handleRequest(
        messages: List<ChatMessage>,
        packageName: String = "",
    ): MagicActionsTaskResponse? {
        val chatMessagesToSubmit =
            ChatMessages.newBuilder()
                .addAllChatMessages(messages.takeLast(MAX_MAGIC_ACTIONS_MESSAGES_COUNT))
                .build()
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
        taskManager.submitTask(
            magicActionSessionView.sessionId,
            AMBIENT_CUE_MAGIC_ACTIONS_TASK_NAME,
            requiredEvents =
                setOf(
                    SessionEventKey.SessionTaskCompleteEventKey(
                        taskName = AMBIENT_CUE_ACTION_INTENT_CLASSIFICATION_TASK_NAME
                    )
                ),
            onTaskCreate = { sessionResults ->
                val intentClassificationResult =
                    sessionResults.getTaskResponseOrNull<ChatIntentClassificationResponse>(
                        AMBIENT_CUE_ACTION_INTENT_CLASSIFICATION_TASK_NAME
                    )
                Log.i(TAG, "$intentClassificationResult")

                // TODO(jiuyu): detected language is a placeholder
                val detectedLanguage = "en"
                val actionSkipReason =
                    getActionsSkipReason(detectedLanguage, intentClassificationResult)
                if (actionSkipReason != null) {
                    SkippingTaskRequest(actionSkipReason).also {
                        Log.i(
                            TAG,
                            "MAGIC_ACTION for ambient cue is not triggered. Skip reason=$actionSkipReason",
                        )
                    }
                } else {
                    MagicActionsTaskRequest.MagicActionsE2ETaskRequest(
                        MagicActionsRequestInput(
                            actionClassificationRequest =
                                ActionClassificationRequest.newBuilder()
                                    .setChatMessages(
                                        ChatMessages.newBuilder()
                                            .addAllChatMessages(
                                                chatMessagesToSubmit.chatMessagesList
                                            )
                                            .build()
                                    )
                                    .build(),
                            actionGenerationCap = MAX_MAGIC_ACTIONS_GENERATION_COUNT,
                            excludedActionTypes = getExcludedActionTypes(packageName),
                            rejectPastTime = true,
                            surface = Surface.AMBIENT_CUE,
                        )
                    )
                }
            },
        )
        taskManager.sealSession(magicActionSessionView.sessionId)

        val sessionResults = magicActionSessionView.waitUntilCompleted()
        val sessionStatus = magicActionSessionView.sessionMetadata
        val magicActionTaskResponse =
            sessionResults.getTaskResponseOrNull<MagicActionsTaskResponse>(
                AMBIENT_CUE_MAGIC_ACTIONS_TASK_NAME
            )
        Log.i(TAG, "sessionResults: $sessionResults")
        Log.i(TAG, "sessionStatus: $sessionStatus")
        Log.i(TAG, "magicActionTaskResponse: $magicActionTaskResponse")

        return magicActionTaskResponse
    }

    private fun getExcludedActionTypes(packageName: String): List<ActionType> {
        if (packageName == ANDROID_MESSAGES_PACKAGE_NAME) {
            return magicActionsConfig.ambientCueExcludedMagicActionTypesFor1P.toActionTypes()
        }
        return magicActionsConfig.ambientCueExcludedMagicActionTypesFor3P.toActionTypes()
    }

    private companion object {
        const val TAG = "MagicActionHandler"

        val AMBIENT_CUE_ACTION_INTENT_CLASSIFICATION_TASK_NAME =
            TaskName("AmbientCueActionIntentClassificationTask")
        val AMBIENT_CUE_MAGIC_ACTIONS_TASK_NAME = TaskName("AmbientCueMagicActionsTask")

        // TODO: Make this configurable.
        // Generate 3 total magic actions
        const val MAX_MAGIC_ACTIONS_GENERATION_COUNT = 3
        const val MAX_MAGIC_ACTIONS_MESSAGES_COUNT = 10

        const val ANDROID_MESSAGES_PACKAGE_NAME = "com.google.android.apps.messaging"
    }
}
