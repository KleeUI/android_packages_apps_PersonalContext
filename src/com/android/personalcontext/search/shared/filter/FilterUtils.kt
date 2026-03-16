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
import com.android.personalcontext.common.rag.document.Document

object FilterUtils {
    fun <T : Document<T>> createDynamicThresholdFilter(
        embeddingDynamicThresholdFactor: Double?,
        embeddingDisableDtThreshold: Double?,
        items: List<ScoredDocument<T>>,
    ): DocumentFilter<T> {
        // If there are no items, pass all.
        if (items.isEmpty()) {
            return { _, _ -> FilterResult(passed = true) }
        }

        // This filter is only active if a positive threshold factor is provided.
        if (embeddingDynamicThresholdFactor == null || embeddingDynamicThresholdFactor <= 0.0) {
            return { _, _ ->
                FilterResult(passed = true, reason = "No dynamic threshold factor provided.")
            }
        }
        // To set a dynamic threshold, we first need to find the highest embedding score
        // among all documents. Each document can have multiple scores; we consider the max for
        // each.
        val maxEmbeddingScore =
            items.mapNotNull { it.embeddingMatchScores?.maxOrNull() }.maxOrNull()

        // If no document has any embedding scores, we can't establish a threshold.
        // In this case, we don't filter.
        if (maxEmbeddingScore == null) {
            return { _, _ -> FilterResult(passed = true, reason = "No embedding scores found.") }
        }

        // If the max embedding score is above the disable DT threshold, we don't filter and pass
        // all
        // documents.
        // If the disable DT threshold is not set, we ignore this filter and apply DT as usual.
        if (
            embeddingDisableDtThreshold != null && maxEmbeddingScore > embeddingDisableDtThreshold
        ) {
            return { _, _ ->
                FilterResult(
                    passed = true,
                    reason =
                        "Max embedding score $maxEmbeddingScore is above the disable DT threshold $embeddingDisableDtThreshold, disabling DT.",
                )
            }
        }

        val dynamicThreshold = maxEmbeddingScore * embeddingDynamicThresholdFactor

        return { scoredDoc, _ ->
            // A document's highest score must exceed the dynamic threshold to pass.
            val highestScore = scoredDoc.embeddingMatchScores?.maxOrNull() ?: 0.0
            if (highestScore > dynamicThreshold) {
                FilterResult(passed = true)
            } else {
                FilterResult(
                    passed = false,
                    reason = "Score $highestScore did not meet dynamic threshold $dynamicThreshold",
                )
            }
        }
    }

    /**
     * Create a [DocumentFilter] that passes the first k documents.
     *
     * @param k The number of top scoring entities to pass. If 0 or not positive, filter out all.
     * @param items The list of [ScoredDocument] to be filtered.
     */
    fun <T : Document<T>> createTakeFirstKFilter(
        k: Int,
        items: List<ScoredDocument<T>>,
    ): DocumentFilter<T> {
        return { _, index ->
            if (index < k) {
                FilterResult(passed = true)
            } else {
                FilterResult(passed = false, reason = "Not in first $k documents")
            }
        }
    }
}
