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

package com.android.personalcontext.common.rag.agent.retrieve

import com.android.personalcontext.common.rag.agent.LoggingSource
import com.android.personalcontext.common.rag.agent.NullLoggingSource
import com.android.personalcontext.common.rag.agent.retrieve.dsl.FilterClause
import com.android.personalcontext.common.rag.agent.retrieve.dsl.FilterDslContext
import com.android.personalcontext.common.rag.agent.retrieve.dsl.TextMatchDslContext
import com.android.personalcontext.common.rag.agent.retrieve.dsl.TextMatchExpr
import com.android.personalcontext.common.rag.agent.retrieve.dsl.condition
import com.android.personalcontext.common.rag.agent.retrieve.dsl.textMatchTo
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.common.rag.shared.EmbeddingData

/**
 * Creates a [SearchRequestBuilder] for the given [DocumentType].
 *
 * @param documentType The type of document to search for.
 * @return A [SearchRequestBuilder] instance.
 */
fun <T : Document<T>> search(documentType: DocumentType<T>): SearchRequestBuilder<T> {
  return SearchRequestBuilder(documentType)
}

/**
 * A builder for creating [SearchRequest] instances using a fluent API.
 *
 * @param T The type of the [Document] to search for.
 * @property documentType The type of document to search for.
 */
class SearchRequestBuilder<T : Document<T>>(private val documentType: DocumentType<T>) {
  private var namespace: String = ""
  private var maxResultCount: Int? = null
  private var embeddingQuery: EmbeddingQuery? = null
  private var textMatchQuery: TextMatchQuery? = null
  private var filterClause: FilterClause? = null
  private var rankingStrategy: RankingStrategy? = null
  private var useBothEmbeddingAndTextMatch: Boolean = false
  private var loggingSource: LoggingSource = NullLoggingSource

  /**
   * Sets the namespace for the search.
   *
   * @param namespace The namespace to search in.
   */
  fun inNamespace(namespace: String): SearchRequestBuilder<T> {
    this.namespace = namespace
    return this
  }

  /**
   * Adds an embedding similarity condition based on pre-computed embeddings.
   *
   * @param embeddings A list of [EmbeddingData] to compare against.
   * @param similarityType The similarity metric to use.
   * @param thresholds Optional similarity thresholds.
   */
  fun similarToEmbeddings(
    embeddings: List<EmbeddingData>,
    similarityType: SimilarityType,
    thresholds: List<Double>? = null,
  ): SearchRequestBuilder<T> {
    embeddingQuery =
      EmbeddingQuery(
        embeddings = embeddings,
        similarityType = similarityType,
        thresholds = thresholds,
      )
    return this
  }

  /**
   * Adds an embedding similarity condition based on query texts. The query texts will be converted
   * to embeddings before comparison.
   *
   * @param queries A list of query strings.
   * @param similarityType The similarity metric to use.
   * @param thresholds Optional similarity thresholds.
   */
  fun similarToQueries(
    queries: List<String>,
    similarityType: SimilarityType,
    thresholds: List<Double>? = null,
  ): SearchRequestBuilder<T> {
    embeddingQuery =
      EmbeddingQuery(queryTexts = queries, similarityType = similarityType, thresholds = thresholds)
    return this
  }

  /**
   * Adds a full-text match condition.
   *
   * @param textMatchType The type of text match (e.g., EXACT, PREFIX).
   * @param textMatchExprBuilder A lambda to build the [TextMatchExpr].
   */
  fun matchTexts(
    textMatchType: TextMatchType,
    textMatchExprBuilder: TextMatchDslContext.() -> TextMatchExpr,
  ): SearchRequestBuilder<T> {
    val textMatchExpr = textMatchTo(textMatchExprBuilder)
    textMatchQuery = TextMatchQuery(textMatchExpr = textMatchExpr, textMatchType)
    return this
  }

  fun useBothEmbeddingAndTextMatch(): SearchRequestBuilder<T> {
    this.useBothEmbeddingAndTextMatch = true
    return this
  }

  fun useEitherEmbeddingOrTextMatch(): SearchRequestBuilder<T> {
    this.useBothEmbeddingAndTextMatch = false
    return this
  }

  /**
   * Adds a filter clause to the search request.
   *
   * @param filterBuilder A lambda to build the [FilterClause].
   */
  fun where(filterBuilder: FilterDslContext.() -> FilterClause): SearchRequestBuilder<T> {
    filterClause = condition(filterBuilder)
    return this
  }

  /**
   * Sets the ranking strategy for the search results.
   *
   * @param rankStrategy The [RankingStrategy] to use.
   */
  fun orderBy(rankStrategy: RankingStrategy): SearchRequestBuilder<T> {
    rankingStrategy = rankStrategy
    return this
  }

  /**
   * Sets the maximum number of results to return.
   *
   * @param count The maximum number of results.
   */
  fun limit(count: Int): SearchRequestBuilder<T> {
    maxResultCount = count
    return this
  }

  /**
   * Sets the logging source for the search request.
   *
   * @param loggingSource The [LoggingSource] to use.
   */
  fun withLoggingSource(loggingSource: LoggingSource): SearchRequestBuilder<T> {
    this.loggingSource = loggingSource
    return this
  }

  /**
   * Builds the [SearchRequest] instance.
   *
   * @return The configured [SearchRequest].
   */
  fun build(): SearchRequest<T> {
    if (useBothEmbeddingAndTextMatch) {
      require(embeddingQuery != null && textMatchQuery != null) {
        "Both embedding and text match should be set when useBothEmbeddingAndTextMatch is true."
      }
    }
    return SearchRequest(
      namespace = namespace,
      documentType = documentType,
      maxResultCount = maxResultCount,
      embeddingQuery = embeddingQuery,
      textMatchQuery = textMatchQuery,
      useBothEmbeddingAndTextMatch = useBothEmbeddingAndTextMatch,
      filterClause = filterClause,
      rankingStrategy = rankingStrategy,
      loggingSource = loggingSource,
    )
  }
}