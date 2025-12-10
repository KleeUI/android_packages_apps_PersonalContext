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

package com.android.personalcontext.shared

import android.util.Slog
import com.android.personalcontext.model.architecture.bert.algo.datetime.CompositeDatetimeParser
import com.android.personalcontext.model.architecture.bert.algo.datetime.SimpleDateTimeRegexParser
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.model.proto.common.NamedEntityProto.NamedEntity
import com.android.personalcontext.shared.proto.DateTimeProto.DateTime

/** Utils for parsing datetime from text. */
object KeywordDateTimeUtils {

    private const val TAG = "KeywordDateTimeUtils"

    private const val ENTITY_TYPE_DATETIME = "DATETIME"

    // TODO): Add support for passed in date time regex
    private const val DATETIME_QUERY_REGEX =
        "\\b((?:next|last|this|past)\\s*(?:morning|afternoon|evening|night|decade|monday|tuesday|wednesday|thursday|friday|saturday|sunday|weekend)|yesterday|today|tomorrow|tonight|recent|recently|now|near future|latest|soon|(?:next|last|this|past)\\s*(?:\\d{0,9}|one|recent|two|three|few|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|)?\\s+?(?:year[s]?|quarter[s]?|month[s]?|week[s]?|day[s]?))\\b"
    private val REGEX_SPECIAL_CHARS =
        setOf('.', '?', '+', '*', '|', '(', ')', '[', ']', '{', '}', '^', '$', '\\')

    data class DateTimeOutput(val rawDateTime: Set<String>, val dateTimesList: List<DateTime>)

    fun IntentKeywordExtractionResponse.hasDateTimeEntity(): Boolean {
        return namedEntitiesList.any { it.type == ENTITY_TYPE_DATETIME }
    }

    fun getDateTimeFromQueryAndModelOutput(
        queryTimeEpochMsTime: Long,
        query: String,
        namedEntityList: List<NamedEntity>,
    ): DateTimeOutput? {
        try {
            val dateTimeQueryRegex =
                Regex(
                    DATETIME_QUERY_REGEX,
                    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
                )

            val timePhrases =
                dateTimeQueryRegex
                    .findAll(query)
                    .map { it.value.lowercase() }
                    .filter { !containsRegexSpecialChars(it) }
                    .toMutableSet()

            // combine with model output
            val extractedDatetimes =
                namedEntityList
                    .filter { it.type == ENTITY_TYPE_DATETIME }
                    .map { it.data }
                    .filter { !containsRegexSpecialChars(it) }
            timePhrases.addAll(extractedDatetimes)

            // handles composite datetime phrases
            val compositeResult =
                CompositeDatetimeParser.findPatterns(
                    query,
                    timePhrases.toList(),
                    queryTimeEpochMsTime,
                )
            timePhrases.removeAll { it in compositeResult.matchedPhrases }

            val dateTimeOutput = mutableListOf<DateTime>()
            dateTimeOutput.addAll(
                compositeResult.compositePhrases.map { compositePhrase ->
                    DateTime.newBuilder()
                        .setText(compositePhrase.phrase)
                        .setStartMs(compositePhrase.startMs ?: 0)
                        .setEndMs(compositePhrase.endMs ?: 0)
                        .build()
                }
            )
            // map rest of datetime phrase to epoch time
            dateTimeOutput.addAll(
                timePhrases.mapNotNull { phrase ->
                    val timeRangeMs = SimpleDateTimeRegexParser.parse(phrase, queryTimeEpochMsTime)
                    if (
                        timeRangeMs != null &&
                            (timeRangeMs.first != null || timeRangeMs.second != null)
                    ) {
                        DateTime.newBuilder()
                            .setText(phrase)
                            .setStartMs(timeRangeMs.first ?: 0)
                            .setEndMs(timeRangeMs.second ?: 0)
                            .build()
                    } else {
                        null
                    }
                }
            )

            return DateTimeOutput(timePhrases, dateTimeOutput)
        } catch (e: Exception) {
            Slog.e(TAG, "Failed to parse DateTime")
            return null
        }
    }

    private fun containsRegexSpecialChars(str: String): Boolean =
        str.any { char -> char in REGEX_SPECIAL_CHARS }
}
