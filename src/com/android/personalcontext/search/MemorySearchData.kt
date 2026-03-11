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

package com.android.personalcontext.search

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.model.proto.common.NamedEntityProto.NamedEntity
import com.android.personalcontext.search.proto.SearchConfigsProto.SemanticSearchConfigs
import com.android.personalcontext.shared.proto.DateTimeProto.DateTime
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.appsearch.documents.l1.PropertyMetadata
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.common.MemoryWrapperData
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData

/** Search Request aims at retrieving memory entities with specified search config. */
data class MemorySearchRequest(
    // Set if it is a query semantic based search.
    val querySearchInfo: QuerySearchInfo? = null,

    // Set if it is a rule-based search based on the context info, fetch entities based on
    // (app -> entity type or entity source) map.
    val contextInfo: ContextInfo? = null,

    // The request query time in ms used for retrieval. If it is set, use it as the query
    // time (usually for evaluation). If unset, will apply as the current time.
    val queryTimeMs: Long? = null,

    // Max number of results to fetch.
    val maxResultNumber: Int = 3,

    // Data sources to fetch from. If unset, fetch from all data sources that fit for the specified
    // search config.
    val sourceDataSources: List<DataSource>? = null,

    // The id of the session that the search request belongs to. If the search request is not
    // initiated from a session, set it to 0.
    val sessionId: Long = 0,

    // Whether to apply interaction based rerank. This is only supported for non-chat apps.
    val applyInteractionBasedRerank: Boolean = false,
) {
    companion object {
        /** Util to build |MemorySearchRequest| from query only, used for early dev. */
        fun buildFromQuery(query: String, sessionId: Long = 0): MemorySearchRequest =
            MemorySearchRequest(
                querySearchInfo = QuerySearchInfo(query = query),
                sessionId = sessionId,
            )

        /** Util to build |MemorySearchRequest| from context info only, used for early dev. */
        fun buildFromContextInfo(appName: String, sessionId: Long = 0): MemorySearchRequest =
            MemorySearchRequest(
                contextInfo = ContextInfo(appName = appName, appActivity = ""),
                sessionId = sessionId,
            )
    }
}

// Info of query semantic based search.
data class QuerySearchInfo(
    // The query used to search memory.
    val query: String = "",

    // The intent type filters applied on entity. If empty, no filtering.
    // If there are multiple lists, will prioritize the results with more entities from one memory.
    val entityTypeFilters: List<List<EntityTypeFilter>> = emptyList(),

    // Named entities (e.g. keywords, datetime) extracted from query to improve search.
    val namedEntities: List<NamedEntity> = emptyList(),

    // The query dateTime extracted from context. It will be used in recency based ranking.
    // The datetimes are defined as range. If it is a datetime point, please set both start and
    // end time to the same value.
    val dateTimes: List<DateTime> = emptyList(),

    // Whether to use prefix search for query semantic based search.
    val isPrefixSearch: Boolean = false,

    // The locale of the query. If not set, will use the system default locale as the fallback. If
    // the
    // locale is not supported, will use "en" as the fallback.
    val locale: String? = null,

    // The embedding of the query. If not set, will generate the embedding from the query.
    val queryEmbedding: EmbeddingData? = null,

    // The semantic search config and recency factor config for the query. If not set or cannot find
    // the semantic search config for the locale or recency factor config, will use the default
    // config
    // in [com/android/personalcontext/search/SemanticSearchConfigUtils.kt].
    val searchConfigs: SemanticSearchConfigs? = null,

    // Whether to enable entity type specific filtering. If true, will apply entity type specific
    // filtering.
    val enableEntityTypeSpecificFiltering: Boolean = true,

    // Whether to skip entity retrieval and only return the memory wrapper data. If true, the search
    // results will live in MemoryRelatedInfo inside AdditionalResult.
    // Currently the only use case is for Magic Action to get the memory info from Gmail data
    // source.
    val skipEntityRetrieval: Boolean = false,
)

// Info of context based search.
data class ContextInfo(
    // Identify the source app name of the input field.
    val appName: String,
    // Identify the activity type of the input field.
    val appActivity: String,
)

/** Request for post processing memory results. */
data class PostProcessMemoryResultsRequest(
    // The query used to search memory.
    val query: String = "",
    // Max number of results to fetch.
    val maxResultNumber: Int = 3,
    // The locale of the query. Only support to use language code, e.g. "en". If not set, will use
    // the
    // system default locale as the fallback. If the locale is not supported, will use "en" as the
    // fallback.
    val locale: String? = null,
    // Whether to deduplicate results based on the entity text.
    // When the same entity text is found in different results, only keep the one with higher
    // final score(relatedMemoryResult.score * memoryDecayRate + 0.1 * it.score * entityDecayRate).
    val shouldDeduplicateResults: Boolean = true,
    // The id of the session that the search request belongs to. If the search request is not
    // initiated from a session, set it to 0.
    val sessionId: Long = 0,
)

// The source L0 data for the memory. Only one of the fields will be set.
data class SourceL0Data(val l0Data: L0Data? = null) {
    val message: Message?
        get() = (l0Data as? MessageL0Data)?.document

    // TODO: Implement
    /** Returns the source data for logging. */
    fun getCandidateSourceData(): SourceData = SourceData.getDefaultInstance()

    fun toDebugString(): String = ""

    fun toNonPiiDebugString(): String = ""
}

data class MemorySearchResponse(
    // The results of the search.
    val results: List<MemorySearchResult> = emptyList(),
    // Additional results only built from the memory level retrieval results. This is only used for
    // RG
    // serving.
    val additionalResult: AdditionalResult = AdditionalResult(),
) {
    fun toDebugString(): String =
        """
    MemorySearchResponse:
      results: ${results.map { it.toDebugString() }},
      additionalResult: ${additionalResult.toDebugString()},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemorySearchResponse:
      results: ${results.map { it.toNonPiiDebugString() }},
      additionalResult: ${additionalResult.toNonPiiDebugString()},
    """
            .trimIndent()

    override fun toString(): String = toDebugString()
}

data class MemorySearchResult(
    // The result text (entity text) to surface.
    val resultText: String?,
    // The attribution info of the result, including the related information, source app and the
    // deeplink information.
    val attributionInfo: AttributionInfo? = null,
    // Add more fields for serving here, e.g., deeplink, source info.

    // Additional debug information are added here.
    // Set this field if the retrieved data is from L1 memory.
    val memoryWrapperResult: MemoryWrapperResultData? = null,

    // Set this field if the retrieved data is from ephemeral memory.
    val ephemeralMemory: EphemeralMemory? = null,
) {
    val genericDatetime: GenericDatetime?
        get() = memoryWrapperResult?.memoryEntityResult?.memoryEntityDocument?.genericDatetime

    fun toDebugString(): String =
        """
    MemorySearchResult:
      resultText: $resultText,
      attributionInfo: $attributionInfo,
      memoryWrapperResult: ${memoryWrapperResult?.toDebugString()},
      ephemeralMemory: ${ephemeralMemory?.toDebugString()},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemorySearchResult:
      memoryWrapperResult: ${memoryWrapperResult?.toNonPiiDebugString()},
      ephemeralMemory: ${ephemeralMemory?.toNonPiiDebugString()},
    """
            .trimIndent()

    override fun toString(): String = toDebugString()
}

/**
 * Additional result built from the retrieval results.
 *
 * @property memoryWrapperDocuments is built from memory level retrieval results and is only used
 *   for RG serving
 * @property entityResultRelatedInfos is built from entity level retrieval results before
 *   type-specific filtering and is only used for mini RG.
 */
data class AdditionalResult(
    val memoryWrapperDocuments: List<MemoryWrapperData> = emptyList(),
    val entityResultRelatedInfos: List<EntityResultRelatedInfo> = emptyList(),
    val memoryResultRelatedInfos: List<MemoryRelatedInfo> = emptyList(),
) {
    fun toDebugString(): String =
        """
    AdditionalResult:
      memoryWrapperDocuments: ${memoryWrapperDocuments.map { it.toDebugString() }},
      entityResultRelatedInfos: ${entityResultRelatedInfos.map { it.toDebugString() }},
      memoryResultRelatedInfos: ${memoryResultRelatedInfos.map { it.toDebugString() }},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    AdditionalResult:
      memoryWrapperDocuments: ${memoryWrapperDocuments.map { it.toNonPiiDebugString() }},
      entityResultRelatedInfos: ${entityResultRelatedInfos.map { it.toNonPiiDebugString() }},
      memoryResultRelatedInfos: ${memoryResultRelatedInfos.map { it.toNonPiiDebugString() }},
    """
            .trimIndent()

    override fun toString(): String = toDebugString()
}

data class EntityResultRelatedInfo(
    val entityResult: EntityResultData,
    val relatedMemoryResult: MemoryResult,
    val entityGroup: EntityResultDataGroup? = null,
    val entityDecayRate: Double = 0.0,
    val relatedMemoryDecayRate: Double = 0.0,
    val memoryWrapperResult: MemoryWrapperResultData? = null,
) {
    fun toDebugString(): String =
        """
    EntityResultRelatedInfo:
      entityResult: ${entityResult.toDebugString()},
      relatedMemoryResult: ${relatedMemoryResult.toDebugString()},
      entityGroup: ${entityGroup?.toDebugString()},
      entityDecayRate: $entityDecayRate,
      relatedMemoryDecayRate: $relatedMemoryDecayRate,
      memoryWrapperResult: ${memoryWrapperResult?.toDebugString()},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntityResultRelatedInfo:
      entityResult: ${entityResult.toNonPiiDebugString()},
      relatedMemoryResult: ${relatedMemoryResult.toNonPiiDebugString()},
      entityGroup: ${entityGroup?.toNonPiiDebugString()},
      entityDecayRate: $entityDecayRate,
      relatedMemoryDecayRate: $relatedMemoryDecayRate,
      memoryWrapperResult: ${memoryWrapperResult?.toNonPiiDebugString()},
    """
            .trimIndent()
}

data class AttributionInfo(
    // The text to show for the attribution.
    val attributionText: String? = null,
    // The source app of the attribution.
    val sourceApp: SourceDataApp? = null,
    // The deeplink Info of the result. It is not the complete deeplink, which will be used to build
    // the deeplink. see go/psi-l0-data-deeplink for more details.
    val deeplinkInfo: String? = null,
    // Whether the result entity contains PII.
    val containsPii: Boolean? = null,
    // The source data type of the attribution.
    val dataSource: DataSource? = null,
    // Add more fields for attribution here.
)

data class MemoryResult(
    val l1Data: L1Data,
    val score: Double,
    val textMatchScore: Double,
    val embeddingMatchScore: Double,
) {
    fun toDebugString(): String =
        """
    MemoryResult:
    memoryDocument: ${l1Data.toDebugString()}.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryResult:
    memoryDocument: ${l1Data.toNonPiiDebugString()}.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()
}

data class EntityPropertyResult(
    val propertyName: String,
    val propertyValue: String,
    val propertyMetadata: PropertyMetadata? = null,

    val score: Double? = null,
    val textMatchScore: Double? = null,
    val embeddingMatchScore: Double? = null,
)

data class EntityResultData(
    val memoryEntityDocument: MemoryEntityData,
    val score: Double,
    val textMatchScore: Double,
    val embeddingMatchScore: Double,
) {
    fun toDebugString(): String =
        """
    MemoryEntityResult:
    memoryEntityDocument: ${memoryEntityDocument.toDebugString()}.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryEntityResult:
    memoryEntityDocument: ${memoryEntityDocument.toNonPiiDebugString()}.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()
}

/**
 * Memory wrapper result.
 *
 * The resulting entity from the 2-step retrieval, along with other related information, including
 * the related memory result, relevant L0 sourcedata and score, etc.
 *
 * @property memoryEntityResult the retrieved entity.
 * @property attributionResult the related entities for the entity.
 * @property memoryResult the related memory for the entity.
 * @property score the score of the entity, calculated by the sum of the similarity score of the
 *   memory and the entity.
 */
data class MemoryWrapperResultData(
    val memoryEntityResult: EntityResultData,
    val memoryResult: MemoryResult,
    val memoryWrapperData: MemoryWrapperData,
    val sourceL0Data: List<SourceL0Data> = emptyList(),
    val score: Double = 0.0,
) {
    fun toDebugString(): String =
        """
    MemoryWrapperResultData:
    EntityResult: ${memoryEntityResult.toDebugString()}.
    MemoryResult: ${memoryResult.toDebugString()}.
    MemoryWrapperData: ${memoryWrapperData.toDebugString()}.
    SourceL0Data: ${sourceL0Data.map { it.toDebugString() }},
    score: $score,
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryWrapperResultData:
    EntityResult: ${memoryEntityResult.toNonPiiDebugString()}.
    MemoryResult: ${memoryResult.toNonPiiDebugString()}.
    MemoryWrapperData: ${memoryWrapperData.toNonPiiDebugString()}.
    SourceL0Data: ${sourceL0Data.map { it.toNonPiiDebugString() }},
    score: $score,
    """
            .trimIndent()
}

/** A group of entities with the same tag and memory id. */
data class EntityResultDataGroup(val entityList: List<EntityResultData>, val score: Double) {
    fun toDebugString(): String =
        """
    EntityResultDataGroup:
    entityList: ${entityList.map { it.toDebugString() }},
    score: $score,
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntityResultDataGroup:
    entityList: ${entityList.map { it.toNonPiiDebugString() }},
    score: $score,
    """
            .trimIndent()
}

/** Ephemeral memory data class. */
sealed interface EphemeralMemory {
    // TODO: Implement

    fun toDebugString(): String

    fun toNonPiiDebugString(): String
}

/**
 * The memory related info for the memory post processor.
 *
 * @param memoryId The memory id.
 * @param memoryResult The memory result.
 * @param l1Data The memory wrapper document.
 * @param genericL0Documents The generic L0 documents.
 * @param memoryDecayRate The memory decay rate.
 */
data class MemoryRelatedInfo(
    val memoryId: String,
    var memoryResult: MemoryResult,
    var l1Data: L1Data? = null,
    var genericL0Documents: List<GenericDocument> = emptyList(),
    var memoryDecayRate: Double = 0.0,
) {
    fun toDebugString(): String =
        """
    MemoryRelatedInfo:
    memoryId: $memoryId.
    memoryResult: ${memoryResult.toDebugString()}.
    genericL0Documents: ${genericL0Documents.map { it.id }}.
    memoryDecayRate: $memoryDecayRate.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String {
        return """
    MemoryRelatedInfo:
    memoryId: $memoryId.
    memoryResult: ${memoryResult.toNonPiiDebugString()}.
    genericL0Document: HIDDEN.
    memoryDecayRate: $memoryDecayRate.
    """
            .trimIndent()
    }
}
