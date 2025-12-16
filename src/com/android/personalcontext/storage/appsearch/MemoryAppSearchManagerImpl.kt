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

package com.android.personalcontext.storage.appsearch

import android.os.Trace
import android.util.Log
import androidx.appsearch.app.AppSearchSession
import androidx.appsearch.app.GenericDocument
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.SearchResult
import androidx.appsearch.app.SearchSpec
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.search.EntityResultData
import com.android.personalcontext.search.MemoryResult
import com.android.personalcontext.systrace.SysTraceConstants
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.guava.await

@Singleton
class MemoryAppSearchManagerImpl
@Inject
internal constructor(
    private val idGenerator: UuidGenerator<String>,
    private val appSearchSessionProvider: AppSearchSessionProvider,
) : MemoryAppSearchManager {
    override suspend fun searchOnMemory(
        query: String?,
        queryEmbedding: EmbeddingData?,
        querySpec: TwoStepSearchQuerySpec,
    ): List<MemoryResult> {
        // TODO: Implement
        return emptyList()
    }

    override suspend fun searchOnEntity(
        query: String?,
        queryEmbedding: EmbeddingData?,
        relatedMemoryIds: List<String>,
        querySpec: TwoStepSearchQuerySpec,
    ): List<EntityResultData> {
        // TODO: Implement
        return emptyList()
    }

    override suspend fun entityTextMatchWithFilters(
        query: List<String>?,
        querySpec: EntityTextMatchQuerySpec,
    ): List<GenericDocument> {
        // Build the search query string for text match. If matchAllQueries is true, the query
        // string
        // will be like: "(query_1) AND (query_2)", otherwise it will be like: "(query_1) OR
        // (query_2)".
        val searchQueryForTextMatch =
            getSearchQueryForTextMatch(query, querySpec.matchAllQueries, querySpec.attributeNames)

        // TODO: Add support for source data sources filter by querySpec.sourceDataSources

        // TODO: Add support for time range filter by querySpec.timeRange

        // Build the search query string for filtering. If null, no filter will be applied.
        val searchQuery = listOfNotNull(searchQueryForTextMatch).joinToString(" AND ")
        Log.i(TAG, "SearchQuery: $searchQuery")

        val searchSpec = getSearchSpec(searchQueryForTextMatch, listOf(NAMESPACE), querySpec)
        val appSearchSession = getAppSearchSession()
        val results: List<SearchResult> = searchWithTrace(appSearchSession, searchQuery, searchSpec)
        return results.map { it.genericDocument }
    }

    override suspend fun publishEntities(entities: List<GenericDocument>) {
        val appSearchSession = appSearchSessionProvider.getAppSearchSession()
        val putDocumentsRequestBuilder = PutDocumentsRequest.Builder()
        for (entity in entities) {
            putDocumentsRequestBuilder.addDocuments(entity)
        }
        appSearchSession.putAsync(putDocumentsRequestBuilder.build()).await()
    }

    private suspend fun searchWithTrace(
        appSearchSession: AppSearchSession,
        searchQuery: String,
        searchSpec: SearchSpec,
    ): List<SearchResult> {
        Trace.beginAsyncSection(
            SysTraceConstants.APPSEARCH_QUERY_LABEL,
            SysTraceConstants.APPSEARCH_QUERY_COOKIE,
        )
        val results =
            try {
                val searchResults = appSearchSession.search(searchQuery, searchSpec)
                val resultsPage = searchResults.nextPageAsync.await()
                searchResults.close()
                resultsPage
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to search with query: $searchQuery", e)
                emptyList()
            }
        Log.i("MemoryAppSearchManagerImpl", "Found ${results?.size} entities")
        Trace.endAsyncSection(
            SysTraceConstants.APPSEARCH_QUERY_LABEL,
            SysTraceConstants.APPSEARCH_QUERY_COOKIE,
        )
        return results
    }

    private fun getSearchSpec(
        query: String?,
        nameSpaces: List<String>,
        querySpec: EntityTextMatchQuerySpec,
        filterProperties: List<Pair<String, List<String>>>? = null,
    ): SearchSpec {
        val querySpecToBuildSearchSpec =
            QuerySpec(
                maxResultNumber = querySpec.maxResultNumber,
                servedProjections = querySpec.servedProjections,
                filterProperties = filterProperties,
            )
        if (query == null) {
            return getSearchSpecRankingByTime(nameSpaces, querySpecToBuildSearchSpec)
        } else {
            return getSearchSpecTextOnly(nameSpaces, querySpecToBuildSearchSpec)
        }
    }

    /** Gets appSearchSession, if it's not initialized, create it. */
    private suspend fun getAppSearchSession(): AppSearchSession =
        appSearchSessionProvider.getAppSearchSession()

    /**
     * Gets the search query string for filtering by verbatim match. If null, no filter will be
     * applied. The query string will be like: "(fieldName: (\"query_1\" OR \"query_2\"))"
     */
    private fun getSearchQueryForVerbatimMatch(
        queryStrings: List<String>?,
        fieldName: String,
    ): String? {
        if (queryStrings.isNullOrEmpty()) {
            return null
        }
        return queryStrings.map { "\"${it}\"" }.joinToString(" OR ", "($fieldName: (", "))")
    }

    private fun getSearchQueryForNumericMatch(
        range: Pair<Long?, Long?>?,
        fieldName: String,
    ): String? {
        if (range == null) {
            return null
        }
        val queryStrings = mutableListOf<String>()
        if (range.first != null) {
            queryStrings.add("($fieldName >= ${range.first})")
        }
        if (range.second != null) {
            queryStrings.add("($fieldName <= ${range.second})")
        }
        return queryStrings.joinToString(" AND ", "(", ")").ifEmpty { null }
    }

    private fun getSearchQueryForTextMatch(
        query: List<String>?,
        matchAllQueries: Boolean = false,
        attributeNames: List<String>? = null,
    ): String? {
        if (query.isNullOrEmpty()) {
            return null
        }
        val operator =
            if (matchAllQueries) {
                " AND "
            } else {
                " OR "
            }
        return query
            .map {
                if (attributeNames != null) {
                    attributeNames
                        .map { attributeName -> "($attributeName:$it)" }
                        .joinToString(" OR ")
                } else {
                    "($it)"
                }
            }
            .joinToString(operator, "(", ")")
    }

    private fun getMaxResultCount(querySpec: QuerySpec): Int {
        val maxResultNumber = querySpec.maxResultNumber
        Log.i(TAG, "maxResultNumber: $maxResultNumber")
        return maxResultNumber ?: MAX_SEARCH_RESULT_COUNT
    }

    private fun getSearchSpecRankingByTime(
        namespaces: List<String>,
        querySpec: QuerySpec = QuerySpec(),
    ): SearchSpec {
        val searchSpecBuilder =
            SearchSpec.Builder()
                .addFilterNamespaces(namespaces)
                .setResultCountPerPage(getMaxResultCount(querySpec))
                .setListFilterQueryLanguageEnabled(true)
                .setTermMatch(SearchSpec.TERM_MATCH_PREFIX)
                .setVerbatimSearchEnabled(true)
                .setRankingStrategy("this.creationTimestamp()")
                .setNumericSearchEnabled(true)
                // Text match score.
                .addInformationalRankingExpressions("0.0")
                // Embedding match score, set to 0 to keep the same informational ranking expression
                // size.
                .addInformationalRankingExpressions("0.0")
        return addFiltersOnFields(searchSpecBuilder, querySpec).build()
    }

    private fun getSearchSpecTextOnly(
        namespaces: List<String>,
        querySpec: QuerySpec = QuerySpec(),
    ): SearchSpec {
        val searchSpecBuilder =
            SearchSpec.Builder()
                .addFilterNamespaces(namespaces)
                .setResultCountPerPage(getMaxResultCount(querySpec))
                .setListFilterQueryLanguageEnabled(true)
                .setTermMatch(SearchSpec.TERM_MATCH_PREFIX)
                .setVerbatimSearchEnabled(true)
                .setRankingStrategy("this.relevanceScore()")
                .setNumericSearchEnabled(true)
                // Text match score.
                .addInformationalRankingExpressions("this.relevanceScore()")
                // Embedding match score, set to 0 to keep the same informational ranking expression
                // size.
                .addInformationalRankingExpressions("0.0")
        return addFiltersOnFields(searchSpecBuilder, querySpec).build()
    }

    /**
     * Adds filters on fields to the search spec.
     *
     * @param searchSpecBuilder the search spec builder to add filters on fields
     * @param querySpec the query spec to get the filters from
     * @return the search spec builder with filters on fields
     */
    private fun addFiltersOnFields(
        searchSpecBuilder: SearchSpec.Builder,
        querySpec: QuerySpec,
    ): SearchSpec.Builder {
        if (querySpec.servedProjections != null) {
            Log.i(TAG, "servedProjections: ${querySpec.servedProjections}")
            for ((schemaName, fieldsToServe) in querySpec.servedProjections) {
                searchSpecBuilder.addProjection(schemaName, fieldsToServe)
            }
        }
        Log.i(TAG, "filterProperties: ${querySpec.filterProperties}")
        if (querySpec.filterProperties != null) {
            for ((schemaName, propertiesToFilter) in querySpec.filterProperties) {
                searchSpecBuilder.addFilterProperties(schemaName, propertiesToFilter)
            }
        }
        return searchSpecBuilder
    }

    private companion object {
        const val TAG = "MemoryAppSearchManagerImpl"
        const val MAX_SEARCH_RESULT_COUNT = 100
        const val NAMESPACE = "ANDROID_CONTEXT_ENGINE"
    }
}
