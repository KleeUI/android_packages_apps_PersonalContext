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


import com.android.personalcontext.common.rag.agent.retrieve.refinement.RefinementStepType
import java.time.Instant

/** Base event interface for RAG agent. */
sealed interface RagEvent

/**
 * Event payload for the start of a retrieve operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property startTime The time when the operation started.
 */
data class RetrieveStartEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val startTime: Instant,
) : RagEvent

/**
 * Event payload for the end of a retrieve operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property latencyMillis The total time spent in the retrieve operation.
 * @property outputCount The number of documents returned by the retrieve operation.
 * @property generateEmbedding True if query embedding generation was part of this operation.
 * @property useTextQuery True if a text query was used in the search phase.
 * @property useEmbeddingQuery True if an embedding query was used in the search phase.
 * @property documentType The type of the document being retrieved.
 */
data class RetrieveEndEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val latencyMillis: Long,
  val outputCount: Int,
  val generateEmbedding: Boolean,
  val useTextQuery: Boolean,
  val useEmbeddingQuery: Boolean,
  val documentType: String,
) : RagEvent

/**
 * Event payload for the start of a generateQueryEmbedding operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property startTime The time when the operation started.
 */
data class GenerateQueryEmbeddingStartEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val startTime: Instant,
) : RagEvent

/**
 * Event payload for the end of a generateQueryEmbedding operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property latencyMillis The total time spent in the generateQueryEmbedding operation.
 * @property outputCount The number of embeddings generated.
 * @property modelName The name of the model used for embedding generation.
 */
data class GenerateQueryEmbeddingEndEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val latencyMillis: Long,
  val outputCount: Int,
  val modelName: String,
) : RagEvent

/**
 * Event payload for the start of a search operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property startTime The time when the operation started.
 */
data class SearchStartEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val startTime: Instant,
) : RagEvent

/**
 * Event payload for the end of a search operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property latencyMillis The total time spent in the search operation.
 * @property outputCount The number of documents returned by the search operation.
 * @property useTextQuery True if a text query was used in the search phase.
 * @property useEmbeddingQuery True if an embedding query was used in the search phase.
 * @property documentType The type of the document being searched.
 */
data class SearchEndEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val latencyMillis: Long,
  val outputCount: Int,
  val useTextQuery: Boolean,
  val useEmbeddingQuery: Boolean,
  val documentType: String,
) : RagEvent

/**
 * Event payload for the start of a refinement operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property startTime The time when the operation started.
 */
data class RefinementStartEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val startTime: Instant,
) : RagEvent

/**
 * Event payload for the end of a refinement operation.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property latencyMillis The total time spent in the refinement operation.
 * @property inputCount The number of documents before refinement.
 * @property outputCount The number of documents after refinement.
 * @property refinementCount The number of refinement steps applied.
 * @property documentType The type of the document being refined.
 */
data class RefinementEndEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val latencyMillis: Long,
  val inputCount: Int,
  val outputCount: Int,
  val refinementCount: Int,
  val documentType: String,
) : RagEvent

/**
 * Event payload for the start of a single refinement step.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property startTime The time when the operation started.
 */
data class RefinementStepStartEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val startTime: Instant,
) : RagEvent

/**
 * Event payload for the end of a single refinement step.
 *
 * @property loggingSource The source that initiated the logging.
 * @property logId A unique identifier to correlate events within a single retrieve operation.
 * @property latencyMillis The total time spent in this refinement step.
 * @property inputCount The number of documents before this refinement step.
 * @property outputCount The number of documents after this refinement step.
 * @property name The name of the refinement step.
 * @property type The type of the refinement step.
 */
data class RefinementStepEndEvent(
  val loggingSource: LoggingSource,
  val logId: Long,
  val latencyMillis: Long,
  val inputCount: Int,
  val outputCount: Int,
  val name: String?,
  val type: RefinementStepType?,
) : RagEvent