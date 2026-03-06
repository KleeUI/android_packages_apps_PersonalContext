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
import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.NextStep
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.task.TaskRequest
import com.android.personalcontext.common.task.testing.FakeTaskMetadata
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.storage.utils.TestUtils
import com.android.personalcontext.task.processor.ProcessorErrorReason
import com.android.personalcontext.task.processor.memorygeneration.MemoryGenerationConstants
import com.android.personalcontext.task.processor.memorygeneration.ProcessorUtils
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerInput
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerOutput
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class ProcessorUtilsTest {

    private val documentManager: CachedDocumentManager = mock()

    @Test
    fun createNode_loadL0DataDocumentNode_l0DataNotFound() = runTest {
        val node =
            ProcessorUtils.createNode(
                nodeName = MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME,
                requiredSignals = emptyList(),
                buildInput = { context ->
                    LoadL0DataProducerInput(
                        mapOf(TestUtils.CONTACT_L0_DATA.key() to TestUtils.CONTACT_L0_DATA)
                    )
                },
            )
        val validationResult =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME to
                                LoadL0DataProducerOutput(mapOf())
                        ),
                ),
                documentManager,
                {},
            )
        assertThat(node.nodeName)
            .isEqualTo(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME)
        assertThat(node.requiredSignals).isEmpty()
        assertThat(validationResult.nextStep).isEqualTo(NextStep.TERMINATE)
        assertThat(validationResult.errorReason).isEqualTo(ProcessorErrorReason.L0_DATA_NOT_FOUND)
    }

    @Test
    fun createNode_mgLlmNode_unsafe() = runTest {
        val node =
            ProcessorUtils.createNode(
                nodeName = MemoryGenerationConstants.MG_LLM_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    GenericMemoryGenerationProducerInput(l0DataList = listOf(), useLegion = false)
                },
            )
        val validationResultGenericUnsafe =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.MG_LLM_NODE_NAME to
                                GenericMemoryGenerationProducerOutput(
                                    errorCodes = listOf(ProducerErrorCode.ERROR_UNSAFE)
                                )
                        ),
                ),
                documentManager,
                {},
            )
        assertThat(node.nodeName).isEqualTo(MemoryGenerationConstants.MG_LLM_NODE_NAME)
        assertThat(node.requiredSignals)
            .containsExactly(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION)
        assertThat(validationResultGenericUnsafe.nextStep).isEqualTo(NextStep.TERMINATE)
        assertThat(validationResultGenericUnsafe.errorReason)
            .isEqualTo(ProcessorErrorReason.AICORE_MG_UNSAFE)

        val validationResultLoraUnsafe =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.MG_LLM_NODE_NAME to
                                GenericMemoryGenerationProducerOutput(
                                    errorCodes = listOf(ProducerErrorCode.UNSAFE_CONTENT_LORA)
                                )
                        ),
                ),
                documentManager,
                {},
            )
        assertThat(validationResultLoraUnsafe.nextStep).isEqualTo(NextStep.TERMINATE)
        assertThat(validationResultLoraUnsafe.errorReason)
            .isEqualTo(ProcessorErrorReason.AICORE_MG_UNSAFE)
    }

    @Test
    fun createNode_mgLlmNode_modelUnavailable() = runTest {
        val node =
            ProcessorUtils.createNode(
                nodeName = MemoryGenerationConstants.MG_LLM_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    GenericMemoryGenerationProducerInput(l0DataList = listOf(), useLegion = false)
                },
            )
        val validationResult =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.MG_LLM_NODE_NAME to
                                GenericMemoryGenerationProducerOutput(
                                    errorCodes = listOf(ProducerErrorCode.ERROR_MODEL_UNAVAILABLE)
                                )
                        ),
                ),
                documentManager,
                {},
            )

        assertThat(validationResult.nextStep).isEqualTo(NextStep.TERMINATE)
        assertThat(validationResult.errorReason)
            .isEqualTo(ProcessorErrorReason.AICORE_MG_ERROR_MODEL_UNAVAILABLE)
    }

    @Test
    fun createNode_mgLlmNode_errorUnhandled() = runTest {
        val node =
            ProcessorUtils.createNode(
                nodeName = MemoryGenerationConstants.MG_LLM_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    GenericMemoryGenerationProducerInput(l0DataList = listOf(), useLegion = false)
                },
            )
        val validationResult =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.MG_LLM_NODE_NAME to
                                GenericMemoryGenerationProducerOutput(
                                    errorCodes = listOf(ProducerErrorCode.ERROR_INFERENCE)
                                )
                        ),
                ),
                documentManager,
                {},
            )

        assertThat(validationResult.nextStep).isEqualTo(NextStep.TERMINATE)
        assertThat(validationResult.errorReason)
            .isEqualTo(ProcessorErrorReason.AICORE_MG_ERROR_UNHANDLED)
    }

    @Test
    fun createNode_nullProducerNode() = runTest {
        val node =
            ProcessorUtils.createNode(
                nodeName = MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    GenericConverterProducerInput(l0DataList = listOf(TestUtils.CONTACT_L0_DATA))
                },
            )
        val validationResult =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME to
                                NullProducerOutput(
                                    errorCode = ProducerErrorCode.LABELS_SIZE_MISMATCH
                                )
                        ),
                ),
                documentManager,
                {},
            )
        assertThat(node.nodeName).isEqualTo(MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME)
        assertThat(node.requiredSignals)
            .containsExactly(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION)
        assertThat(validationResult.nextStep).isEqualTo(NextStep.TERMINATE)
        assertThat(validationResult.errorReason).isEqualTo(ProcessorErrorReason.UNKNOWN)
    }

    @Test
    fun createNode_noError_continue() = runTest {
        val node =
            ProcessorUtils.createNode(
                nodeName = MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    GenericConverterProducerInput(l0DataList = listOf(TestUtils.CONTACT_L0_DATA))
                },
            )
        val validationResult =
            node.onComplete(
                ProcessorContext(
                    taskRequest = TASK_REQUEST,
                    taskMetadata = FakeTaskMetadata.DEFAULT,
                    producerOutputMap =
                        mapOf(
                            MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME to
                                GenericConverterProducerOutput()
                        ),
                ),
                documentManager,
                {},
            )
        assertThat(node.nodeName).isEqualTo(MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME)
        assertThat(node.requiredSignals)
            .containsExactly(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION)
        assertThat(validationResult.nextStep).isEqualTo(NextStep.CONTINUE)
    }

    private companion object {
        val TASK_REQUEST = object : TaskRequest {}
    }
}
