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

/**
 * The rank result on a scored document.
 *
 * @param score The score of the scored document, which will be reorderd in descending order.
 * @param reason The reason of the score, if any.
 */
data class RankerResult(val score: Double, val reason: String? = null)

/**
 * A function that takes a scored document and returns a rank result.
 *
 * @param candidate The scored document to rank.
 * @return The rank result.
 */
typealias DocumentRanker<T> = (candidate: ScoredDocument<T>) -> RankerResult

/**
 * A rule that can be used to rank scored documents. The element will be ranked by the score in
 * descending order.
 *
 * @param name The name of the rank rule.
 * @param createRanker A function that creates a ranker function for a list of scored documents.
 */
interface RankerRule<T : Document<T>> {
  val name: String

  fun createRanker(items: List<ScoredDocument<T>>): DocumentRanker<T>
}