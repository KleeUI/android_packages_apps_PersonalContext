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

package com.android.personalcontext.search.magicrecall

import android.util.Log
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.QuerySearchInfo
import com.android.personalcontext.search.proto.SearchConfigsProto.SemanticSearchConfigs
import com.android.personalcontext.task.producer.retrieval.MemoryDocumentRetrievalProducerInput
import com.android.personalcontext.task.producer.retrieval.MemoryDocumentRetrievalProducerOutput
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MagicRecallRetrievalFlowImpl @Inject internal constructor() : MagicRecallRetrievalFlow {
    override val nodeGroupName: NodeName =
        MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_GROUP_NAME

    override fun provideNodeGroup(
        bindRequest: (context: ProcessorContext) -> MagicRecallRetrievalRequest,
        requiredSignals: List<ProcessorSignal>,
        nullableSignals: List<ProcessorSignal>,
    ): NodeGroup {
        return NodeGroup(nodeGroupName, requiredSignals, nullableSignals) { context ->
            val magicRecallRetrievalRequest = bindRequest(context)

            listOf(
                Node(
                    nodeName = MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_NAME,
                    buildInput = { context ->
                        MemoryDocumentRetrievalProducerInput(
                            MemorySearchRequest(
                                querySearchInfo =
                                    QuerySearchInfo(
                                        query = magicRecallRetrievalRequest.query,
                                        dateTimes = magicRecallRetrievalRequest.dateTimes,
                                        entityTypeFilters =
                                            listOf(magicRecallRetrievalRequest.entityTypeFilters),
                                        namedEntities = magicRecallRetrievalRequest.namedEntities,
                                        locale = magicRecallRetrievalRequest.locale,
                                        // TODO: Add real config for MagicRecallSearch once setup
                                        searchConfigs = SemanticSearchConfigs.getDefaultInstance(),
                                        enableEntityTypeSpecificFiltering = false,
                                    ),
                                queryTimeMs = magicRecallRetrievalRequest.queryTimeMs,
                                sourceDataSources = magicRecallRetrievalRequest.enabledDataSources,
                                sessionId = magicRecallRetrievalRequest.sessionId,
                            )
                        )
                    },
                )
            )
        }
    }

    override fun getRetrievedDocuments(
        context: ProcessorContext
    ): List<ScoredDocument<MemoryEntityData>> {
        throw UnsupportedOperationException("Not implemented")
    }

    override fun getRetrieveResult(context: ProcessorContext): MagicRecallRetrievalResponse {
        val (memoryDocumentRetrievalResponse, memoryDocumentRetrievalErrorCode) =
            TaskUtils.getProducerOutputAndErrorCodeOrNull<MemoryDocumentRetrievalProducerOutput>(
                MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_NAME,
                context,
            ) ?: return MagicRecallRetrievalResponse()
        if (memoryDocumentRetrievalResponse?.response == null) {
            Log.i(TAG, "Retrieval response is null")
            return MagicRecallRetrievalResponse(
                nodeStatus =
                    MagicRecallRetrievalNodesStatus(
                        memoryDocumentRetrievalStatus =
                            ProducerStatus(errorCode = memoryDocumentRetrievalErrorCode)
                    )
            )
        }
        val magicRecallResults = memoryDocumentRetrievalResponse.response.results
        return MagicRecallRetrievalResponse(
            results = magicRecallResults,
            nodeStatus =
                MagicRecallRetrievalNodesStatus(
                    memoryDocumentRetrievalStatus =
                        ProducerStatus(errorCode = memoryDocumentRetrievalErrorCode)
                ),
            // TODO: Add additional result for Mini RG
        )
    }

    private fun getMemoryDocumentRetrievalResult(
        context: ProcessorContext
    ): MagicRecallRetrievalResponse {
        val memoryDocumentRetrievalResponse =
            TaskUtils.getRequiredProducerOutput<MemoryDocumentRetrievalProducerOutput>(
                    MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_NAME,
                    context,
                )
                .response
        return MagicRecallRetrievalResponse(
            results = memoryDocumentRetrievalResponse.results
            // TODO: Add additional result for Mini RG
        )
    }

    private companion object {
        const val TAG = "MagicRecallRetrievalFlowImpl"
    }
}
