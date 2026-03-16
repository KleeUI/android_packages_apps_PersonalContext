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

package com.android.personalcontext.model.service

import com.android.personalcontext.model.inference.miniresponsegeneration.MiniResponseGenerationModelRequest
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationRequest
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationRequest
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionRequest
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionRequest
import com.android.personalcontext.model.proto.TextClassifierProto.TextClassifierRequest
import com.android.personalcontext.model.proto.EmbedProto.EmbedRequest
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationRequest
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType

sealed interface NonLlmModelRequest: ModelRequest {
    data class IntentClassification(val request: IntentClassificationRequest) : NonLlmModelRequest
    data class IntentQueryGeneration(val request: IntentQueryGenerationRequest) : NonLlmModelRequest
    data class IntentKeywordExtraction(val request: IntentKeywordExtractionRequest) : NonLlmModelRequest
    data class ActionClassification(val request: ActionClassificationRequest) : NonLlmModelRequest
    data class ActionParamExtraction(val request: ActionParamExtractionRequest) : NonLlmModelRequest
    data class TextClassifier(val request: TextClassifierRequest) : NonLlmModelRequest
    data class Embedding(val request: EmbedRequest) : NonLlmModelRequest
}

sealed interface LlmModelRequest: ModelRequest {
    data class MemoryGeneration(val request: MemoryGenerationRequest) : LlmModelRequest
    // data class ResponseGeneration(val request: ResponseGenerationModelRequest) : LlmModelRequest
    data class MiniResponseGeneration(val request: MiniResponseGenerationModelRequest) : LlmModelRequest
    // data class BeaconSearchResponseGeneration(val request: BeaconSearchResponseGenerationRequest) : LlmModelRequest
}

sealed interface ModelRequest

data class InferenceRequest(
    val requestId: ModelRequestId,
    val modelType: ModelType,
    val modelRequest: ModelRequest,
    // The priority of the inference request. The higher the priority, the more
    // prioritized the request is.
    val priority: Int = 0,
)
