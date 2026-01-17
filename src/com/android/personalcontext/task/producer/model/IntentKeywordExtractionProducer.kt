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

package com.android.personalcontext.task.producer.model

import android.util.Log
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as ProducerTypeInterface
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionRequest
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.NonLlmModelRequest
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.ActionExtractionDataProto
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.event.IntentKeywordExtractionTaskEvent
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionInputType.ActionParamExtractionRequest
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionInputType.SingleRequest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A model producer that runs the intent keyword extraction model. */
@Singleton
class IntentKeywordExtractionProducer
@Inject
internal constructor(private val modelService: OsiModelService) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val intentKeywordExtractionProducerInput =
            TaskUtils.cast<IntentKeywordExtractionProducerInputWrapper>(input)

        try {
            return when (val inputType = intentKeywordExtractionProducerInput.inputType) {
                is SingleRequest ->
                    handleSingleRequest(
                        inputType,
                        intentKeywordExtractionProducerInput.request?.query,
                        emitEventFn,
                    )
                is ActionParamExtractionRequest ->
                    handleActionParamExtractionRequest(inputType, emitEventFn)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run intent keyword extraction model")
            return NullProducerOutput(errorCode = ProducerErrorCode.FAILED)
        }
    }

    private suspend fun handleSingleRequest(
        inputType: SingleRequest,
        query: String?,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val request = createSingleInferenceRequest(inputType.request)
        val response = modelService.runInference(request)
        val intentKeywordExtractionResponse =
            response.modelResponse.nonLlmModelResponse.intentKeywordExtractionResponse
        Log.i(TAG, "intentKeywordExtractionResponse=$intentKeywordExtractionResponse")

        emitEventFn(
            IntentKeywordExtractionTaskEvent(
                response = intentKeywordExtractionResponse,
                query = query,
            )
        )

        return IntentKeywordExtractionProducerOutputWrapper(
            IntentKeywordExtractionOutputType.SingleResponse(intentKeywordExtractionResponse)
        )
    }

    private suspend fun handleActionParamExtractionRequest(
        inputType: ActionParamExtractionRequest,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val resultsMap =
            mutableMapOf<
                ActionParamExtractionProto.ActionParamExtractionResponse,
                MutableMap<String, IntentKeywordExtractionResponse>,
            >()
        for (response in inputType.responses) {
            val queryResultsMap = mutableMapOf<String, IntentKeywordExtractionResponse>()

            // If actionType is ACTION_TYPE_SEARCH_EMAIL, look for PARAMETER_NAME_SEARCH with
            // plainValue
            if (
                response.actionType ==
                    ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL
            ) {
                val searchParameterData =
                    response.actionExtractionDatasList.find { data ->
                        data.hasActionParameter() &&
                            data.actionParameter.parameterName ==
                                ActionExtractionDataProto.ActionParameter.ParameterName
                                    .PARAMETER_NAME_SEARCH &&
                            data.actionParameter.parameterValue.hasPlainValue()
                    }

                searchParameterData?.let { data ->
                    val plainText = data.actionParameter.parameterValue.plainValue.value
                    if (plainText.isNotEmpty()) {
                        val singleQueryRequest =
                            IntentKeywordExtractionRequest.newBuilder().setQuery(plainText).build()
                        val modelResponse =
                            modelService.runInference(
                                createSingleInferenceRequest(singleQueryRequest)
                            )
                        val inferenceResponse =
                            modelResponse.modelResponse.nonLlmModelResponse
                                .intentKeywordExtractionResponse
                        Log.i(TAG, "SEARCH_EMAIL inferenceResponse=$inferenceResponse")
                        emitEventFn(
                            IntentKeywordExtractionTaskEvent(
                                response = inferenceResponse,
                                query = plainText,
                            )
                        )
                        queryResultsMap[plainText] = inferenceResponse
                    }
                }
            }
            for (actionExtractionData in response.actionExtractionDatasList) {
                if (
                    actionExtractionData.hasActionParameter() &&
                        actionExtractionData.actionParameter.parameterValue.hasQueryBasedValue()
                ) {
                    val queryBasedValue =
                        actionExtractionData.actionParameter.parameterValue.queryBasedValue
                    val queryToResolve = queryBasedValue.queryToResolveList.firstOrNull()
                    if (!queryToResolve.isNullOrEmpty()) {
                        val singleQueryRequest =
                            IntentKeywordExtractionRequest.newBuilder()
                                .setQuery(queryToResolve)
                                .build()
                        val modelResponse =
                            modelService.runInference(
                                createSingleInferenceRequest(singleQueryRequest)
                            )
                        val inferenceResponse =
                            modelResponse.modelResponse.nonLlmModelResponse
                                .intentKeywordExtractionResponse
                        Log.i(TAG, "QueryBasedValue inferenceResponse=$inferenceResponse")
                        emitEventFn(
                            IntentKeywordExtractionTaskEvent(
                                response = inferenceResponse,
                                query = queryToResolve,
                            )
                        )
                        queryResultsMap[queryToResolve] = inferenceResponse
                    }
                }
            }
            if (queryResultsMap.isNotEmpty()) {
                resultsMap[response] = queryResultsMap
            }
        }
        Log.i(TAG, "resultsMap=$resultsMap")
        return IntentKeywordExtractionProducerOutputWrapper(
            IntentKeywordExtractionOutputType.ActionParamExtractionResponse(resultsMap)
        )
    }

    private fun createSingleInferenceRequest(
        request: IntentKeywordExtractionRequest
    ): InferenceRequest {
        return InferenceRequest.newBuilder()
            .setRequestId(ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()))
            .setModelType(
                ModelType.newBuilder().setNonllmModel(NonLlmModelType.INTENT_KEYWORD_EXTRACTION)
            )
            .setModelRequest(
                ModelRequest.newBuilder()
                    .setNonLlmModelRequest(
                        NonLlmModelRequest.newBuilder().setIntentKeywordExtractionRequest(request)
                    )
            )
            .build()
    }

    private companion object {
        const val TAG = "IntentKeywordExtractionProducer"
    }
}

/** Defines the different types of input for IntentKeywordExtraction. */
sealed class IntentKeywordExtractionInputType {
    /** Represents a single [IntentKeywordExtractionRequest]. */
    data class SingleRequest(val request: IntentKeywordExtractionRequest) :
        IntentKeywordExtractionInputType()

    /**
     * Represents a list of [ActionParamExtractionProto.ActionParamExtractionResponse] to process.
     */
    data class ActionParamExtractionRequest(
        val responses: List<ActionParamExtractionProto.ActionParamExtractionResponse>
    ) : IntentKeywordExtractionInputType()
}

/** Wrapper for input requests for the IntentKeywordExtraction producer. */
data class IntentKeywordExtractionProducerInputWrapper(
    val inputType: IntentKeywordExtractionInputType
) : LoggableProducerInput {
    // Convenience accessor for SingleRequest, will be null if not a SingleRequest
    val request: IntentKeywordExtractionRequest?
        get() = (inputType as? IntentKeywordExtractionInputType.SingleRequest)?.request
}

/** Defines the different types of output for IntentKeywordExtraction. */
sealed class IntentKeywordExtractionOutputType {
    /** Represents a single [IntentKeywordExtractionResponse]. */
    data class SingleResponse(val response: IntentKeywordExtractionResponse) :
        IntentKeywordExtractionOutputType()

    /**
     * Represents results mapped from [ActionParamExtractionProto.ActionParamExtractionResponse].
     */
    data class ActionParamExtractionResponse(
        val results:
            Map<
                ActionParamExtractionProto.ActionParamExtractionResponse,
                Map<String, IntentKeywordExtractionResponse>,
            >
    ) : IntentKeywordExtractionOutputType()
}

/** Wrapper for different types of output responses from the IntentKeywordExtraction producer. */
data class IntentKeywordExtractionProducerOutputWrapper(
    val outputType: IntentKeywordExtractionOutputType,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun producerType(): ProducerTypeInterface = ProducerType.INTENT_KEYWORD_EXTRACTION
}
