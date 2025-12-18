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

package com.android.personalcontext.common.utils

import androidx.appsearch.app.SearchSpec

/** Utility class for AppSearch Debugging. */
object AppSearchDebugUtils {
    /**
    * Converts the given SearchSpec object to a debug string.
    *
    * @param searchSpec The SearchSpec object to convert to a debug string.
    */
    fun toDebugString(searchSpec: SearchSpec?): String {
        if (searchSpec == null) {
            return "null"
        }

        val details = buildString {
        appendLine("SearchSpec Details:")
        appendLine("  Term Match Type: ${termMatchToString(searchSpec.termMatch)}")
        appendLine("  Result Count Per Page: ${searchSpec.resultCountPerPage}")
        appendLine("  Ranking Strategy: ${rankingStrategyToString(searchSpec.rankingStrategy)}")
        appendLine("  Order: ${orderToString(searchSpec.order)}")
        appendLine("  Snippet Count: ${searchSpec.snippetCount}")
        appendLine("  Snippet Count Per Property: ${searchSpec.snippetCountPerProperty}")
        appendLine("  Max Snippet Size: ${searchSpec.maxSnippetSize}")
        appendLine("  Result Grouping Type Flags: ${searchSpec.resultGroupingTypeFlags}")
        appendLine("  Filter Namespaces: ${searchSpec.filterNamespaces}")
        appendLine("  Filter Schemas: ${searchSpec.filterSchemas}")
        appendLine("  Filter Properties: ${searchSpec.filterProperties}")

        appendLine("  Projections: ")
        if (searchSpec.projections.isEmpty()) {
            appendLine("    Empty (all fields)")
        } else {
            for ((schema, paths) in searchSpec.projections) {
            appendLine("    Schema '$schema': $paths")
            }
        }

        appendLine("  Property Weights: ")
        if (searchSpec.propertyWeights.isEmpty()) {
            appendLine("    Empty")
        } else {
            for ((schema, pathWeights) in searchSpec.propertyWeights) {
                appendLine("    Schema '$schema': $pathWeights")
            }
        }

        appendLine("  Join Spec: ${searchSpec.joinSpec}")
        appendLine("  Advanced Ranking Expression: ${searchSpec.advancedRankingExpression}")
        appendLine("  Search Source Log Tag: ${searchSpec.searchSourceLogTag}")
        }

        return details
    }

    // Helper to convert TERM_MATCH int constants to meaningful strings
    private fun termMatchToString(termMatch: Int): String =
        when (termMatch) {
            SearchSpec.TERM_MATCH_EXACT_ONLY -> "TERM_MATCH_EXACT_ONLY"
            SearchSpec.TERM_MATCH_PREFIX -> "TERM_MATCH_PREFIX"
            else -> "UNKNOWN ($termMatch)"
        }

    // Helper to convert RANKING_STRATEGY int constants to meaningful strings
    private fun rankingStrategyToString(rankingStrategy: Int): String =
        when (rankingStrategy) {
            SearchSpec.RANKING_STRATEGY_NONE -> "RANKING_STRATEGY_NONE"
            SearchSpec.RANKING_STRATEGY_DOCUMENT_SCORE -> "RANKING_STRATEGY_DOCUMENT_SCORE"
            SearchSpec.RANKING_STRATEGY_CREATION_TIMESTAMP -> "RANKING_STRATEGY_CREATION_TIMESTAMP"
            SearchSpec.RANKING_STRATEGY_RELEVANCE_SCORE -> "RANKING_STRATEGY_RELEVANCE_SCORE"
            SearchSpec.RANKING_STRATEGY_USAGE_COUNT -> "RANKING_STRATEGY_USAGE_COUNT"
            SearchSpec.RANKING_STRATEGY_USAGE_LAST_USED_TIMESTAMP ->
                "RANKING_STRATEGY_USAGE_LAST_USED_TIMESTAMP"
            else -> "UNKNOWN ($rankingStrategy)"
        }

    // Helper to convert ORDER int constants to meaningful strings
    private fun orderToString(order: Int): String =
        when (order) {
            SearchSpec.ORDER_ASCENDING -> "ORDER_ASCENDING"
            SearchSpec.ORDER_DESCENDING -> "ORDER_DESCENDING"
            else -> "UNKNOWN ($order)"
        }
}