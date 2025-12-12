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

package com.android.personalcontext.model.architecture.bert.algo.datetime

import java.time.ZoneId
import java.util.Locale

/** Find composite pattern matched date/time. */
object CompositeDatetimeParser {
    private val patterns =
        listOf(
            """\bbetween\s+(?<startdate>{START_DATE})\s+and\s+(?<enddate>{END_DATE})\b""",
            """\bfrom\s+(?<startdate>{START_DATE})\s+(?:to|through|until|till)\s+(?<enddate>{END_DATE})\b""",
            """\b(?<startdate>{START_DATE})\s+(?:to|through|until|till)\s+(?<enddate>{END_DATE})\b""",
            """\b(?:until|till)\s+(?<enddate>{END_DATE})\b""",
            """\b(?:since|after|starting from)\s+(?<startdate>{START_DATE})\b""",
            """\bbefore\s+(?<enddate>{END_DATE})\b""",
        )

    data class CompositeResult(
        val compositePhrases: List<DateTimePhrase>,
        val matchedPhrases: List<String>,
    )

    data class DateTimePhrase(val phrase: String, val startMs: Long?, val endMs: Long?)

    fun findPatterns(
        query: String,
        datetimeList: List<String>,
        referenceEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): CompositeResult {
        val matchedDatetimeList = mutableListOf<String>()
        val compositePhrases = mutableListOf<DateTimePhrase>()
        for (pattern in patterns) {
            val datetimeGroup = datetimeList.joinToString("|")
            val regex =
                pattern
                    .replace("{START_DATE}", datetimeGroup)
                    .replace("{END_DATE}", datetimeGroup)
                    .toRegex(RegexOption.IGNORE_CASE)
            val matches = regex.findAll(query)
            for (match in matches) {
                val startPhrase =
                    try {
                        match.groups["startdate"]?.value
                    } catch (ex: IllegalArgumentException) {
                        null
                    }
                val endPhrase =
                    try {
                        match.groups["enddate"]?.value
                    } catch (ex: IllegalArgumentException) {
                        null
                    }
                if (startPhrase == null && endPhrase == null) {
                    continue
                }
                val startMs: Long? =
                    if (startPhrase == null) {
                        null
                    } else {
                        matchedDatetimeList.add(startPhrase)
                        SimpleDateTimeRegexParser.parse(
                                startPhrase,
                                referenceEpochMs,
                                zoneId,
                                locale,
                            )
                            ?.first ?: 0L
                    }
                val endMs: Long? =
                    if (endPhrase == null) {
                        null
                    } else {
                        matchedDatetimeList.add(endPhrase)
                        SimpleDateTimeRegexParser.parse(endPhrase, referenceEpochMs, zoneId, locale)
                            ?.second ?: 0L
                    }
                compositePhrases.add(
                    DateTimePhrase(match.value, min(startMs, endMs), max(startMs, endMs))
                )
            }
        }
        return CompositeResult(
            compositePhrases = compositePhrases,
            matchedPhrases = matchedDatetimeList,
        )
    }

    private fun min(a: Long?, b: Long?): Long? {
        if (a == null || b == null) return a
        return minOf(a, b)
    }

    private fun max(a: Long?, b: Long?): Long? {
        if (a == null || b == null) return b
        return maxOf(a, b)
    }
}
