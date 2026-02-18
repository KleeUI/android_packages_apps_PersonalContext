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

package com.android.personalcontext.search

import android.os.Trace
import android.util.Log
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType
import com.android.personalcontext.model.proto.EmbedProto.EmbedRequest
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.NonLlmModelRequest
import com.android.personalcontext.systrace.SysTraceConstants
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** The util class for embedding text. */
@Singleton
class EmbeddingUtilsImpl @Inject constructor(private val modelService: OsiModelService) :
    EmbeddingUtils {

    /** Embeds the text with task type and title. */
    override suspend fun embedText(
        taskType: EmbeddingTaskType,
        text: String,
        title: String?,
        isInteractive: Boolean,
    ): EmbeddingData? {
        return if (text.isBlank() && title.isNullOrBlank()) {
            null
        } else {
            Trace.beginAsyncSection(
                SysTraceConstants.EMBEDDING_TRACE_LABEL,
                SysTraceConstants.EMBEDDING_TRACE_COOKIE,
            )
            val res = embedText(EmbeddingTaskType.formatText(taskType, text, title), isInteractive)
            Trace.endAsyncSection(
                SysTraceConstants.EMBEDDING_TRACE_LABEL,
                SysTraceConstants.EMBEDDING_TRACE_COOKIE,
            )
            res
        }
    }

    private suspend fun embedText(text: String, isInteractive: Boolean): EmbeddingData? {
        try {
            val inferenceRequest =
                createEmbeddingInferenceRequest(text = text, isInteractive = isInteractive)
            val response = modelService.runInference(inferenceRequest)

            val embeddingResponseList =
                response.modelResponse.nonLlmModelResponse.embeddingResponse.embeddingResponseList
            if (embeddingResponseList.isEmpty()) {
                Log.e(TAG, "Embedding model response list is empty")
                return null
            }
            val embeddingList = embeddingResponseList[0].embeddingList

            // NOTE: DO NOT return empty vector if the embedding inference failed. Returns null
            // instead.
            return if (embeddingList.isNotEmpty()) {
                EmbeddingData(embeddingList, EmbeddingUtils.MODEL_VERSION)
            } else {
                Log.e(TAG, "Embedding model response is empty")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run embedding model", e)
            return null
        }
    }

    private fun createEmbeddingInferenceRequest(
        text: String,
        isInteractive: Boolean,
    ): InferenceRequest {
        val inferenceRequest =
            InferenceRequest.newBuilder()
                .setRequestId(
                    ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()).build()
                )
                .setModelType(
                    ModelType.newBuilder()
                        .setNonllmModel(getNonLlmModelType(isInteractive = isInteractive))
                        .build()
                )
                .setModelRequest(
                    ModelRequest.newBuilder()
                        .setNonLlmModelRequest(
                            NonLlmModelRequest.newBuilder()
                                .setEmbeddingRequest(
                                    EmbedRequest.newBuilder().addInputText(text).build()
                                )
                                .build()
                        )
                        .build()
                )
                .build()
        return inferenceRequest
    }

    private fun getNonLlmModelType(isInteractive: Boolean): NonLlmModelType {
        return if (isInteractive) {
            NonLlmModelType.INTERACTIVE_EMBEDDING
        } else {
            NonLlmModelType.NON_INTERACTIVE_EMBEDDING
        }
    }

    companion object {
        private const val TAG = "EmbeddingUtils"
    }
}
