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

package com.android.personalcontext.search.shared.ranker

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.refinement.DocumentRanker
import com.android.personalcontext.common.rag.agent.retrieve.refinement.RankerResult
import com.android.personalcontext.common.rag.agent.retrieve.refinement.RankerRule
import com.android.personalcontext.search.shared.EntityAttribute
import com.android.personalcontext.storage.L1Data

/**
 * A rank rule that ranks [ScoredDocument] of [L1Data] by score * decay_rate in descending
 * order. If the decay_rate is not available, the score will be used as is.
 */
class EntityDecayRateRanker : RankerRule<L1Data> {
  override val name = "EntityDecayRateRanker"

  override fun createRanker(items: List<ScoredDocument<L1Data>>): DocumentRanker<L1Data> =
    { scoredDocument ->
      val decayRate = scoredDocument.extraInfo[EntityAttribute.DECAY_RATE] ?: 1.0
      RankerResult(
        score = scoredDocument.score * decayRate,
        reason = "score=${scoredDocument.score}, decayRate=$decayRate",
      )
    }
}