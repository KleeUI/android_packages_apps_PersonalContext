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

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.android.personalcontext.model.inference.actionclassifier.ActionClassifier
import com.android.personalcontext.model.inference.embedding.Embedding
import com.android.personalcontext.model.inference.intentclassifier.IntentClassifier
import com.android.personalcontext.model.inference.intentkeywordextraction.IntentKeywordExtraction
import com.android.personalcontext.model.inference.intentquerygenerator.IntentQueryGenerator
import com.android.personalcontext.model.inference.memorygeneration.MemoryGenerationModel
import com.android.personalcontext.model.inference.miniresponsegeneration.MiniResponseGenerationModel
import com.android.personalcontext.model.proto.ModelTypeProto.LlmModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadSingleModelRequest

class ModelDownloadWorker(
    context: Context,
    workerParams: WorkerParameters,
    private val intentClassifier: IntentClassifier,
    private val intentQueryGenerator: IntentQueryGenerator,
    private val intentKeywordExtraction: IntentKeywordExtraction,
    private val actionClassifier: ActionClassifier,
    private val embedding: Embedding,
    private val memoryGenerationModel: MemoryGenerationModel,
    private val miniResponseGenerationModel: MiniResponseGenerationModel,
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        if (runAttemptCount >= RETRY_TIMES) {
            Log.e(TAG, "Max retry attempts reached for model download.")
            return Result.failure()
        }

        val requestBytes = inputData.getByteArray(KEY_MODEL_REQUEST)
        if (requestBytes == null) {
            Log.e(TAG, "No model request data found.")
            return Result.failure()
        }

        val request = LoadSingleModelRequest.parseFrom(requestBytes)
        return try {
            downloadSingleModel(request)
            Result.success()
        } catch (e: Exception) {
            Log.e(
                TAG,
                "Error downloading model: ${request.modelType}, retrying... Attempt: $runAttemptCount",
                e,
            )
            Result.retry()
        }
    }

    private suspend fun downloadSingleModel(request: LoadSingleModelRequest) {
        val modelType = request.modelType
        when {
            modelType.hasNonllmModel() -> {
                Log.i(TAG, "Downloading model: ${modelType.nonllmModel.name}")
                downloadNonLlm(modelType.nonllmModel)
            }
            modelType.hasLlmModel() -> {
                Log.i(TAG, "Downloading model: ${modelType.llmModel.name}")
                downloadLlm(modelType.llmModel)
            }
            else -> throw IllegalArgumentException("Request contains no valid model type")
        }
    }

    private suspend fun downloadNonLlm(type: NonLlmModelType) {
        val downloader =
            when (type) {
                NonLlmModelType.INTENT_CLASSIFICATION -> intentClassifier
                NonLlmModelType.ACTION_CLASSIFICATION -> actionClassifier
                // actionParamExtraction downloads the same model so no need to call
                NonLlmModelType.INTENT_QUERY_GENERATION,
                NonLlmModelType.ACTION_PARAM_EXTRACTION -> intentQueryGenerator

                NonLlmModelType.INTENT_KEYWORD_EXTRACTION -> intentKeywordExtraction

                NonLlmModelType.NON_INTERACTIVE_EMBEDDING,
                NonLlmModelType.INTERACTIVE_EMBEDDING -> embedding

                else -> throw IllegalArgumentException("Unsupported non-LLM model: $type")
            }
        downloader.download()
    }

    private suspend fun downloadLlm(type: LlmModelType) {
        val downloader =
            when (type) {
                LlmModelType.MODEL_TYPE_MEMORY_GENERATION -> memoryGenerationModel
                LlmModelType.MODEL_TYPE_MINI_RESPONSE_GENERATION -> miniResponseGenerationModel
                else -> throw IllegalArgumentException("Unsupported LLM model: $type")
            }
        downloader.download()
    }

    companion object {
        const val KEY_MODEL_REQUEST = "key_model_request"

        private const val TAG = "ModelDownloadWorker"
        private const val RETRY_TIMES = 3
    }
}
