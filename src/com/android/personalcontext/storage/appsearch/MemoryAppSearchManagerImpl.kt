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
import androidx.appsearch.app.Features
import androidx.appsearch.app.GenericDocument
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.SearchResult
import androidx.appsearch.app.SearchSpec
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.utils.AppSearchDebugUtils
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.search.EntityResultData
import com.android.personalcontext.search.MemoryResult
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.android.personalcontext.storage.common.MemoryConverter.toData
import com.android.personalcontext.storage.common.MemoryConverter.toWrapperDocument
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.common.MemoryWrapperData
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

    override suspend fun getAll(fillEmbeddings: Boolean): List<MemoryWrapperDocument> {
        val appSearchSession = getAppSearchSession()
        val memories =
            if (fillEmbeddings) {
                AppSearchUtils.getAllTyped<MemoryDocument>(
                    appSearchSession,
                    namespace = MemoryDocument.NAMESPACE,
                )
            } else {
                // Only fetch displayable fields, exclude embeddings.
                AppSearchUtils.getAll(
                        appSearchSession,
                        namespace = MemoryDocument.NAMESPACE,
                        projections = MemoryDocument.FIELDS_TO_SERVE,
                        schemaName = MemoryDocument.SCHEMA_NAME,
                    )
                    .map { it.toDocumentClass(MemoryDocument::class.java) }
            }
        if (!fillEmbeddings) {
            // MemoryDocument already has entity data but without embeddings.
            return memories.map { memory -> memory.toWrapperDocument() }
        }

        // 1. Collect all entity IDs bridged by the fetched memories
        val allEntityIds = memories.mapNotNull { it.entityIds }.flatten().distinct()

        // 2. Fetch the MemoryEntityDocuments
        val memoryEntitiesByMemoryIds =
            AppSearchUtils.getAllTyped<MemoryEntityDocument>(
                    appSearchSession,
                    namespace = MemoryEntityDocument.NAMESPACE,
                )
                .groupBy { it.parentMemoryId }

        // 3. Fetch the specific entities from ANDROID_CONTEXT_ENGINE
        val aceEntities =
            if (allEntityIds.isNotEmpty()) {
                AppSearchUtils.getByIds(
                    appSearchSession,
                    allEntityIds,
                    Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                )
            } else {
                emptyList()
            }

        // 3. Map the entities back to their parent MemoryDocument based on the ID lists
        val aceEntityMap = aceEntities.associateBy { it.id }

        return memories.map { memory ->
            val memoryEntityDocuments = memoryEntitiesByMemoryIds[memory.id] ?: emptyList()
            val aceEntityDocuments =
                memory.entityIds?.mapNotNull { aceEntityMap[it] } ?: emptyList()
            MemoryWrapperDocument(
                memoryDocument = memory,
                memoryEntityDocuments = memoryEntityDocuments,
                aceEntityDocuments = aceEntityDocuments,
            )
        }
    }

    override suspend fun getAllMemoryMetadata(): List<MemoryMetadata> {
        val appSearchSession = getAppSearchSession()
        return AppSearchUtils.getAll(
                appSearchSession,
                namespace = MemoryDocument.NAMESPACE,
                projections =
                    listOf(
                        "sourceDataIds",
                        "sourceDataHashes",
                        "sourceNamespace",
                        "memoryInfoBytes",
                        "servingState",
                    ),
                schemaName = MemoryDocument.SCHEMA_NAME,
            )
            .map {
                MemoryDocument(
                        id = it.id,
                        sourceDataIds = it.getPropertyStringArray("sourceDataIds")?.toList(),
                        sourceDataHashes = it.getPropertyLongArray("sourceDataHashes")?.toList(),
                        sourceNamespace = it.getPropertyString("sourceNamespace"),
                        memoryInfoBytes = it.getPropertyBytes("memoryInfoBytes"),
                        servingState = it.getPropertyStringArray("servingState")?.toList(),
                    )
                    .getMemoryMetadata()
            }
    }

    override suspend fun getAllMemoryEntityMetadata(): List<MemoryEntityData> {
        val appSearchSession = getAppSearchSession()
        return AppSearchUtils.getAll(
                appSearchSession,
                namespace = MemoryEntityDocument.NAMESPACE,
                projections = listOf(MemoryEntityDocument.PARENT_MEMORY_ID_FIELD),
                schemaName = MemoryEntityDocument.SCHEMA_NAME,
            )
            .map {
                MemoryEntityData(
                    id = it.id,
                    parentMemoryId =
                        it.getPropertyString(MemoryEntityDocument.PARENT_MEMORY_ID_FIELD) ?: "",
                )
            }
    }

    override suspend fun getById(id: String): MemoryWrapperDocument? {
        val appSearchSession = getAppSearchSession()
        val memory =
            getByIdsTypedWithTrace<MemoryDocument>(
                    appSearchSession,
                    listOf(id),
                    MemoryDocument.NAMESPACE,
                )
                .firstOrNull() ?: return null

        val memoryEntityIds = memory.entityIds ?: emptyList()
        val memoryEntities =
            getByIdsTypedWithTrace<MemoryEntityDocument>(
                appSearchSession,
                memoryEntityIds,
                MemoryEntityDocument.NAMESPACE,
            )

        val aceEntities =
            getByIdsTypedWithTrace<GenericDocument>(
                appSearchSession,
                memoryEntityIds,
                Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
            )

        return MemoryWrapperDocument(memory, memoryEntities, aceEntities)
    }

    override suspend fun getByIdV2(id: String): MemoryWrapperData? {
        return getById(id)?.toData()
    }

    override suspend fun insertMemory(memoryWrapperDocument: MemoryWrapperDocument) {
        val originalMemoryDocument = memoryWrapperDocument.memoryDocument

        // 1. Delete any existing memory with the same ID and associated entities.
        if (originalMemoryDocument.id.isNotEmpty()) {
            deleteMemory(listOf(originalMemoryDocument.id))
        }

        // 2. Establish common identity and context for the memory and its children
        val parentId = originalMemoryDocument.id.ifEmpty { idGenerator.randomUUID() }
        val sourceNamespace = originalMemoryDocument.sourceNamespace

        // 3. Process Memory Entities: Fill in IDs and link back to the parent memory
        val memoryEntityDocuments =
            memoryWrapperDocument.memoryEntityDocuments.map { entity ->
                entity.copy(
                    id = entity.id.ifEmpty { idGenerator.randomUUID() },
                    parentMemoryId = parentId,
                    sourceNamespace = sourceNamespace,
                    memoryQualifiedId = MemoryEntityDocument.createQualifiedId(parentId),
                )
            }

        // 4. Process ACE Entities: Ensure they have IDs and reside in the correct ACE namespace
        val aceEntityDocuments =
            memoryWrapperDocument.aceEntityDocuments.map { doc ->
                if (
                    doc.id.isEmpty() ||
                        doc.namespace != Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME
                ) {
                    GenericDocument.Builder<GenericDocument.Builder<*>>(doc)
                        .setId(doc.id.ifEmpty { idGenerator.randomUUID() })
                        .setNamespace(Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME)
                        .build()
                } else {
                    doc
                }
            }

        // 5. The MemoryDocument acts as the associative bridge, tracking all child entity IDs
        val memoryDocument =
            originalMemoryDocument.copy(
                id = parentId,
                entityIds = memoryEntityDocuments.map { it.id } + aceEntityDocuments.map { it.id },
            )

        // 6. Persist
        val putRequest =
            PutDocumentsRequest.Builder()
                .addDocuments(memoryDocument)
                .addDocuments(memoryEntityDocuments)
                .addGenericDocuments(aceEntityDocuments)
                .build()

        insertWithTrace(getAppSearchSession(), putRequest)
    }

    override suspend fun deleteMemory(memoryIds: List<String>) {
        val appSearchSession = getAppSearchSession()

        // 1. Fetch memories to find which entities they bridge
        val memories =
            getByIdsTypedWithTrace<MemoryDocument>(
                appSearchSession,
                memoryIds,
                MemoryDocument.NAMESPACE,
            )

        val entityIdsToDelete = memories.mapNotNull { it.entityIds }.flatten().toSet().toList()
        Log.i(
            TAG,
            "Deleting ${memoryIds.size} memories and ${entityIdsToDelete.size} associated entities",
        )

        // 2. Delete the Memories
        AppSearchUtils.deleteByIds(appSearchSession, MemoryDocument.NAMESPACE, memoryIds)

        // 3. Delete the actual pure entities
        if (entityIdsToDelete.isNotEmpty()) {
            // MemoryEntityDocuments
            deleteEntityByEntityIDs(entityIdsToDelete)
            // AceEntityDocuments
            AppSearchUtils.deleteByIds(
                appSearchSession,
                Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                entityIdsToDelete,
            )
        }
    }

    override suspend fun deleteEntityByEntityIDs(entityIds: List<String>) {
        val appSearchSession = getAppSearchSession()
        AppSearchUtils.deleteByIds(appSearchSession, MemoryEntityDocument.NAMESPACE, entityIds)
    }

    override suspend fun deleteAll() {
        val appSearchSession = getAppSearchSession()
        appSearchSession
            .removeAsync(
                "",
                getSearchSpecTextOnly(
                    listOf(MemoryDocument.NAMESPACE, MemoryEntityDocument.NAMESPACE)
                ),
            )
            .await()
        Log.i(TAG, "Removed all data from AppSearch")
    }

    /**
     * Deletes MemoryDocuments and their associated documents based on a specific generationTag.
     *
     * @param generationTag The tag to filter MemoryDocuments by.
     */
    override suspend fun deleteMemoryByGenerationTag(generationTag: String) {
        val appSearchSession = getAppSearchSession()

        // Check if VERBATIM_SEARCH is supported
        if (!appSearchSession.features.isFeatureSupported(Features.VERBATIM_SEARCH)) {
            Log.e(
                TAG,
                "VERBATIM_SEARCH feature is not supported by the current AppSearch backend. Cannot delete by tag.",
            )
            return
        }

        val query = "memoryGenerationTag:\"$generationTag\""
        val searchSpec =
            SearchSpec.Builder()
                .addFilterNamespaces(MemoryDocument.NAMESPACE)
                .addProjection(
                    MemoryDocument.SCHEMA_NAME,
                    listOf("id", MemoryDocument.ENTITY_IDS_FIELD),
                )
                .setVerbatimSearchEnabled(true)
                .build()

        val memoryIdsToDelete = mutableListOf<String>()
        val entityIdsToDelete = mutableSetOf<String>()

        try {
            appSearchSession.search(query, searchSpec).use { searchResults ->
                var page = searchResults.nextPageAsync.await()
                while (page.isNotEmpty()) {
                    for (result in page) {
                        val doc = result.genericDocument
                        memoryIdsToDelete.add(doc.id)
                        // Collect all entity IDs directly from the search result
                        doc.getPropertyStringArray(MemoryDocument.ENTITY_IDS_FIELD)?.let {
                            entityIdsToDelete.addAll(it)
                        }
                    }
                    page = searchResults.nextPageAsync.await()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error searching for documents to delete", e)
            return
        }

        if (memoryIdsToDelete.isEmpty()) {
            Log.w(TAG, "No memories found with memoryGenerationTag: $generationTag")
            return
        }

        Log.i(TAG, "Found ${memoryIdsToDelete.size} memories to delete with tag: $generationTag")

        // 1. Delete the MemoryDocuments
        AppSearchUtils.deleteByIds(appSearchSession, MemoryDocument.NAMESPACE, memoryIdsToDelete)

        // 2. Delete all associated entities (both MemoryEntity and ACE documents)
        if (entityIdsToDelete.isNotEmpty()) {
            val entityIdList = entityIdsToDelete.toList()
            // MemoryEntityDocuments
            deleteEntityByEntityIDs(entityIdList)
            // AceEntityDocuments
            AppSearchUtils.deleteByIds(
                appSearchSession,
                Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                entityIdList,
            )
        }

        Log.i(
            TAG,
            "Finished deleting ${memoryIdsToDelete.size} memories and ${entityIdsToDelete.size} associated entities with tag: $generationTag",
        )
    }

    private suspend inline fun <reified T> getByIdsTypedWithTrace(
        appSearchSession: AppSearchSession,
        ids: List<String>,
        namespace: String,
    ): List<T> {
        Trace.beginAsyncSection(
            SysTraceConstants.APPSEARCH_QUERY_LABEL,
            SysTraceConstants.APPSEARCH_QUERY_COOKIE,
        )
        val results = AppSearchUtils.getByIdsTyped<T>(appSearchSession, ids, namespace)
        Trace.endAsyncSection(
            SysTraceConstants.APPSEARCH_QUERY_LABEL,
            SysTraceConstants.APPSEARCH_QUERY_COOKIE,
        )
        return results
    }

    override suspend fun updateMemoryMetadata(
        id: String,
        toUpdatedMemoryMetadata: (MemoryDocument) -> MemoryMetadata,
    ) {
        val appSearchSession = getAppSearchSession()
        val memoryDocument =
            getByIdsTypedWithTrace<MemoryDocument>(
                    appSearchSession,
                    listOf(id),
                    MemoryDocument.NAMESPACE,
                )
                .firstOrNull() ?: return
        val updatedMemoryMetadata = toUpdatedMemoryMetadata(memoryDocument)
        val updatedMemoryDocument =
            memoryDocument.copy(
                servingState = updatedMemoryMetadata.servingState.map { it.name },
                memoryInfoBytes = updatedMemoryMetadata.toMemoryInfo().toByteArray(),
            )
        val putRequest = PutDocumentsRequest.Builder().addDocuments(updatedMemoryDocument).build()
        insertWithTrace(appSearchSession, putRequest)
    }

    private suspend fun insertWithTrace(
        appSearchSession: AppSearchSession,
        putRequest: PutDocumentsRequest,
    ) {
        Trace.beginAsyncSection(
            SysTraceConstants.APPSEARCH_PUT_DOC_LABEL,
            SysTraceConstants.APPSEARCH_PUT_DOC_COOKIE,
        )
        val result = appSearchSession.putAsync(putRequest).await()
        if (result.failures.isNotEmpty()) {
            Log.e(TAG, String.format("Failed to put documents to AppSearch: %s", result.failures))
        } else {
            Log.i(TAG, "Successfully put documents to AppSearch")
        }
        Trace.endAsyncSection(
            SysTraceConstants.APPSEARCH_PUT_DOC_LABEL,
            SysTraceConstants.APPSEARCH_PUT_DOC_COOKIE,
        )
    }

    override suspend fun searchOnMemory(
        query: String?,
        queryEmbedding: EmbeddingData?,
        querySpec: TwoStepSearchQuerySpec,
    ): List<MemoryResult> {
        Log.d(
            TAG,
            "searchOnMemory: query: $query, queryEmbedding: $queryEmbedding, querySpec: $querySpec",
        )

        val memoryNamespace = listOf(NAMESPACE)
        val appSearchSession = getGlobalSearchSession()
        val embeddingThreshold = querySpec.embeddingThreshold

        val searchMemorySpec =
            getSearchSpec(
                query,
                queryEmbedding,
                memoryNamespace,
                querySpec,
                null,
                querySpec.maxMemoryNumber,
            )

        // Build the search query string for text and embedding. If null, no filter will be applied.
        val searchQueryStringForTextAndEmbedding =
            getSearchQueryForTextAndEmbedding(query, queryEmbedding, embeddingThreshold)

        // TODO: Implement L0 data types filter

        // TODO: Filter by time range

        // Build the search query for MemoryDocument.
        val searchMemoryQuery =
            listOfNotNull(searchQueryStringForTextAndEmbedding).joinToString(" AND ")
        Log.d(TAG, "SearchMemoryQuery: $searchMemoryQuery")

        // Search for MemoryDocument and get the top k results.
        val memoryResults = searchWithTrace(appSearchSession, searchMemoryQuery, searchMemorySpec)
        val memoryResultList =
            memoryResults.take(querySpec.maxMemoryNumber).map {
                Log.d(TAG, "matchInfos: ${it.matchInfos}")
                MemoryResult(
                    l1Data = L1AppSearchData(it.getGenericDocument()),
                    // TODO: fillEmbeddings
                    score = it.rankingSignal,
                    textMatchScore = it.informationalRankingSignals[0],
                    embeddingMatchScore = it.informationalRankingSignals[1],
                )
            }

        Log.d(
            TAG,
            "memoryResultList: size: ${memoryResultList.size} \n" +
                memoryResultList.take(10).map { it.toDebugString() }.joinToString("\n"),
        )
        return memoryResultList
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
        val appSearchSession = getGlobalSearchSession()
        val results: List<SearchResult> = searchWithTrace(appSearchSession, searchQuery, searchSpec)
        return results.map { it.genericDocument }
    }

    private fun getSearchSpec(
        query: String?,
        queryEmbedding: EmbeddingData?,
        nameSpaces: List<String>,
        querySpec: TwoStepSearchQuerySpec,
        filterProperties: List<Pair<String, List<String>>>? = null,
        maxResultCount: Int = MAX_SEARCH_RESULT_COUNT,
    ): SearchSpec {
        val querySpecToBuildSearchSpec =
            QuerySpec(
                maxResultNumber = maxResultCount,
                textMatchScoreWeight = querySpec.textMatchScoreWeight,
                servedProjections = querySpec.servedProjections,
                filterProperties = filterProperties,
            )
        if (queryEmbedding == null && query == null) {
            return getSearchSpecRankingByTime(nameSpaces, querySpecToBuildSearchSpec)
        }
        if (queryEmbedding == null) {
            return getSearchSpecTextOnly(nameSpaces, querySpecToBuildSearchSpec)
        } else if (query == null) {
            return getSearchSpecEmbeddingOnly(
                nameSpaces,
                queryEmbedding,
                querySpecToBuildSearchSpec,
            )
        } else {
            return getSearchSpecTextAndEmbedding(
                nameSpaces,
                queryEmbedding,
                querySpecToBuildSearchSpec,
            )
        }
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
        appSearchSession: GlobalSearchSession,
        searchQuery: String,
        searchSpec: SearchSpec,
    ): List<SearchResult> {
        Trace.beginAsyncSection(
            SysTraceConstants.APPSEARCH_QUERY_LABEL,
            SysTraceConstants.APPSEARCH_QUERY_COOKIE,
        )
        Log.i(TAG, "SearchQuery: $searchQuery")
        Log.i(TAG, "SearchSpec: ${AppSearchDebugUtils.toDebugString(searchSpec)}")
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
        Log.d(TAG, "Found ${results?.size} entities")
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

    /**
     * Gets the search query string for text and embedding. If null, no filter will be applied.
     *
     * If query and embedding is not empty, the query string will be like: "(($query) OR
     * semanticSearch(getEmbeddingParameter(0), $threshold, 1.05)))"
     */
    private fun getSearchQueryForTextAndEmbedding(
        query: String?,
        queryEmbedding: EmbeddingData?,
        embeddingThreshold: Double,
    ): String? {
        if (queryEmbedding == null) {
            return query?.ifEmpty { null }
        } else if (query == null) {
            return searchQueryEmbeddingOnly(embeddingThreshold)
        } else {
            // If text query is empty, the hybrid search query would be "() OR semanticSearch...",
            // then AppSearch will crash with error.
            // Here we replace the query with "\'\'", in this case only embedding search takes
            // effect.
            return searchQueryTextAndEmbedding(query.ifEmpty { "\'\'" }, embeddingThreshold)
        }
    }

    /** Gets appSearchSession, if it's not initialized, create it. */
    private suspend fun getAppSearchSession(): AppSearchSession =
        appSearchSessionProvider.getAppSearchSession()

    /** Gets globalSearchSession, if it's not initialized, create it. */
    private suspend fun getGlobalSearchSession(): GlobalSearchSession =
        appSearchSessionProvider.getGlobalSearchSession()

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

    private fun searchQueryTextAndEmbedding(query: String, threshold: Double): String {
        return "(($query) OR semanticSearch(getEmbeddingParameter(0), $threshold, 1.05))"
    }

    private fun searchQueryEmbeddingOnly(threshold: Double): String {
        return "(semanticSearch(getEmbeddingParameter(0), $threshold, 1.05))"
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
                .setSnippetCount(getMaxResultCount(querySpec))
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
                .setSnippetCount(getMaxResultCount(querySpec))
        return addFiltersOnFields(searchSpecBuilder, querySpec).build()
    }

    private fun getSearchSpecEmbeddingOnly(
        namespaces: List<String>,
        embedding: EmbeddingData,
        querySpec: QuerySpec = QuerySpec(),
    ): SearchSpec {
        val searchSpecBuilder =
            SearchSpec.Builder()
                .addFilterNamespaces(namespaces)
                .setResultCountPerPage(getMaxResultCount(querySpec))
                .setListFilterQueryLanguageEnabled(true)
                .setTermMatch(SearchSpec.TERM_MATCH_PREFIX)
                .setVerbatimSearchEnabled(true)
                .setDefaultEmbeddingSearchMetricType(
                    SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_DOT_PRODUCT
                )
                .addEmbeddingParameters(embedding.toEmbeddingVector())
                .setNumericSearchEnabled(true)
                .setRankingStrategy(
                    "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter(0)), 0.0)"
                )
                // Text match score, set to 0 to keep the same informational ranking expression
                // size.
                .addInformationalRankingExpressions("0.0")
                // Embedding match score.
                .addInformationalRankingExpressions(
                    "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter(0)), 0.0)"
                )
                .setSnippetCount(getMaxResultCount(querySpec))

        return addFiltersOnFields(searchSpecBuilder, querySpec).build()
    }

    private fun getSearchSpecTextAndEmbedding(
        namespaces: List<String>,
        embedding: EmbeddingData,
        querySpec: QuerySpec,
    ): SearchSpec {
        val searchSpecBuilder =
            SearchSpec.Builder()
                .addFilterNamespaces(namespaces)
                .setResultCountPerPage(getMaxResultCount(querySpec))
                .setListFilterQueryLanguageEnabled(true)
                .setTermMatch(SearchSpec.TERM_MATCH_PREFIX)
                .setVerbatimSearchEnabled(true)
                .setDefaultEmbeddingSearchMetricType(
                    SearchSpec.EMBEDDING_SEARCH_METRIC_TYPE_DOT_PRODUCT
                )
                .addEmbeddingParameters(embedding.toEmbeddingVector())
                .setNumericSearchEnabled(true)
                .setRankingStrategy(
                    "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter(0)), 0.0) + ${querySpec.textMatchScoreWeight} * this.relevanceScore()"
                )
                // Text match score.
                .addInformationalRankingExpressions("this.relevanceScore()")
                // Embedding match score.
                .addInformationalRankingExpressions(
                    "maxOrDefault(this.matchedSemanticScores(getEmbeddingParameter(0)), 0.0)"
                )
                .setSnippetCount(getMaxResultCount(querySpec))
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
