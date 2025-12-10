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

package com.android.personalcontext.search.shared

import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.document.Document

/**
 * A builder for creating a retrieval flow. This flow is responsible for retrieving relevant scored
 * documents from the RAG system based on a given request.
 *
 * Type Parameters:
 * - T : The type of the [Document] to retrieve.
 * - Req : The type of the request to retrieve documents.
 *
 * Example Usage:
 * ```
 * class FakeProcessor(val retrievalFlowBuilder: MyRetrievalFlowBuilder) : Processor {
 *   override fun buildGraph(graph: ProcessorGraph) {
 *     // Define a node to produce the retrieval request
 *     graph.addNode(Node(
 *       name = "NodeA",
 *       ...
 *     ))
 *     // Add the retrieval flow node group to the graph
 *     graph.addNode(retrievalFlowBuilder.provideNodeGroup { context ->
 *       val data = TaskUtils.getRequiredProducerOutput("NodeA", context)
 *       MyRequest(data)
 *     })
 *     // Add a node to consume the retrieval result
 *     graph.addNode(Node(
 *       name = "NodeB",
 *       requiredSignals = listOf(retrievalFlowBuilder.nodeGroupName),
 *       bindInput = { context ->
 *         val retrieveResult = retrievalFlowBuilder.getRetrieveResult(context)
 *         ConsumerProducerInput(retrieveResult)
 *       }
 *     ))
 *   }
 * }
 * ```
 */
interface RetrievalFlowBuilder<T : Document<T>, Req, Resp> {
    /** The name of the node group to be added to the graph. */
    val nodeGroupName: NodeName

    /**
     * Provides a node group that will be added to the processor DAG graph.
     *
     * @param bindRequest A lambda that provides the retrieval request. This lambda will be called
     *   when the retrieval flow is executed.
     * @property requiredSignals The list of [ProcessorSignal]s that this nodeGroup depends on. If
     *   any of the dependent node signal is a Node completion and provides a [NullProducerOutput],
     *   the node will be skipped.
     * @property nullableSignals The list of [ProcessorSignal]s that this nodeGroup depends on. The
     *   node will be executed even if the dependent node provides a [NullProducerOutput]. Note that
     *   the dependent node will still need to be visited before the node to be executed. The same
     *   node cannot be in both [requiredSignals] and [nullableSignals].
     * @return The node group to be added to the graph.
     */
    fun provideNodeGroup(
        bindRequest: (context: ProcessorContext) -> Req,
        requiredSignals: List<ProcessorSignal> = emptyList(),
        nullableSignals: List<ProcessorSignal> = emptyList(),
    ): NodeGroup

    /**
     * Gets the retrieved document from the graph. It could be used in bindInput lambda of the
     * consumer node.
     *
     * @param context The processor context to get the retrieval result from.
     * @return The retrieval result as a list of [ScoredDocument] instances.
     */
    fun getRetrievedDocuments(context: ProcessorContext): List<ScoredDocument<T>>

    /**
     * Gets the retrieval result from the graph. It could be used in bindInput lambda of the
     * consumer node.
     *
     * @param context The processor context to get the retrieval result from.
     * @return The retrieval result as a [Resp] instance.
     */
    fun getRetrieveResult(context: ProcessorContext): Resp
}
