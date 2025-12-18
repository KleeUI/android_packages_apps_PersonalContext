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

import android.content.Context
import android.util.Log
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.IntentData
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithSelfTag
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationRequest
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationResponse
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionExtractionData
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.google.android.apps.aicore.context.api.intentextraction.IntentExtractionRequest
import com.google.android.apps.aicore.context.api.intentextraction.IntentExtractor
import com.google.android.apps.aicore.context.api.intentextraction.IntentExtractorOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Singleton
class IntentQueryGenerator
@Inject
internal constructor(
    @ApplicationContext private val applicationContext: Context,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
) : GenericModelInferenceRunner {

    private val intentExtractor: IntentExtractor by lazy {
        IntentExtractor.getClient(context = applicationContext, options = IntentExtractorOptions())
    }

    override suspend fun warmup() {
        // TODO(jiuyu): implement
    }

    override suspend fun getBaseModelName(): String {
        return intentExtractor.getBaseModelName()
    }

    suspend fun runInference(request: IntentQueryGenerationRequest): IntentQueryGenerationResponse {
        try {
            val featureStatus = intentExtractor.checkStatus()
            Log.d(TAG, "intentExtractor featureStatus=$featureStatus")

            val modelInput = preprocess(request)
            Log.d(TAG, "modelInput=$modelInput")

            val rawResponse = intentExtractor.runInference(IntentExtractionRequest(modelInput))
            Log.d(TAG, "rawResponse=$rawResponse")

            val response = postprocess(rawResponse.result)
            Log.d(TAG, "Postprocessed intentQuery=${response.intentQuery}")
            response.entityTypeFiltersList.forEachIndexed { index, filter ->
                Log.d(TAG, "filter $index=${filter.intentDataType}; ${filter.entityCategory}")
            }
            return response
        } catch (e: Throwable) {
            Log.e(TAG, "Error running inference", e)
        }

        return IntentQueryGenerationResponse.newBuilder().build()
    }

    // intentquerygenerator/ModelAdapterImplV8
    private fun preprocess(input: IntentQueryGenerationRequest): String {
        val inputWithTag = parseModelInputFromChatMessagesWithSelfTag(input.chatMessages)
        return inputWithTag.cleanText(skipEscapeSequences = true)
    }

    private fun parseModelInputFromChatMessagesWithSelfTag(chatMessages: ChatMessages): String =
        chatMessages.joinMessagesWithSelfTag() + " <Action> Chat to Query"

    private fun postprocess(rawModelOutput: String): IntentQueryGenerationResponse {
        val output =
            IntentData.parseStringToActionExtractionData(rawModelOutput).firstOrNull()
                ?: ActionExtractionData.getDefaultInstance()
        val entityCategory = output.actionParameter.entityCategoryList.firstOrNull()
        val responseBuilder = IntentQueryGenerationResponse.newBuilder()
        for (intentDataType in output.actionParameter.intentDataTypeList) {
            val entityFilterBuilder =
                EntityTypeFilter.newBuilder().setIntentDataType(intentDataType)
            entityCategory?.let { entityFilterBuilder.setEntityCategory(it) }
            responseBuilder.addEntityTypeFilters(entityFilterBuilder.build())
        }
        responseBuilder.setIntentQuery(
            output.actionParameter.parameterValue.queryBasedValue.queryToResolveList.firstOrNull()
                ?: ""
        )
        // TODO(jiuyu): inputTokenLength and outputTokenLength
        return responseBuilder.build()
    }

    private companion object {
        const val TAG = "IntentQueryGenerator"
    }
}
