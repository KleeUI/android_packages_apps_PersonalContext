/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.search.magicrecall

import com.android.personalcontext.common.processor.NextStep
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.processor.ValidationResult
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.task.event.MemoryRetrievalTaskEvent
import com.android.personalcontext.task.producer.rag.QueryEmbeddingProducerInput
import com.android.personalcontext.task.producer.rag.QueryEmbeddingProducerOutput
import com.android.personalcontext.task.producer.retrieval.MagicRecallResponseConverterProducerInput
import com.android.personalcontext.task.producer.retrieval.MagicRecallResponseConverterProducerOutput
import javax.inject.Inject
import javax.inject.Singleton

/** The implementation of [MagicRecallRetrievalFlow]. */
@Singleton
class MagicRecallRetrievalFlowV2Impl
@Inject
internal constructor(
) : MagicRecallRetrievalFlow {
    override val nodeGroupName: NodeName =
        MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_GROUP_NAME

    override fun provideNodeGroup(
        bindRequest: (context: ProcessorContext) -> MagicRecallRetrievalRequest,
        requiredSignals: List<ProcessorSignal>,
        nullableSignals: List<ProcessorSignal>,
    ): NodeGroup {
        return NodeGroup(nodeGroupName, requiredSignals, nullableSignals) { context ->
            val request = bindRequest(context)

            fun buildQueryEmbeddingInput(): ProducerInput =
                QueryEmbeddingProducerInput(queries = listOf(request.query))

            // Construct DAG nodes for magic recall retrieval flow.
            val queryEmbeddingNode =
                Node(
                    nodeName = QUERY_EMBEDDING_NODE_NAME,
                    buildInput = { _ -> buildQueryEmbeddingInput() },
                    onComplete = { currentContext, emitEventFn ->
                        emitEventFn(MemoryRetrievalTaskEvent(getQueryEmbedding(currentContext)))
                        ValidationResult(NextStep.CONTINUE)
                    },
                )

            listOf(
                queryEmbeddingNode
            )
        }
    }

    override fun getRetrievedDocuments(
        context: ProcessorContext
    ): List<ScoredDocument<MemoryEntityData>> {
        throw UnsupportedOperationException("Not implemented")
    }

    override fun getRetrieveResult(context: ProcessorContext): MagicRecallRetrievalResponse {
        return TaskUtils.getProducerOutputOrNull<MagicRecallResponseConverterProducerOutput>(
            RESPONSE_CONVERTER_NODE_NAME,
            context,
        )
        ?.magicRecallRetrievalResponse ?: MagicRecallRetrievalResponse()
    }

    private fun getQueryEmbedding(context: ProcessorContext): EmbeddingData =
        TaskUtils.getRequiredProducerOutput<QueryEmbeddingProducerOutput>(
            QUERY_EMBEDDING_NODE_NAME,
            context,
        )
        .embeddings
        .first()

    companion object {
        val QUERY_EMBEDDING_NODE_NAME = NodeName("QueryEmbeddingNode")
        val RESPONSE_CONVERTER_NODE_NAME = NodeName("ResponseConverterNode")
    }
}
