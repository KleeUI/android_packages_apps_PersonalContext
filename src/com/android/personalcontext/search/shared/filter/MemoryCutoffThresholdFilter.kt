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

package com.android.personalcontext.search.shared.filter

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.refinement.DocumentFilter
import com.android.personalcontext.common.rag.agent.retrieve.refinement.FilterResult
import com.android.personalcontext.common.rag.agent.retrieve.refinement.FilterRule
import com.android.personalcontext.storage.L1Data

class MemoryCutoffThresholdFilter(private val embeddingCutoffThreshold: Double?) :
    FilterRule<L1Data> {
    override val name = "MemoryCutoffThresholdFilter"

    override fun createFilter(items: List<ScoredDocument<L1Data>>): DocumentFilter<L1Data> =
        { scoredDocument, index ->
            val embeddingMatchScore = scoredDocument.embeddingMatchScores?.maxOrNull() ?: 0.0
            if (
                embeddingCutoffThreshold == null || embeddingMatchScore >= embeddingCutoffThreshold
            ) {
                FilterResult(passed = true)
            } else {
                FilterResult(
                    passed = false,
                    reason =
                        "Score $embeddingMatchScore did not meet threshold $embeddingCutoffThreshold",
                )
            }
        }
}
