/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.task.producer.model

import android.os.Trace
import android.util.Log
import androidx.annotation.RequiresApi
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.model.inference.actionparamextraction.datetimeconverter.DateTimeConverter
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.proto.TextClassifierProto.EpochTimeRequest
import com.android.personalcontext.model.proto.TextClassifierProto.TextClassifierRequest
import com.android.personalcontext.model.proto.TextClassifierProto.TextClassifierResponse
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.NonLlmModelRequest
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.ActionExtractionDataProto
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue.PlainValue
import com.android.personalcontext.systrace.SysTraceConstants
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import java.util.UUID
import javax.inject.Inject

/** A model producer that runs the text classifier model using the OSI model service. */
@RequiresApi(29)
class TextClassifierProducer
@Inject
internal constructor(
    private val modelService: OsiModelService,
    private val timeSource: TimeSource,
) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        logTraceStart()
        val textClassifierInput = TaskUtils.cast<TextClassifierProducerInput>(input).request
        return when (textClassifierInput) {
            is ResolutionRequest.ActionParamExtractionResolutionRequest ->
                executeActionParamExtraction(textClassifierInput.responses)

            is ResolutionRequest.SingleResolutionRequest ->
                executeSingleRequest(textClassifierInput.request)
        }
    }

    private suspend fun executeActionParamExtraction(
        actionParamExtractionResponses: List<ActionParamExtractionResponse>
    ): ProducerOutput {
        val responses = mutableListOf<ActionParamExtractionResponse>()
        for (actionParamExtractionResponse in actionParamExtractionResponses) {
            val actionType = actionParamExtractionResponse.actionType
            val requests = actionParamExtractionResponse.buildTextClassifierRequests()
            // For Set Reminder and Create Calendar actions, if the start time parameter is invalid,
            // do not trigger the action.
            if (
                (actionType == ActionType.ACTION_TYPE_SET_REMINDER ||
                    actionType == ActionType.ACTION_TYPE_CREATE_CALENDAR) &&
                    requests.entries.any { (actionExtractionData, request) ->
                        actionExtractionData.actionParameter.parameterName ==
                            ActionExtractionDataProto.ActionParameter.ParameterName
                                .PARAMETER_NAME_START && request == null
                    }
            ) {
                Log.i(
                    TAG,
                    String.format(
                        "Invalid start time for %s action, skipping text classification",
                        actionType.name,
                    ),
                )
                continue
            }
            if (requests.values.isEmpty()) {
                // No text classifier requests, just return as is
                responses.add(actionParamExtractionResponse)
                continue
            }
            val textClassifierResponseMap: Map<TextClassifierRequest, TextClassifierResponse> =
                buildMap {
                    for ((actionExtractionData, request) in requests.entries) {
                        if (request == null) {
                            Log.i(
                                TAG,
                                String.format(
                                    "request is null for action %s and extraction data %s",
                                    actionType.name,
                                    actionExtractionData,
                                ),
                            )
                            continue
                        }
                        logTraceStartIndividual()
                        val inferenceRequest =
                            InferenceRequest.newBuilder()
                                .setRequestId(
                                    ModelRequestId.newBuilder()
                                        .setTaskId(UUID.randomUUID().toString())
                                        .build()
                                )
                                .setModelType(
                                    ModelType.newBuilder()
                                        .setNonllmModel(NonLlmModelType.TEXT_CLASSIFIER)
                                        .build()
                                )
                                .setModelRequest(
                                    ModelRequest.newBuilder()
                                        .setNonLlmModelRequest(
                                            NonLlmModelRequest.newBuilder()
                                                .setTextClassifierRequest(request)
                                                .build()
                                        )
                                        .build()
                                )
                                .build()
                        try {
                            val response = modelService.runInference(inferenceRequest)
                            if (response.canceled) {
                                Log.e(TAG, "Text Classification model request was canceled")
                                logTraceEndIndividual()
                                continue
                            }
                            val textClassificationResponse =
                                response.modelResponse.nonLlmModelResponse.textClassifierResponse
                            put(request, textClassificationResponse)
                        } catch (e: Exception) {
                            logTraceEndIndividual()
                            Log.e(TAG, "Failed to run text classification model", e)
                            continue
                        } finally {
                            logTraceEndIndividual()
                        }
                    }
                }
            responses.add(
                actionParamExtractionResponse.updateWithTextClassification(
                    requests,
                    textClassifierResponseMap,
                )
            )
        }
        logTraceEnd()

        return TextClassifierProducerOutput(
            TextClassifierOutput.ActionParamExtractionResponse(responses)
        )
    }

    private suspend fun executeSingleRequest(request: TextClassifierRequest): ProducerOutput {
        logTraceStartIndividual()
        val inferenceRequest =
            InferenceRequest.newBuilder()
                .setRequestId(
                    ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()).build()
                )
                .setModelType(
                    ModelType.newBuilder().setNonllmModel(NonLlmModelType.TEXT_CLASSIFIER).build()
                )
                .setModelRequest(
                    ModelRequest.newBuilder()
                        .setNonLlmModelRequest(
                            NonLlmModelRequest.newBuilder()
                                .setTextClassifierRequest(request)
                                .build()
                        )
                        .build()
                )
                .build()
        val output =
            try {
                val response = modelService.runInference(inferenceRequest)
                if (response.canceled) {
                    Log.e(TAG, "Text Classification model request was canceled")
                    NullProducerOutput(errorCode = ProducerErrorCode.CANCELED)
                } else {
                    val textClassificationResponse =
                        response.modelResponse.nonLlmModelResponse.textClassifierResponse

                    TextClassifierProducerOutput(
                        TextClassifierOutput.SingleResponse(
                            textClassifierResponse = textClassificationResponse
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to run text classification model", e)
                TextClassifierProducerOutput(TextClassifierOutput.Error)
            } finally {
                logTraceEndIndividual()
            }
        return output
    }

    private fun logTraceStart() {
        Trace.beginAsyncSection(
            SysTraceConstants.TEXT_CLASSIFICATION_LABEL,
            SysTraceConstants.TEXT_CLASSIFICATION_COOKIE,
        )
    }

    private fun logTraceStartIndividual() {
        Trace.beginAsyncSection(
            SysTraceConstants.TEXT_CLASSIFICATION_INDIVIDUAL_LABEL,
            SysTraceConstants.TEXT_CLASSIFICATION_INDIVIDUAL_COOKIE,
        )
    }

    private fun logTraceEndIndividual() {
        Trace.endAsyncSection(
            SysTraceConstants.TEXT_CLASSIFICATION_INDIVIDUAL_LABEL,
            SysTraceConstants.TEXT_CLASSIFICATION_INDIVIDUAL_COOKIE,
        )
    }

    private fun logTraceEnd() {
        Trace.endAsyncSection(
            SysTraceConstants.TEXT_CLASSIFICATION_LABEL,
            SysTraceConstants.TEXT_CLASSIFICATION_COOKIE,
        )
    }

    private fun ActionParamExtractionResponse.updateWithTextClassification(
        requests: Map<ActionExtractionDataProto.ActionExtractionData, TextClassifierRequest?>,
        textClassificationResponseMap: Map<TextClassifierRequest, TextClassifierResponse>,
    ): ActionParamExtractionResponse {

        if (textClassificationResponseMap.isEmpty()) {
            return this
        }
        val newActionExtractionDataList =
            this.actionExtractionDatasList.map {
                oldExtractionData: ActionExtractionDataProto.ActionExtractionData ->
                if (requests[oldExtractionData] != null) {
                    oldExtractionData
                        .toBuilder()
                        .setActionParameter(
                            oldExtractionData.actionParameter
                                .toBuilder()
                                .setParameterValue(
                                    ParameterValue.newBuilder()
                                        .setPlainValue(
                                            PlainValue.newBuilder()
                                                .setValue(
                                                    textClassificationResponseMap[
                                                            requests[oldExtractionData]]
                                                        ?.epochTimeResponse
                                                        ?.output
                                                        ?.toString() ?: ""
                                                )
                                                .build()
                                        )
                                        .build()
                                )
                                .build()
                        )
                        .build()
                } else {
                    oldExtractionData
                }
            }
        return this.toBuilder()
            .clearActionExtractionDatas()
            .addAllActionExtractionDatas(newActionExtractionDataList)
            .build()
    }

    private fun ActionParamExtractionResponse.buildTextClassifierRequests():
        Map<ActionExtractionDataProto.ActionExtractionData, TextClassifierRequest?> {
        return actionExtractionDatasList
            .filter { it.shouldRunTextClassifier() }
            .associateWith { it.toTextClassifierRequest() }
    }

    private fun ActionExtractionDataProto.ActionExtractionData.shouldRunTextClassifier(): Boolean {
        return actionParameter.parameterName ==
            ActionExtractionDataProto.ActionParameter.ParameterName.PARAMETER_NAME_START ||
            actionParameter.parameterName ==
                ActionExtractionDataProto.ActionParameter.ParameterName.PARAMETER_NAME_END
    }

    private fun ActionExtractionDataProto.ActionExtractionData.toTextClassifierRequest():
        TextClassifierRequest? {
        var replacedDatetime =
            DateTimeConverter.replacePlaceHolderDate(
                actionParameter.parameterValue.plainValue.value,
                timeSource,
            )
        return replacedDatetime?.let {
            TextClassifierRequest.newBuilder()
                .setEpochTimeRequest(EpochTimeRequest.newBuilder().setInput(it).build())
                .build()
        }
    }

    private companion object {
        private const val TAG = "TextClassifierProducer"
    }
}

data class TextClassifierProducerInput(val request: ResolutionRequest) : LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = false
}

data class TextClassifierProducerOutput(
    val output: TextClassifierOutput,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = false

    override fun producerType(): IProducerType = ProducerType.TEXT_CLASSIFIER
}

/**
 * Input for the text classifier producer that can be used to classify the underlying
 * [ActionExtractionDataProto.ActionExtractionData] given a list of
 * [ActionParamExtractionProto.ActionParamExtractionResponse]
 */
sealed class ResolutionRequest {
    /**
     * Input for the text classifier producer that can be used to classify the underlying
     * [ActionExtractionDataProto.ActionExtractionData] given a list of
     * [ActionParamExtractionProto.ActionParamExtractionResponse]
     *
     * @property responses the list of [ActionParamExtractionResponse] to be classified.
     */
    data class ActionParamExtractionResolutionRequest(
        val responses: List<ActionParamExtractionResponse>
    ) : ResolutionRequest()

    /**
     * Input for the text classifier producer that can be used to classify a single
     * [TextClassifierRequest].
     *
     * @property request the [TextClassifierRequest] to be classified.
     */
    data class SingleResolutionRequest(val request: TextClassifierRequest) : ResolutionRequest()
}

/**
 * Output for the text classifier producer that contains the [TextClassifierResponse] in a list from
 * the model.
 */
sealed class TextClassifierOutput {
    data class ActionParamExtractionResponse(
        val responses: List<ActionParamExtractionProto.ActionParamExtractionResponse>
    ) : TextClassifierOutput()

    data class SingleResponse(val textClassifierResponse: TextClassifierResponse) :
        TextClassifierOutput()

    data object Error : TextClassifierOutput()
}
