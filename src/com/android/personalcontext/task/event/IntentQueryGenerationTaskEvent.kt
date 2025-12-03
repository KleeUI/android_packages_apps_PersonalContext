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
import com.android.personalcontext.common.proto.SessionResultsProto.IntentQueryGenerationTaskEventCache
import com.android.personalcontext.common.proto.SessionResultsProto.SessionData
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationResponse
import com.android.personalcontext.task.LoggableTaskEvent

/** Event for Intent Query Generation results. */
data class IntentQueryGenerationTaskEvent(
    val response: IntentQueryGenerationResponse? = null,
    val chatMessages: List<String> = emptyList(),
) : LoggableTaskEvent, Cacheable {

    override val cacheConverterType: CacheConverterType =
        CacheConverterType.TYPE_INTENT_QUERY_GENERATION_TASK_EVENT
}

/** Cache converter for [IntentQueryGenerationTaskEvent]. */
class IntentQueryGenerationTaskEventCacheConverter : SessionCacheConverter {

    override fun toSessionData(cacheable: Cacheable): SessionData {
        require(cacheable is IntentQueryGenerationTaskEvent) {
            "Cacheable is not IntentQueryGenerationTaskEvent"
        }
        return SessionData.newBuilder()
            .setIntentQueryGenerationTaskEventCache(
                IntentQueryGenerationTaskEventCache.newBuilder()
                    .setQueryGenerationResponse(
                        cacheable.response ?: IntentQueryGenerationResponse.getDefaultInstance()
                    )
                    .addAllChatMessages(cacheable.chatMessages)
                    .build()
            )
            .build()
    }

    override fun fromSessionData(sessionData: SessionData): Cacheable {
        require(sessionData.hasIntentQueryGenerationTaskEventCache()) {
            "Session data doesn't contain IntentQueryGenerationTaskEventCache"
        }
        with(sessionData.intentQueryGenerationTaskEventCache) {
            return IntentQueryGenerationTaskEvent(
                response = this.queryGenerationResponse,
                chatMessages = this.chatMessagesList,
            )
        }
    }
}
