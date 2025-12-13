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

package com.android.personalcontext.task.event

import com.android.personalcontext.common.cache.Cacheable
import com.android.personalcontext.common.cache.SessionCacheConverter
import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.common.proto.SessionResultsProto.EmbeddingData as ProtoEmbeddingData
import com.android.personalcontext.common.proto.SessionResultsProto.MemoryRetrievalTaskEventCache
import com.android.personalcontext.common.proto.SessionResultsProto.SessionData
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.task.LoggableTaskEvent

/** Event for Memory Retrieval results. */
data class MemoryRetrievalTaskEvent(val queryEmbedding: EmbeddingData? = null) :
    LoggableTaskEvent, Cacheable {
    override val cacheConverterType: CacheConverterType =
        CacheConverterType.TYPE_MEMORY_RETRIEVAL_TASK_EVENT
}

/** Cache converter for [MemoryRetrievalTaskEvent]. */
class MemoryRetrievalTaskEventCacheConverter : SessionCacheConverter {
    override fun toSessionData(cacheable: Cacheable): SessionData {
        require(cacheable is MemoryRetrievalTaskEvent) {
            "Cacheable is not MemoryRetrievalTaskEvent"
        }
        return SessionData.newBuilder()
            .setMemoryRetrievalTaskEventCache(
                MemoryRetrievalTaskEventCache.newBuilder()
                    .setQueryEmbedding(
                        ProtoEmbeddingData.newBuilder()
                            .setModelName(cacheable.queryEmbedding?.modelName ?: "")
                            .addAllEmbedding(cacheable.queryEmbedding?.embedding ?: emptyList())
                            .build()
                    )
                    .build()
            )
            .build()
    }

    override fun fromSessionData(sessionData: SessionData): Cacheable {
        require(sessionData.hasMemoryRetrievalTaskEventCache()) {
            "Session data doesn't contain MemoryRetrievalTaskEventCache"
        }
        with(sessionData.memoryRetrievalTaskEventCache) {
            return MemoryRetrievalTaskEvent(
                queryEmbedding =
                    EmbeddingData(
                        modelName = this.queryEmbedding.modelName,
                        embedding = this.queryEmbedding.embeddingList,
                    )
            )
        }
    }
}
