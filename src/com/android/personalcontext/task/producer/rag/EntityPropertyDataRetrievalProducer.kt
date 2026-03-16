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
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.search.EntityPropertyResult
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject

/** Producer for retrieving entity property data. */
class EntityPropertyDataRetrievalProducer
@Inject
internal constructor() : Producer {
  override suspend fun execute(
    input: ProducerInput,
    previousExecutionOutput: ProducerOutput?,
    taskId: String,
    emitEventFn: ((TaskEvent) -> Unit),
  ): EntityPropertyDataRetrievalProducerOutput {
    val producerInput = TaskUtils.cast<EntityPropertyDataRetrievalProducerInput>(input)
    return EntityPropertyDataRetrievalProducerOutput(
      entityPropertyResults = producerInput.entityResults.flatMap {
        entityResult -> producerInput.entityTypeFilters.map {
          entityTypeFilters -> entityResult.getEntityPropertyResult(entityTypeFilters)
        }.filterNotNull()
      },
    )
  }

  private fun ScoredDocument<L1Data>.getEntityPropertyResult(
    entityTypeFilter: EntityTypeFilter
  ): EntityPropertyResult? {
    val intentDataType = entityTypeFilter.intentDataType
    val propertyName = this.document.getFieldNameFromIntentDataType(intentDataType)
    if (propertyName != null) {
      val propertyValue = this.document.getField(propertyName)
      if (propertyValue != null) {
        return EntityPropertyResult(
          propertyName = propertyName,
          propertyValue = propertyValue,
          // TODO: Add property metadata.
          entityResult = this,
          score = this.score,
          textMatchScore = this.textMatchScore ?: 0.0,
          embeddingMatchScore = this.embeddingMatchScores?.maxOrNull() ?: 0.0,
        )
      }
    }
    return null
  }
}

data class EntityPropertyDataRetrievalProducerInput(val entityResults: List<ScoredDocument<L1Data>>, val entityTypeFilters: List<EntityTypeFilter>) :
  LoggableProducerInput {
  override fun isLoggedInEvaluation(): Boolean = false
}

data class EntityPropertyDataRetrievalProducerOutput(
  val entityPropertyResults: List<EntityPropertyResult>,
  override val errorCode: ProducerErrorCode? = null,
) : LoggableProducerOutput {
  override fun isLoggedInEvaluation(): Boolean = true

  override fun producerType(): IProducerType = ProducerType.ENTITY_PROPERTY_DATA_RETRIEVAL
}