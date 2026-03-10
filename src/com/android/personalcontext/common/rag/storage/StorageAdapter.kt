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

package com.android.personalcontext.common.rag.storage

import com.android.personalcontext.common.rag.agent.retrieve.SearchRequest
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentConfig
import com.android.personalcontext.common.rag.document.StorageSchemaConfig


/**
 * An adapter for interacting with a specific storage backend (e.g., AppSearch, Room).
 *
 * This interface abstracts the underlying storage mechanism, providing a consistent way to perform
 * CRUD (Create, Read, Update, Delete) and search operations on documents.
 */
interface StorageAdapter {
  /** Saves a list of data to the storage. */
  suspend fun save(dataList: List<Any>, storageSchemaConfig: StorageSchemaConfig)

  /** Retrieves data from storage based on a list of IDs. */
  suspend fun get(ids: List<String>, storageSchemaConfig: StorageSchemaConfig): List<Any>

  /** Retrieves all data of a specific type from storage. */
  suspend fun <T : Document<T>> getAll(documentConfig: DocumentConfig<T>): List<Any>

  /** Deletes data from storage based on a list of IDs. */
  suspend fun delete(ids: List<String>, storageSchemaConfig: StorageSchemaConfig)

  /** Deletes all data of a specific type from storage. */
  suspend fun deleteAll(storageSchemaConfig: StorageSchemaConfig)

  /** Searches for data in storage based on a search request. */
  suspend fun <T : Document<T>> search(
    documentConfig: DocumentConfig<T>,
    searchRequest: SearchRequest<T>,
  ): List<SearchResultItem>
}

data class SearchResultItem(
  val data: Any,
  val score: Double,
  val textMatchScore: Double?,
  val embeddingMatchScores: List<Double>?,
) {
  companion object {
    const val KEY_SCORE = "score"
    const val KEY_TEXT_MATCH_SCORE = "text_match_score"
    const val KEY_EMBEDDING_MATCH_SCORES = "embedding_match_scores"

    fun SearchResultItem.toDebugInfo(): Map<String, Any?> =
      mapOf(
        KEY_SCORE to score,
        KEY_TEXT_MATCH_SCORE to textMatchScore,
        KEY_EMBEDDING_MATCH_SCORES to embeddingMatchScores,
      )
  }
}