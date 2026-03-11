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

package com.android.personalcontext.task.producer.rag

import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.rag.agent.DocumentRetriever
import com.android.personalcontext.common.rag.agent.RetrieveRequest
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject

/** Producer for retrieving L1Data documents. */
class EntityDataRetrievalProducer
@Inject
internal constructor(private val documentRetriever: DocumentRetriever) : Producer {
  override suspend fun execute(
    input: ProducerInput,
    previousExecutionOutput: ProducerOutput?,
    taskId: String,
    emitEventFn: ((TaskEvent) -> Unit),
  ): EntityDataRetrievalProducerOutput {
    val producerInput = TaskUtils.cast<EntityDataRetrievalProducerInput>(input)
    val response = documentRetriever.retrieve(producerInput.retrieveRequest)
    return EntityDataRetrievalProducerOutput(response.documents)
  }
}

data class EntityDataRetrievalProducerInput(val retrieveRequest: RetrieveRequest<L1Data>) :
  LoggableProducerInput {
  override fun isLoggedInEvaluation(): Boolean = false
}

data class EntityDataRetrievalProducerOutput(
  val documents: List<ScoredDocument<L1Data>>,
  override val errorCode: ProducerErrorCode? = null,
) : LoggableProducerOutput {
  override fun isLoggedInEvaluation(): Boolean = true

  override fun producerType(): IProducerType = ProducerType.ENTITY_DATA_RETRIEVAL
}