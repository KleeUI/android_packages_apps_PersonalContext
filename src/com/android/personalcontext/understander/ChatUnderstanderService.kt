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

package com.android.personalcontext.understander

import android.service.personalcontext.hint.ChatMessageData
import android.service.personalcontext.hint.ContentCaptureConversationEvent
import android.service.personalcontext.hint.ContentCaptureConversationHint
import android.service.personalcontext.hint.ContextHintWithSignature
import android.service.personalcontext.hint.HintFilter
import android.service.personalcontext.insight.ActionableInsight
import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.insight.DisplayInsight
import android.service.personalcontext.insight.InsightDisplayDetails
import android.service.personalcontext.understander.ContextUnderstanderService
import android.util.Log
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.magicactions.actions.toActionableInsights
import com.android.personalcontext.requesthandler.ChatMagicActionRequestHandler
import com.android.personalcontext.requesthandler.ChatMagicRecallRequestHandler
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskResponse
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskResponse
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

@AndroidEntryPoint(ContextUnderstanderService::class)
class ChatUnderstanderService : Hilt_ChatUnderstanderService() {

    @Inject lateinit var magicRecallHandler: ChatMagicRecallRequestHandler

    @Inject lateinit var magicActionHandler: ChatMagicActionRequestHandler

    @Inject @BackgroundExecutor lateinit var backgroundScope: CoroutineScope

    override fun onInitializeFilter(): HintFilter {
        return HintFilter.Builder()
            .addHintType(ContentCaptureConversationHint::class.java, true)
            .build()
    }

    override fun onUnderstand(hints: List<ContextHintWithSignature>) {
        Log.i(TAG, "onUnderstand: ${hints.size}")

        backgroundScope.launch {
            val deferredOutputInsights: MutableList<Deferred<List<ContextInsight>?>> =
                mutableListOf<Deferred<List<ContextInsight>?>>()

            for (hint in hints) {
                Log.i(TAG, "hintType=${hint.contextHint.hintTypeName}")
                when (val contextHint = hint.contextHint) {
                    is ContentCaptureConversationHint -> {
                        val conversationEvent = contextHint.conversationEvent
                        if (
                            conversationEvent
                                is ContentCaptureConversationEvent.ConversationUpdateEvent
                        ) {
                            // chatMessages is the only field we handled in a conversationData for
                            // now
                            val conversationData = conversationEvent.conversationData
                            val chatMessagesProtoList = mutableListOf<ChatMessage>()
                            for (chatMessage in conversationData.chatMessages) {
                                val chatMessageProto = toMessage(chatMessage)
                                chatMessagesProtoList.add(chatMessageProto)
                            }

                            // MR
                            val deferredMRInsight: Deferred<List<ContextInsight>?> = async {
                                magicRecallHandler
                                    .handleRequest(chatMessagesProtoList)
                                    ?.toDisplayInsights(hint)
                            }
                            Log.i(TAG, "deferredMRInsight: $deferredMRInsight")
                            deferredOutputInsights.add(deferredMRInsight)

                            // MA
                            val deferredMAInsight: Deferred<List<ContextInsight>?> = async {
                                magicActionHandler
                                    .handleRequest(chatMessagesProtoList)
                                    ?.toActionableInsights(hint)
                            }
                            Log.i(TAG, "deferredMAInsight: $deferredMAInsight")
                            deferredOutputInsights.add(deferredMAInsight)
                        }
                    }
                }
            }

            val outputInsights = deferredOutputInsights.awaitAll().filterNotNull().flatten()
            Log.i(
                TAG,
                "Posting insights to understood: ${outputInsights.size}/${deferredOutputInsights.size} $outputInsights",
            )
            for (outputInsight in outputInsights) {
                understood(outputInsight)
            }
        }
    }

    fun ChatMagicRecallTaskResponse.toDisplayInsights(
        hint: ContextHintWithSignature
    ): List<DisplayInsight> =
        listOf(
            DisplayInsight.Builder(InsightDisplayDetails.Builder(this.response.temp).build())
                .addOriginHint(hint)
                .build()
        )

    fun MagicActionsTaskResponse.toActionableInsights(
        hint: ContextHintWithSignature
    ): List<ActionableInsight> =
        actionParsingProducerOutput.parsedActions.map { it.actionData }.toActionableInsights(hint)

    private fun toMessage(chatMessageData: ChatMessageData): ChatMessage {
        val messageBuilder = ChatMessage.newBuilder()
        messageBuilder.text = chatMessageData.text
        messageBuilder.authorName = chatMessageData.author
        messageBuilder.referenceTimeMillis = chatMessageData.referenceTime.toEpochMilli()
        messageBuilder.isOutgoingMessage = chatMessageData.isOutgoingMessage
        chatMessageData.contentCaptureData?.apply {
            messageBuilder.timestamp = rawParsedTimeString
            messageBuilder.date = rawParsedDateString
        }
        return messageBuilder.build()
    }

    private companion object {
        const val TAG = "ChatUnderstanderService"
    }
}
