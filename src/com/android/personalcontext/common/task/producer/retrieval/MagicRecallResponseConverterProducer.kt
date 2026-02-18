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

package com.android.personalcontext.task.producer.retrieval

import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.search.MemorySearchResult
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalNodesStatus
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalResponse
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.storage.common.MemoryData
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject

data class MagicRecallResponseConverterProducerInput(
  val magicRecallResults: List<MemorySearchResult>,
  val memoryDataList: List<ScoredDocument<MemoryData>>,
  val memoryEntityDataList: List<ScoredDocument<MemoryEntityData>>,
  val skipEntityRetrieval: Boolean,
  val nodeStatus: MagicRecallRetrievalNodesStatus,
) : LoggableProducerInput {
  override fun isLoggedInEvaluation(): Boolean = false
}

data class MagicRecallResponseConverterProducerOutput(
  val magicRecallRetrievalResponse: MagicRecallRetrievalResponse,
  override val errorCode: ProducerErrorCode? = null,
) : LoggableProducerOutput {
  override fun isLoggedInEvaluation(): Boolean = false

  override fun producerType(): IProducerType = ProducerType.MAGIC_RECALL_RESPONSE_CONVERTER
}