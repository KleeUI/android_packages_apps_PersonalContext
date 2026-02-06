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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Utils functions for annotator. */
object AnnotatorUtils {

    fun getL0DataListFromToday(l0DataList: List<L0Data>): List<L0Data> {
        return l0DataList.filter { isTimestampToday(it.updateTimeMs) }
    }

    /**
     * Filters in the L0 data from today.
     *
     * @param l0DataList The list of L0 data to filter.
     * @return The filtered list of L0 data from today.
     */
    fun filterInL0DataFromToday(l0DataList: List<L0Data>): List<L0Data> {
        return l0DataList.filter { isTimestampToday(it.updateTimeMs) }
    }

    /**
     * Checks if a given timestamp falls on the current date in the system default time zone.
     *
     * @param timestampMillis The timestamp to check.
     * @return True if the timestamp is on the current date, false otherwise.
     */
    private fun isTimestampToday(timestampMillis: Long): Boolean {
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val timestampDate = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()

        return timestampDate == today
    }
}
