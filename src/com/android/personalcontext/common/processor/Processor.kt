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
package com.android.personalcontext.common.processor

import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.producer.ProducerCacheManager
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskResponse

/** The interface for a Processor which determines how a task is executed. */
interface Processor {
    /**
     * Builds the processor graph.
     *
     * @param graph The [ProcessorGraph] to build the graph.
     */
    fun buildGraph(graph: ProcessorGraph)

    /**
     * Provides the executable [BaseNode]s given the finished [NodeName]s.
     *
     * @param context The context data of the Processor, which includes the request and the map of
     *   finished nodes.
     * @return a list of executable nodes.
     */
    suspend fun getExecutableNodes(graph: ProcessorGraph): List<BaseNode> =
        graph.getExecutableNodes()

    /**
     * Opens the document for the task.
     *
     * This method is called before the task is executed. It's only called when the task requires a
     * document.
     *
     * @param context The context data of the Processor.
     * @param documentManager The [DocumentManager] to access the document.
     */
    suspend fun openDocument(context: ProcessorContext, documentManager: CachedDocumentManager) {}

    /**
     * Binds the producer cache tag for the processor.
     *
     * @param context The context data of the Processor, which includes the request and all the
     *   producer outputs.
     * @param producerCacheManager The [ProducerCacheManager] to manage the producer cache.
     */
    fun bindProducerCache(context: ProcessorContext, producerCacheManager: ProducerCacheManager) {}

    /**
     * Generates the response for the task when the task is completed. Storage update can be done in
     * this method.
     *
     * @param context The context data of the Processor, which includes the request and all the
     *   producer outputs.
     * @param responseCode The response code of the task which is provided by the [TaskRunner].
     * @param documentManager The [CachedDocumentManager] to access the document. It provides the
     *   ability to update the document at the end of the task.
     */
    suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
        documentManager: CachedDocumentManager,
    ): TaskResponse?
}
