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

package com.android.personalcontext.task.producer.retrieval

import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.search.MemorySearchAgent
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.MemorySearchResponse
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.event.MemoryRetrievalResultTaskEvent
import com.android.personalcontext.task.event.MemoryRetrievalTaskEvent
import javax.inject.Inject

/** Producer for retrieving documents from memory. */
class MemoryDocumentRetrievalProducer
@Inject
internal constructor(private val memorySearchAgent: MemorySearchAgent) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val memorySearchRequest =
            TaskUtils.cast<MemoryDocumentRetrievalProducerInput>(input).request
        val queryTimeMs =
            TaskUtils.cast<MemoryDocumentRetrievalProducerInput>(input).request.queryTimeMs ?: 0L

        val querySearchInfo = memorySearchRequest.querySearchInfo
        var queryEmbedding: EmbeddingData? = null
        if (querySearchInfo != null) {
            // TODO: Inject EmbeddingUtils and retrieve the query embedding
            queryEmbedding = null
            emitEventFn(MemoryRetrievalTaskEvent(queryEmbedding))
        }

        val response =
            memorySearchAgent.search(
                memorySearchRequest.copy(
                    querySearchInfo = querySearchInfo?.copy(queryEmbedding = queryEmbedding)
                )
            )
        emitEventFn(MemoryRetrievalResultTaskEvent(response, queryTimeMs))
        return MemoryDocumentRetrievalProducerOutput(response)
    }
}

data class MemoryDocumentRetrievalProducerInput(val request: MemorySearchRequest) :
    LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

data class MemoryDocumentRetrievalProducerOutput(
    val response: MemorySearchResponse,
    override val errorCode: ProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): IProducerType = ProducerType.MEMORY_DOCUMENT_RETRIEVAL
}
