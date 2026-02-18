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

package com.android.personalcontext.common.rag.agent.retrieve.refinement

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.logger.RagDebugLogger
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_DOCUMENT_TYPE
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_FILTER_RESULT
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_ID
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_MAPPER_RESULT
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_PASSED
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_RANKER_RESULT
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_REASON
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_RESULT
import com.android.personalcontext.common.rag.logger.RagDebugLogger.Companion.KEY_SCORE
import java.util.logging.Level

enum class RefinementStepType {
  FILTER,
  MAPPER,
  RANKER,
}

/**
 * A refinement step is a single step in the refinement process. It can be one of several types,
 * such as a filter, mapper, or ranker.
 */
// TODO: Add sealed modifier and clean up mocks of this type
interface RefinementStep<T : Document<T>> {
  val name: String
  val type: RefinementStepType

  suspend fun apply(items: List<ScoredDocument<T>>, logger: RagDebugLogger): List<ScoredDocument<T>>
}

/** A refinement step that filters documents based on a filter rule. */
class FilterStep<T : Document<T>>(val filterRule: FilterRule<T>) : RefinementStep<T> {
  override val name: String
    get() = "FilterStep ${filterRule.name}"

  override val type: RefinementStepType
    get() = RefinementStepType.FILTER

  override suspend fun apply(
    items: List<ScoredDocument<T>>,
    logger: RagDebugLogger,
  ): List<ScoredDocument<T>> {
    val documentType = items.firstOrNull()?.documentId?.documentType
    return logger.logSpan(Level.INFO, name, documentType) {
      val filter = filterRule.createFilter(items)
      items.filterIndexed { index, item ->
        val result = filter(item, index)
        logger.logNonPii(Level.INFO) {
          put(
            KEY_FILTER_RESULT,
            mapOf(
              KEY_ID to item.documentId.id,
              KEY_PASSED to result.passed,
              KEY_REASON to result.reason,
            ),
          )
        }
        result.passed
      }
    }
  }
}

/** A refinement step that maps documents based on a mapper rule. */
class MapperStep<T : Document<T>>(val mapperRule: MapperRule<T>) : RefinementStep<T> {
  override val name: String
    get() = "MapperStep ${mapperRule.name}"

  override val type: RefinementStepType
    get() = RefinementStepType.MAPPER

  override suspend fun apply(
    items: List<ScoredDocument<T>>,
    logger: RagDebugLogger,
  ): List<ScoredDocument<T>> {
    val documentType = items.firstOrNull()?.documentId?.documentType
    return logger.logSpan(Level.INFO, name, documentType) {
      val mapper = mapperRule.createMapper(items)
      items.map { item ->
        val mapperResult = mapper(item)
        logger.logNonPii(Level.INFO) {
          put(
            KEY_MAPPER_RESULT,
            mapOf(KEY_ID to item.documentId.id, KEY_RESULT to mapperResult.toDebugString()),
          )
        }
        val mergedExtraInfo = item.extraInfo.merge(mapperResult.extraInfo)
        item.copy(extraInfo = mergedExtraInfo)
      }
    }
  }
}

/** A refinement step that ranks documents based on a rank rule. */
class RankerStep<T : Document<T>>(val rankerRule: RankerRule<T>) : RefinementStep<T> {
  override val name: String
    get() = "RankerStep ${rankerRule.name}"

  override val type: RefinementStepType
    get() = RefinementStepType.RANKER

  override suspend fun apply(
    items: List<ScoredDocument<T>>,
    logger: RagDebugLogger,
  ): List<ScoredDocument<T>> {
    val documentType = items.firstOrNull()?.documentId?.documentType
    return logger.logSpan(Level.INFO, name, documentType) {
      val ranker = rankerRule.createRanker(items)
      items
        .map {
          val result = ranker(it)
          logger.logNonPii(Level.INFO) {
            put(
              KEY_RANKER_RESULT,
              mapOf(
                KEY_ID to it.documentId.id,
                KEY_SCORE to result.score,
                KEY_REASON to result.reason,
              ),
            )
          }
          it to result.score
        }
        .sortedByDescending { it.second }
        .map { it.first }
    }
  }
}

private suspend fun <T : Document<T>> RagDebugLogger.logDocumentType(document: ScoredDocument<T>?) {
  if (document == null) return
  this.logNonPii(Level.INFO) { put(KEY_DOCUMENT_TYPE, document.documentId.documentType) }
}