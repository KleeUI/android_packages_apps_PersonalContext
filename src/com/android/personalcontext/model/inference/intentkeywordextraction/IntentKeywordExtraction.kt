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

import android.content.Context
import android.util.Log
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionRequest
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.model.proto.common.NamedEntityProto.NamedEntity
import com.google.android.apps.aicore.context.api.keywordextraction.KeywordExtractionRequest
import com.google.android.apps.aicore.context.api.keywordextraction.KeywordExtractor
import com.google.android.apps.aicore.context.api.keywordextraction.KeywordExtractorOptions
import com.google.android.apps.aicore.context.api.keywordextraction.KeywordType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Singleton
class IntentKeywordExtraction
@Inject
internal constructor(
    @ApplicationContext private val applicationContext: Context,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
) : GenericModelInferenceRunner {

    private val keywordExtractor: KeywordExtractor by lazy {
        KeywordExtractor.getClient(
            context = applicationContext,
            KeywordExtractorOptions(KeywordType.QUERY),
        )
    }

    override suspend fun warmup() {
        // TODO(jiuyu): implement
    }

    override suspend fun getBaseModelName(): String {
        return keywordExtractor.getBaseModelName()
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
            Log.d(TAG, "modelResponse=$modelResponse")

            // TODO(jiuyu): Use string to parse is a temporary workaround before AICore's getter
            // issue is  fixed.
            val response = postprocess(modelResponse.toString())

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
        /*modelOutput: KeywordExtractionResponse*/ modelOutput: String
    ): IntentKeywordExtractionResponse {
        val regex = "NamedEntity\\(type=([^,]+), data=([^)]+)\\)"
        val matches = Regex(regex).findAll(modelOutput)
        val responseBuilder = IntentKeywordExtractionResponse.newBuilder()
        matches.forEach { matchResult ->
            val typeString = matchResult.groups[1]?.value ?: return@forEach
            val dataString = matchResult.groups[2]?.value ?: return@forEach
            Log.d(TAG, "type=$typeString, data=$dataString")

            val newNamedEntity =
                NamedEntity.newBuilder().setType(typeString).setData(dataString).build()
            responseBuilder.addNamedEntities(newNamedEntity)
        }
        return responseBuilder.build()
    }

    private companion object {
        const val TAG = "IntentKeywordExtraction"
    }
}
