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

import android.content.Context
import android.util.Log
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as ProducerTypeInterface
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.MemoryGenerationLlmUtils
import com.android.personalcontext.common.utils.MemoryGenerationSanitizer
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.model.proto.ErrorProto.LlmErrorCode
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationRequest
import com.android.personalcontext.model.proto.ModelTypeProto.LlmModelType
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.model.service.proto.ModelRequestProto.InferenceRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.LlmModelRequest
import com.android.personalcontext.model.service.proto.ModelRequestProto.ModelRequest
import com.android.personalcontext.model.service.proto.ModelResponseProto.LlmModelResponse
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.processor.memorygeneration.MemoryGenerationTaskUtils.getMemoryGenerationPromptData
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A model producer that runs memory generation model. */
@Singleton
class GenericMemoryGenerationProducer
@Inject
internal constructor(
    private val modelService: OsiModelService,
    private val mgConfigReader: MemoryGenerationConfig,
    @ApplicationContext private val context: Context,
    private val memoryGenerationLlmUtils: MemoryGenerationLlmUtils,
    private val memoryGenerationSanitizer: MemoryGenerationSanitizer,
    private val timeSource: TimeSource,
) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val memoryGenerationProducerInput =
            TaskUtils.cast<GenericMemoryGenerationProducerInput>(input)
        val l0DataList = memoryGenerationProducerInput.l0DataList

        val llmModelType: LlmModelType = LlmModelType.MODEL_TYPE_MEMORY_GENERATION

        val inferenceRequest =
            InferenceRequest.newBuilder()
                .setRequestId(
                    ModelRequestId.newBuilder().setTaskId(UUID.randomUUID().toString()).build()
                )
                .setModelType(ModelType.newBuilder().setLlmModel(llmModelType).build())
                .setModelRequest(
                    ModelRequest.newBuilder()
                        .setLlmModelRequest(
                            LlmModelRequest.newBuilder()
                                .setMemoryGenerationRequest(
                                    buildAiCoreHostedPromptMemoryGenerationRequest(l0DataList)
                                )
                                .build()
                        )
                        .build()
                )
                .build()
        var debugMessage = ""
        try {
            val response = modelService.runInference(inferenceRequest)
            val llmModelResponse = response.modelResponse.llmModelResponse

            //            if (buildType != BuildTypeEnum.RELEASE) {
            debugMessage =
                """
          |MG LLM error: ${llmModelResponse.errorList},
          |MG LLM doc ID: ${l0DataList.map { it.keyString() }},
          |MG LLM response: ${llmModelResponse.message},
          |MG LLM structured response: ${llmModelResponse.memoryGenerationResponse},
        """
                    .trimMargin()
            //            }

            Log.i(TAG, String.format("MG LLM error: %s,", llmModelResponse.errorList))

            if (response.canceled) {
                Log.e(TAG, "MG LLM request was canceled")
                return GenericMemoryGenerationProducerOutput(
                    errorCodes = listOf(ProducerErrorCode.CANCELED),
                    debugMessage = debugMessage,
                    modelVersion = response.modelVersion,
                )
            } else if (llmModelResponse.errorList.size > 0) {
                val errorCodes = llmModelResponse.errorList.map { toProducerErrorCode(it) }.toSet()
                return GenericMemoryGenerationProducerOutput(
                    errorCodes = errorCodes.toList(),
                    debugMessage = debugMessage,
                    modelVersion = response.modelVersion,
                )
            } else if (llmModelResponse.message.contains("<K_UNSAFE>")) {
                return GenericMemoryGenerationProducerOutput(
                    errorCodes = listOf(ProducerErrorCode.UNSAFE_CONTENT_LORA),
                    debugMessage = debugMessage,
                    modelVersion = response.modelVersion,
                )
            }
            val sourceDataTimeMs =
                l0DataList.maxOfOrNull { it.updateTimeMs } ?: timeSource.instant().toEpochMilli()
            val mgLlmResultData: MgResultData
            mgLlmResultData =
                if (llmModelResponse.hasMemoryGenerationResponse()) {
                    MgResultData.fromProto(llmModelResponse.memoryGenerationResponse).also {
                        // Sanitize entities in place, add generic datetime, and drop entities if
                        // needed.
                        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(
                            it,
                            sourceDataTimeMs,
                        )
                    }
                } else {
                    memoryGenerationLlmUtils.parseMgLlmResponse(
                        llmModelResponse.message,
                        sourceDataTimeMs,
                    )
                }
            return GenericMemoryGenerationProducerOutput(
                mgResultData = mgLlmResultData,
                debugMessage = debugMessage,
                modelVersion = response.modelVersion,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run MG LLM or parse MG result")
            debugMessage += "\nFailed to run MG LLM or parse MG result: $e"
            val errorCode =
                if (e is IllegalArgumentException) {
                    ProducerErrorCode.UNSUPPORTED_FORMAT
                } else {
                    ProducerErrorCode.ERROR_INFERENCE
                }
            return GenericMemoryGenerationProducerOutput(
                errorCodes = listOf(errorCode),
                debugMessage = debugMessage,
            )
        }
    }

    private fun buildAiCoreHostedPromptMemoryGenerationRequest(
        l0DataList: List<L0Data>
    ): MemoryGenerationRequest {
        val (metadataText, dataText) = getMemoryGenerationPromptData(l0DataList, mgConfigReader)
        return MemoryGenerationRequest.newBuilder()
            .setSystemLanguage(getPrimarySystemLanguages())
            .setMetadata(metadataText)
            .setData(dataText)
            .build()
    }

    private fun getPrimarySystemLanguages(): String {
        val locale = context.resources.configuration.locales[0]
        // Return English if no locale is found.
        // Since the prompt is in English, it's better to return
        // the system language in English instead of the default language.
        return locale?.getDisplayLanguage(java.util.Locale.ENGLISH) ?: "English"
    }

    private fun toProducerErrorCode(error: LlmErrorCode): ProducerErrorCode {
        val nonFatalLlmErrorCodes =
            mgConfigReader.nonfatalLlmErrorCodes.map { LlmErrorCode.valueOf(it) }.toSet()
        val unsafeLlmErrorCodes =
            mgConfigReader.unsafeLlmErrorCodes.map { LlmErrorCode.valueOf(it) }.toSet()
        return when (error) {
            in nonFatalLlmErrorCodes -> ProducerErrorCode.ERROR_MODEL_UNAVAILABLE
            in unsafeLlmErrorCodes -> ProducerErrorCode.ERROR_UNSAFE
            else -> ProducerErrorCode.ERROR_INFERENCE
        }
    }

    private companion object {
        const val TAG = "GenericMemoryGenerationProducer"
    }
}

data class GenericMemoryGenerationProducerInput(
    val l0DataList: List<L0Data>,
    val useLegion: Boolean = false,
) : LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

data class GenericMemoryGenerationProducerOutput(
    val mgResultData: MgResultData? = null,
    val errorCodes: List<ProducerErrorCode> = emptyList(),
    val response: LlmModelResponse? = null,
    val modelVersion: String? = null,
    val debugMessage: String? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): ProducerTypeInterface = ProducerType.GENERIC_MG

    override val errorCode: IProducerErrorCode? = errorCodes.firstOrNull()

    fun toDebugString(): String {
        return """
    ------------------------------------------
    MG result:
    ${mgResultData?.toDebugString()}
    ------------------------------------------
    MG Error: ${errorCodes.joinToString(",") { it.name }}
    MG debug message: $debugMessage
    ------------------------------------------
    """
            .trimIndent()
    }
}
