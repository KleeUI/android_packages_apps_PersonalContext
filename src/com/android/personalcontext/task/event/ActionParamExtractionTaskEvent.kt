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

package com.android.personalcontext.task.event

import com.android.personalcontext.common.cache.Cacheable
import com.android.personalcontext.common.cache.SessionCacheConverter
import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.common.proto.SessionResultsProto.ActionParamExtractionTaskEventCache
import com.android.personalcontext.common.proto.SessionResultsProto.SessionData
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.task.LoggableTaskEvent

/** Event for Action Param Extraction results. */
data class ActionParamExtractionTaskEvent(val responses: List<ActionParamExtractionResponse>) :
    LoggableTaskEvent, Cacheable {
    override val cacheConverterType: CacheConverterType =
        CacheConverterType.TYPE_ACTION_PARAM_EXTRACTION_TASK_EVENT
}

/** Cache converter for [ActionParamExtractionTaskEvent]. */
class ActionParamExtractionTaskEventCacheConverter : SessionCacheConverter {
    override fun toSessionData(cacheable: Cacheable): SessionData {
        require(cacheable is ActionParamExtractionTaskEvent) {
            "Cacheable is not ActionParamExtractionTaskEvent"
        }
        return SessionData.newBuilder()
            .setActionParamExtractionTaskEventCache(
                ActionParamExtractionTaskEventCache.newBuilder()
                    .addAllResponses(cacheable.responses)
                    .build()
            )
            .build()
    }

    override fun fromSessionData(sessionData: SessionData): Cacheable {
        require(sessionData.hasActionParamExtractionTaskEventCache()) {
            "Session data doesn't contain ActionParamExtractionTaskEventCache"
        }
        with(sessionData.actionParamExtractionTaskEventCache) {
            return ActionParamExtractionTaskEvent(responses = this.responsesList)
        }
    }
}
