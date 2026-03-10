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

package com.android.personalcontext.common.rag.agent.retrieve

import com.android.personalcontext.common.rag.agent.LoggingSource
import com.android.personalcontext.common.rag.agent.retrieve.dsl.FilterClause
import com.android.personalcontext.common.rag.agent.retrieve.dsl.TextMatchExpr
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.common.rag.shared.EmbeddingData

/** Defines the similarity metrics used for embedding-based search. */
enum class SimilarityType {
  /** Backend-dependent default similarity measure. */
  DEFAULT,
  /** Cosine similarity. */
  COSINE,
  /** Dot product similarity. */
  DOT_PRODUCT,
}

/** Defines the operation to apply to multiple embeddings for embedding-based search. */
enum class EmbeddingMatchOperation {
  /** All embeddings must match. Will take effect only when thresholds are provided. */
  AND,
  /** At least one embedding must match. Will take effect only when thresholds are provided. */
  OR,
}

/**
 * Represents a query based on embedding similarity.
 *
 * NOTICE: queryTexts and embeddings should not be set at the same time, and at least one of them
 * should be set.
 *
 * @property queryTexts Optional list of texts to be converted to embeddings for querying.
 * @property embeddings Optional list of pre-computed embeddings for querying.
 * @property similarityType The similarity metric to use for comparison.
 * @property thresholds Optional similarity threshold for each embedding. If set, the document will
 *   be droped if any of the embedding scores is less than its threshold.
 * @property matchOperation The operation to apply to multiple embeddings default to OR.
 */
data class EmbeddingQuery(
  val queryTexts: List<String>? = null,
  val embeddings: List<EmbeddingData>? = null,
  val similarityType: SimilarityType = SimilarityType.DEFAULT,
  val thresholds: List<Double>? = null,
  val matchOperation: EmbeddingMatchOperation = EmbeddingMatchOperation.OR,
) {
  companion object {
    const val KEY_NAME = "embedding_query"
    const val KEY_QUERY_TEXTS = "query_texts"
    const val KEY_SIMILARITY_TYPE = "similarity_type"
    const val KEY_THRESHOLDS = "thresholds"

    fun EmbeddingQuery?.toDebugInfo(): Map<String, Any> =
      if (this == null) {
        mapOf(KEY_NAME to "null")
      } else {
        mapOf(
          KEY_NAME to
            mapOf(
              KEY_QUERY_TEXTS to queryTexts,
              KEY_SIMILARITY_TYPE to similarityType,
              KEY_THRESHOLDS to thresholds,
            )
        )
      }
  }
}

/** Specifies how text matching should be performed. */
enum class TextMatchType {
  /** Matches the exact term or phrase. */
  EXACT,
  /** Matches terms or phrases that start with the given prefix. */
  PREFIX,
}

/**
 * Represents a query based on text matching.
 *
 * @property textMatchExpr The text match expression tree defining the match logic.
 * @property textMatchType The type of text match to perform (e.g., EXACT, PREFIX).
 */
data class TextMatchQuery(val textMatchExpr: TextMatchExpr, val textMatchType: TextMatchType)

/** Defines how search results should be ranked. */
enum class RankingStrategyType {
  /** Rank based only on embedding similarity score. */
  EMBEDDING_ONLY,
  /** Rank based on a combination of embedding similarity and text match scores. */
  EMBEDDING_AND_TEXT_MATCH,
  /** Rank based on text match scores only. */
  TEXT_ONLY,
  /** Rank based on creation time in descending order. */
  CREATION_TIME_DESCENDING,
  /** Rank based on a custom expression. */
  CUSTOM_EXPRESSION,
}

/**
 * Defines the ranking strategy for search results.
 *
 * @property type The type of ranking strategy to apply.
 * @property embeddingWeight Weight for the embedding match score when combining scores.
 * @property textMatchWeight Weight for the text match score when combining scores.
 * @property ascending If true, ranks in ascending order of score; otherwise, descending.
 */
data class RankingStrategy(
  val type: RankingStrategyType = RankingStrategyType.EMBEDDING_AND_TEXT_MATCH,
  val embeddingWeight: Double = 1.0,
  val textMatchWeight: Double = 1.0,
  val ascending: Boolean = false,
) {
  companion object {
    const val KEY_NAME = "ranking_strategy"
    const val KEY_TYPE = "type"
    const val KEY_EMBEDDING_WEIGHT = "embedding_weight"
    const val KEY_TEXT_MATCH_WEIGHT = "text_match_weight"
    const val KEY_ASCENDING = "ascending"

    fun RankingStrategy?.toDebugInfo(): Map<String, Any> =
      if (this == null) {
        mapOf(KEY_NAME to "null")
      } else {
        mapOf(
          KEY_NAME to
            mapOf(
              KEY_TYPE to type,
              KEY_EMBEDDING_WEIGHT to embeddingWeight,
              KEY_TEXT_MATCH_WEIGHT to textMatchWeight,
              KEY_ASCENDING to ascending,
            )
        )
      }
  }
}

/**
 * Represents a search request in the document retrieval process.
 *
 * @param T The type of the [Document] to search for.
 * @property namespace The namespace to search in.
 * @property documentType The type of document to search for.
 * @property maxResultCount The maximum number of results to return.
 * @property embeddingQuery The embedding-based query, if any.
 * @property textMatchQuery The text-match-based query, if any.
 * @property useBothEmbeddingAndTextMatch Whether to use AND operation for embedding and text match
 *   conditions, if false, use OR operation.
 * @property filterClause Filtering conditions to apply during the search.
 * @property rankingStrategy How to rank the results. If it is not set, the AppSearch default
 *   ranking method will be used.
 */
data class SearchRequest<T : Document<T>>(
  val namespace: String,
  val documentType: DocumentType<T>,
  val maxResultCount: Int?,
  val embeddingQuery: EmbeddingQuery?,
  val textMatchQuery: TextMatchQuery?,
  val useBothEmbeddingAndTextMatch: Boolean,
  val filterClause: FilterClause?,
  val rankingStrategy: RankingStrategy?,
  val loggingSource: LoggingSource,
)