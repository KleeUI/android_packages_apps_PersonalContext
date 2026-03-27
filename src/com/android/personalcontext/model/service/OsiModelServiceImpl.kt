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
import android.service.personalcontext.PersonalContextManager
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
import com.android.personalcontext.model.inference.miniresponsegeneration.MiniResponseGenerationModel
import com.android.personalcontext.model.inference.textclassifier.TextClassifier
import com.android.personalcontext.model.proto.ModelTypeProto.LlmModelType
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadModelsRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadSingleModelRequest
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
    private val miniResponseGenerationModel: MiniResponseGenerationModel,
) : OsiModelService {

    private val personalContextManager: PersonalContextManager? by lazy {
        context.getSystemService(PersonalContextManager::class.java)
    }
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
                    InferenceResponse(
                        requestId = ModelRequestId.getDefaultInstance(),
                        modelType = ModelType.getDefaultInstance(),
                        modelResponse = EmptyModelResponse,
                        modelVersion = "",
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error running inference", e)
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = EmptyModelResponse,
                    modelVersion = "",
                )
            }
        return response
    }

    // TODO: Use when over sealed class request.modelType to avoid casting.
    private suspend fun getNonLlmModelResponse(request: InferenceRequest): InferenceResponse {
        return when (request.modelType.nonllmModel) {
            NonLlmModelType.INTENT_CLASSIFICATION -> {
                val baseModelName = intentClassifier.getBaseModelName()
                val modelResponse =
                    NonLlmModelResponse.IntentClassification(
                        intentClassifier.runInference(
                            (request.modelRequest as NonLlmModelRequest.IntentClassification)
                                .request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            NonLlmModelType.INTENT_QUERY_GENERATION -> {
                val baseModelName = intentQueryGenerator.getBaseModelName()
                val modelResponse =
                    NonLlmModelResponse.IntentQueryGeneration(
                        intentQueryGenerator.runInference(
                            (request.modelRequest as NonLlmModelRequest.IntentQueryGeneration)
                                .request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            NonLlmModelType.INTENT_KEYWORD_EXTRACTION -> {
                val baseModelName = intentKeywordExtraction.getBaseModelName()
                val modelResponse =
                    NonLlmModelResponse.IntentKeywordExtraction(
                        intentKeywordExtraction.runInference(
                            (request.modelRequest as NonLlmModelRequest.IntentKeywordExtraction)
                                .request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            NonLlmModelType.ACTION_CLASSIFICATION -> {
                val baseModelName = actionClassifier.getBaseModelName()
                val modelResponse =
                    NonLlmModelResponse.ActionClassification(
                        actionClassifier.runInference(
                            (request.modelRequest as NonLlmModelRequest.ActionClassification)
                                .request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            NonLlmModelType.ACTION_PARAM_EXTRACTION -> {
                val baseModelName = actionParamExtraction.getBaseModelName()
                val modelResponse =
                    NonLlmModelResponse.ActionParamExtraction(
                        actionParamExtraction.runInference(
                            (request.modelRequest as NonLlmModelRequest.ActionParamExtraction)
                                .request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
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
                    NonLlmModelResponse.Embedding(
                        embedding.runInference(
                            (request.modelRequest as NonLlmModelRequest.Embedding).request,
                            requestKind,
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            NonLlmModelType.TEXT_CLASSIFIER -> {
                val baseModelName = textClassifier.getBaseModelName()
                val modelResponse =
                    NonLlmModelResponse.TextClassifier(
                        textClassifier.runInference(
                            (request.modelRequest as NonLlmModelRequest.TextClassifier).request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            else -> {
                // TODO(jiuyu): complete other non-llm model types
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = EmptyModelResponse,
                    modelVersion = "",
                )
            }
        }
    }

    // TODO: Use when over sealed class request.modelType to avoid casting.
    private suspend fun getLlmModelResponse(request: InferenceRequest): InferenceResponse {
        return when (request.modelType.llmModel) {
            LlmModelType.MODEL_TYPE_MEMORY_GENERATION -> {
                val baseModelName = memoryGenerationModel.getBaseModelName()
                val modelResponse =
                    LlmModelResponse.MemoryGeneration(
                        memoryGenerationModel.runInference(
                            (request.modelRequest as LlmModelRequest.MemoryGeneration).request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            LlmModelType.MODEL_TYPE_MINI_RESPONSE_GENERATION -> {
                val baseModelName = miniResponseGenerationModel.getBaseModelName()
                val modelResponse =
                    LlmModelResponse.MiniResponseGeneration(
                        miniResponseGenerationModel.runInference(
                            (request.modelRequest as LlmModelRequest.MiniResponseGeneration).request
                        )
                    )
                InferenceResponse(
                    requestId = request.requestId,
                    modelType = request.modelType,
                    modelVersion = baseModelName ?: "",
                    modelResponse = modelResponse,
                )
            }
            LlmModelType.MODEL_TYPE_UNKNOWN,
            LlmModelType.UNRECOGNIZED -> {
                // TODO(samcackett):
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = EmptyModelResponse,
                    modelVersion = "",
                )
            }
        }
    }

    override suspend fun downloadModels(request: LoadModelsRequest) {
        val manager = personalContextManager
        if (manager == null) {
            Log.e(TAG, "PersonalContextManager is null.")
            return
        }
        if (!manager.isEnabled()) {
            Log.e(TAG, "PersonalContextManager is NOT enabled.")
            return
        }

        var enqueuedCount = 0
        for (singleModelLoadRequest in request.requestsList) {
            val runner = getRunner(singleModelLoadRequest.modelType)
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

    private fun getRunner(modelType: ModelType): GenericModelInferenceRunner? {
        if (modelType.hasNonllmModel()) {
            return when (modelType.nonllmModel) {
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
        } else {
            return when (modelType.llmModel) {
                LlmModelType.MODEL_TYPE_MEMORY_GENERATION -> memoryGenerationModel
                LlmModelType.MODEL_TYPE_MINI_RESPONSE_GENERATION -> miniResponseGenerationModel
                else -> null
            }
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
        val runner = getRunner(singleModelLoadRequest.modelType)
        if (runner != null) {
            runner.warmup()
        } else {
            throw IllegalArgumentException(
                "Unsupported model type for warmup: ${singleModelLoadRequest.modelType}"
            )
        }
        // TODO(jiuyu): log latency
    }

    private companion object {
        const val TAG = "OsiModelServiceImpl"
    }
}
