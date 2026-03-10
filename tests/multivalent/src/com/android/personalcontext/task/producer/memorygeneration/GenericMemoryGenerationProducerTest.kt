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

package com.android.personalcontext.task.producer.memorygeneration

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.personalcontext.aicore.infoextraction.Info
import com.android.personalcontext.aicore.infoextraction.InfoExtractionResponse
import com.android.personalcontext.common.shared.FakeTimeSource
import com.android.personalcontext.common.utils.AirportTimezoneRepo
import com.android.personalcontext.common.utils.GenericDatetimeHelper
import com.android.personalcontext.common.utils.MemoryGenerationLlmUtils
import com.android.personalcontext.common.utils.MemoryGenerationSanitizer
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.syncer.MessageGrouperImplTest.Companion.NOW_MS
import com.android.personalcontext.model.inference.memorygeneration.MemoryGenerationModel
import com.android.personalcontext.model.proto.ErrorProto.LlmErrorCode
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationResponse
import com.android.personalcontext.model.proto.ModelTypeProto.ModelType
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.InferenceResponse
import com.android.personalcontext.model.service.LlmModelResponse
import com.android.personalcontext.model.service.ModelResponse
import com.android.personalcontext.model.service.proto.ModelInfoProto.ModelRequestId
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducer
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerInput
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerOutput
import com.google.common.collect.ImmutableList
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class GenericMemoryGenerationProducerTest {

    private lateinit var timeSource: FakeTimeSource

    private val osiModelService = mock<OsiModelService>()
    private lateinit var genericMemoryGenerationProducer: GenericMemoryGenerationProducer
    private val mgConfigReader: MemoryGenerationConfig = MemoryGenerationConfig()
    private val airportTimezoneRepo: AirportTimezoneRepo =
        AirportTimezoneRepo(InstrumentationRegistry.getInstrumentation().context)
    // TODO(b/485478805): Ideally use real generic date time helper once the impl is done
    private val genericDatetimeHelper = mock<GenericDatetimeHelper>()
    private val memoryGenerationSanitizer =
        MemoryGenerationSanitizer(genericDatetimeHelper, airportTimezoneRepo)
    private val memoryGenerationLlmUtils = MemoryGenerationLlmUtils(memoryGenerationSanitizer)

    @Before
    fun setUp() = runTest {
        timeSource = FakeTimeSource()
        timeSource.setNow(Instant.ofEpochMilli(NOW_MS))
        genericMemoryGenerationProducer =
            GenericMemoryGenerationProducer(
                osiModelService,
                mgConfigReader,
                InstrumentationRegistry.getInstrumentation().context,
                memoryGenerationLlmUtils,
                memoryGenerationSanitizer,
                timeSource,
            )
    }

    @Test
    fun execute_returnsValidMGProducerOutput() = runTest {
        val responseText = VALID_TSV_MULTIPLE_ENTITIES
        val rawResult = InfoExtractionResponse(ImmutableList.of(Info(responseText)))
        val infoExtraction = MemoryGenerationModel(mock())
        whenever(osiModelService.runInference(any()))
            .thenReturn(
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = LlmModelResponse.MemoryGeneration(
                        response = infoExtraction.postprocess(rawResult.infos)
                    ),
                    modelVersion = "",
                )
            )

        val message = Message(id = "id", text = "bodyText", dateReceived = 123456789L)
        val l0Data = MessageL0Data(message)

        val producerInput = GenericMemoryGenerationProducerInput(l0DataList = listOf(l0Data))

        val response =
            genericMemoryGenerationProducer.execute(
                producerInput,
                previousExecutionOutput = null,
                taskId = "test_task_id",
                emitEventFn = {},
            )

        assertThat(response.errorCode).isNull()
        assertThat(response).isInstanceOf(GenericMemoryGenerationProducerOutput::class.java)
        assertThat((response as GenericMemoryGenerationProducerOutput).errorCodes).isEmpty()
    }

    @Test
    fun execute_returnsUnsafeMGProducerOutput() = runTest {
        whenever(osiModelService.runInference(any()))
            .thenReturn(
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = LlmModelResponse.MemoryGeneration(
                        response = MemoryGenerationResponse.getDefaultInstance(),
                        message = "<K_UNSAFE>"
                    ),
                    modelVersion = "",
                )
            )

        val message = Message(id = "id", text = "bodyText", dateReceived = 123456789L)
        val l0Data = MessageL0Data(message)

        val producerInput = GenericMemoryGenerationProducerInput(l0DataList = listOf(l0Data))

        val response =
            genericMemoryGenerationProducer.execute(
                producerInput,
                previousExecutionOutput = null,
                taskId = "test_task_id",
                emitEventFn = {},
            )

        assertThat(response).isInstanceOf(GenericMemoryGenerationProducerOutput::class.java)
        assertThat((response as GenericMemoryGenerationProducerOutput).errorCodes)
            .contains(ProducerErrorCode.UNSAFE_CONTENT_LORA)
    }

    @Test
    fun execute_returnsErrorMGProducerOutput() = runTest {
        whenever(osiModelService.runInference(any()))
            .thenReturn(
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = LlmModelResponse.MemoryGeneration(
                        response = MemoryGenerationResponse.getDefaultInstance(),
                        errorList = listOf(LlmErrorCode.LLM_ERROR_UNKNOWN)
                    ),
                    modelVersion = "",
                )
            )

        val message = Message(id = "id", text = "bodyText", dateReceived = 123456789L)
        val l0Data = MessageL0Data(message)

        val producerInput = GenericMemoryGenerationProducerInput(l0DataList = listOf(l0Data))

        val response =
            genericMemoryGenerationProducer.execute(
                producerInput,
                previousExecutionOutput = null,
                taskId = "test_task_id",
                emitEventFn = {},
            )

        assertThat(response).isInstanceOf(GenericMemoryGenerationProducerOutput::class.java)
        assertThat((response as GenericMemoryGenerationProducerOutput).errorCodes)
            .contains(ProducerErrorCode.ERROR_INFERENCE)
    }

    @Test
    fun execute_returnsInvalidMGProducerOutput() = runTest {
        whenever(osiModelService.runInference(any()))
            .thenReturn(
                InferenceResponse(
                    requestId = ModelRequestId.getDefaultInstance(),
                    modelType = ModelType.getDefaultInstance(),
                    modelResponse = LlmModelResponse.MemoryGeneration(response = MemoryGenerationResponse.getDefaultInstance()),
                    modelVersion = "",
                )
            )

        val message = Message(id = "id", text = "bodyText", dateReceived = 123456789L)
        val l0Data = MessageL0Data(message)

        val producerInput = GenericMemoryGenerationProducerInput(l0DataList = listOf(l0Data))

        val response =
            genericMemoryGenerationProducer.execute(
                producerInput,
                previousExecutionOutput = null,
                taskId = "test_task_id",
                emitEventFn = {},
            )

        assertThat(response).isInstanceOf(GenericMemoryGenerationProducerOutput::class.java)
        assertThat((response as GenericMemoryGenerationProducerOutput).errorCodes)
            .contains(ProducerErrorCode.UNSUPPORTED_FORMAT)
    }

    @Test
    fun executeCanceled_returnsCanceled() = runTest {
        whenever(osiModelService.runInference(any()))
            .thenReturn(InferenceResponse(
                requestId = ModelRequestId.getDefaultInstance(),
                modelType = ModelType.getDefaultInstance(),
                modelResponse = ModelResponse.EmptyModelResponse(),
                modelVersion = "",
                canceled = true
            ))

        val message = Message(id = "id", text = "bodyText", dateReceived = 123456789L)
        val l0Data = MessageL0Data(message)

        val producerInput = GenericMemoryGenerationProducerInput(l0DataList = listOf(l0Data))

        val response =
            genericMemoryGenerationProducer.execute(
                producerInput,
                previousExecutionOutput = null,
                taskId = "test_task_id",
                emitEventFn = {},
            )

        assertThat(response).isInstanceOf(GenericMemoryGenerationProducerOutput::class.java)
        assertThat((response as GenericMemoryGenerationProducerOutput).errorCodes[0])
            .isEqualTo(ProducerErrorCode.CANCELED)
    }

    companion object {
        private val VALID_TSV_MULTIPLE_ENTITIES =
            """
            |Info{text=[SUMMARY]
            |* **Contact:** Yash Ramchandani
            |[TITLE]
            |Contact Information
            |[ENTITIES]
            |entity_type     entity_value    entity_description      tag
            |PERSON_NAME     Yash Ramchandani     The name of the contact person.     Yash Ramchandani
            |}"""
                .trimMargin()
    }
}
