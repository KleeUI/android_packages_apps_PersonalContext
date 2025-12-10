/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.storage.appsearch

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.storage.config.DataSource

/** Manages L1+ Memory read/write via AppSearch. */
interface MemoryAppSearchManager {
  /**
   * Search for memory entities by text match.
   *
   * @param query the queries to search for. If there are multiple queries, they will be OR'ed.
   * @param querySpec the query spec for entity text match search.
   * @return the list of memory entities that match the query and filters.
   */
  suspend fun entityTextMatchWithFilters(
    query: List<String>?,
    querySpec: EntityTextMatchQuerySpec = EntityTextMatchQuerySpec(),
  ): List<GenericDocument>
}

/**
 * The query spec for entity text match search.
 *
 * @property attributeNames Filter the attribute names to fetch from. If there are multiple attribute names,
 *   they will be OR'ed.
 * @property maxResultNumber The max number of results to return.
 * @property sourceDataSources Filter the source data types to fetch from. If unset, fetch from all
 *   data source types that fit for the specified search config. If there are multiple source data
 *   types, they will be OR'ed.
 * @property servedProjections The projections to serve for the search. If null, serve all fields.
 *   It should be a list of pairs, where the first element is the document schema name, and the
 *   second element is the list of fields to serve, e.g.,
 *   [("Person", listOf("displayName", "givenName")), ("Hotel", listOf("name", "address"))].
 * @property matchAllQueries If true, match all queries. If false, match at least one query.
 * @property timeRange Filter the entities by time range. If null, no filter.
 */
data class EntityTextMatchQuerySpec(
  val attributeNames: List<String>? = null,
  val maxResultNumber: Int? = null,
  val sourceDataSources: List<DataSource>? = null,
  val servedProjections: List<Pair<String, List<String>>>? = null,
  val matchAllQueries: Boolean = false,
  val timeRange: Pair<Long?, Long?>? = null,
)

/**
 * The query spec to build search spec for AppSearch.
 *
 * @property maxResultNumber The max number of results to return.
 * @property textMatchScoreWeight The weight of text match score in the final ranking score.
 * @property servedProjections The projections to serve for the search. If null, serve all fields.
 *   It should be a list of pairs, where the first element is the document schema name, and the
 *   second element is the list of fields to serve, e.g.,
 *   [("Person", listOf("displayName", "givenName")), ("Hotel", listOf("name", "address"))].
 * @property filterProperties The filter properties to match the search queries. Only when the
 *   queries match the filter properties will be returned. If null for one schema, it will not be
 *   filtered. It should be a list of pairs, where the first element is the document schema name,
 *   and the second element is the list of properties to filter, e.g.,
 *   [("Person", listOf("displayName", "givenName")), ("Hotel", listOf("name", "address"))].
 */
data class QuerySpec(
  val maxResultNumber: Int? = null,
  val textMatchScoreWeight: Double = 1.0,
  val servedProjections: List<Pair<String, List<String>>>? = null,
  val filterProperties: List<Pair<String, List<String>>>? = null,
)