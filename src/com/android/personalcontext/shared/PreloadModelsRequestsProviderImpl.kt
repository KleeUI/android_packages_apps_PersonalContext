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

package com.android.personalcontext.shared

import com.android.personalcontext.model.proto.ModelTypeProto
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadModelsRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadSingleModelRequest
import javax.inject.Inject

/** Provides for warming up models. */
class PreloadModelsRequestsProviderImpl @Inject internal constructor() :
    PreloadModelsRequestsProvider {

    override fun getDownloadModelsRequest(): LoadModelsRequest {
        val nonLlmModelTypes =
            setOf(
                ModelTypeProto.NonLlmModelType.INTENT_CLASSIFICATION,
                ModelTypeProto.NonLlmModelType.ACTION_CLASSIFICATION,

                // INTENT_QUERY_GENERATION and ACTION_PARAM_EXTRACTION share the same model
                ModelTypeProto.NonLlmModelType.INTENT_QUERY_GENERATION,
                // ModelTypeProto.NonLlmModelType.ACTION_PARAM_EXTRACTION,

                ModelTypeProto.NonLlmModelType.INTENT_KEYWORD_EXTRACTION,

                // NON_INTERACTIVE_EMBEDDING and INTERACTIVE_EMBEDDING share the same model
                ModelTypeProto.NonLlmModelType.NON_INTERACTIVE_EMBEDDING,
                // ModelTypeProto.NonLlmModelType.INTERACTIVE_EMBEDDING,
            )
        val llmModelTypes = setOf(
            ModelTypeProto.LlmModelType.MODEL_TYPE_MEMORY_GENERATION,
            ModelTypeProto.LlmModelType.MODEL_TYPE_MINI_RESPONSE_GENERATION,
        )

        // Concurrent is set to true by default
        val builder = LoadModelsRequest.newBuilder().setConcurrentLoad(true)
        for (type in nonLlmModelTypes) {
            builder.addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(ModelType.newBuilder().setNonllmModel(type).build())
                    .build()
            )
        }
        for (type in llmModelTypes) {
            builder.addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(ModelType.newBuilder().setLlmModel(type).build())
                    .build()
            )
        }

        return builder.build()
    }

    // TODO(jiuyu): Complete the full list of models to warmup for MA
    override fun getWarmupModelsRequestForMaTask(): LoadModelsRequest {
        return LoadModelsRequest.newBuilder()
            .addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(
                        ModelType.newBuilder()
                            .setNonllmModel(ModelTypeProto.NonLlmModelType.ACTION_PARAM_EXTRACTION)
                            .build()
                    )
                    .build()
            )
            .addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(
                        ModelType.newBuilder()
                            .setNonllmModel(
                                ModelTypeProto.NonLlmModelType.INTENT_KEYWORD_EXTRACTION
                            )
                            .build()
                    )
                    .build()
            )
            .setConcurrentLoad(true)
            .build()
    }

    // TODO(jiuyu): Check whether the below is a complete list for MR
    override fun getWarmupModelsRequestForMrTask(): LoadModelsRequest {
        return LoadModelsRequest.newBuilder()
            .addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(
                        ModelType.newBuilder()
                            .setNonllmModel(ModelTypeProto.NonLlmModelType.INTENT_QUERY_GENERATION)
                            .build()
                    )
                    .build()
            )
            .addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(
                        ModelType.newBuilder()
                            .setNonllmModel(
                                ModelTypeProto.NonLlmModelType.INTENT_KEYWORD_EXTRACTION
                            )
                            .build()
                    )
                    .build()
            )
            .addRequests(
                LoadSingleModelRequest.newBuilder()
                    .setModelType(
                        ModelType.newBuilder()
                            .setNonllmModel(
                                ModelTypeProto.NonLlmModelType.NON_INTERACTIVE_EMBEDDING
                            )
                            .build()
                    )
                    .build()
            )
            .setConcurrentLoad(true)
            .build()
    }
}
