/*
 * Copyright (C) 2025 The Android Open Source Project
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
package com.android.personalcontext.search

import android.content.Context
import android.service.personalcontext.hint.CapturedText
import android.util.Log
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.OsiConfig
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.search.QueryUtils.removePunctuation
import com.android.personalcontext.search.QueryUtils.tokenizeAndRemovePunctuation
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.shared.proto.EntityCategoryProto.MemoryEntityCategory.EntityCategory
import com.android.personalcontext.storage.appsearch.MemoryAppSearchManager
import com.android.personalcontext.storage.appsearch.TwoStepSearchQuerySpec
import com.android.personalcontext.storage.proto.MemoryProto.ServingState
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex

@Singleton
class MemorySearchAgentImpl
@Inject
internal constructor(
    @param:ApplicationContext private val context: Context,
    private val config: OsiConfig,
    private val embeddingUtils: EmbeddingUtils,
    private val memoryAppSearchManager: MemoryAppSearchManager,
    private val timeSource: TimeSource,
) : MemorySearchAgent {
    private val mutex = Mutex()

    override suspend fun search(request: MemorySearchRequest): MemorySearchResponse {
        val searchStartTime = timeSource.instant()
        val querySearchInfo = request.querySearchInfo
        val queryTimeMs = getQueryTimeMs(request)
        when {
            querySearchInfo != null && !querySearchInfo.isPrefixSearch -> {
                val searchStartTime = timeSource.instant()
                val searchResults = searchForMemoryEntities(request)

                // TODO: Implement post processing

                val results = searchResults.results // TODO: Used for debug
                return MemorySearchResponse(results, AdditionalResult())
            }
            querySearchInfo != null && querySearchInfo.isPrefixSearch -> {
                // TODO: Implement
                return MemorySearchResponse(emptyList(), AdditionalResult())
            }
            request.contextInfo != null -> {
                // TODO: Implement
                return MemorySearchResponse(emptyList(), AdditionalResult())
            }
            else -> throw IllegalArgumentException("Unsupported search request: $request")
        }
    }

    /**
     * Retrieves memories from L1 memory and returns the entity retrieval results for mini RG.
     *
     * @param request the search request.
     * @param querySpec the query spec for the search.
     * @return the additional result for mini RG.
     */
    private suspend fun searchForMemoryEntities(
        request: MemorySearchRequest
    ): MemorySearchResponse {
        Log.i(TAG, "Semantic retrieval request")
        val searchStartTime = timeSource.instant()
        // Get the locale of the query. If not in the supported locale list, use the default locale
        // "en".
        val locale =
            SemanticSearchConfigUtils.getTargetLocale(context, request.querySearchInfo?.locale)
        val querySpec = setTwoStepSearchQuerySpecForMR(request, locale)
        val querySearchInfo = request.querySearchInfo
        if (querySearchInfo == null) return MemorySearchResponse(emptyList(), AdditionalResult())

        val entityCategoryFilters =
            querySearchInfo.entityTypeFilters.flatten().map { it.entityCategory }
        val entityTypeFilters = querySearchInfo.entityTypeFilters.flatten()
        if (entityCategoryFilters.contains(EntityCategory.PERSONAL_INFO)) {
            Log.i(TAG, "Drop query with PERSONAL_INFO category.")
            return MemorySearchResponse(emptyList(), AdditionalResult())
        }

        Log.i(TAG, "Retrieval query: ${querySearchInfo.query}")
        val queryEmbedding: EmbeddingData? =
            embeddingUtils.embedText(EmbeddingTaskType.RETRIEVAL_QUERY, querySearchInfo.query)

        // Log the embedding latency.
        val embeddingFinishTime = timeSource.instant()
        Log.i(
            TAG,
            "searchForMemoryEntities embedding latency: ${Duration.between(searchStartTime, embeddingFinishTime).toMillis()}",
        )

        Log.i(TAG, "Query embedding:${queryEmbedding?.embedding}")
        val intentDataTypes = MemoryUtils.getIntentDataTypesFromEntityTypeFilters(entityTypeFilters)
        Log.i(TAG, "Intent data types: $intentDataTypes")
        val keywordEntities =
            querySearchInfo.namedEntities.filter { it.type == KEYWORD_TYPE }.map { it.data }.toSet()
        Log.i(TAG, "Input keyword set:$keywordEntities")
        val queryKeywordsSet =
            getQueryKeywordsSet(querySearchInfo.query, keywordEntities, querySpec.locale)
        Log.i(TAG, "Query keywords set: $queryKeywordsSet")
        val rewrittenQuery = getRewrittenQuery(querySearchInfo.query, keywordEntities)
        Log.i(TAG, "Rewritten query: $rewrittenQuery")
        val queryTimeMs = getQueryTimeMs(request)
        val queryTimeRanges = MemoryUtils.getQueryTimeRanges(queryTimeMs, querySearchInfo.dateTimes)
        Log.i(TAG, "Query time ms: $queryTimeMs, Query time ranges: $queryTimeRanges")

        // Step 1: retrieve the top memories by text and embedding.
        val memoryRetrievalStartTime = timeSource.instant()
        val memoryResults: List<MemoryResult> =
            memoryAppSearchManager.searchOnMemory(
                rewrittenQuery,
                queryEmbedding,
                querySpec,
            ) // TODO: converted from memoryAppSearchManager.searchOnMemory
        val memoryRetrievalFinishTime = timeSource.instant()

        logMemoryResults(memoryResults)

        // Step 2: post process the memory results.
        // TODO: Implement

        // Step 3: Extract the related entity fields
        val fieldResults: List<String> =
            memoryResults.flatMap { memory ->
                intentDataTypes
                    .map { intentDataType ->
                        memory.memoryData.memoryContent?.getFieldFromIntentDataType(intentDataType)
                    }
                    .filterNotNull()
            }

        val results: List<MemorySearchResult> = fieldResults.map { MemorySearchResult(it) }
        return MemorySearchResponse(results, AdditionalResult())
    }

    /**
     * Post process the retrieval results for Magic Recall when the mini RG is not triggered and
     * Magic Action.
     *
     * @param request the post process memory results request.
     * @param entityResultRelatedInfos the entity result related infos from the retrieval.
     * @return the memory search response after post processing.
     */
    override suspend fun postProcessMemoryResults(
        request: PostProcessMemoryResultsRequest,
        entityResultRelatedInfos: List<EntityResultRelatedInfo>,
    ): MemorySearchResponse {
        // TODO: Implement
        return MemorySearchResponse(emptyList(), AdditionalResult())
    }

    /**
     * Get the rewritten query for text match in memory retrieval.
     *
     * If no keyword is extracted, use the original query instead, tokenize and remove punctuation.
     */
    private suspend fun getRewrittenQuery(query: String, keywordSet: Set<String>): String {
        return if (keywordSet.isEmpty()) {
            query.tokenizeAndRemovePunctuation().joinToString(" OR ")
        } else {
            keywordSet.flatMap { it.tokenizeAndRemovePunctuation() }.joinToString(" AND ")
        }
    }

    /**
     * Get the keywords set from the query and input extracted keyword set for keword hit rate
     * filter.
     *
     * If no keyword is extracted, return an empty set to skip the keyword hit rate check. The
     * keywords are tokenized and punctuation is removed.
     */
    private suspend fun getQueryKeywordsSet(
        query: String,
        keywordSet: Set<String>,
        locale: String,
    ): Set<String> {
        val keywords = keywordSet.map { it.removePunctuation() }.filter { !it.isBlank() }
        Log.d(TAG, "Result of keywords extraction: $keywords")
        return if (!keywords.isEmpty() && locale == "en") {
            rewriteQueryKeywordsSet(keywords + query, locale)
        } else {
            Log.i(
                TAG,
                "Keyword set is empty or locale is not en, return empty set to skip keyword hit rate check.",
            )
            emptySet()
        }
    }

    /**
     * Rewrite the query keywords set to expand the keywords and use for keyword hit rate filter.
     *
     * Rewrite the keywords set with the Stemmer expander to get the their roots.
     */
    private suspend fun rewriteQueryKeywordsSet(words: List<String>, locale: String): Set<String> {
        // The Stemmer expander is not thread-safe. So add a mutex to avoid race condition.
        val results =
            try {
                words
                    // Tokenize and remove punctuation.
                    .flatMap { it.tokenizeAndRemovePunctuation() }
                    // TODO: Implement Stemmer expander
                    .toSet()
            } catch (e: Exception) {
                Log.i(TAG, "Failed to rewrite words")
                Log.d(TAG, "Failed to rewrite words: $words")
                words.toSet()
            }
        return results
    }

    /** Set 2-step search query spec for magic recall (chat). */
    private fun setTwoStepSearchQuerySpecForMR(
        request: MemorySearchRequest,
        locale: String,
    ): TwoStepSearchQuerySpec {
        Log.i(TAG, "SetTwoSpecSemanticSearchQuerySpec: $locale")
        val queryTimeMs = getQueryTimeMs(request)
        // Add extra retrieval count to get more results for filtering.
        var querySpec =
            DEFAULT_MAGIC_RECALL_TWO_STEP_QUERY_SPEC.copy(maxResultNumber = request.maxResultNumber)
        if (request.sourceDataSources != null) {
            querySpec = querySpec.copy(sourceDataSources = request.sourceDataSources)
        }
        val semanticSearchConfig =
            SemanticSearchConfigUtils.getSearchConfig(
                request.querySearchInfo?.searchConfigs,
                locale,
            )
        val decayConfig =
            SemanticSearchConfigUtils.getDecayConfig(request.querySearchInfo?.searchConfigs)
        querySpec =
            querySpec.copy(
                locale = locale,
                textMatchScoreWeight = semanticSearchConfig.textMatchScoreWeight,
                embeddingThreshold = semanticSearchConfig.embeddingThreshold,
                embeddingDynamicThresholdFactor =
                    semanticSearchConfig.embeddingDynamicThresholdFactor,
                entityEmbeddingDynamicThresholdFactor =
                    semanticSearchConfig.entityEmbeddingDynamicThresholdFactor,
                entityCutOffThreshold = semanticSearchConfig.entityCutOffThreshold,
                keywordHitRateThreshold = semanticSearchConfig.keywordHitRateThreshold,
                maxRerankNumber = semanticSearchConfig.maxRerankNumber,
                recencyDecayConstant = decayConfig.recencyDecayConstant,
                recencyDecayRate = decayConfig.recencyDecayRate,
                recencyPastDecayRate = decayConfig.recencyPastDecayRate,
                recencyFutureDecayRate = decayConfig.recencyFutureDecayRate,
                shouldUseTwoPhaseDecayRate = decayConfig.shouldUseTwoPhaseDecayRate,
                shouldUseEntityCategoryFilter = semanticSearchConfig.shouldUseEntityCategoryFilter,
                updatedTimeDecayRules =
                    decayConfig.updatedTimeDecayRulesList.map {
                        Pair(it.entityCategory, it.intentDataType)
                    },
            )

        // TODO: Add eval build detection

        Log.i(TAG, "QuerySpec for semantic search: $querySpec")
        return querySpec
    }

    // TODO: Implement
    override suspend fun checkIfEphemeralCapturedTextProcessed(
        capturedText: CapturedText
    ): Boolean = false

    // TODO: Implement
    override suspend fun checkIfEphemeralChatMessageProcessed(chatMessage: ChatMessage): Boolean =
        false

    private fun getQueryTimeMs(request: MemorySearchRequest): Long {
        return request.queryTimeMs ?: timeSource.instant().toEpochMilli()
    }

    private fun logMemoryResults(memoryResults: List<MemoryResult>) {
        Log.d(
            TAG,
            "Memory retrieval results: size: ${memoryResults.size}.\n" +
                memoryResults.take(10).map { it.toDebugString() }.joinToString("\n"),
        )
    }

    override suspend fun warmUp() {
        // TODO: Implement
    }

    private companion object {
        const val TAG = "MemorySearchAgentImpl"

        // Retrieve additional results to compensate for post-retrieval filtering (e.g., filtering
        // by L0
        // data status).
        const val EXTRA_RETRIEVAL_COUNT = 5

        const val KEYWORD_TYPE = "KEYWORD"

        // TODO: Move schema name and field names to common location.
        const val SCHEMA_NAME = "AndroidContextEngine_ANDROID_CONTEXT_ENGINE"
        val MEMORY_FIELDS_TO_SERVE = listOf("summary", "contextSnippets") // TODO: Are more needed?
        val MEMORY_FIELDS_TO_SERVE_RG = listOf("summaryEmbedding", "contextEmbeddings")

        val DEFAULT_MAGIC_RECALL_TWO_STEP_QUERY_SPEC =
            TwoStepSearchQuerySpec(
                maxMemoryNumber = 15 + EXTRA_RETRIEVAL_COUNT,
                maxResultNumber = 3,
                finalMemoryNumber = 5,
                sourceDataSources = null,
                embeddingThreshold = 0.70,
                embeddingDynamicThresholdFactor = 0.95,
                entityEmbeddingDynamicThresholdFactor = 0.0,
                topKEntitiesForGroupScore = 3,
                entityCutOffThreshold = 1.5,
                textMatchScoreWeight = 0.001,
                maxRerankNumber = 10,
                recencyDecayConstant = 2.0,
                recencyDecayRate = 0.1,
                keywordHitRateThreshold = 0.05,
                relaxedIntentFilterThreshold = 0.725,
                servedProjections =
                    listOf(
                        Pair(SCHEMA_NAME, MEMORY_FIELDS_TO_SERVE + MEMORY_FIELDS_TO_SERVE_RG),
                        Pair(SCHEMA_NAME, MEMORY_FIELDS_TO_SERVE),
                    ),
                servingState = listOf(ServingState.STATE_MR_OK),
                includeDataForRg = true,
            )
    }
}
