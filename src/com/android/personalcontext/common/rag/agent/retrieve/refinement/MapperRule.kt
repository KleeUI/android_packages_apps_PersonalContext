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

import com.android.personalcontext.common.rag.agent.retrieve.AttributeKey
import com.android.personalcontext.common.rag.agent.retrieve.AttributeStore
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.document.Document

/**
 * The mapper result on a scored document.
 *
 * @param extraInfo The attribute store for storing any additional information about the document.
 */
data class MapperResult(val extraInfo: AttributeStore = AttributeStore()) {
  fun toDebugString(): String =
    extraInfo
      .getAttributes()
      .map {
        val valueString =
          if (it.value is ScoredDocument<*>) {
            (it.value as ScoredDocument<*>).toSimpleString()
          } else {
            it.value.toString()
          }
        "${it.key.name}=${valueString}"
      }
      .joinToString(", ", "(", ")")
}

/**
 * A function that takes a scored document and returns a mapper result.
 *
 * @param document The scored document to map.
 * @return The mapper result.
 */
typealias DocumentMapper<T> = (document: ScoredDocument<T>) -> MapperResult

/**
 * A rule that can be used to do a `map` process on scored documents. The mapper rule will be
 * applied to each scored document in the list. And the returned mapper result extraInfo will be
 * merged into the original scored document's extraInfo.
 *
 * @param name The name of the mapper rule.
 * @param createMapper A function that creates a mapper function for a list of scored documents.
 */
interface MapperRule<T : Document<T>> {
  val name: String

  suspend fun createMapper(items: List<ScoredDocument<T>>): DocumentMapper<T>

  companion object {
    fun <V : Any> buildMapperResult(key: AttributeKey<V>, value: V): MapperResult {
      return MapperResult(extraInfo = AttributeStore().apply { set(key, value) })
    }
  }
}