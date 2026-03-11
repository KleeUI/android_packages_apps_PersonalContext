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

package com.android.personalcontext.common.rag.shared

// Wrap all query specs used by AppSearchUtils.
object AppSearchQuerySpec {
  /**
   * The query spec for fetching documents.
   *
   * @property namespace the namespace to search.
   * @property packageName The package to fetch data from.
   * @property schemaNames the document schema names.
   * @property maxResult Num of max results to fetch. Null means not set maxResult.
   * @property databaseName The database name to fetch data from. Null means all databases.
   */
  data class GlobalGetDocSpec(
    val namespace: String,
    val packageName: String,
    val schemaNames: List<String> = emptyList(),
    val maxResult: Int? = null,
    val databaseName: String? = null,
  )
}