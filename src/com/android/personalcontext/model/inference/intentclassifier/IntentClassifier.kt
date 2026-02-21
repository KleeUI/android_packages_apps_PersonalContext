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

import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.IntentClassification
import com.android.personalcontext.aicore.contextclassification.Classification as AICoreClassification
import com.android.personalcontext.aicore.contextclassification.ContextClassificationRequest
import com.android.personalcontext.aicore.contextclassification.ContextClassificationResponse
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithSelfAndOtherTag
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationRequest
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationResponse
import com.android.personalcontext.model.proto.common.ClassificationProto.Classification
import com.android.personalcontext.shared.proto.ChatDataProto
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.filter

@Singleton
class IntentClassifier
@Inject
internal constructor(
    @IntentClassification
    private val intentClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>
) : GenericModelInferenceRunner {

    override suspend fun download() {
        intentClassifier.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "ContextClassification download progress=$status")
            } else {
                Log.i(TAG, "ContextClassification download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            intentClassifier.warmup()
            Log.i(TAG, "ContextClassification warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "ContextClassification warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? {
        return intentClassifier.getBaseModelName()
    }

    override suspend fun checkStatus(): Int {
        return intentClassifier.checkStatus()
    }

    suspend fun runInference(request: IntentClassificationRequest): IntentClassificationResponse {
        val featureStatus = intentClassifier.checkStatus()
        Log.d(TAG, "intentClassifier featureStatus=$featureStatus")

        val modelInput = preprocess(request)
        Log.d(TAG, "modelInput=$modelInput")

        val modelResponse = intentClassifier.runInference(ContextClassificationRequest(modelInput))
        Log.d(TAG, "modelResponse=$modelResponse")

        val response = postprocess(modelResponse?.classifications)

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
        rawClassifications: List<AICoreClassification>?
    ): IntentClassificationResponse {
        if (rawClassifications == null) {
            Log.e(TAG, "rawClassifications is null")
            return IntentClassificationResponse.newBuilder().build()
        }
        val classifications =
            rawClassifications
                .filter {
                    val defaultThreshold =
                        LABEL_TO_DEFAULT_THRESHOLD.getOrDefault(it.label, Float.MAX_VALUE)
                    it.score >= defaultThreshold
                }
                .map { classification ->
                    Log.d(TAG, "Passed classification=${classification.label}")
                    Classification.newBuilder()
                        .setClassLabel(classification.label)
                        .setLogitScore(classification.score)
                        .build()
                }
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
