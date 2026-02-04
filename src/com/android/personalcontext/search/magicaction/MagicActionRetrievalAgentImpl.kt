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

import com.android.personalcontext.search.MemorySearchAgent
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.QuerySearchInfo
import com.android.personalcontext.search.proto.SearchConfigsProto.SemanticSearchConfigs
import javax.inject.Inject

class MagicActionRetrievalAgentImpl
@Inject
internal constructor(private val memorySearchAgent: MemorySearchAgent) : MagicActionRetrievalAgent {
    override suspend fun retrieve(
        request: MagicActionRetrievalRequest,
        flags: MagicActionRetrievalFlags,
    ): MagicActionRetrievalResponse {
        val response = memorySearchAgent.search(request.toMemorySearchRequest(flags))
        return MagicActionRetrievalResponse(
            results = response.results,
            memoryResultRelatedInfos = response.additionalResult.memoryResultRelatedInfos,
        )
    }

    private companion object {
        fun MagicActionRetrievalRequest.toMemorySearchRequest(flags: MagicActionRetrievalFlags) =
            MemorySearchRequest(
                querySearchInfo =
                    QuerySearchInfo(
                        query = query,
                        entityTypeFilters = listOf(entityTypeFilters),
                        namedEntities = namedEntities,
                        dateTimes = dateTimes,
                        isPrefixSearch = false,
                        locale = locale,
                        searchConfigs = SemanticSearchConfigs.getDefaultInstance(),
                        enableEntityTypeSpecificFiltering = enablePostProcessing,
                        skipEntityRetrieval = skipEntityRetrieval,
                    ),
                queryTimeMs = queryTimeMs,
                sourceDataSources = enabledDataSources,
                sessionId = sessionId,
            )
    }
}
