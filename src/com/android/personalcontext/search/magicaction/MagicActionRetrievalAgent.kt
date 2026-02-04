/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.search.magicaction

import com.android.personalcontext.model.proto.common.NamedEntityProto.NamedEntity
import com.android.personalcontext.search.MemoryRelatedInfo
import com.android.personalcontext.search.MemorySearchResult
import com.android.personalcontext.shared.proto.DateTimeProto.DateTime
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.config.DataSource

interface MagicActionRetrievalAgent {
    suspend fun retrieve(
        request: MagicActionRetrievalRequest,
        flags: MagicActionRetrievalFlags,
    ): MagicActionRetrievalResponse
}

data class MagicActionRetrievalRequest(
    // The query used to search memory.
    val query: String = "",

    // The request query time in ms used for retrieval. If it is set, use it as the query
    // time (usually for evaluation). If unset, will apply as the current time.
    val queryTimeMs: Long? = null,

    // The intent type filters applied on entity. If empty, no filtering.
    // If there are multiple lists, will prioritize the results with more entities from one memory.
    val entityTypeFilters: List<EntityTypeFilter> = emptyList(),

    // Named entities (e.g. keywords, datetime) extracted from query to improve search.
    val namedEntities: List<NamedEntity> = emptyList(),

    // The query dateTime extracted from context. It will be used in recency based ranking.
    // The datetimes are defined as range. If it is a datetime point, please set both start and
    // end time to the same value.
    val dateTimes: List<DateTime> = emptyList(),

    // The locale of the query. If not set, will use the system default locale as the fallback. If
    // the
    // locale is not supported, will use "en" as the fallback.
    val locale: String? = null,

    // Data sources enabled. It is used to filter out specific Ephemeral data captured from
    // unenabled
    // data sources.
    val enabledDataSources: List<DataSource>? = null,

    // The id of the session that the search request belongs to. If the search request is not
    // initiated from a session, set it to 0.
    val sessionId: Long = 0,

    // Whether to skip entity retrieval and only return the memory wrapper data. If true, the search
    // results will live in MemoryRelatedInfo inside AdditionalResult.
    // Currently the only use case is for Magic Action to get the memory info from Gmail data
    // source.
    val skipEntityRetrieval: Boolean = false,

    // Whether to enable post-process (eg. enable entity type specific filtering).
    // Set to false by magic action when searching emails.
    val enablePostProcessing: Boolean = true,
)

data class MagicActionRetrievalResponse(
    // The results of the search.
    val results: List<MemorySearchResult> = emptyList(),
    val memoryResultRelatedInfos: List<MemoryRelatedInfo> = emptyList(),
)

data class MagicActionRetrievalFlags(
    // TODO: b/454377988 - update with real config.
    val temp: String
)
