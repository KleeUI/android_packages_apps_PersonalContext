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

package com.android.personalcontext.search.magicrecall

import android.content.Context
import android.util.Log
import com.android.personalcontext.common.processor.NextStep
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.processor.ProcessorSignal.NodeCompletion
import com.android.personalcontext.common.processor.ValidationResult
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.rag.agent.RetrieveRequest
import com.android.personalcontext.common.rag.agent.retrieve.refinement.MapperStep
import com.android.personalcontext.common.rag.agent.retrieve.refinement.RankerStep
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategy
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategyType
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.SimilarityType
import com.android.personalcontext.common.rag.agent.retrieve.TextMatchType
import com.android.personalcontext.common.rag.agent.retrieve.dsl.and
import com.android.personalcontext.common.rag.agent.retrieve.search
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.search.AdditionalResult as LegacyAdditionalResult
import com.android.personalcontext.search.EntityPropertyResult
import com.android.personalcontext.search.MemorySearchResponse
import com.android.personalcontext.search.MemoryUtils
import com.android.personalcontext.search.QueryUtils.tokenizeAndRemovePunctuation
import com.android.personalcontext.search.SemanticSearchConfigUtils
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalNodesStatus
import com.android.personalcontext.search.shared.mapper.EntityDecayRateMapper
import com.android.personalcontext.search.shared.ranker.EntityDecayRateRanker
import com.android.personalcontext.search.shared.queryable.EntityDataQueryable
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.task.event.MemoryRetrievalResultTaskEvent
import com.android.personalcontext.task.event.MemoryRetrievalTaskEvent
import com.android.personalcontext.task.producer.rag.EntityDataRetrievalProducerInput
import com.android.personalcontext.task.producer.rag.EntityDataRetrievalProducerOutput
import com.android.personalcontext.task.producer.rag.EntityPropertyDataRetrievalProducerInput
import com.android.personalcontext.task.producer.rag.EntityPropertyDataRetrievalProducerOutput
import com.android.personalcontext.task.producer.rag.QueryEmbeddingProducerInput
import com.android.personalcontext.task.producer.rag.QueryEmbeddingProducerOutput
import com.android.personalcontext.task.producer.retrieval.MagicRecallResponseConverterProducerInput
import com.android.personalcontext.task.producer.retrieval.MagicRecallResponseConverterProducerOutput
import javax.inject.Inject
import javax.inject.Singleton

/** The implementation of [MagicRecallRetrievalFlow]. */
@Singleton
class MagicRecallRetrievalFlowV2Impl
@Inject
internal constructor(
  @ApplicationContext private val context: Context,
  private val timeSource: TimeSource,
) : MagicRecallRetrievalFlow {
    override val nodeGroupName: NodeName =
        MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_GROUP_NAME

    override fun provideNodeGroup(
        bindRequest: (context: ProcessorContext) -> MagicRecallRetrievalRequest,
        requiredSignals: List<ProcessorSignal>,
        nullableSignals: List<ProcessorSignal>,
    ): NodeGroup {
        return NodeGroup(nodeGroupName, requiredSignals, nullableSignals) { context ->
            val request = bindRequest(context)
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
            val currentTimeMs = timeSource.instant().toEpochMilli()
            val queryTimeMs = request.queryTimeMs ?: currentTimeMs
            val queryTimeRanges = MemoryUtils.getQueryTimeRanges(queryTimeMs, request.dateTimes)
            // TODO: Load decay config from config reader
            val decayConfig = SemanticSearchConfigUtils.getDecayConfig(null)
            val maxMemoryCount = searchConfig.maxMemoryCount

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
                          allTokens(keywordEntities.flatMap { it.tokenizeAndRemovePunctuation() })
                        } else {
                          anyTokens(request.query.tokenizeAndRemovePunctuation())
                        }
                      }
                      // TODO: Add time filter once lastUpdateTimeMs is available in the data.
                      // .where {
                      //   EntityDataQueryable.isTimeInRange(null, queryTimeMs)
                      // }
                      .orderBy(
                        RankingStrategy(
                          type = RankingStrategyType.EMBEDDING_AND_TEXT_MATCH,
                          embeddingWeight = 1.0,
                          textMatchWeight = searchConfig.textMatchScoreWeight,
                        )
                      )
                      .limit(maxMemoryCount)
                      .build(),
                  refinementSteps = listOf(
                    MapperStep(
                      EntityDecayRateMapper(queryTimeRanges, decayConfig, request.entityTypeFilters)
                    ),
                    RankerStep(EntityDecayRateRanker()),
                  ),
                  traceTags = emptyList(),
                )
              )

            fun buildEntityPropertyDataRetrievalInput(entityResults: List<ScoredDocument<L1Data>>): ProducerInput =
              EntityPropertyDataRetrievalProducerInput(
                entityResults = entityResults,
                entityTypeFilters = request.entityTypeFilters,
              )

            // Construct DAG nodes for magic recall retrieval flow.
            val queryEmbeddingNode =
                Node(
                    nodeName = QUERY_EMBEDDING_NODE_NAME,
                    buildInput = { _ -> buildQueryEmbeddingInput() },
                    onComplete = { currentContext, _, emitEventFn ->
                        emitEventFn(MemoryRetrievalTaskEvent(getQueryEmbedding(currentContext)))
                        ValidationResult(NextStep.CONTINUE)
                    },
                )

            val entityDataRetrievalNode =
                Node(
                    nodeName = ENTITY_RETRIEVAL_NODE_NAME,
                    requiredSignals = listOf(NodeCompletion(QUERY_EMBEDDING_NODE_NAME)),
                    buildInput = { currentContext ->
                        // Get embedding from the preivous node.
                        val embedding = getQueryEmbedding(currentContext)
                        // Build the memory data retrieval node input.
                        buildEntityDataRetrievalInput(embedding)
                    },
                )

            val entityPropertyDataRetrievalNode =
                Node(
                    nodeName = ENTITY_PROPERTY_DATA_RETRIEVAL_NODE_NAME,
                    requiredSignals = listOf(NodeCompletion(ENTITY_RETRIEVAL_NODE_NAME)),
                    buildInput = { currentContext ->
                        val entityResults = getRetrievedEntityDataList(currentContext)
                        buildEntityPropertyDataRetrievalInput(entityResults)
                    },
                )

            val responseConverterNode =
                Node(
                    nodeName = RESPONSE_CONVERTER_NODE_NAME,
                    requiredSignals = listOf(
                        NodeCompletion(ENTITY_RETRIEVAL_NODE_NAME),
                        NodeCompletion(ENTITY_PROPERTY_DATA_RETRIEVAL_NODE_NAME)
                    ),
                    buildInput = { currentContext ->
                        val entityResults = getRetrievedEntityDataList(currentContext)
                        val entityPropertyResults = getRetrievedEntityPropertyDataList(currentContext)
                        buildResponseConverterInput(context, entityResults, entityPropertyResults)
                    },
                    onComplete = { currentContext, _, emitEventFn ->
                        val entitySearchResponse = getRetrieveResult(currentContext).toLegacyEntitySearchResponse()
                        emitEventFn(
                            MemoryRetrievalResultTaskEvent(entitySearchResponse)
                        )
                        ValidationResult(NextStep.CONTINUE)
                    },
                )

            listOf(
                queryEmbeddingNode,
                entityDataRetrievalNode,
                entityPropertyDataRetrievalNode,
                responseConverterNode,
            )
        }
    }

    override fun getRetrievedDocuments(
        context: ProcessorContext
    ): List<ScoredDocument<MemoryEntityData>> {
        throw UnsupportedOperationException("Not implemented")
    }

    override fun getRetrieveResult(context: ProcessorContext): MagicRecallRetrievalResponse {
        return try {
            TaskUtils.getProducerOutputOrNull<MagicRecallResponseConverterProducerOutput>(
                RESPONSE_CONVERTER_NODE_NAME,
                context,
            )
            ?.magicRecallRetrievalResponse ?: MagicRecallRetrievalResponse()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get retrieve result, returning empty response.", e)
            MagicRecallRetrievalResponse()
        }
    }

    private fun buildResponseConverterInput(
        context: ProcessorContext,
        entityResults: List<ScoredDocument<L1Data>>,
        entityPropertyResults: List<EntityPropertyResult>,
    ): MagicRecallResponseConverterProducerInput =
        MagicRecallResponseConverterProducerInput(
            entityResults = entityResults,
            entityPropertyResults = entityPropertyResults,
            nodeStatus =
                MagicRecallRetrievalNodesStatus(
                  memoryDocumentRetrievalStatus =
                    ProducerStatus(errorCode = null, producerOutputCount = entityPropertyResults.size),
                ),
        )

    private fun getQueryEmbedding(context: ProcessorContext): EmbeddingData =
        TaskUtils.getRequiredProducerOutput<QueryEmbeddingProducerOutput>(
                QUERY_EMBEDDING_NODE_NAME,
                context,
            )
            .embeddings
            .first()

    private fun getRetrievedEntityDataList(context: ProcessorContext): List<ScoredDocument<L1Data>> =
        TaskUtils.getRequiredProducerOutput<EntityDataRetrievalProducerOutput>(
                ENTITY_RETRIEVAL_NODE_NAME,
                context,
            )
            .documents

    private fun getRetrievedEntityPropertyDataList(
      context: ProcessorContext
    ): List<EntityPropertyResult> =
      TaskUtils.getRequiredProducerOutput<EntityPropertyDataRetrievalProducerOutput>(
          ENTITY_PROPERTY_DATA_RETRIEVAL_NODE_NAME,
          context,
        )
        .entityPropertyResults

    private fun MagicRecallRetrievalResponse.toLegacyEntitySearchResponse(): MemorySearchResponse =
      MemorySearchResponse(
        results = results,
        // TODO: add additional result
        additionalResult = LegacyAdditionalResult(),
      )

    companion object {
        private const val TAG = "MagicRecallRetrievalFlowV2Impl"

        val QUERY_EMBEDDING_NODE_NAME = NodeName("QueryEmbeddingNode")
        val ENTITY_RETRIEVAL_NODE_NAME = NodeName("EntityRetrievalNode")
        val ENTITY_PROPERTY_DATA_RETRIEVAL_NODE_NAME = NodeName("EntityPropertyDataRetrievalNode")
        val RESPONSE_CONVERTER_NODE_NAME = NodeName("ResponseConverterNode")

        private const val KEYWORD_TYPE = "KEYWORD"
        private const val PROPER_NOUN_TYPE = "PROPER_NOUN"
    }
}
