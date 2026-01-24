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

package com.android.personalcontext.search.magicrecall

import com.android.personalcontext.search.MemorySearchAgent
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.QuerySearchInfo
import com.android.personalcontext.search.proto.SearchConfigsProto.SemanticSearchConfigs
import javax.inject.Inject

class MagicRecallRetrievalAgentV1Impl
@Inject
internal constructor(private val memorySearchAgent: MemorySearchAgent) : MagicRecallRetrievalAgent {
    override suspend fun retrieve(
        request: MagicRecallRetrievalRequest
    ): MagicRecallRetrievalResponse {
        val response = memorySearchAgent.search(request.toMemorySearchRequest())
        return MagicRecallRetrievalResponse(results = response.results)
    }

    private companion object {
        fun MagicRecallRetrievalRequest.toMemorySearchRequest() =
            MemorySearchRequest(
                querySearchInfo =
                    QuerySearchInfo(
                        query = query,
                        entityTypeFilters = listOf(entityTypeFilters),
                        namedEntities = namedEntities,
                        dateTimes = dateTimes,
                        isPrefixSearch = false,
                        locale = locale,
                        queryEmbedding = queryEmbedding,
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
