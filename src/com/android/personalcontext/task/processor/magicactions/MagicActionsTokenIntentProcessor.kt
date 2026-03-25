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

package com.android.personalcontext.task.processor.magicactions

import android.util.Log
import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskResponse
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.task.producer.model.ActionParsingProducerOutput

/**
 * Processor for running the classification and package resolving Producer nodes in order to
 * generate Magic Actions related data for trampoline activity.
 */
class MagicActionsTokenIntentProcessor : StaticTaskProcessor() {

    override val allNodes: List<Node> =
        with(MagicActionsProcessorNodes) {
            listOf(
                getMagicActionsClassificationProcessorNode(
                    pipelineType = PipelineType.TOKEN_INTENT
                ),
                getMagicActionsValidateClassificationProcessorNode(
                    pipelineType = PipelineType.TOKEN_INTENT
                ),
                getMagicActionsParamExtractProcessorNode(pipelineType = PipelineType.TOKEN_INTENT),
                getMagicActionsParserProcessorNode(pipelineType = PipelineType.TOKEN_INTENT),
            )
        }

    override suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
        documentManager: CachedDocumentManager,
    ): TaskResponse {
        val actionParsingOutput =
            TaskUtils.getProducerOutputOrNull<ActionParsingProducerOutput>(
                MagicActionsProcessorNodes.MAGIC_ACTIONS_PARSER_PROCESSOR_NODE_NAME,
                context,
            )
        Log.e(TAG, "actionParsingOutput: $actionParsingOutput")
        return MagicActionsTaskResponse(
            actionParsingOutput ?: ActionParsingProducerOutput(listOf()),
            ActionTaskDetails(),
        )
    }

    private companion object {
        const val TAG = "MagicActionsTokenIntentProcessor"
    }
}
