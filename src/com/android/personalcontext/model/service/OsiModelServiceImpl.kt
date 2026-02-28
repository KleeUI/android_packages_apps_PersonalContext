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

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.android.personalcontext.aicore.Status
import com.android.personalcontext.aicore.textembedding.OverrideRequestKind
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.actionclassifier.ActionClassifier
import com.android.personalcontext.model.inference.actionparamextraction.ActionParamExtraction
import com.android.personalcontext.model.inference.embedding.Embedding
import com.android.personalcontext.model.inference.intentclassifier.IntentClassifier
import com.android.personalcontext.model.inference.intentkeywordextraction.IntentKeywordExtraction
import com.android.personalcontext.model.inference.intentquerygenerator.IntentQueryGenerator
import com.android.personalcontext.model.inference.memorygeneration.MemoryGenerationModel
import com.android.personalcontext.model.inference.textclassifier.TextClassifier
import com.android.personalcontext.model.proto.ModelTypeProto.LlmModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadModelsRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadSingleModelRequest
import com.android.personalcontext.model.service.proto.ModelResponseProto.InferenceResponse
import com.android.personalcontext.model.service.proto.ModelResponseProto.LlmModelResponse
import com.android.personalcontext.model.service.proto.ModelResponseProto.ModelResponse
import com.android.personalcontext.model.service.proto.ModelResponseProto.NonLlmModelResponse
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

@Singleton
class OsiModelServiceImpl
@Inject
internal constructor(
    @param:ApplicationContext private val context: Context,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
    private val intentQueryGenerator: IntentQueryGenerator,
    private val intentClassifier: IntentClassifier,
    private val intentKeywordExtraction: IntentKeywordExtraction,
    private val actionClassifier: ActionClassifier,
    private val actionParamExtraction: ActionParamExtraction,
    private val textClassifier: TextClassifier,
    private val embedding: Embedding,
    private val memoryGenerationModel: MemoryGenerationModel,
) : OsiModelService {

    private val workManager by lazy { WorkManager.getInstance(context) }

    override suspend fun runInference(request: InferenceRequest): InferenceResponse {
        val response =
            try {
                if (request.modelType.hasNonllmModel()) {
                    getNonLlmModelResponse(request)
                } else if (request.modelType.hasLlmModel()) {
                    getLlmModelResponse(request)
                } else {
                    Log.e(TAG, "Unknown model type: ${request.modelType}")
                    InferenceResponse.newBuilder().build()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error running inference", e)
                InferenceResponse.newBuilder().build()
            }
        return response
    }

    private suspend fun getNonLlmModelResponse(request: InferenceRequest): InferenceResponse {
        return when (request.modelType.nonllmModel) {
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
            NonLlmModelType.ACTION_PARAM_EXTRACTION -> {
                val baseModelName = actionParamExtraction.getBaseModelName()
                val modelResponse =
                    ModelResponse.newBuilder()
                        .setNonLlmModelResponse(
                            NonLlmModelResponse.newBuilder()
                                .setActionParamExtractionResponse(
                                    actionParamExtraction.runInference(
                                        request.modelRequest.nonLlmModelRequest
                                            .actionParamExtractionRequest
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
            NonLlmModelType.NON_INTERACTIVE_EMBEDDING,
            NonLlmModelType.INTERACTIVE_EMBEDDING -> {
                val requestKind =
                    if (request.modelType.nonllmModel == NonLlmModelType.INTERACTIVE_EMBEDDING) {
                        OverrideRequestKind.INTERACTIVE
                    } else {
                        OverrideRequestKind.NON_INTERACTIVE
                    }
                val baseModelName = embedding.getBaseModelName()
                val modelResponse =
                    ModelResponse.newBuilder()
                        .setNonLlmModelResponse(
                            NonLlmModelResponse.newBuilder()
                                .setEmbeddingResponse(
                                    embedding.runInference(
                                        request.modelRequest.nonLlmModelRequest.embeddingRequest,
                                        requestKind,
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
            NonLlmModelType.TEXT_CLASSIFIER -> {
                val baseModelName = textClassifier.getBaseModelName()
                val modelResponse =
                    ModelResponse.newBuilder()
                        .setNonLlmModelResponse(
                            NonLlmModelResponse.newBuilder()
                                .setTextClassifierResponse(
                                    textClassifier.runInference(
                                        request.modelRequest.nonLlmModelRequest
                                            .textClassifierRequest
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
    }

    private suspend fun getLlmModelResponse(request: InferenceRequest): InferenceResponse {
        return when (request.modelType.llmModel) {
            LlmModelType.MODEL_TYPE_MEMORY_GENERATION -> {
                val baseModelName = memoryGenerationModel.getBaseModelName()
                val modelResponse =
                    ModelResponse.newBuilder()
                        .setLlmModelResponse(
                            LlmModelResponse.newBuilder()
                                .setMemoryGenerationResponse(
                                    memoryGenerationModel.runInference(
                                        request.modelRequest.llmModelRequest.memoryGenerationRequest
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
            LlmModelType.MODEL_TYPE_UNKNOWN,
            LlmModelType.UNRECOGNIZED -> {
                // TODO(samcackett):
                InferenceResponse.newBuilder().build()
            }
        }
    }

    override suspend fun downloadModels(request: LoadModelsRequest) {
        var enqueuedCount = 0
        for (singleModelLoadRequest in request.requestsList) {
            val runner = getRunner(singleModelLoadRequest.modelType.nonllmModel)
            if (runner?.checkStatus() == Status.AVAILABLE) {
                Log.d(
                    TAG,
                    "Model ${singleModelLoadRequest.modelType.nonllmModel.name} is already available. Skipping download.",
                )
                continue
            }

            val inputData =
                workDataOf(
                    ModelDownloadWorker.KEY_MODEL_REQUEST to singleModelLoadRequest.toByteArray()
                )

            val workRequest =
                OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                    .setInputData(inputData)
                    .setConstraints(
                        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                    .build()

            val modelName =
                when {
                    singleModelLoadRequest.modelType.hasLlmModel() ->
                        singleModelLoadRequest.modelType.llmModel.name
                    singleModelLoadRequest.modelType.hasNonllmModel() ->
                        singleModelLoadRequest.modelType.nonllmModel.name
                    else -> "Unknown name"
                }
            val uniqueWorkName = "Download_$modelName"
            workManager.enqueueUniqueWork(uniqueWorkName, ExistingWorkPolicy.KEEP, workRequest)
            enqueuedCount++
        }

        Log.i(TAG, "Enqueued $enqueuedCount model download tasks.")
    }

    private fun getRunner(nonLlmModelType: NonLlmModelType): GenericModelInferenceRunner? {
        return when (nonLlmModelType) {
            NonLlmModelType.INTENT_CLASSIFICATION -> intentClassifier
            NonLlmModelType.ACTION_CLASSIFICATION -> actionClassifier
            NonLlmModelType.INTENT_QUERY_GENERATION -> intentQueryGenerator
            NonLlmModelType.ACTION_PARAM_EXTRACTION -> actionParamExtraction
            NonLlmModelType.INTENT_KEYWORD_EXTRACTION -> intentKeywordExtraction
            NonLlmModelType.NON_INTERACTIVE_EMBEDDING,
            NonLlmModelType.INTERACTIVE_EMBEDDING -> embedding
            NonLlmModelType.TEXT_CLASSIFIER -> textClassifier
            else -> null
        }
    }

    override suspend fun warmupModels(request: LoadModelsRequest) {
        Log.i(TAG, "warmupModels is called with request: $request")
        return if (request.concurrentLoad) {
            warmupModelsConcurrently(request)
        } else {
            warmupModelsSequentially(request)
        }
    }

    private suspend fun warmupModelsSequentially(request: LoadModelsRequest) {
        for (singleModelLoadRequest in request.requestsList) {
            warmupSingleModel(singleModelLoadRequest)
        }
    }

    private suspend fun warmupModelsConcurrently(request: LoadModelsRequest) {
        val loadingJobs = mutableListOf<Job>()
        for (singleModelLoadRequest in request.requestsList) {
            val job = backgroundScope.launch { warmupSingleModel(singleModelLoadRequest) }
            loadingJobs.add(job)
        }
        loadingJobs.joinAll()
    }

    private suspend fun warmupSingleModel(singleModelLoadRequest: LoadSingleModelRequest) {
        val runner = getRunner(singleModelLoadRequest.modelType.nonllmModel)
        if (runner != null) {
            runner.warmup()
        } else {
            throw IllegalArgumentException(
                "Unsupported non-LLM model type for warmup: ${singleModelLoadRequest.modelType}"
            )
        }
        if (
            singleModelLoadRequest.modelType.llmModel == LlmModelType.MODEL_TYPE_MEMORY_GENERATION
        ) {
            memoryGenerationModel.warmup()
        }
        // TODO(jiuyu): log latency
    }

    private companion object {
        const val TAG = "OsiModelServiceImpl"
    }
}
