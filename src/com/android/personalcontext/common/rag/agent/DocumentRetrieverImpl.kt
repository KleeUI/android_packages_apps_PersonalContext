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
import com.android.personalcontext.common.rag.logger.RagDebugLogger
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
  private val logger: RagDebugLogger,
  private val eventDispatcher: EventDispatcher,
  private val timeSource: TimeSource,
  private val longIdGenerator: UuidGenerator<Long>,
) : DocumentRetriever {
  override suspend fun <T : Document<T>> retrieve(
    request: RetrieveRequest<T>,
    loggingSource: LoggingSource,
  ): RetrieveResponse<T> {
    throw UnsupportedOperationException("Not implemented")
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
}