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

package com.android.personalcontext.task.producer.model

import android.os.Trace
import android.util.Log
import androidx.annotation.RequiresApi
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as ProducerTypeInterface
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.proto.magicactions.ActionParametersProto.ViewCalendarParameters
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.NonLlmModelRequest
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionExtractionData
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterName
import com.android.personalcontext.systrace.SysTraceConstants
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.event.ActionParamExtractionTaskEvent
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A model producer that runs the action parameter extraction model. */
@Singleton
@RequiresApi(29)
class ActionParamExtractionProducer
@Inject
internal constructor(private val modelService: OsiModelService) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        logTraceStart()
        val actionParamExtractionProducerInput =
            TaskUtils.cast<ActionParamExtractionProducerInput>(input)
        val responses = mutableListOf<ActionParamExtractionResponse>()
        val errorCodes = mutableListOf<ProducerErrorCode>()
        val hasCreateCalendar =
            actionParamExtractionProducerInput.request.any {
                it.actionType == ActionType.ACTION_TYPE_CREATE_CALENDAR
            }
        var hasViewCalendar = false
        for (request in actionParamExtractionProducerInput.request) {
            if (request.skipParamExtraction) {
                responses.add(
                    ActionParamExtractionResponse.newBuilder()
                        .setActionType(request.actionType)
                        .build()
                )
                continue
            }
            if (request.actionType == ActionType.ACTION_TYPE_VIEW_CALENDAR) {
                hasViewCalendar = true
                // Skip VIEW_CALENDAR request if CREATE_CALENDAR request is present.
                // This is to avoid multiple requests to reduce the latency.
                if (hasCreateCalendar) continue
            }

            val inferenceRequest =
                InferenceRequest.newBuilder()
                    .setRequestId(
                        ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()).build()
                    )
                    .setModelType(
                        ModelType.newBuilder()
                            .setNonllmModel(NonLlmModelType.ACTION_PARAM_EXTRACTION)
                            .build()
                    )
                    .setModelRequest(
                        ModelRequest.newBuilder()
                            .setNonLlmModelRequest(
                                NonLlmModelRequest.newBuilder()
                                    .setActionParamExtractionRequest(request)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            try {
                val response = modelService.runInference(inferenceRequest)
                Log.d(TAG, "response=$response")
                responses.add(
                    response.modelResponse.nonLlmModelResponse.actionParamExtractionResponse
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to run action parameter extraction model")
                errorCodes.add(ProducerErrorCode.FAILED)
                continue
            }
        }
        if (hasViewCalendar && hasCreateCalendar) {
            // If both VIEW_CALENDAR and CREATE_CALENDAR requests are present in the request, we
            // need to
            // copy the parameters from CREATE_CALENDAR to VIEW_CALENDAR.
            val createCalendarResponse =
                responses.firstOrNull { it.actionType == ActionType.ACTION_TYPE_CREATE_CALENDAR }
            if (createCalendarResponse != null) {
                responses.add(
                    ActionParamExtractionResponse.newBuilder()
                        .setActionType(ActionType.ACTION_TYPE_VIEW_CALENDAR)
                        .setViewCalendarParameters(
                            ViewCalendarParameters.newBuilder()
                                .setStartTimeEpochMillis(
                                    createCalendarResponse.createCalendarEventParameters
                                        .startTimeEpochMillis
                                )
                                .setEndTimeEpochMillis(
                                    createCalendarResponse.createCalendarEventParameters
                                        .endTimeEpochMillis
                                )
                                .setTitle(
                                    createCalendarResponse.createCalendarEventParameters.title
                                )
                                .setLocation(
                                    createCalendarResponse.createCalendarEventParameters.location
                                )
                                .build()
                        )
                        .addAllActionExtractionDatas(
                            createCalendarResponse.actionExtractionDatasList
                        )
                        .build()
                )
            } else {
                Log.i(TAG, "No CREATE_CALENDAR response found for VIEW_CALENDAR request")
            }
        }

        // If SEARCH_EMAIL response is present, we need to copy the email link query parameters from
        // the
        // model and add a placeholder for the email title.
        // The email title does not need to be queried from the model because the memory search
        // response
        // for email link already contains the email title.
        val searchEmailResponse =
            responses.firstOrNull { it.actionType == ActionType.ACTION_TYPE_SEARCH_EMAIL }
        if (
            searchEmailResponse != null &&
                responses.removeIf { it.actionType == ActionType.ACTION_TYPE_SEARCH_EMAIL }
        ) {
            Log.i(TAG, "Found SEARCH_EMAIL response. Adding placeholder for email title.")
            responses.add(
                searchEmailResponse
                    .toBuilder()
                    .addActionExtractionDatas(
                        ActionExtractionData.newBuilder()
                            .setActionParameter(
                                ActionParameter.newBuilder()
                                    .setParameterName(ParameterName.PARAMETER_NAME_TITLE)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
        }

        if (responses.isEmpty()) {
            if (errorCodes.all { it == ProducerErrorCode.CANCELED }) {
                logTraceEnd()
                return NullProducerOutput(errorCode = ProducerErrorCode.CANCELED)
            }
            logTraceEnd()
            return NullProducerOutput(errorCode = ProducerErrorCode.FAILED)
        }
        logTraceEnd()
        emitEventFn(ActionParamExtractionTaskEvent(responses = responses))
        return ActionParamExtractionProducerOutput(responses)
    }

    private fun logTraceStart() {
        Trace.beginAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_PARAM_EXTRACTION_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_PARAM_EXTRACTION_COOKIE,
        )
    }

    private fun logTraceEnd() {
        Trace.endAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_PARAM_EXTRACTION_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_PARAM_EXTRACTION_COOKIE,
        )
    }

    private companion object {
        const val TAG = "ActionParamExtractionProducer"
    }
}

data class ActionParamExtractionProducerInput(val request: List<ActionParamExtractionRequest>) :
    LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

data class ActionParamExtractionProducerOutput(
    val response: List<ActionParamExtractionResponse>,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): ProducerTypeInterface = ProducerType.ACTION_PARAM_EXTRACTION
}
