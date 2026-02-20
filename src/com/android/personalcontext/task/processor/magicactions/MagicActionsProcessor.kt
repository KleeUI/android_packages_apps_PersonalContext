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

package com.android.personalcontext.task.processor.magicactions

import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskResponse
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.shared.PreloadModelsRequestsProvider
import com.android.personalcontext.task.producer.model.ActionParsingProducerOutput

/**
 * Processor for running the classification and parameter extraction Producer nodes in order to
 * generate Magic Actions related data
 */
class MagicActionsProcessor(
    private val preloadModelsRequestsProvider: PreloadModelsRequestsProvider
) : StaticTaskProcessor() {

    override val allNodes: List<Node> =
        with(MagicActionsProcessorNodes) {
            listOf(
                getMagicActionsClassificationProcessorNode(pipelineType = PipelineType.E2E),
                getMagicActionsValidateClassificationProcessorNode(pipelineType = PipelineType.E2E),
                getMagicActionsModelWarmupProcessorNode(
                    pipelineType = PipelineType.E2E,
                    preloadModelsRequestsProvider,
                ),
                getMagicActionsParamExtractProcessorNode(pipelineType = PipelineType.E2E),
                getMagicActionsKeywordExtractionProcessorNode(pipelineType = PipelineType.E2E),
                getMagicActionsPersonalContextProcessorNode(pipelineType = PipelineType.E2E),
                getMagicActionsTextClassifierProcessorNode(pipelineType = PipelineType.E2E),
                getMagicActionsParserProcessorNode(pipelineType = PipelineType.E2E),
            )
        }

    override suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
        documentManager: CachedDocumentManager,
    ): TaskResponse {
        val parsingOutput =
            TaskUtils.getProducerOutputOrNull<ActionParsingProducerOutput>(
                MagicActionsProcessorNodes.MAGIC_ACTIONS_PARSER_PROCESSOR_NODE_NAME,
                context,
            )

        return MagicActionsTaskResponse(
            parsingOutput ?: ActionParsingProducerOutput(listOf()),
            ActionTaskDetails(),
        )
    }
}
