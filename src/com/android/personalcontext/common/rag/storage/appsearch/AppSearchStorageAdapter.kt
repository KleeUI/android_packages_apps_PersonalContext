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

package com.android.personalcontext.common.rag.storage.appsearch

import android.util.Log
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.SearchSpec
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategy
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategyType
import com.android.personalcontext.common.rag.agent.retrieve.SearchRequest
import com.android.personalcontext.common.rag.agent.retrieve.SimilarityType
import com.android.personalcontext.common.rag.agent.retrieve.TextMatchType
import com.android.personalcontext.common.rag.document.AppSearchStorageSchemaConfig
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentConfig
import com.android.personalcontext.common.rag.document.DocumentRegistration
import com.android.personalcontext.common.rag.document.StorageSchemaConfig
import com.android.personalcontext.common.rag.shared.AppSearchUtils
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.storage.SearchResultItem
import com.android.personalcontext.common.rag.storage.StorageAdapter
import com.android.personalcontext.common.utils.AppSearchDebugUtils
import java.util.concurrent.atomic.AtomicReference
import java.util.logging.Level
import javax.inject.Inject
import kotlinx.coroutines.guava.await

/**
 * An implementation of [StorageAdapter] that uses AppSearch as the underlying storage.
 */
class AppsearchStorageAdapter
@Inject
internal constructor(
  private val globalSearchSessionFactory: GlobalSearchSessionFactory,
  registrations: Set<@JvmSuppressWildcards DocumentRegistration<*>>,
) : StorageAdapter {

  private val allDocumentSchemaNames: List<String>

  init {
    val appSearchRegistrations =
      registrations.filter {
        it.documentConfig.storageSchemaConfig.storageType ==
          AppSearchStorageSchemaConfig.STORAGE_TYPE
      }

    allDocumentSchemaNames =
      appSearchRegistrations.map {
        (it.documentConfig.storageSchemaConfig as AppSearchStorageSchemaConfig).schemaName
      }.filterNotNull()
  }

  private val globalSearchSessionProvider: GlobalSearchSessionProvider = globalSearchSessionFactory.create()

  override suspend fun save(dataList: List<Any>, storageSchemaConfig: StorageSchemaConfig) {
    throw UnsupportedOperationException("Not implemented")
  }

  override suspend fun get(ids: List<String>, storageSchemaConfig: StorageSchemaConfig): List<Any> {
    throw UnsupportedOperationException("Not implemented")
  }

  override suspend fun <T : Document<T>> getAll(documentConfig: DocumentConfig<T>): List<Any> {
    throw UnsupportedOperationException("Not implemented")
  }

  override suspend fun delete(ids: List<String>, storageSchemaConfig: StorageSchemaConfig) {
    throw UnsupportedOperationException("Not implemented")
  }

  override suspend fun deleteAll(storageSchemaConfig: StorageSchemaConfig) {
    throw UnsupportedOperationException("Not implemented")
  }

  suspend fun getGlobalSearchSession(): GlobalSearchSession {
    return globalSearchSessionProvider.searchSessionFuture.await()
  }

  override suspend fun <T : Document<T>> search(
    documentConfig: DocumentConfig<T>,
    searchRequest: SearchRequest<T>,
  ): List<SearchResultItem> {
    val storageSchemaConfig = documentConfig.storageSchemaConfig
    require(storageSchemaConfig is AppSearchStorageSchemaConfig)

    // Get appsearch session and namespace
    val namespace = storageSchemaConfig.namespace
    val schemaName = storageSchemaConfig.schemaName ?: ""
    val servedProjections = documentConfig.readConverter?.fieldProjections
    val otherDocumentSchemaNames =
      allDocumentSchemaNames.filter { it != storageSchemaConfig.schemaName }

    val hasTextMatch = searchRequest.textMatchQuery != null
    val hasEmbeddingMatch = searchRequest.embeddingQuery != null
    val searchSpec =
      buildSearchSpec(
        namespace,
        searchRequest,
        schemaName,
        servedProjections,
        otherDocumentSchemaNames,
      )
    val searchQuery = buildSearchQuery(namespace, searchRequest)
    Log.d(TAG, "searchSpec: ${AppSearchDebugUtils.toDebugString(searchSpec)}")

    if (storageSchemaConfig.useGlobalSearchSession) {
      return searchWithGlobalSearchSession(
        searchQuery,
        searchSpec,
        hasTextMatch,
        hasEmbeddingMatch,
      )
    }
    throw UnsupportedOperationException("Not implemented")
  }

  private suspend fun searchWithGlobalSearchSession(
    searchQuery: String,
    searchSpec: SearchSpec,
    hasTextMatch: Boolean,
    hasEmbeddingMatch: Boolean,
  ): List<SearchResultItem> {
    val session = getGlobalSearchSession()
    val results =
      try {
        val searchResults = session.search(searchQuery, searchSpec)
        val resultsPage = searchResults.nextPageAsync.await()
        searchResults.close()
        resultsPage
      } catch (e: Throwable) {
        Log.e(TAG, "Failed to search with global search session", e)
        emptyList()
      }
    Log.i(TAG, "results size: ${results.size}")
            val testSearchSpec =
            SearchSpec.Builder()
                .setRankingStrategy(SearchSpec.RANKING_STRATEGY_RELEVANCE_SCORE)
                .setResultCountPerPage(100)
                .addFilterNamespaces("ANDROID_CONTEXT_ENGINE")
                .build()
    return results.map {
      SearchResultItem(
        data = it.genericDocument,
        score = it.rankingSignal,
        textMatchScore =
          if (hasTextMatch) {
            it.informationalRankingSignals[0]
          } else {
            null
          },
        embeddingMatchScores =
          if (hasEmbeddingMatch) {
            it.informationalRankingSignals.subList(1, it.informationalRankingSignals.size)
          } else {
            null
          },
      )
    }
  }

  private fun <T : Document<T>> buildSearchSpec(
    namespace: String,
    searchRequest: SearchRequest<T>,
    schemaName: String,
    servedProjections: List<String>?,
    otherDocumentSchemaNames: List<String>,
  ): SearchSpec {
    val embeddings = searchRequest.embeddingQuery?.embeddings ?: emptyList()
    val maxResultCount = searchRequest.maxResultCount ?: DEFAULT_MAX_RESULT_COUNT
    val textMatchType = searchRequest.textMatchQuery?.textMatchType
    val embeddingMatchType = searchRequest.embeddingQuery?.similarityType
    val rankingStrategy = searchRequest.rankingStrategy

    return SearchSpec.Builder()
      // Default config for all namespaces.
      .addFilterNamespaces(listOf(namespace))
      .setResultCountPerPage(maxResultCount)
      .setListFilterQueryLanguageEnabled(true)
      .setVerbatimSearchEnabled(true)
      .setNumericSearchEnabled(true)
      // Custom text match config.
      .setTextMatchConfig(textMatchType)
      // Custom embedding match config.
      .setEmbeddingMatchConfig(embeddings, embeddingMatchType)
      // Custom ranking strategy.
      .setAdvancedRankingStrategy(embeddings, rankingStrategy)
      // Custom served projections.
      .addServedProjections(schemaName, servedProjections)
      // Custom empty properties for other schemas to reduce latency.
      .addEmptyPropertiesForOtherSchemas(otherDocumentSchemaNames)
      .apply {
        // Specify the source of this search.
        val logTag = searchRequest.loggingSource.logTag
        if (logTag.isNotEmpty()) {
          setSearchSourceLogTag(logTag)
        }
      }
      .build()
  }

  private fun <T : Document<T>> buildSearchQuery(
    namespace: String,
    searchRequest: SearchRequest<T>,
  ): String {
    val textMatchQuery =
      AppsearchDslHandler.buildTextMatchQuery(searchRequest.textMatchQuery?.textMatchExpr)
    Log.i(TAG, "textMatchQuery: $textMatchQuery")
    val embeddingQuery = AppsearchDslHandler.buildEmbeddingQuery(searchRequest.embeddingQuery)
    val filterQuery = AppsearchDslHandler.buildFilterQuery(searchRequest.filterClause)

    val opBetweenTextAndEmbedding =
      if (searchRequest.useBothEmbeddingAndTextMatch) {
        " AND "
      } else {
        " OR "
      }
    val textAndEmbeddingQuery =
      if (textMatchQuery == null && embeddingQuery == null) {
        ""
      } else {
        listOf(textMatchQuery, embeddingQuery)
          .filter { !it.isNullOrBlank() }
          .joinToString(opBetweenTextAndEmbedding, "(", ")")
      }
    val query = listOf(textAndEmbeddingQuery, filterQuery)
      .filter { !it.isNullOrBlank() }
      .joinToString(" AND ")
    Log.i(TAG, "Full search query: $query")
    return query
  }

  // Set text match type and add informational ranking expression.
  //
  // If no text match, set to 0 to keep the same informational ranking expression size.
  private fun SearchSpec.Builder.setTextMatchConfig(
    textMatchType: TextMatchType?
  ): SearchSpec.Builder {
    val searchSpecBuilder =
      if (textMatchType != null) {
        this.addInformationalRankingExpressions("this.relevanceScore()")
      } else {
        // If no text match, set to 0 to keep the same informational ranking expression size.
        this.addInformationalRankingExpressions("0.0")
      }
    return searchSpecBuilder.setTermMatch(
      when (textMatchType) {
        TextMatchType.PREFIX -> SearchSpec.TERM_MATCH_PREFIX
        TextMatchType.EXACT -> SearchSpec.TERM_MATCH_EXACT_ONLY
        else -> SearchSpec.TERM_MATCH_PREFIX
      }
    )
  }

  // Set embedding match type and add informational ranking expression.
  private fun SearchSpec.Builder.setEmbeddingMatchConfig(
    embeddings: List<EmbeddingData>,
    embeddingMatchType: SimilarityType?,
  ): SearchSpec.Builder {
    if (embeddingMatchType == null || embeddings.isEmpty()) {
      return this.addInformationalRankingExpressions("0.0")
    }
    val searchSpecBuilder =
      this.setDefaultEmbeddingSearchMetricType(
        when (embeddingMatchType) {
          SimilarityType.COSINE -> SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_COSINE
          SimilarityType.DOT_PRODUCT -> SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_DOT_PRODUCT
          else -> SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_COSINE
        }
      )
    for ((index, embedding) in embeddings.withIndex()) {
      searchSpecBuilder.addEmbeddingParameters(embedding.toEmbeddingVector())
      searchSpecBuilder.addInformationalRankingExpressions(
        "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter($index)), 0)"
      )
    }
    return searchSpecBuilder
  }

  private fun SearchSpec.Builder.setAdvancedRankingStrategy(
    embeddings: List<EmbeddingData>,
    rankingStrategy: RankingStrategy?,
  ): SearchSpec.Builder {
    if (rankingStrategy == null) {
      // If no ranking strategy is specified, use relevance score as the default ranking strategy.
      return this.setRankingStrategy("this.relevanceScore()")
    }
    val searchSpecBuilder =
      if (rankingStrategy.ascending) {
        this.setOrder(SearchSpec.ORDER_ASCENDING)
      } else {
        this.setOrder(SearchSpec.ORDER_DESCENDING)
      }

    val textMatchWeight = rankingStrategy.textMatchWeight
    val embeddingWeight = rankingStrategy.embeddingWeight
    val embeddingScore = getMaxEmbeddingScoreFormat(embeddings.size)

    return when (rankingStrategy.type) {
      RankingStrategyType.EMBEDDING_AND_TEXT_MATCH ->
        searchSpecBuilder.setRankingStrategy(
          "${embeddingWeight} * " + embeddingScore + " + ${textMatchWeight} * this.relevanceScore()"
        )
      RankingStrategyType.EMBEDDING_ONLY ->
        if (embeddings.isNotEmpty()) {
          searchSpecBuilder.setRankingStrategy(embeddingScore)
        } else {
          searchSpecBuilder
        }
      RankingStrategyType.TEXT_ONLY -> searchSpecBuilder.setRankingStrategy("this.relevanceScore()")
      RankingStrategyType.CREATION_TIME_DESCENDING ->
        searchSpecBuilder.setRankingStrategy("this.creationTimestamp()")
      else -> searchSpecBuilder
    }
  }

  private fun SearchSpec.Builder.addServedProjections(
    schemaName: String,
    servedProjections: List<String>?,
  ): SearchSpec.Builder = servedProjections?.let { this.addProjection(schemaName, it) } ?: this

  private fun SearchSpec.Builder.addEmptyPropertiesForOtherSchemas(
    otherDocumentSchemaNames: List<String>
  ): SearchSpec.Builder {
    val searchSpecBuilder = this
    for (otherSchemaName in otherDocumentSchemaNames) {
      searchSpecBuilder.addFilterProperties(otherSchemaName, emptyList())
    }
    return searchSpecBuilder
  }

  private fun getMaxEmbeddingScoreFormat(embeddingSize: Int): String {
    if (embeddingSize == 0) {
      return "0.0"
    }
    if (embeddingSize > 1) {
      return (0 until embeddingSize).joinToString(" , ", "max(", ")") {
        "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter($it)), 0)"
      }
    } else {
      // If there is only one embedding, max(max()) will cause error.
      return "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter(0)), 0)"
    }
  }

  companion object {
    private const val DEFAULT_MAX_RESULT_COUNT = 100

    private const val TAG = "AppsearchStorageAdapter"
  }
}