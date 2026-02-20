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

package com.android.personalcontext.common.rag.agent

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.SearchRequest
import com.android.personalcontext.common.rag.agent.retrieve.refinement.RefinementStep
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.shared.EmbeddingData

/**
 * Encapsulates a request to retrieve documents.
 *
 * @param T The type of the [Document] to retrieve.
 * @property searchRequest The search request to perform the initial search.
 * @property refinementSteps A list of post-search refinement steps to apply to the retrieved
 *   documents.
 * @property traceTags A list of trace tags for logging and tracing.
 */
data class RetrieveRequest<T : Document<T>>(
  /** The search request to embedding query and perform search. */
  val searchRequest: SearchRequest<T>,

  /** The post-search refinement steps to apply to the retrieved documents. */
  val refinementSteps: List<RefinementStep<T>>,

  /** trace tags for logging and tracing. */
  val traceTags: List<String>,
)

/**
 * Encapsulates the response from a retrieve operation.
 *
 * @param T The type of the [Document] that was retrieved.
 * @property documents A list of [ScoredDocument]s that match the retrieve request.
 */
data class RetrieveResponse<T : Document<T>>(val documents: List<ScoredDocument<T>>)

/** An agent that can retrieve documents based on a [RetrieveRequest]. */
interface DocumentRetriever {
  /**
   * Performs a standard retrieval operation, which typically includes:
   * 1. Query Embedding
   * 2. Search
   * 3. Refinements on the search results, eg. filtering, ranking, etc.
   *
   * @param request The [RetrieveRequest] specifying what to retrieve.
   * @param loggingSource The [LoggingSource] used to identify the caller.
   * @return A [RetrieveResponse] containing the retrieved documents.
   */
  suspend fun <T : Document<T>> retrieve(
    request: RetrieveRequest<T>,
    loggingSource: LoggingSource = NullLoggingSource,
  ): RetrieveResponse<T>

  /**
   * Generates embedding data for a given query string.
   *
   * @param queries The query string.
   * @param loggingSource The [LoggingSource] used to identify the caller.
   * @return The list of [EmbeddingData] for given queries.
   */
  suspend fun generateQueryEmbedding(
    queries: List<String>,
    loggingSource: LoggingSource = NullLoggingSource,
  ): List<EmbeddingData>

  /**
   * Searches for documents based on a [SearchRequest].
   *
   * @param searchSpec The [SearchRequest] specifying the search criteria.
   * @param loggingSource The [LoggingSource] used to identify the caller.
   * @return A list of [ScoredDocument]s that match the search criteria.
   */
  suspend fun <T : Document<T>> search(
    searchSpec: SearchRequest<T>,
    loggingSource: LoggingSource = NullLoggingSource,
  ): List<ScoredDocument<T>>

  /**
   * Refines a list of [ScoredDocument]s using a series of [RefinementStep]s.
   *
   * @param scoredDocuments The initial list of [ScoredDocument]s.
   * @param refinementSteps The list of [RefinementStep]s to apply.
   * @param loggingSource The [LoggingSource] used to identify the caller.
   * @return The refined list of [ScoredDocument]s.
   */
  suspend fun <T : Document<T>> refineScoredDocuments(
    scoredDocuments: List<ScoredDocument<T>>,
    refinementSteps: List<RefinementStep<T>>,
    loggingSource: LoggingSource = NullLoggingSource,
  ): List<ScoredDocument<T>>
}