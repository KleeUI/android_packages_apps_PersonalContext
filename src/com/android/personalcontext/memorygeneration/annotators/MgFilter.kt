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

import com.android.personalcontext.storage.l0data.L0Data

/** Interface for Memory Generation filters. */
interface MgFilter {
    /**
     * Tier1 MG filter applied on L0 data.
     *
     * Returns true if the L0 data should not generate L1, while existing L1 from this L0 will get
     * DELETED in memory sync.
     *
     * @param l0Data the L0 data to check the filter.
     * @param queryTimeMs the query time.
     * @param allSameSourceL0Data all the L0 data views for the same L0 data type.
     */
    fun checkFilterForL0DataMg(
        l0Data: L0Data,
        queryTimeMs: Long,
        allSameSourceL0Data: List<L0Data> = emptyList(),
    ): MgFilterResult

    /**
     * Tier2 MG filter applied on <L0, L1> pair.
     *
     * Returns true if the <L0, L1> pair should not run MG, while existing L1 from this L0 will not
     * get deleted in memory sync.
     */
    suspend fun checkFilterForMgTier2(l0DocAndL1Metadata: L0DocAndL1Metadata): MgFilterResult

    data class MgFilterResult(
        /**
         * True if the data shouldn't be a memory. A message might be excluded because it's too
         * short (e.g., "OK"), but it still belongs in a group to provide context for other
         * messages.
         */
        val isExcluded: Boolean,
        /** The reason if the data should be excluded. */
        val exclusionReasons: List<String> = listOf(),
        /**
         * If the data should be excluded before grouping. This means the message is useless to the
         * entire grouping logic. If a message is from a blocked sender or is spam, the system wants
         * to drop it immediately so it never even enters the grouping algorithm.
         */
        val isExcludedBeforeGrouping: Boolean = false,
    ) {
        fun getReasonText(): String = exclusionReasons.joinToString(", ")
    }
}
