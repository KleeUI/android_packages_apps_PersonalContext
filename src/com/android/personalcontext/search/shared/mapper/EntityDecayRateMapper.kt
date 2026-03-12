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

 package com.android.personalcontext.search.shared.mapper

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.refinement.DocumentMapper
import com.android.personalcontext.common.rag.agent.retrieve.refinement.MapperRule
import com.android.personalcontext.common.rag.agent.retrieve.refinement.MapperRule.Companion.buildMapperResult
import com.android.personalcontext.search.MemoryUtils
import com.android.personalcontext.search.proto.SearchConfigsProto.RecencyFactorConfig
import com.android.personalcontext.search.shared.EntityAttribute
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.proto.MemoryProto.TimeRange

/**
 * A [MapperRule] that calculates the decay rate for each entity.
 *
 * @property queryTimeRanges The time ranges from the query.
 * @property recencyFactorConfig The decay rate parameters.
 * @property entityTypeFilters The entity type filters from the query.
 */
class EntityDecayRateMapper(
  private val queryTimeRanges: List<TimeRange>,
  private val recencyFactorConfig: RecencyFactorConfig,
  private val entityTypeFilters: List<EntityTypeFilter>,
) : MapperRule<L1Data> {
  override val name: String = "EntityDecayRateMapper"

  override suspend fun createMapper(
    items: List<ScoredDocument<L1Data>>
  ): DocumentMapper<L1Data> {
    return { scoredDoc ->
      val entityData = scoredDoc.document
      val decayRate =
        getDecayRateForEntity(queryTimeRanges, entityData, recencyFactorConfig, entityTypeFilters)
          ?: 1.0
      buildMapperResult(EntityAttribute.DECAY_RATE, decayRate)
    }
  }

  /**
   * Calculate the decay rate for the entity based on the query time ranges.
   *
   * The decay rate is the decay rate of the minimum time difference between the entity time range
   * and the query time ranges.
   */
  private fun getDecayRateForEntity(
    queryTimeRanges: List<TimeRange>,
    entityData: L1Data,
    recencyFactorConfig: RecencyFactorConfig,
    entityTypeFilters: List<EntityTypeFilter>,
  ): Double? {
    val memoryTimeRanges = MemoryUtils.getEntityTimeRanges(entityData)
    if (memoryTimeRanges.isEmpty()) {
      return null
      // Add flag to control whether to use the new decay rate calculation.
    }
    return MemoryUtils.calculateTwoPhaseDecayRate(
      entityTypeFilters,
      memoryTimeRanges,
      queryTimeRanges,
      recencyFactorConfig.recencyDecayConstant,
      recencyFactorConfig.recencyPastDecayRate,
      recencyFactorConfig.recencyFutureDecayRate,
      recencyFactorConfig.updatedTimeDecayRulesList.map { it.entityCategory to it.intentDataType },
    )
  }
}