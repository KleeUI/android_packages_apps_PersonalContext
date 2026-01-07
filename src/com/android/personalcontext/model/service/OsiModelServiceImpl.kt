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

package com.android.personalcontext.model.service

import android.util.Log
import com.android.personalcontext.model.inference.actionclassifier.ActionClassifier
import com.android.personalcontext.model.inference.intentclassifier.IntentClassifier
import com.android.personalcontext.model.inference.intentkeywordextraction.IntentKeywordExtraction
import com.android.personalcontext.model.inference.intentquerygenerator.IntentQueryGenerator
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelResponseProto.InferenceResponse
import com.android.personalcontext.model.service.proto.ModelResponseProto.ModelResponse
import com.android.personalcontext.model.service.proto.ModelResponseProto.NonLlmModelResponse
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OsiModelServiceImpl
@Inject
internal constructor(
    private val intentQueryGenerator: IntentQueryGenerator,
    private val intentClassifier: IntentClassifier,
    private val intentKeywordExtraction: IntentKeywordExtraction,
    private val actionClassifier: ActionClassifier,
) : OsiModelService {

    override suspend fun runInference(request: InferenceRequest): InferenceResponse {

        val response =
            try {
                when (request.modelType.nonllmModel) {
                    NonLlmModelType.INTENT_CLASSIFICATION -> {
                        val baseModelName = intentClassifier.getBaseModelName()
                        val modelResponse =
                            ModelResponse.newBuilder()
                                .setNonLlmModelResponse(
                                    NonLlmModelResponse.newBuilder()
                                        .setIntentClassificationResponse(
                                            intentClassifier.runInference(
                                                request.modelRequest.nonLlmModelRequest
                                                    .intentClassificationRequest
                                            )
                                        )
                                )
                                .build()
                        InferenceResponse.newBuilder()
                            .setRequestId(request.requestId)
                            .setModelType(request.modelType)
                            .setModelVersion(baseModelName)
                            .setModelResponse(modelResponse)
                            .build()
                    }
                    NonLlmModelType.INTENT_QUERY_GENERATION -> {
                        val baseModelName = intentQueryGenerator.getBaseModelName()
                        val modelResponse =
                            ModelResponse.newBuilder()
                                .setNonLlmModelResponse(
                                    NonLlmModelResponse.newBuilder()
                                        .setIntentQueryGenerationResponse(
                                            intentQueryGenerator.runInference(
                                                request.modelRequest.nonLlmModelRequest
                                                    .intentQueryGenerationRequest
                                            )
                                        )
                                )
                                .build()
                        InferenceResponse.newBuilder()
                            .setRequestId(request.requestId)
                            .setModelType(request.modelType)
                            .setModelVersion(baseModelName)
                            .setModelResponse(modelResponse)
                            .build()
                    }
                    NonLlmModelType.INTENT_KEYWORD_EXTRACTION -> {
                        val baseModelName = intentKeywordExtraction.getBaseModelName()
                        val modelResponse =
                            ModelResponse.newBuilder()
                                .setNonLlmModelResponse(
                                    NonLlmModelResponse.newBuilder()
                                        .setIntentKeywordExtractionResponse(
                                            intentKeywordExtraction.runInference(
                                                request.modelRequest.nonLlmModelRequest
                                                    .intentKeywordExtractionRequest
                                            )
                                        )
                                )
                                .build()
                        InferenceResponse.newBuilder()
                            .setRequestId(request.requestId)
                            .setModelType(request.modelType)
                            .setModelVersion(baseModelName)
                            .setModelResponse(modelResponse)
                            .build()
                    }
                    NonLlmModelType.ACTION_CLASSIFICATION -> {
                        val baseModelName = actionClassifier.getBaseModelName()
                        val modelResponse =
                            ModelResponse.newBuilder()
                                .setNonLlmModelResponse(
                                    NonLlmModelResponse.newBuilder()
                                        .setActionClassificationResponse(
                                            actionClassifier.runInference(
                                                request.modelRequest.nonLlmModelRequest
                                                    .actionClassificationRequest
                                            )
                                        )
                                )
                                .build()
                        InferenceResponse.newBuilder()
                            .setRequestId(request.requestId)
                            .setModelType(request.modelType)
                            .setModelVersion(baseModelName)
                            .setModelResponse(modelResponse)
                            .build()
                    }
                    else -> {
                        // TODO(jiuyu): complete other non-llm model types
                        InferenceResponse.newBuilder().build()
                    }
                }
                // TODO(jiuyu): implement inference to llm model
            } catch (e: Exception) {
                Log.e(TAG, "Error running inference", e)
                InferenceResponse.newBuilder().build()
            }
        return response
    }

    private companion object {
        const val TAG = "OsiModelServiceImpl"
    }
}
