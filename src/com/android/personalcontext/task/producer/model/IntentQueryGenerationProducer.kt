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
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationRequest
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationResponse
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.proto.ModelTypeProto.NonLlmModelType
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.NonLlmModelRequest
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.event.IntentQueryGenerationTaskEvent
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A model producer that runs the intent query generation model. */
@Singleton
class IntentQueryGenerationProducer
@Inject
internal constructor(private val modelService: OsiModelService) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val intentQueryGenerationProducerInput =
            TaskUtils.cast<IntentQueryGenerationProducerInput>(input)
        val inferenceRequest =
            InferenceRequest.newBuilder()
                .setRequestId(
                    ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()).build()
                )
                .setModelType(
                    ModelType.newBuilder()
                        .setNonllmModel(NonLlmModelType.INTENT_QUERY_GENERATION)
                        .build()
                )
                .setModelRequest(
                    ModelRequest.newBuilder()
                        .setNonLlmModelRequest(
                            NonLlmModelRequest.newBuilder()
                                .setIntentQueryGenerationRequest(
                                    intentQueryGenerationProducerInput.request
                                )
                                .build()
                        )
                        .build()
                )
                .build()
        try {
            val response = modelService.runInference(inferenceRequest)
            val intentQueryGenerationResponse =
                response.modelResponse.nonLlmModelResponse.intentQueryGenerationResponse

            emitEventFn(
                IntentQueryGenerationTaskEvent(
                    response = intentQueryGenerationResponse,
                    chatMessages =
                        intentQueryGenerationProducerInput.request.chatMessages.chatMessagesList
                            .map { it.text },
                )
            )

            return IntentQueryGenerationProducerOutput(intentQueryGenerationResponse)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run intent query generation model", e)
            return NullProducerOutput(errorCode = ProducerErrorCode.FAILED)
        }
    }

    companion object {
        private const val TAG = "IntentQueryGenerationProducer"
    }
}

data class IntentQueryGenerationProducerInput(val request: IntentQueryGenerationRequest) :
    LoggableProducerInput

data class IntentQueryGenerationProducerOutput(
    val response: IntentQueryGenerationResponse,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun producerType(): ProducerTypeInterface = ProducerType.INTENT_QUERY_GENERATION
}
