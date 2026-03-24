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

package com.android.personalcontext.task.processor.magicrecall

import android.service.personalcontext.hint.PublishedContextHint
import android.service.personalcontext.insight.DisplayInsight
import android.service.personalcontext.insight.InsightDisplayDetails
import com.android.personalcontext.common.cache.Cacheable
import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.magicrecall.data.RecallSuggestionResult
import com.android.personalcontext.task.LoggableTaskResponse

/** Response for ChatMagicRecallTask. */
data class ChatMagicRecallTaskResponse(
    val response: RecallSuggestionResult,
    val recallTaskDetails: RecallTaskDetails,
) : LoggableTaskResponse, Cacheable {
    fun toDisplayInsights(hint: PublishedContextHint): List<DisplayInsight> {
        // TODO: Update once results are returned as list
        val results: List<String> = if (response.temp == null) {
             emptyList()
        } else {
            listOf(response.temp)
        }

        return results.map { result ->
            DisplayInsight.Builder(InsightDisplayDetails.Builder(result).build())
                .addOriginHint(hint)
                .build()
        }
    }

    override fun isLoggedInEvaluation(): Boolean = true

    override val cacheConverterType: CacheConverterType =
        CacheConverterType.TYPE_CHAT_MAGIC_RECALL_TASK_RESPONSE
}

// TODO(jiuyu): Implement ChatMagicRecallTaskResponseCacheConverter when RecallSuggestionResult is
// ready
