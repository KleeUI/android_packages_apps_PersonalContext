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

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.search.EntityResultData
import com.android.personalcontext.search.MemoryResult
import com.android.personalcontext.shared.proto.EntityCategoryProto.MemoryEntityCategory.EntityCategory
import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.common.MemoryWrapperData
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.proto.MemoryProto.ServingState
import com.android.personalcontext.storage.proto.MemoryProto.TimeRange

/** Manages L1+ Memory read/write via AppSearch. */
interface MemoryAppSearchManager {
    /**
     * Insert or update a memory wrapper document.
     *
     * PLEASE DO NOT directly call it for index, call [MemoryIndexManager.indexMemory] instead.
     */
    suspend fun insertMemory(memoryWrapperDocument: MemoryWrapperDocument)

    /** Get memory and associated entities by memory ID. */
    suspend fun getById(id: String): MemoryWrapperDocument?

    suspend fun getByIdV2(id: String): MemoryWrapperData?

    /**
     * Get all memories and associated entities.
     *
     * @param fillEmbeddings Whether to also fetch embeddings. If call it mainly for display, do not
     *   fetch embeddings, embeddings will use a lot of RAM.
     */
    suspend fun getAll(fillEmbeddings: Boolean = true): List<MemoryWrapperDocument>

    /** Gets all memories metadata. */
    suspend fun getAllMemoryMetadata(): List<MemoryMetadata>

    /** Gets all memory entity metadata (include entityId and parentMemoryId). */
    suspend fun getAllMemoryEntityMetadata(): List<MemoryEntityData>

    /** Delete memories and associated entities. */
    suspend fun deleteMemory(memoryIds: List<String>)

    /** Delete L1 entity by entity ID. Used to clear orphan entities left by unexpected errors. */
    suspend fun deleteEntityByEntityIDs(entityIds: List<String>)

    /** Delete all memories and associated entities. */
    suspend fun deleteAll()

    /** Update the memory metadata. */
    suspend fun updateMemoryMetadata(
        id: String,
        toUpdatedMemoryMetadata: (MemoryDocument) -> MemoryMetadata,
    )

    /** Search for memories by text and embedding to support the first step of two-step search. */
    suspend fun searchOnMemory(
        query: String?,
        queryEmbedding: EmbeddingData?,
        querySpec: TwoStepSearchQuerySpec = TwoStepSearchQuerySpec(),
    ): List<MemoryResult>

    /**
     * Search for memory entities by text and embedding to support the second step of two-step
     * search.
     */
    suspend fun searchOnEntity(
        query: String?,
        queryEmbedding: EmbeddingData?,
        relatedMemoryIds: List<String>,
        querySpec: TwoStepSearchQuerySpec = TwoStepSearchQuerySpec(),
    ): List<EntityResultData>

    /**
     * Search for memory entities by text match.
     *
     * @param query the queries to search for. If there are multiple queries, they will be OR'ed.
     * @param querySpec the query spec for entity text match search.
     * @return the list of memory entities that match the query and filters.
     */
    suspend fun entityTextMatchWithFilters(
        query: List<String>?,
        querySpec: EntityTextMatchQuerySpec = EntityTextMatchQuerySpec(),
    ): List<GenericDocument>

    /**
     * Indexes documents into the AppSearchSession database.
     *
     * @param entities the entities to be published.
     */
    suspend fun publishEntities(entities: List<GenericDocument>)
}

/**
 * The query spec for two-step search.
 *
 * @property sourceDataSources Filter the source data types to fetch from. If unset, fetch from all
 *   data source types that fit for the specified search config.
 */
data class TwoStepSearchQuerySpec(
    // The max number of memories to retrieve, will add more memories to avoid being filtered out.
    val maxMemoryNumber: Int = 5,
    // The final number of memories to return in memory retrieval.
    val finalMemoryNumber: Int = 5,
    // The max number of results to return.
    val maxResultNumber: Int = 1,
    // The locale of the query.
    val locale: String = "en",

    // The weight of text match score in the final ranking score. Used on both memory and entity
    // retrieval.
    val textMatchScoreWeight: Double = 0.1,

    // Filter the source data types to fetch from. Used in memory retrieval.If unset, fetch from all
    // data source types
    // that fit for the specified search config.
    val sourceDataSources: List<DataSource>? = null,
    // The embedding threshold. Used in memory retrieval.If null, use the default value.
    val embeddingThreshold: Double = 0.0,

    // The factor to calculate embedding dynamic threshold: |max(embeddingMatchScore) * factor| will
    // be the threshold. Used on memory result.
    val embeddingDynamicThresholdFactor: Double = 0.0,

    // The factor to calculate entity embedding dynamic threshold: |max(embeddingMatchScore) *
    // factor|
    // will be the threshold. Used on entity result.
    val entityEmbeddingDynamicThresholdFactor: Double = 0.0,

    // The top k entities to use for group score calculation. Used on entity result.
    val topKEntitiesForGroupScore: Int = 0,
    // The cut off threshold for entity and group embedding. Used on entity result.
    val entityCutOffThreshold: Double = 0.0,

    // The max number of memories to rerank by recency decay rate. Used in memory retrieval.
    val maxRerankNumber: Int = 0,
    // The threshold for keywords hit rate filtering. Used in memory retrieval.
    val keywordHitRateThreshold: Double = 0.0,

    // The constant to calculate the decay rate. Used in memory and entity retrieval.
    val recencyDecayConstant: Double = 0.0,
    // The updated rules for time decay.
    val updatedTimeDecayRules: List<Pair<EntityCategory, IntentDataType>> = emptyList(),
    // The rate to calculate the decay rate. Used in memory and entity retrieval.
    val recencyDecayRate: Double = 0.0,
    // The rate to calculate the past decay rate. Used in memory and entity retrieval.
    val recencyPastDecayRate: Double = 0.05,
    // The rate to calculate the past decay rate. Used in memory and entity retrieval.
    val recencyFutureDecayRate: Double = 0.01,
    // Flag guard decay changes.
    val shouldUseTwoPhaseDecayRate: Boolean = false,
    // The memory relevance threshold for relaxed intent filter. Used in post-entity-retrieval
    // filtering.
    val relaxedIntentFilterThreshold: Double = 0.725,
    // Flag guard entity category filter.
    val shouldUseEntityCategoryFilter: Boolean = false,

    // The time range to filter the memories. Used in memory retrieval. If null, no filter.
    val timeRange: TimeRange? = null,

    // The projections to serve for the search. If null, serve all fields. It should be a list of
    // pairs, where the first element is the document schema name, and the second element is the
    // list
    // of fields to serve, e.g., [("MemoryDocument", listOf("title", "summary")),
    // ("MemoryEntityDocument", listOf("entityText", "entityDescription"))].
    val servedProjections: List<Pair<String, List<String>>>? = null,

    // The needed serving state of the memories, e.g: for MR, it should be STATE_MR_OK. If null, no
    // filter.
    val servingState: List<ServingState>? = null,

    // Whether to include the data for RG in result MemoryData.
    val includeDataForRg: Boolean = false,
)

/**
 * The query spec for entity text match search.
 *
 * @property attributeNames Filter the attribute names to fetch from. If there are multiple
 *   attribute names, they will be OR'ed.
 * @property maxResultNumber The max number of results to return.
 * @property sourceDataSources Filter the source data types to fetch from. If unset, fetch from all
 *   data source types that fit for the specified search config. If there are multiple source data
 *   types, they will be OR'ed.
 * @property servedProjections The projections to serve for the search. If null, serve all fields.
 *   It should be a list of pairs, where the first element is the document schema name, and the
 *   second element is the list of fields to serve, e.g.,
 *   [("Person", listOf("displayName", "givenName")), ("Hotel", listOf("name", "address"))].
 * @property matchAllQueries If true, match all queries. If false, match at least one query.
 * @property timeRange Filter the entities by time range. If null, no filter.
 */
data class EntityTextMatchQuerySpec(
    val attributeNames: List<String>? = null,
    val maxResultNumber: Int? = null,
    val sourceDataSources: List<DataSource>? = null,
    val servedProjections: List<Pair<String, List<String>>>? = null,
    val matchAllQueries: Boolean = false,
    val timeRange: Pair<Long?, Long?>? = null,
)

/**
 * The query spec to build search spec for AppSearch.
 *
 * @property maxResultNumber The max number of results to return.
 * @property textMatchScoreWeight The weight of text match score in the final ranking score.
 * @property servedProjections The projections to serve for the search. If null, serve all fields.
 *   It should be a list of pairs, where the first element is the document schema name, and the
 *   second element is the list of fields to serve, e.g.,
 *   [("Person", listOf("displayName", "givenName")), ("Hotel", listOf("name", "address"))].
 * @property filterProperties The filter properties to match the search queries. Only when the
 *   queries match the filter properties will be returned. If null for one schema, it will not be
 *   filtered. It should be a list of pairs, where the first element is the document schema name,
 *   and the second element is the list of properties to filter, e.g.,
 *   [("Person", listOf("displayName", "givenName")), ("Hotel", listOf("name", "address"))].
 */
data class QuerySpec(
    val maxResultNumber: Int? = null,
    val textMatchScoreWeight: Double = 1.0,
    val servedProjections: List<Pair<String, List<String>>>? = null,
    val filterProperties: List<Pair<String, List<String>>>? = null,
)
