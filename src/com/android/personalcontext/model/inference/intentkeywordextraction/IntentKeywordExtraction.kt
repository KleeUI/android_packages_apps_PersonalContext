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

package com.android.personalcontext.model.inference.intentkeywordextraction

import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.IntentKeywordExtraction as IntentKeywordExtractionAnnotation
import com.android.personalcontext.aicore.keywordextraction.KeywordExtractionRequest
import com.android.personalcontext.aicore.keywordextraction.KeywordExtractionResponse
import com.android.personalcontext.aicore.keywordextraction.NamedEntity as AICoreNamedEntity
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionRequest
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.model.proto.common.NamedEntityProto.NamedEntity
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IntentKeywordExtraction
@Inject
internal constructor(
    @IntentKeywordExtractionAnnotation
    private val keywordExtractor: ApiEndpoint<KeywordExtractionRequest, KeywordExtractionResponse>
) : GenericModelInferenceRunner {

    override suspend fun download() {
        keywordExtractor.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "KeywordExtraction download progress=$status")
            } else {
                Log.i(TAG, "KeywordExtraction download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            keywordExtractor.warmup()
            Log.i(TAG, "KeywordExtraction warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "KeywordExtraction warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? {
        return keywordExtractor.getBaseModelName()
    }

    override suspend fun checkStatus(): Int {
        return keywordExtractor.checkStatus()
    }

    suspend fun runInference(
        request: IntentKeywordExtractionRequest
    ): IntentKeywordExtractionResponse {
        try {
            val featureStatus = keywordExtractor.checkStatus()
            Log.d(TAG, "keywordExtractor featureStatus=$featureStatus")

            val modelInput = preprocess(request)
            Log.d(TAG, "modelInput=$modelInput")

            val modelResponse = keywordExtractor.runInference(KeywordExtractionRequest(modelInput))
            Log.d(TAG, "modelResponse=${modelResponse?.entities}")

            val response = postprocess(modelResponse?.entities)

            return response
        } catch (e: Throwable) {
            Log.e(TAG, "Error running inference", e)
        }

        return IntentKeywordExtractionResponse.newBuilder().build()
    }

    // intentkeywordextraction/ModelAdapterImplV1
    private fun preprocess(input: IntentKeywordExtractionRequest): String {
        return input.query.cleanText()
    }

    private fun postprocess(
        rawEntityList: List<AICoreNamedEntity>?
    ): IntentKeywordExtractionResponse {
        val responseBuilder = IntentKeywordExtractionResponse.newBuilder()
        if (rawEntityList == null) {
            return responseBuilder.build()
        }
        rawEntityList.forEach { rawEntity ->
            val namedEntity =
                NamedEntity.newBuilder().setType(rawEntity.type).setData(rawEntity.data).build()
            responseBuilder.addNamedEntities(namedEntity)
        }
        return responseBuilder.build()
    }

    private companion object {
        const val TAG = "IntentKeywordExtraction"
    }
}
