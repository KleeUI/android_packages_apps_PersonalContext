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
import com.android.personalcontext.common.task.TaskResponse
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.storage.common.MemoryWrapperData
import com.android.personalcontext.task.processor.ProcessorErrorReasonUtils
import com.android.personalcontext.task.processor.memorygeneration.ProcessorUtils.createNode
import com.android.personalcontext.task.producer.memorygeneration.LoadL0DataProducerInput
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerInput
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerOutput

/** Processor for Generic Memory Generation (unstructured text-based data source). */
class GenericMemoryGenerationProcessor(
    private val documentIdGenerator: UuidGenerator<String>,
    private val timeSource: TimeSource,
    private val mgConfigReader: MemoryGenerationConfig,
    private val aceDocumentConverter: AceDocumentConverter,
) : StaticTaskProcessor() {
    override val allNodes: List<Node> =
        listOf(
            createNode(
                nodeName = MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME,
                requiredSignals = emptyList(),
                buildInput = { context ->
                    val l0DataKeys = getTaskRequest(context).l0DataKeys
                    LoadL0DataProducerInput(l0Datas = l0DataKeys.associate { it to null })
                },
            ),
            createNode(
                nodeName = MemoryGenerationConstants.MG_LLM_NODE_NAME,
                requiredSignals =
                    listOf(MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_COMPLETION),
                buildInput = { context ->
                    val l0DataList = MgResponseUtils.getL0DataList(context)
                    if (l0DataList.isEmpty()) {
                        ErrorProducerInput("L0 data does not exist")
                    } else {
                        GenericMemoryGenerationProducerInput(l0DataList = l0DataList)
                    }
                },
            ),
        )

    override suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
        documentManager: CachedDocumentManager,
    ): TaskResponse {
        val mgLlmNodeOutput = getMgResult(context)
        val mgResultData = mgLlmNodeOutput?.mgResultData ?: MgResultData()
        val processorErrors = ProcessorErrorReasonUtils.getAllProcessorErrors(context)
        MgResponseUtils.updateL1Memory(
            responseCode,
            processorErrors,
            mgResultData,
            context,
            documentManager,
            timeSource,
            modelVersion = mgLlmNodeOutput?.modelVersion,
            l0DataKey = getTaskRequest(context).l0DataKeys.first(),
            mgConfigReader = mgConfigReader,
            aceDocumentConverter = aceDocumentConverter,
        )
        return GenericMemoryGenerationTaskResponse(
            errorReasons = processorErrors,
            // TODO: Don't log this in production
            message = (mgLlmNodeOutput?.toDebugString() ?: ""),
        )
    }

    override suspend fun openDocument(
        context: ProcessorContext,
        documentManager: CachedDocumentManager,
    ) {
        val taskRequest = getTaskRequest(context)
        val memoryId = taskRequest.memoryId ?: documentIdGenerator.randomUUID()
        val documentId = MemoryWrapperData.TYPE.createId(memoryId)
        documentManager.openDocument(documentId)
    }

    private fun getTaskRequest(context: ProcessorContext): GenericMemoryGenerationTaskRequest =
        TaskUtils.cast<GenericMemoryGenerationTaskRequest>(context.taskRequest)

    private fun getMgResult(context: ProcessorContext): GenericMemoryGenerationProducerOutput? {
        return TaskUtils.getProducerOutputOrNull<GenericMemoryGenerationProducerOutput>(
            MemoryGenerationConstants.MG_LLM_NODE_NAME,
            context,
        )
    }
}
