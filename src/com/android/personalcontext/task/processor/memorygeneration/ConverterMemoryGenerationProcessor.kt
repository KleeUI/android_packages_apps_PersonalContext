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

import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.producer.ErrorProducerInput
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.MemoryGenerationSanitizer
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.storage.common.MemoryWrapperData
import com.android.personalcontext.task.processor.ProcessorErrorReasonUtils
import com.android.personalcontext.task.processor.memorygeneration.ProcessorUtils.createNode
import com.android.personalcontext.task.producer.memorygeneration.GenericConverterProducerInput
import com.android.personalcontext.task.producer.memorygeneration.GenericConverterProducerOutput
import com.android.personalcontext.task.producer.memorygeneration.LoadL0DataProducerInput

/** Processor for Converter Memory Generation. */
class ConverterMemoryGenerationProcessor(
    private val documentIdGenerator: UuidGenerator<String>,
    private val timeSource: TimeSource,
    private val memoryGenerationSanitizer: MemoryGenerationSanitizer,
    private val mgConfigReader: MemoryGenerationConfig,
    private val aceDocumentConverter: AceDocumentConverter,
) : StaticTaskProcessor() {

    override val allNodes: List<Node> =
        listOf(
            createNode(
                nodeName = MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME,
                requiredSignals = emptyList(),
                buildInput = { context ->
                    val taskRequest = getTaskRequest(context)
                    if (taskRequest.l0DataKeys.size == taskRequest.l0DataList.size) {
                        LoadL0DataProducerInput(
                            taskRequest.l0DataKeys.zip(taskRequest.l0DataList).toMap()
                        )
                    } else {
                        LoadL0DataProducerInput(taskRequest.l0DataKeys.map { it to null }.toMap())
                    }
                },
            ),
            createNode(
                nodeName = MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    val l0DataList = MgResponseUtils.getL0DataList(context)
                    if (l0DataList.isEmpty()) {
                        ErrorProducerInput("L0 Document is null.")
                    } else {
                        GenericConverterProducerInput(l0DataList)
                    }
                },
            ),
        )

    override suspend fun openDocument(
        context: ProcessorContext,
        documentManager: CachedDocumentManager,
    ) {
        val taskRequest = getTaskRequest(context)
        val memoryId = taskRequest.memoryId ?: documentIdGenerator.randomUUID()
        val documentId = MemoryWrapperData.TYPE.createId(memoryId)
        documentManager.openDocument(documentId)
    }

    override suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
        documentManager: CachedDocumentManager,
    ): ConverterMemoryGenerationTaskResponse {
        val mgResultData = getMgResultData(context)
        val l0Data = MgResponseUtils.getL0Data(context)
        val baseDatetimeMs =
            if (l0Data == null) {
                timeSource.instant().toEpochMilli()
            } else {
                l0Data.updateTimeMs
            }
        // TODO: Do we want this for Messages MG? Right now we don't have separate entities.
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, baseDatetimeMs)
        val processorErrors = ProcessorErrorReasonUtils.getAllProcessorErrors(context)

        // Not applicable for MemoryDataWrapper, it only supports full update.
        MgResponseUtils.updateL1Memory(
            responseCode,
            processorErrors,
            mgResultData,
            context,
            documentManager,
            timeSource,
            l0DataKey = getTaskRequest(context).l0DataKeys.first(),
            mgConfigReader = mgConfigReader,
            aceDocumentConverter = aceDocumentConverter,
        )

        return ConverterMemoryGenerationTaskResponse(
            errorReasons = processorErrors,
            message = responseCode.toString(),
        )
    }

    private fun getTaskRequest(context: ProcessorContext): ConverterMemoryGenerationTaskRequest =
        TaskUtils.cast<ConverterMemoryGenerationTaskRequest>(context.taskRequest)

    private fun getMgResultData(context: ProcessorContext): MgResultData? {
        val converterProducerOutput =
            context.producerOutputMap[MemoryGenerationConstants.CONVERTER_PROCESSOR_NODE_NAME]
        return converterProducerOutput?.let { producerOutput ->
            when (producerOutput) {
                is GenericConverterProducerOutput -> producerOutput.mgResultData
                else -> null
            }
        }
    }

    private companion object {
        private const val TAG = "ConverterMemoryGenerationProcessor"
    }
}
