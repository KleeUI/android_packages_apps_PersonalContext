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

package com.android.personalcontext.task.processor.memorygeneration

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorGraph
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.processor.StaticTaskProcessorBaseTest
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.task.TaskRequest
import com.android.personalcontext.common.task.testing.FakeTaskMetadata
import com.android.personalcontext.common.utils.AirportTimezoneRepo
import com.android.personalcontext.common.utils.GenericDatetimeHelperImpl
import com.android.personalcontext.common.utils.MemoryGenerationSanitizer
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.syncer.FakeTimeSource
import com.android.personalcontext.storage.utils.TestUtils
import com.android.personalcontext.task.producer.memorygeneration.GenericConverterProducerOutput
import com.android.personalcontext.task.producer.memorygeneration.LoadL0DataProducerOutput
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class ConverterMemoryGenerationProcessorTest : StaticTaskProcessorBaseTest {
    private val airportTimezoneRepo: AirportTimezoneRepo =
        AirportTimezoneRepo(InstrumentationRegistry.getInstrumentation().context)
    private val timeSource: FakeTimeSource = FakeTimeSource()
    private val genericDatetimeHelper = GenericDatetimeHelperImpl(timeSource)
    private val memoryGenerationSanitizer =
        MemoryGenerationSanitizer(genericDatetimeHelper, airportTimezoneRepo)
    private val aceDocumentConverter: AceDocumentConverter = mock()

    private lateinit var processorInstance: ConverterMemoryGenerationProcessor
    override val processor: StaticTaskProcessor
        get() = processorInstance

    private lateinit var graphInstance: ProcessorGraph
    override val graph: ProcessorGraph
        get() = graphInstance

    @Before
    fun setUp() {
        processorInstance =
            ConverterMemoryGenerationProcessor(
                object : UuidGenerator<String> {
                    override fun randomUUID(): String = FAKE_RANDOM_ID
                },
                timeSource,
                memoryGenerationSanitizer,
                MemoryGenerationConfig(),
                aceDocumentConverter,
            )
        graphInstance = ProcessorGraph().also { processorInstance.buildGraph(it) }
    }

    @Test
    fun getExecutableNodes_nodesVisited() = runTest {
        populateNodeCompletionSignals(PROCESSOR_CONTEXT_INITIAL)
        var executableNodes = processor.getExecutableNodes(graph)

        assertThat(executableNodes).hasSize(1)
        assertThat(executableNodes[0].nodeName)
            .isEqualTo(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME)

        populateNodeCompletionSignals(PROCESSOR_CONTEXT_CHECKPOINT_1)
        executableNodes = processor.getExecutableNodes(graph)

        assertThat(executableNodes).hasSize(1)
        assertThat(executableNodes[0].nodeName)
            .isEqualTo(MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME)

        populateNodeCompletionSignals(PROCESSOR_CONTEXT_CHECKPOINT_2)
        executableNodes = processor.getExecutableNodes(graph)
        assertThat(executableNodes).hasSize(0)
    }

    private companion object {
        val CONVERTER_MEMORY_GENERATION_TASK_REQUEST = object : TaskRequest {}
        const val FAKE_RANDOM_ID = "FAKE_RANDOM_ID"

        val L0_DATA_DOCUMENT_NODE_OUTPUT =
            LoadL0DataProducerOutput(
                mapOf(TestUtils.CONTACT_L0_DATA.key() to TestUtils.CONTACT_L0_DATA)
            )
        val CONVERTER_PROCESSOR_NODE_OUTPUT =
            GenericConverterProducerOutput(
                mgResultData =
                    MgResultData(
                        title = "title",
                        summary = "summary",
                        entities =
                            listOf(
                                MgEntityData(
                                    entityType = "entityType",
                                    entityValue = "entityValue",
                                    entityDescription = "entityDescription",
                                    entityTag = "entityTag",
                                )
                            ),
                    )
            )

        val PROCESSOR_CONTEXT_INITIAL =
            ProcessorContext(
                taskRequest = CONVERTER_MEMORY_GENERATION_TASK_REQUEST,
                taskMetadata = FakeTaskMetadata.DEFAULT,
            )
        val PROCESSOR_CONTEXT_CHECKPOINT_1 =
            ProcessorContext(
                taskRequest = CONVERTER_MEMORY_GENERATION_TASK_REQUEST,
                taskMetadata = FakeTaskMetadata.DEFAULT,
                producerMetadataMap =
                    mapOf(
                        MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME to
                            ProducerMetadata()
                    ),
                producerOutputMap =
                    mapOf<NodeName, ProducerOutput>(
                        MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME to
                            L0_DATA_DOCUMENT_NODE_OUTPUT
                    ),
            )
        val PROCESSOR_CONTEXT_CHECKPOINT_2 =
            ProcessorContext(
                taskRequest = CONVERTER_MEMORY_GENERATION_TASK_REQUEST,
                taskMetadata = FakeTaskMetadata.DEFAULT,
                producerMetadataMap =
                    mapOf(
                        MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME to
                            ProducerMetadata()
                    ),
                producerOutputMap =
                    mapOf(
                        MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME to
                            L0_DATA_DOCUMENT_NODE_OUTPUT,
                        MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME to
                            CONVERTER_PROCESSOR_NODE_OUTPUT,
                    ),
            )
    }
}
