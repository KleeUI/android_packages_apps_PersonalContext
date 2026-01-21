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
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.magicrecall.MagicRecallConfig
import com.android.personalcontext.magicrecall.data.RecallSuggestionResult
import com.android.personalcontext.magicrecall.util.MagicRecallUtils.getRecallSkipReason
import com.android.personalcontext.shared.ChatMessagesUtils.reformat
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationRequest
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponse
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskRequest
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskResponse
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.currentCoroutineContext

class MagicRecallHandler
@Inject
internal constructor(
    private val taskManager: TaskManager,
    private val timeSource: TimeSource,
    private val magicRecallConfig: MagicRecallConfig,
) {

    suspend fun handleRequest(messages: List<ChatMessage>): RecallSuggestionResult? {
        val maxChatMessagesCount = magicRecallConfig.maxChatMessagesCount
        val formattedMessages =
            ChatMessages.newBuilder()
                .addAllChatMessages(messages.takeLast(maxChatMessagesCount).map { it.reformat() })
                .build()
        val endToEndTimeoutMs = magicRecallConfig.autofillChatRequestTimeoutMs

        val magicRecallSessionView =
            taskManager.createSession(
                ttl = 5.minutes,
                sessionType = SessionType.CHAT_REPLY_RECALL,
                coroutineContext = currentCoroutineContext(),
            )
        taskManager.submitTask(
            magicRecallSessionView.sessionId,
            CHAT_INTENT_CLASSIFICATION_TASK_NAME,
            onTaskCreate = { ChatIntentClassificationRequest(formattedMessages) },
        )
        taskManager.submitTask(
            magicRecallSessionView.sessionId,
            CHAT_REPLY_RECALL_TASK_NAME,
            requiredEvents =
                setOf(
                    SessionEventKey.SessionTaskCompleteEventKey(
                        taskName = CHAT_INTENT_CLASSIFICATION_TASK_NAME
                    )
                ),
            onTaskCreate = { sessionResults ->
                val intentClassificationResult =
                    sessionResults.getTaskResponseOrNull<ChatIntentClassificationResponse>(
                        CHAT_INTENT_CLASSIFICATION_TASK_NAME
                    )
                Log.i(TAG, "$intentClassificationResult")

                // TODO(jiuyu): detected language is a placeholder
                val detectedLanguage = "en"
                val recallSkipReason =
                    getRecallSkipReason(detectedLanguage, intentClassificationResult)
                if (recallSkipReason != null) {
                    Log.i(
                        TAG,
                        "${CHAT_REPLY_RECALL_TASK_NAME.name} is skipped due to $recallSkipReason",
                    )
                    SkippingTaskRequest(recallSkipReason)
                } else {
                    Log.i(TAG, "Valid for MR")
                    // TODO(jiuyu): use passed in requestTimeMs
                    ChatMagicRecallTaskRequest(
                        chatMessages = formattedMessages,
                        requestTimeMs = timeSource.instant().toEpochMilli(),
                        acceptableLatencyInMs = endToEndTimeoutMs,
                        detectedLanguage = detectedLanguage,
                    )
                }
            },
        )
        taskManager.sealSession(magicRecallSessionView.sessionId)

        val sessionResults = magicRecallSessionView.waitUntilCompleted()
        val sessionStatus = magicRecallSessionView.sessionMetadata
        val magicRecallTaskResponse =
            sessionResults.getTaskResponseOrNull<ChatMagicRecallTaskResponse>(
                CHAT_REPLY_RECALL_TASK_NAME
            )
        Log.i(TAG, "sessionResults: $sessionResults")
        Log.i(TAG, "sessionStatus: $sessionStatus")
        Log.i(TAG, "magicRecallTaskResponse: $magicRecallTaskResponse")

        return magicRecallTaskResponse?.response?.takeIf { it.temp.isNotEmpty() }
    }

    private companion object {
        const val TAG = "MagicRecallHandler"

        val CHAT_INTENT_CLASSIFICATION_TASK_NAME: TaskName = TaskName("ChatIntentClassification")
        val CHAT_REPLY_RECALL_TASK_NAME: TaskName = TaskName("ChatReplyRecallTask")
    }
}
