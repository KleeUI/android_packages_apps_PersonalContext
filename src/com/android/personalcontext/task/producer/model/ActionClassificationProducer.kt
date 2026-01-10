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

import android.os.Trace
import android.util.Log
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationResponse
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.NonLlmModelRequest
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.systrace.SysTraceConstants
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A model producer that runs the action classification model (BERT) supplemented with regex based
 * action classifier.
 */
@Singleton
class ActionClassificationProducer
@Inject
internal constructor(private val modelService: OsiModelService) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        logTraceStart()

        val actionClassificationProducerInput =
            TaskUtils.cast<ActionClassificationProducerInput>(input)
        val inferenceRequest: InferenceRequest =
            InferenceRequest.newBuilder()
                .setRequestId(
                    ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()).build()
                )
                .setModelType(
                    ModelType.newBuilder()
                        .setNonllmModel(NonLlmModelType.ACTION_CLASSIFICATION)
                        .build()
                )
                .setModelRequest(
                    ModelRequest.newBuilder()
                        .setNonLlmModelRequest(
                            NonLlmModelRequest.newBuilder()
                                .setActionClassificationRequest(
                                    actionClassificationProducerInput.request
                                )
                                .build()
                        )
                        .build()
                )
                .build()

        try {
            val response = modelService.runInference(inferenceRequest)
            logTraceEnd()
            return ActionClassificationProducerOutput(
                response = response.modelResponse.nonLlmModelResponse.actionClassificationResponse
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run action classification model", e)
            logTraceEnd()
            return NullProducerOutput(errorCode = ProducerErrorCode.FAILED)
        }
    }

    private fun logTraceStart() {
        Trace.beginAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_CLASSIFICATION_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_CLASSIFICATION_COOKIE,
        )
    }

    private fun logTraceEnd() {
        Trace.endAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_CLASSIFICATION_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_CLASSIFICATION_COOKIE,
        )
    }

    private companion object {
        const val TAG = "ActionClassificationProducer"
    }
}

data class ActionClassificationProducerInput(val request: ActionClassificationRequest) :
    LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

data class ActionClassificationProducerOutput(
    val response: ActionClassificationResponse,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): IProducerType = ProducerType.ACTION_CLASSIFICATION
}
