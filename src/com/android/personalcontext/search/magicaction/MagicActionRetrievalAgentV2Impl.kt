/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.search.magicaction

import android.content.Context
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.rag.agent.RetrieveRequest
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategy
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategyType
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.SimilarityType
import com.android.personalcontext.common.rag.agent.retrieve.TextMatchType
import com.android.personalcontext.common.rag.agent.retrieve.refinement.FilterStep
import com.android.personalcontext.common.rag.agent.retrieve.refinement.MapperStep
import com.android.personalcontext.common.rag.agent.retrieve.refinement.RankerStep
import com.android.personalcontext.common.rag.agent.retrieve.search
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.search.MemorySearchResult
import com.android.personalcontext.search.MemoryUtils
import com.android.personalcontext.search.QueryUtils.tokenizeAndRemovePunctuation
import com.android.personalcontext.search.SemanticSearchConfigUtils
import com.android.personalcontext.search.shared.filter.MemoryCutoffThresholdFilter
import com.android.personalcontext.search.shared.filter.MemoryDynamicThresholdFilter
import com.android.personalcontext.search.shared.filter.MemoryTakeFirstKFilter
import com.android.personalcontext.search.shared.mapper.EntityDecayRateMapper
import com.android.personalcontext.search.shared.ranker.EntityDecayRateRanker
import com.android.personalcontext.search.shared.ranker.MemoryScoreRanker
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.task.producer.rag.EntityDataRetrievalProducer
import com.android.personalcontext.task.producer.rag.EntityDataRetrievalProducerInput
import com.android.personalcontext.task.producer.rag.EntityPropertyDataRetrievalProducer
import com.android.personalcontext.task.producer.rag.EntityPropertyDataRetrievalProducerInput
import com.android.personalcontext.task.producer.rag.QueryEmbeddingProducer
import com.android.personalcontext.task.producer.rag.QueryEmbeddingProducerInput
import javax.inject.Inject

class MagicActionRetrievalAgentV2Impl
@Inject
internal constructor(
    @ApplicationContext private val context: Context,
    private val timeSource: TimeSource,
    private val queryEmbeddingProducer: QueryEmbeddingProducer,
    private val entityDataRetrievalProducer: EntityDataRetrievalProducer,
    private val entityPropertyDataRetrievalProducer: EntityPropertyDataRetrievalProducer,
) : MagicActionRetrievalAgent {
    override suspend fun retrieve(
        request: MagicActionRetrievalRequest,
        flags: MagicActionRetrievalFlags,
    ): MagicActionRetrievalResponse {

        // Common parameters computed from request
        val locale = SemanticSearchConfigUtils.getTargetLocale(this.context, request.locale)
        // TODO: Load search config from config reader
        val searchConfig = SemanticSearchConfigUtils.getSearchConfig(null, locale)
        val shouldUseProperNounsForKeywordHitRateFilter =
            searchConfig.shouldUseProperNounsForKeywordHitRateFilter
        val keywordTypeSet =
            if (shouldUseProperNounsForKeywordHitRateFilter) {
                setOf(KEYWORD_TYPE, PROPER_NOUN_TYPE)
            } else {
                setOf(KEYWORD_TYPE)
            }
        val keywordEntities =
            request.namedEntities.filter { it.type in keywordTypeSet }.map { it.data }.toSet()
        val maxMemoryCount = searchConfig.maxMemoryCount
        val currentTimeMs = timeSource.instant().toEpochMilli()
        val queryTimeMs = request.queryTimeMs ?: currentTimeMs
        val queryTimeRanges = MemoryUtils.getQueryTimeRanges(queryTimeMs, request.dateTimes)
        val decayConfig = SemanticSearchConfigUtils.getDecayConfig(null)

        fun buildQueryEmbeddingInput(): ProducerInput =
            QueryEmbeddingProducerInput(queries = listOf(request.query))

        fun buildEntityDataRetrievalInput(embedding: EmbeddingData): ProducerInput =
            EntityDataRetrievalProducerInput(
                RetrieveRequest(
                    searchRequest =
                        search(L1Data.TYPE)
                            .similarToEmbeddings(
                                embeddings = listOf(embedding),
                                similarityType = SimilarityType.DOT_PRODUCT,
                                thresholds = listOf(searchConfig.embeddingThreshold),
                            )
                            // Or by default
                            .matchTexts(TextMatchType.PREFIX) {
                                if (keywordEntities.isNotEmpty()) {
                                    allTokens(
                                        keywordEntities.flatMap {
                                            it.tokenizeAndRemovePunctuation()
                                        }
                                    )
                                } else {
                                    anyTokens(request.query.tokenizeAndRemovePunctuation())
                                }
                            }
                            .orderBy(
                                RankingStrategy(
                                    type = RankingStrategyType.EMBEDDING_AND_TEXT_MATCH,
                                    embeddingWeight = 1.0,
                                    textMatchWeight = searchConfig.textMatchScoreWeight,
                                )
                            )
                            .limit(maxMemoryCount)
                            .build(),
                    refinementSteps =
                        listOf(
                            FilterStep(
                                MemoryCutoffThresholdFilter(searchConfig.embeddingThreshold)
                            ),
                            FilterStep(
                                MemoryDynamicThresholdFilter(
                                    searchConfig.embeddingDynamicThresholdFactor
                                )
                            ),
                            RankerStep(MemoryScoreRanker()),
                            FilterStep(MemoryTakeFirstKFilter(searchConfig.maxRerankNumber)),
                            MapperStep(
                                EntityDecayRateMapper(
                                    queryTimeRanges,
                                    decayConfig,
                                    request.entityTypeFilters,
                                )
                            ),
                            RankerStep(EntityDecayRateRanker()),
                            FilterStep(MemoryTakeFirstKFilter(FINAL_MEMORY_COUNT)),
                        ),
                    traceTags = emptyList(),
                )
            )

        fun buildEntityPropertyDataRetrievalInput(
            entityResults: List<ScoredDocument<L1Data>>
        ): ProducerInput =
            EntityPropertyDataRetrievalProducerInput(
                entityResults = entityResults,
                entityTypeFilters = request.entityTypeFilters,
            )

        val embedding =
            executeProducer(queryEmbeddingProducer::execute, buildQueryEmbeddingInput())
                .embeddings
                .first()
        val entityDataList =
            executeProducer(
                    entityDataRetrievalProducer::execute,
                    buildEntityDataRetrievalInput(embedding),
                )
                .documents

        val propertyDataList =
            executeProducer(
                    entityPropertyDataRetrievalProducer::execute,
                    buildEntityPropertyDataRetrievalInput(entityDataList),
                )
                .entityPropertyResults

        return MagicActionRetrievalResponse(
            propertyDataList.map { entityPropertyResult ->
                MemorySearchResult(
                    resultText = entityPropertyResult.propertyValue
                    // TODO: Add attribution.
                )
            },
            listOf(),
        )
    }

    companion object {
        /**
         * Executes a producer function with the given input.
         *
         * @param func The producer function to execute.
         * @param input The input for the producer function.
         * @return The result of the producer function.
         */
        suspend fun <T, R> executeProducer(
            func: suspend (ProducerInput, ProducerOutput?, String, (T) -> Unit) -> R,
            input: ProducerInput,
        ): R = func(input, null, "", {})

        private const val KEYWORD_TYPE = "KEYWORD"
        private const val PROPER_NOUN_TYPE = "PROPER_NOUN"

        private const val FINAL_MEMORY_COUNT = 5
    }
}
