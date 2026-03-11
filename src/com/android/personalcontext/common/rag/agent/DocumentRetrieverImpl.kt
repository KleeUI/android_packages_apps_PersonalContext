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

import com.android.personalcontext.common.rag.agent.retrieve.EmbeddingQuery.Companion.toDebugInfo
import com.android.personalcontext.common.rag.agent.retrieve.RankingStrategy.Companion.toDebugInfo
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.SearchRequest
import com.android.personalcontext.common.rag.agent.retrieve.refinement.RefinementStep
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.logger.RagDebugLogger
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_DOCUMENT_TYPE
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_ID
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_NAMESPACE
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_RESULT
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_STORAGE_TYPE
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.search.EmbeddingUtils
import java.lang.UnsupportedOperationException
import java.time.Duration
import java.util.logging.Level
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope


@Singleton
class DocumentRetrieverImpl
@Inject
internal constructor(
  private val embeddingUtils: EmbeddingUtils,
  private val registry: RagInfraRegistry,
  private val logger: RagDebugLogger,
  private val eventDispatcher: EventDispatcher,
  private val timeSource: TimeSource,
  private val longIdGenerator: UuidGenerator<Long>,
) : DocumentRetriever {
  override suspend fun <T : Document<T>> retrieve(
    request: RetrieveRequest<T>,
    loggingSource: LoggingSource,
  ): RetrieveResponse<T> {
    val documentType = request.searchRequest.documentType
    val loggingSource = request.searchRequest.loggingSource
    return logger.logSpan(Level.INFO, "retrieve", documentType) {
      val logId = longIdGenerator.randomUUID()
      val retrieveStartTime = timeSource.instant()
      eventDispatcher.dispatch(
        RetrieveStartEvent(
          loggingSource = loggingSource,
          logId = logId,
          startTime = retrieveStartTime,
        )
      )
      val embeddingQuery = request.searchRequest.embeddingQuery
      val searchRequest =
        if (
          embeddingQuery != null &&
            embeddingQuery.queryTexts?.isNotEmpty() == true &&
            embeddingQuery.embeddings.isNullOrEmpty()
        ) {
          val embeddings =
            generateQueryEmbeddingAndLog(embeddingQuery.queryTexts!!, loggingSource, logId)
          request.searchRequest.copy(
            embeddingQuery = embeddingQuery.copy(embeddings = embeddings, queryTexts = null)
          )
        } else {
          request.searchRequest
        }

      val searchResults = searchAndLog(searchRequest, loggingSource, logId)
      val refinedResults =
        refineScoredDocumentsAndLog(searchResults, request.refinementSteps, loggingSource, logId)
      RetrieveResponse(refinedResults).also {
        val retrieveEndTime = timeSource.instant()
        eventDispatcher.dispatch(
          RetrieveEndEvent(
            loggingSource = loggingSource,
            logId = logId,
            latencyMillis = Duration.between(retrieveStartTime, retrieveEndTime).toMillis(),
            outputCount = refinedResults.size,
            generateEmbedding = embeddingQuery != null,
            useTextQuery = embeddingQuery?.queryTexts?.isNotEmpty() == true,
            useEmbeddingQuery = embeddingQuery?.embeddings?.isNotEmpty() == true,
            documentType = documentType.name,
          )
        )
      }
    }
  }

  override suspend fun generateQueryEmbedding(
    queries: List<String>,
    loggingSource: LoggingSource,
  ): List<EmbeddingData> =
    generateQueryEmbeddingAndLog(queries, loggingSource, longIdGenerator.randomUUID())

  override suspend fun <T : Document<T>> search(
    searchSpec: SearchRequest<T>,
    loggingSource: LoggingSource,
  ): List<ScoredDocument<T>> {
    throw UnsupportedOperationException("Not implemented")
  }

  override suspend fun <T : Document<T>> refineScoredDocuments(
    scoredDocuments: List<ScoredDocument<T>>,
    refinementSteps: List<RefinementStep<T>>,
    loggingSource: LoggingSource,
  ): List<ScoredDocument<T>> {
    throw UnsupportedOperationException("Not implemented")
  }

  private suspend fun generateQueryEmbeddingAndLog(
    queries: List<String>,
    loggingSource: LoggingSource,
    logId: Long,
  ): List<EmbeddingData> =
      logger.logSpan(Level.INFO, "generateQueryEmbedding", null) {
      coroutineScope {
        val startTime = timeSource.instant()
        eventDispatcher.dispatch(
          GenerateQueryEmbeddingStartEvent(
            loggingSource = loggingSource,
            logId = logId,
            startTime = startTime,
          )
        )
        val embeddings =
          queries
            .map { query ->
              async {
                embeddingUtils.embedText(taskType = EmbeddingTaskType.RETRIEVAL_QUERY, text = query)
              }
            }
            .awaitAll()
            .filterNotNull()
        val endTime = timeSource.instant()
        eventDispatcher.dispatch(
          GenerateQueryEmbeddingEndEvent(
            loggingSource = loggingSource,
            logId = logId,
            latencyMillis = Duration.between(startTime, endTime).toMillis(),
            outputCount = embeddings.size,
            modelName = embeddings.firstOrNull()?.modelName ?: "",
          )
        )
        embeddings
      }
    }

  private suspend fun <T : Document<T>> searchAndLog(
    searchSpec: SearchRequest<T>,
    loggingSource: LoggingSource,
    logId: Long,
  ): List<ScoredDocument<T>> {
    return logger.logSpan(Level.INFO, "search", searchSpec.documentType) {
      val startTime = timeSource.instant()
      eventDispatcher.dispatch(
        SearchStartEvent(loggingSource = loggingSource, logId = logId, startTime = startTime)
      )
      val registration =
        registry.getRegistrationOrThrow(searchSpec.documentType, searchSpec.namespace)

      val documentConfig = registration.documentConfig
      val storageSchemaConfig = documentConfig.storageSchemaConfig
      val storageAdapter = registry.getStorageAdapterOrThrow(storageSchemaConfig)

      logger.logNonPii(Level.INFO) {
        put(KEY_DOCUMENT_TYPE, searchSpec.documentType)
        put(KEY_NAMESPACE, searchSpec.namespace)
        put(KEY_STORAGE_TYPE, storageSchemaConfig.storageType)
      }
      logger.logPii(Level.INFO) { putAll(searchSpec.embeddingQuery.toDebugInfo()) }
      logger.logNonPii(Level.INFO) { putAll(searchSpec.rankingStrategy.toDebugInfo()) }

      val searchResultItems = storageAdapter.search(documentConfig, searchSpec)
      logger.logNonPii(Level.INFO) { put("search_result_count", "${searchResultItems.size}") }

      // Convert SearchResultItem to ScoredDocument
      val searchResults =
        searchResultItems.map { searchResultItem ->
          val document = ConversionUtils.convertToDocument(searchResultItem.data, registration)
          logger.logNonPii(Level.INFO) { put(KEY_RESULT, mapOf(KEY_ID to document.documentId.id)) }
          ScoredDocument(
            document = document,
            score = searchResultItem.score,
            textMatchScore = searchResultItem.textMatchScore,
            embeddingMatchScores = searchResultItem.embeddingMatchScores,
          )
        }
      val endTime = timeSource.instant()
      eventDispatcher.dispatch(
        SearchEndEvent(
          loggingSource = loggingSource,
          logId = logId,
          latencyMillis = Duration.between(startTime, endTime).toMillis(),
          outputCount = searchResults.size,
          useTextQuery = searchSpec.embeddingQuery?.queryTexts?.isNotEmpty() == true,
          useEmbeddingQuery = searchSpec.embeddingQuery?.embeddings?.isNotEmpty() == true,
          documentType = searchSpec.documentType.name,
        )
      )
      searchResults
    }
  }

  private suspend fun <T : Document<T>> refineScoredDocumentsAndLog(
    scoredDocuments: List<ScoredDocument<T>>,
    refinementSteps: List<RefinementStep<T>>,
    loggingSource: LoggingSource,
    logId: Long,
  ): List<ScoredDocument<T>> {
    val documentType = scoredDocuments.firstOrNull()?.documentId?.documentType
    return logger.logSpan(Level.INFO, "refineScoredDocuments", documentType) {
      logger.logNonPii(Level.INFO) { put(KEY_REFINEMENT_STEPS, refinementSteps.size) }
      val startTime = timeSource.instant()
      eventDispatcher.dispatch(
        RefinementStartEvent(loggingSource = loggingSource, logId = logId, startTime = startTime)
      )
      val refinedResults =
        refinementSteps.fold(scoredDocuments) { documents, step ->
          val stepStartTime = timeSource.instant()
          val inputDocs = documents
          eventDispatcher.dispatch(
            RefinementStepStartEvent(
              loggingSource = loggingSource,
              logId = logId,
              startTime = stepStartTime,
            )
          )
          val stepResults = step.apply(documents, logger)
          val stepEndTime = timeSource.instant()
          eventDispatcher.dispatch(
            RefinementStepEndEvent(
              loggingSource = loggingSource,
              logId = logId,
              latencyMillis = Duration.between(stepStartTime, stepEndTime).toMillis(),
              inputCount = inputDocs.size,
              outputCount = stepResults.size,
              name = step.name,
              type = step.type,
            )
          )
          stepResults
        }
      val endTime = timeSource.instant()
      eventDispatcher.dispatch(
        RefinementEndEvent(
          loggingSource = loggingSource,
          logId = logId,
          latencyMillis = Duration.between(startTime, endTime).toMillis(),
          inputCount = scoredDocuments.size,
          outputCount = refinedResults.size,
          refinementCount = refinementSteps.size,
          documentType = documentType?.name ?: "",
        )
      )
      refinedResults
    }
  }

  private companion object {
    const val KEY_REFINEMENT_STEPS = "refinement_steps"
  }
}