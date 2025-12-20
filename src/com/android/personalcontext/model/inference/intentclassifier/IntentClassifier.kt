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

package com.android.personalcontext.model.inference.intentclassifier

import android.content.Context
import android.util.Log
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithSelfAndOtherTag
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationRequest
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationResponse
import com.android.personalcontext.model.proto.common.ClassificationProto
import com.android.personalcontext.shared.proto.ChatDataProto
import com.google.android.apps.aicore.context.api.contextclassification.ClassificationType
import com.google.android.apps.aicore.context.api.contextclassification.ContextClassificationRequest
import com.google.android.apps.aicore.context.api.contextclassification.ContextClassifier
import com.google.android.apps.aicore.context.api.contextclassification.ContextClassifierOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Singleton
class IntentClassifier
@Inject
internal constructor(
    @ApplicationContext private val applicationContext: Context,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
) : GenericModelInferenceRunner {

    private val intentClassifier: ContextClassifier by lazy {
        ContextClassifier.getClient(
            context = applicationContext,
            options = ContextClassifierOptions(ClassificationType.INTENT_CLASSIFICATION),
        )
    }

    override suspend fun warmup() {
        // TODO(jiuyu): implement
    }

    override suspend fun getBaseModelName(): String {
        return intentClassifier.getBaseModelName()
    }

    suspend fun runInference(request: IntentClassificationRequest): IntentClassificationResponse {
        val featureStatus = intentClassifier.checkStatus()
        Log.d(TAG, "intentClassifier featureStatus=$featureStatus")

        val modelInput = preprocess(request)
        Log.d(TAG, "modelInput=$modelInput")

        val modelResponse = intentClassifier.runInference(ContextClassificationRequest(modelInput))
        Log.d(TAG, "modelResponse=$modelResponse")

        // TODO(jiuyu): Use string to parse is a temporary workaround before AICore's getter issue
        // is fixed.
        val response = postprocess(modelResponse.toString())
        Log.e(TAG, "Passed response=$response")

        return response
    }

    // intentclassifier/ModelAdapterImplV11
    private fun preprocess(input: IntentClassificationRequest): String {
        val inputWithTag =
            parseModelInputFromChatMessagesWithSelfTag(input.chatMessages, CHAT_MESSAGES_MAX_SIZE)
        return inputWithTag.cleanText()
    }

    private fun parseModelInputFromChatMessagesWithSelfTag(
        chatMessages: ChatDataProto.ChatMessages,
        chatMessagesMaxSize: Int = Int.MAX_VALUE,
    ): String =
        chatMessages
            .joinMessagesWithSelfAndOtherTag(chatMessagesMaxSize)
            .appendSentTagIfRequired(chatMessages)

    private fun String.appendSentTagIfRequired(chatMessages: ChatDataProto.ChatMessages): String =
        if (chatMessages.chatMessagesList.lastOrNull()?.isOutgoingMessage == true) {
            SENT_TAG + this
        } else {
            this
        }

    private fun postprocess(
        /*modelOutput: ContextClassificationResponse*/ modelOutput: String
    ): IntentClassificationResponse {
        val regex = Regex("""label=([^,]+),.*?score=([^)]+)""")
        val classifications =
            regex
                .findAll(modelOutput)
                .map { match ->
                    val (label, scoreStr) = match.destructured
                    label to (scoreStr.toFloatOrNull() ?: Float.NEGATIVE_INFINITY)
                }
                .filter { (label, score) ->
                    val defaultThreshold =
                        LABEL_TO_DEFAULT_THRESHOLD.getOrDefault(label, Float.MAX_VALUE)
                    score >= defaultThreshold
                }
                .map { (label, score) ->
                    ClassificationProto.Classification.newBuilder()
                        .setClassLabel(label)
                        .setLogitScore(score)
                        .build()
                }
                .asIterable()
        return IntentClassificationResponse.newBuilder()
            .addAllIntentClasses(classifications)
            .build()
    }

    private companion object {
        const val TAG = "IntentClassifier"
        const val CHAT_MESSAGES_MAX_SIZE = 5
        const val SENT_TAG = "[SENT] "

        const val HAS_ACTION_LABEL = "has_intention_action"
        const val ACTION_THRESHOLD = -0.847f // Probability = 0.3
        const val HAS_RECALL_LABEL = "has_intention_query"
        const val RECALL_THRESHOLD = 0f // Probability = 0.5
        const val IS_UNSAFE_LABEL = "is_unsafe"
        const val IS_UNSAFE_THRESHOLD = 0f // Probability = 0.5
        val LABEL_TO_DEFAULT_THRESHOLD =
            mapOf(
                HAS_ACTION_LABEL to ACTION_THRESHOLD,
                HAS_RECALL_LABEL to RECALL_THRESHOLD,
                IS_UNSAFE_LABEL to IS_UNSAFE_THRESHOLD,
            )
    }
}
