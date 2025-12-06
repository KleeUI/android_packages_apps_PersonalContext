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
import com.android.personalcontext.common.proto.SessionResultsProto.IntentKeywordExtractionTaskEventCache
import com.android.personalcontext.common.proto.SessionResultsProto.SessionData
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.task.LoggableTaskEvent

/** Event for Intent Keyword Extraction results. */
data class IntentKeywordExtractionTaskEvent(
    val response: IntentKeywordExtractionResponse? = null,
    val query: String? = null,
) : LoggableTaskEvent, Cacheable {
    override val cacheConverterType: CacheConverterType =
        CacheConverterType.TYPE_INTENT_KEYWORD_EXTRACTION_TASK_EVENT
}

/** Cache converter for [IntentKeywordExtractionTaskEvent]. */
class IntentKeywordExtractionTaskEventCacheConverter : SessionCacheConverter {
    override fun toSessionData(cacheable: Cacheable): SessionData {
        require(cacheable is IntentKeywordExtractionTaskEvent) {
            "Cacheable is not IntentKeywordExtractionTaskEvent"
        }
        return SessionData.newBuilder()
            .setIntentKeywordExtractionTaskEventCache(
                IntentKeywordExtractionTaskEventCache.newBuilder()
                    .setResponse(
                        cacheable.response ?: IntentKeywordExtractionResponse.getDefaultInstance()
                    )
                    .setQuery(cacheable.query ?: "")
                    .build()
            )
            .build()
    }

    override fun fromSessionData(sessionData: SessionData): Cacheable {
        require(sessionData.hasIntentKeywordExtractionTaskEventCache()) {
            "Session data doesn't contain IntentKeywordExtractionTaskEventCache"
        }
        with(sessionData.intentKeywordExtractionTaskEventCache) {
            return IntentKeywordExtractionTaskEvent(response = this.response, query = this.query)
        }
    }
}
