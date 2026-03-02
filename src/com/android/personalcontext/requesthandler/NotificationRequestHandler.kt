/*
 * Copyright (C) 2026 The Android Open Source Project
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

import android.os.Trace
import android.util.Log
import com.android.personalcontext.common.task.SessionEventKey
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.task.SkippingTaskRequest
import com.android.personalcontext.common.task.TaskManager
import com.android.personalcontext.common.task.TaskName
import com.android.personalcontext.common.task.waitUntilCompleted
import com.android.personalcontext.config.OsiConfig
import com.android.personalcontext.config.magicactions.MagicActionsConfig
import com.android.personalcontext.config.magicrecall.MagicRecallConfig
import com.android.personalcontext.magicactions.util.MagicActionsUtils.getActionsSkipReason
import com.android.personalcontext.magicrecall.util.MagicRecallUtils.getRecallSkipReason
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.model.proto.common.NotificationDataProto.NotificationData
import com.android.personalcontext.notification.proto.NotificationSuggestionRequest
import com.android.personalcontext.shared.ProtoUtils.toActionTypes
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import com.android.personalcontext.systrace.SysTraceConstants
import com.android.personalcontext.task.event.MemoryRetrievalTaskEvent
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationRequest
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponse
import com.android.personalcontext.task.processor.magicactions.MagicActionsRequestInput
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskResponse
import com.android.personalcontext.task.processor.magicactions.Surface
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskRequest
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskResponse
import com.google.errorprone.annotations.CanIgnoreReturnValue
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.currentCoroutineContext

class NotificationRequestHandler
@Inject
internal constructor(
    private val taskManager: TaskManager,
    private val magicRecallConfig: MagicRecallConfig,
    private val magicActionConfig: MagicActionsConfig,
    private val config: OsiConfig,
) {
    @CanIgnoreReturnValue
    suspend fun handleRequest(
        request: NotificationSuggestionRequest
    ): NotificationSuggestionResponse {
        Trace.beginAsyncSection(
            SysTraceConstants.NOTIFICATION_REQUEST_RPC_HANDLING_LABEL,
            SysTraceConstants.NOTIFICATION_REQUEST_RPC_HANDLING_COOKIE,
        )

        val packageName = request.chatNotificationMessages.packageName

        val chatMessagesList = request.chatNotificationMessages.chatMessagesList.toMutableList()
        val extraText = request.chatNotificationMessages.extraText
        val bigText = request.chatNotificationMessages.bigText
        val latestText =
            if (extraText.isNotEmpty()) {
                extraText
            } else {
                bigText
            }
        if (latestText.isNotEmpty() && chatMessagesList.lastOrNull()?.text != latestText) {
            val latestChatMessage =
                ChatMessage.newBuilder()
                    .setText(latestText)
                    .setAuthorName(request.chatNotificationMessages.extraTitle)
                    .setReferenceTimeMillis(request.chatNotificationMessages.postTimeMs)
                    .setIsOutgoingMessage(false)
                    .build()
            Log.i(TAG, "add latestChatMessage")
            chatMessagesList.add(latestChatMessage)
        }

        val chatMessagesInNotification =
            ChatMessages.newBuilder().addAllChatMessages(chatMessagesList).build()
        val chatMessagesForMagicRecall =
            ChatMessages.newBuilder()
                .addAllChatMessages(
                    chatMessagesList.takeLast(magicRecallConfig.maxChatMessagesCount)
                )
                .build()
        Log.i(TAG, "Sending ${chatMessagesList.size} chat messages to task manager")

        val notificationSessionView =
            taskManager.createSession(
                ttl = 5.minutes,
                sessionType = SessionType.NOTIFICATIONS,
                coroutineContext = currentCoroutineContext(),
            )

        taskManager.submitTask(
            notificationSessionView.sessionId,
            NOTIFICATIONS_INTENT_CLASSIFICATION_TASK_NAME,
            onTaskCreate = { ChatIntentClassificationRequest(chatMessagesInNotification) },
        )

        // Slight different logic from ChatMagicActionsRequestHandler, e.g. message count
        taskManager.submitTask(
            notificationSessionView.sessionId,
            NOTIFICATIONS_MAGIC_ACTIONS_TASK_NAME,
            requiredEvents =
                setOf(
                    INTENT_CLASSIFICATION_TASK_COMPLETE_EVENT_KEY
                    // MAGIC_RECALL_TASK_RETRIEVAL_EVENT_KEY, // TODO(jiuyu): b/489183285
                ),
            onTaskCreate = { sessionResults ->
                val intentClassificationResult =
                    sessionResults.getTaskResponseOrNull<ChatIntentClassificationResponse>(
                        NOTIFICATIONS_INTENT_CLASSIFICATION_TASK_NAME
                    )
                val magicActionCount =
                    if (intentClassificationResult?.shouldTriggerMagicRecall == true) {
                        1
                    } else {
                        config.notificationMagicActionMaxCount
                    }
                // TODO(jiuyu): detected language is a placeholder
                val detectedLanguage = "en"
                val actionSkipReason =
                    getActionsSkipReason(detectedLanguage, intentClassificationResult)

                if (actionSkipReason != null) {
                    Log.i(
                        TAG,
                        "MAGIC_ACTION for notification suggestions is not triggered. Skip reason=$actionSkipReason",
                    )
                    SkippingTaskRequest(actionSkipReason)
                } else {
                    MagicActionsTaskRequest.MagicActionsE2ETaskRequest(
                        MagicActionsRequestInput(
                            actionClassificationRequest =
                                ActionClassificationRequest.newBuilder()
                                    .setNotificationData(
                                        NotificationData.newBuilder()
                                            .addAllChatMessages(
                                                chatMessagesInNotification.chatMessagesList
                                            )
                                            .build()
                                    )
                                    .build(),
                            actionGenerationCap = magicActionCount,
                            excludedActionTypes = getExcludedActionTypes(packageName),
                            rejectPastTime = true,
                            surface = Surface.NOTIFICATION,
                        )
                    )
                }
            },
        )

        // Slight different logic from ChatMagicRecallRequestHandler, e.g. latency
        taskManager.submitTask(
            notificationSessionView.sessionId,
            taskName = NOTIFICATIONS_MAGIC_RECALL_TASK_NAME,
            requiredEvents = setOf(INTENT_CLASSIFICATION_TASK_COMPLETE_EVENT_KEY),
            onTaskCreate = { sessionResults ->
                val intentClassificationResult =
                    sessionResults.getTaskResponseOrNull<ChatIntentClassificationResponse>(
                        NOTIFICATIONS_INTENT_CLASSIFICATION_TASK_NAME
                    )
                // TODO(jiuyu): detected language is a placeholder
                val detectedLanguage = "en"
                val recallSkipReason =
                    getRecallSkipReason(detectedLanguage, intentClassificationResult)

                if (recallSkipReason != null) {
                    Log.i(
                        TAG,
                        "MAGIC_RECALL for notification suggestions is skipped, due to $recallSkipReason",
                    )
                    SkippingTaskRequest(recallSkipReason)
                } else {
                    ChatMagicRecallTaskRequest(
                        chatMessages = chatMessagesForMagicRecall,
                        requestTimeMs = request.chatNotificationMessages.postTimeMs,
                        acceptableLatencyInMs = config.notificationRequestTimeoutMillis,
                        detectedLanguage = detectedLanguage,
                    )
                }
            },
            onTaskEvent = { taskEvent ->
                if (taskEvent is MemoryRetrievalTaskEvent) {
                    Log.i(TAG, "memoryRetrievalTaskEvent from onTaskEvent")
                    taskManager.emitSessionExternalEvent(
                        notificationSessionView.sessionId,
                        taskEvent,
                    )
                }
            },
            onTaskResponse = { _, _ ->
                Log.i(TAG, "NotificationsMagicRecallTask completed")
                taskManager.emitSessionExternalEvent(
                    notificationSessionView.sessionId,
                    MemoryRetrievalTaskEvent(null),
                )
            },
        )

        taskManager.sealSession(notificationSessionView.sessionId)

        val sessionResults = notificationSessionView.waitUntilCompleted()
        Log.i(TAG, "sessionResults: $sessionResults")

        val notificationMagicRecallTaskResponse =
            sessionResults.getTaskResponseOrNull<ChatMagicRecallTaskResponse>(
                taskName = NOTIFICATIONS_MAGIC_RECALL_TASK_NAME
            )
        val notificationMagicActionTaskResponse =
            sessionResults.getTaskResponseOrNull<MagicActionsTaskResponse>(
                taskName = NOTIFICATIONS_MAGIC_ACTIONS_TASK_NAME
            )
        Log.i(TAG, "notificationMagicRecallTaskResponse: $notificationMagicRecallTaskResponse")
        Log.i(TAG, "notificationMagicActionTaskResponse: $notificationMagicActionTaskResponse")

        Trace.endAsyncSection(
            SysTraceConstants.NOTIFICATION_REQUEST_RPC_HANDLING_LABEL,
            SysTraceConstants.NOTIFICATION_REQUEST_RPC_HANDLING_COOKIE,
        )

        return NotificationSuggestionResponse(
            magicRecallSuggestion = listOf(notificationMagicRecallTaskResponse).filterNotNull(),
            magicActionSuggestion = listOf(notificationMagicActionTaskResponse).filterNotNull(),
        )
    }

    private fun getExcludedActionTypes(packageName: String): List<ActionType> {
        if (packageName == ANDROID_MESSAGES_PACKAGE_NAME) {
            return magicActionConfig.notificationExcludedMagicActionTypesFor1P.toActionTypes()
        }
        return magicActionConfig.notificationExcludedMagicActionTypesFor3P.toActionTypes()
    }

    companion object {
        const val TAG = "NotificationRequestHandler"

        val NOTIFICATIONS_INTENT_CLASSIFICATION_TASK_NAME =
            TaskName("NotificationsIntentClassificationTask")
        val NOTIFICATIONS_MAGIC_ACTIONS_TASK_NAME = TaskName("NotificationsMagicActionsTask")
        val NOTIFICATIONS_MAGIC_RECALL_TASK_NAME = TaskName("NotificationsMagicRecallTask")
        val INTENT_CLASSIFICATION_TASK_COMPLETE_EVENT_KEY =
            SessionEventKey.SessionTaskCompleteEventKey(
                taskName = NOTIFICATIONS_INTENT_CLASSIFICATION_TASK_NAME
            )
        //  val MAGIC_RECALL_TASK_RETRIEVAL_EVENT_KEY =
        //      SessionEventKey.SessionExternalEventKey(MemoryRetrievalTaskEvent::class.java)

        const val ANDROID_MESSAGES_PACKAGE_NAME = "com.google.android.apps.messaging"
    }

    data class NotificationSuggestionResponse(
        val magicRecallSuggestion: List<ChatMagicRecallTaskResponse>?,
        val magicActionSuggestion: List<MagicActionsTaskResponse>?,
    )
}
