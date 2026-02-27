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

package com.android.personalcontext.memorygeneration.annotators

import android.util.Log
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.MgFilter.MgFilterResult
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.android.personalcontext.storage.l0data.EmailL0Data
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.MessageL0Data
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MgFilterImpl @Inject constructor(mgConfigReader: MemoryGenerationConfig) : MgFilter {
    private val messageFilterRegexPattern: Pattern? =
        if (mgConfigReader.messageFilterRegex.isBlank()) {
            null
        } else {
            try {
                Pattern.compile(
                    mgConfigReader.messageFilterRegex,
                    Pattern.CASE_INSENSITIVE or Pattern.DOTALL,
                )
            } catch (e: PatternSyntaxException) {
                Log.e(TAG, "Error: Failed to compile messageFilterRegex.")
                null
            }
        }

    override fun checkFilterForL0DataMg(
        l0Data: L0Data,
        queryTimeMs: Long,
        allSameSourceL0Data: List<L0Data>,
    ): MgFilterResult {
        return when (l0Data) {
            is MessageL0Data -> {
                shouldFilterMessageL0DataForMg(l0Data, queryTimeMs)
            }
            is ContactL0Data -> MgFilterResult(isExcluded = false)
            is EmailL0Data -> TODO()
        }
    }

    private fun shouldFilterMessageL0DataForMg(
        l0Data: MessageL0Data,
        queryTimeMs: Long,
    ): MgFilterResult {
        // Exclude short messages.
        val exclusionReasons = mutableListOf<String>()
        if (l0Data.text.split(" ").size < MIN_MESSAGE_LENGTH_FOR_MG) {
            exclusionReasons.add("Message: Short message")
        }
        // Check if message is needed to be filtered before grouping.
        var isExcludedBeforeGrouping = false
        if (l0Data.updateTimeMs < (queryTimeMs - MESSAGE_TTL_MS)) {
            exclusionReasons.add("Message: too old data")
            isExcludedBeforeGrouping = true
        }
        val sender = l0Data.document.participant
        // Drop message if sender is null to avoid serving spam messages. b/429293829
        // After b/399494259 all participant will be donated.
        if (sender == null) {
            exclusionReasons.add("Message unsecure: sender is null")
            isExcludedBeforeGrouping = true
        } else {
            if (sender.isSpam == true) {
                exclusionReasons.add("Message unsecure: sender is spam")
                isExcludedBeforeGrouping = true
            }
            if (sender.isBlocked == true) {
                exclusionReasons.add("Message unsecure: sender is blocked")
                isExcludedBeforeGrouping = true
            }
            // If the isSpam / isBlocked field not populated, it means the schema update is not
            // finished.
            // The participant is in contacts since only contacts sender will be indexed now.
            // In this case we'll keep the message
        }

        if (
            messageFilterRegexPattern != null &&
                messageFilterRegexPattern.matcher(l0Data.text).find()
        ) {
            exclusionReasons.add("Message: drop by regex filter")
        }
        val isExcluded = exclusionReasons.isNotEmpty()
        return MgFilterResult(
            isExcluded = isExcluded,
            exclusionReasons = exclusionReasons,
            isExcludedBeforeGrouping = isExcludedBeforeGrouping,
        )
    }

    override suspend fun checkFilterForMgTier2(
        l0DocAndL1Metadata: L0DocAndL1Metadata
    ): MgFilterResult = MgFilterResult(isExcluded = false)

    private companion object {
        const val TAG = "MgFilterImpl"
        const val MIN_MESSAGE_LENGTH_FOR_MG = 5

        // Message L0 is permanent, we set to ttl 180 days to avoid serving too old messages.
        const val MESSAGE_TTL_MS = 180 * 24 * 60 * 60 * 1000L // 180 days
    }
}
