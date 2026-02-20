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
 * The filter result on a scored document.
 *
 * @param passed Whether the scored document passed the filter check.
 * @param reason The reason for the filter result.
 */
data class FilterResult(val passed: Boolean = true, val reason: String? = null)

/**
 * A function that takes a scored document and returns a filter result.
 *
 * @param item The scored document to filter.
 * @param index The index of the scored document in the list.
 * @return The filter result.
 */
typealias DocumentFilter<T> = (item: ScoredDocument<T>, index: Int) -> FilterResult

/**
 * A rule that can be used to filter scored documents.
 *
 * @param name The name of the filter rule.
 * @param createFilter A function that creates a filter function for a list of scored documents.
 */
interface FilterRule<T : Document<T>> {
  val name: String

  fun createFilter(items: List<ScoredDocument<T>>): DocumentFilter<T>
}