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

package com.android.personalcontext.model.inference.intentquerygenerator

import android.text.TextUtils
import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.IntentExtraction
import com.android.personalcontext.aicore.intentextraction.IntentExtractionRequest
import com.android.personalcontext.aicore.intentextraction.IntentExtractionResponse
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.IntentData
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationRequest
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationResponse
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionExtractionData
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.filter

@Singleton
class IntentQueryGenerator
@Inject
internal constructor(
    @IntentExtraction
    private val intentExtractor: ApiEndpoint<IntentExtractionRequest, IntentExtractionResponse>
) : GenericModelInferenceRunner {

    override suspend fun download() {
        intentExtractor.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "IntentQueryGeneration download progress=$status")
            } else {
                Log.i(TAG, "IntentQueryGeneration download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            intentExtractor.warmup()
            Log.i(TAG, "IntentExtraction warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "IntentExtraction warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? {
        return intentExtractor.getBaseModelName()
    }

    override suspend fun checkStatus(): Int {
        return intentExtractor.checkStatus()
    }

    suspend fun runInference(request: IntentQueryGenerationRequest): IntentQueryGenerationResponse {
        try {
            val featureStatus = intentExtractor.checkStatus()
            Log.d(TAG, "intentExtractor featureStatus=$featureStatus")

            val modelInput = preprocess(request)
            Log.d(TAG, "modelInput=$modelInput")

            val rawResponse = intentExtractor.runInference(IntentExtractionRequest(modelInput))
            Log.d(TAG, "rawResponse=$rawResponse")

            val response = postprocess(rawResponse?.result)
            response.entityTypeFiltersList.forEachIndexed { index, filter ->
                Log.d(TAG, "filter $index=${filter.intentDataType}; ${filter.entityCategory}")
            }
            return response
        } catch (e: Throwable) {
            Log.e(TAG, "Error running inference", e)
        }

        return IntentQueryGenerationResponse.newBuilder().build()
    }

    // intentquerygenerator/ModelAdapterImplV7
    private fun preprocess(input: IntentQueryGenerationRequest): String {
        val inputWithTag =
            PreprocessUtils.parseModelInputFromChatMessagesWithSelfTag(input.chatMessages)
        return inputWithTag.cleanText(skipEscapeSequences = true)
    }

    private fun postprocess(rawModelOutput: String?): IntentQueryGenerationResponse {
        val responseBuilder = IntentQueryGenerationResponse.newBuilder()
        if (TextUtils.isEmpty(rawModelOutput)) {
            Log.e(TAG, "Empty rawModelOutput")
            return responseBuilder.build()
        }

        val output =
            IntentData.parseStringToActionExtractionData(rawModelOutput!!).firstOrNull()
                ?: ActionExtractionData.getDefaultInstance()

        // TODO(jiuyu): inputTokenLength and outputTokenLength
        return IntentQueryGenerationResponse.newBuilder()
            .addAllEntityTypeFilters(
                output.actionParameter.intentDataTypeList.map { intentDataType ->
                    EntityTypeFilter.newBuilder().setIntentDataType(intentDataType).build()
                }
            )
            .setIntentQuery(
                output.actionParameter.parameterValue.queryBasedValue.queryToResolveList
                    .firstOrNull() ?: ""
            )
            .build()
    }

    private companion object {
        const val TAG = "IntentQueryGenerator"
    }
}
