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

import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationResponse
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationResponse
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationResponse
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.model.proto.TextClassifierProto.TextClassifierResponse
import com.android.personalcontext.model.proto.EmbedProto.EmbedResponse
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationResponse
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ErrorProto.LlmErrorCode

sealed interface NonLlmModelResponse: ModelResponse {
  data class IntentClassification(val response: IntentClassificationResponse) : NonLlmModelResponse
  data class IntentQueryGeneration(val response: IntentQueryGenerationResponse) : NonLlmModelResponse
  data class IntentKeywordExtraction(val response: IntentKeywordExtractionResponse) : NonLlmModelResponse
  data class ActionClassification(val response: ActionClassificationResponse) : NonLlmModelResponse
  data class ActionParamExtraction(val response: ActionParamExtractionResponse) : NonLlmModelResponse
  data class TextClassifier(val response: TextClassifierResponse) : NonLlmModelResponse
  data class Embedding(val response: EmbedResponse) : NonLlmModelResponse
  // TODO(jiuyu): error code
}

sealed class LlmModelResponse(
  // The common message of a model inference.
  open val message: String = "",

  // Indicates whether there are errors during model inference.
  open val errorList: List<LlmErrorCode> = emptyList(),
): ModelResponse {
  data class MemoryGeneration(
    val response: MemoryGenerationResponse,
    override val message: String = "",
    override val errorList: List<LlmErrorCode> = emptyList(),
  ) : LlmModelResponse(message, errorList)
  // data class ResponseGeneration(
  //   val message: String = "",
  //   override val errorList: List<LlmErrorCode> = emptyList(),
  //   override val response: ResponseGenerationModelResponse
  // ) : LlmModelResponse(message, errorList)
  // data class MiniResponseGeneration(
  //   val message: String = "",
  //   override val errorList: List<LlmErrorCode> = emptyList(),
  //   override val response: MiniResponseGenerationModelResponse
  // ) : LlmModelResponse(message, errorList)
  // data class BeaconSearchResponseGeneration(
  //   val message: String = "",
  //   override val errorList: List<LlmErrorCode> = emptyList(),
  //   override val response: BeaconSearchResponseGenerationResponse
  // ) : LlmModelResponse(message, errorList)
}

sealed interface ModelResponse {
  class EmptyModelResponse() : ModelResponse
}

data class InferenceResponse(
  val requestId: ModelRequestId,
  val modelType: ModelType,
  val modelResponse: ModelResponse,
  val modelVersion: String,
  val canceled: Boolean = false,
)