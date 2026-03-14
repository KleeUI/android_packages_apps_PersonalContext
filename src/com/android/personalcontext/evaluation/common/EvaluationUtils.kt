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

package com.android.personalcontext.evaluation.common

import android.util.Log
import com.android.personalcontext.common.task.TaskMetadata
import com.android.personalcontext.evaluation.proto.EvaluationProto.EvaluationEvent
import com.android.personalcontext.evaluation.proto.EvaluationProto.EvaluationPayload
import com.android.personalcontext.task.logger.Loggable
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationRequest
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponse
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskRequest
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskResponse
import java.util.function.Function

object EvaluationUtils {
    fun TaskMetadata.toEvaluationEvent(): EvaluationEvent {
        val metadata = this
        return EvaluationEvent.newBuilder()
            .setSessionId(metadata.sessionId.toString())
            .setTaskId(metadata.taskId)
            .build()
    }

    fun toEvaluationPayload(loggable: Loggable): EvaluationPayload? {
        if (!loggable.isLoggedInEvaluation()) return null

        val payloadBuilder = EvaluationPayload.newBuilder()
        when (loggable) {
            is ChatIntentClassificationRequest -> {
                payloadBuilder.setChatIntentClassificationRequest(
                    ChatIntentClassificationRequestConverter.apply(loggable)
                )
            }
            is ChatIntentClassificationResponse -> {
                payloadBuilder.setChatIntentClassificationResponse(
                    ChatIntentClassificationResponseConverter.apply(loggable)
                )
            }
            is ChatMagicRecallTaskRequest -> {
                payloadBuilder.setChatMagicRecallTaskRequest(
                    ChatMagicRecallTaskRequestConverter.apply(loggable)
                )
            }
            is ChatMagicRecallTaskResponse -> {
                payloadBuilder.setChatMagicRecallTaskResponse(
                    ChatMagicRecallTaskResponseConverter.apply(loggable)
                )
            }
            else -> {
                Log.e(TAG, "Unsupported loggable: ${loggable::class.java}")
                return null
            }
        }
        return payloadBuilder.build()
    }

    private const val TAG = "EvaluationUtils"
}

internal object ChatIntentClassificationRequestConverter :
    Function<ChatIntentClassificationRequest, EvaluationPayload.ChatIntentClassificationRequest> {
    override fun apply(
        source: ChatIntentClassificationRequest
    ): EvaluationPayload.ChatIntentClassificationRequest {
        val builder = EvaluationPayload.ChatIntentClassificationRequest.newBuilder()
        builder.setChatMessages(source.chatMessages)
        return builder.build()
    }
}

internal object ChatIntentClassificationResponseConverter :
    Function<ChatIntentClassificationResponse, EvaluationPayload.ChatIntentClassificationResponse> {

    override fun apply(
        source: ChatIntentClassificationResponse
    ): EvaluationPayload.ChatIntentClassificationResponse {
        val builder = EvaluationPayload.ChatIntentClassificationResponse.newBuilder()
        builder.setShouldTriggerMagicAction(source.shouldTriggerMagicAction)
        builder.setShouldTriggerMagicRecall(source.shouldTriggerMagicRecall)
        return builder.build()
    }
}

internal object ChatMagicRecallTaskRequestConverter :
    Function<ChatMagicRecallTaskRequest, EvaluationPayload.ChatMagicRecallTaskRequest> {
    override fun apply(
        source: ChatMagicRecallTaskRequest
    ): EvaluationPayload.ChatMagicRecallTaskRequest {
        val builder = EvaluationPayload.ChatMagicRecallTaskRequest.newBuilder()
        builder.setChatMessages(source.chatMessages)
        builder.setRequestTimeMs(source.requestTimeMs)
        builder.setDetectedLanguage(source.detectedLanguage)
        builder.setAcceptableLatencyInMs(source.acceptableLatencyInMs)
        return builder.build()
    }
}

internal object ChatMagicRecallTaskResponseConverter :
    Function<ChatMagicRecallTaskResponse, EvaluationPayload.ChatMagicRecallTaskResponse> {
    override fun apply(
        source: ChatMagicRecallTaskResponse
    ): EvaluationPayload.ChatMagicRecallTaskResponse {
        val builder = EvaluationPayload.ChatMagicRecallTaskResponse.newBuilder()
        builder.setRecallSuggestResult(
            EvaluationPayload.RecallSuggestionResult.newBuilder()
                .setTemp(source.response.temp)
                .build()
        )
        // TODO: setRecallTaskDetails
        return builder.build()
    }
}
