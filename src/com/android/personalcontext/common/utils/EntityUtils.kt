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

package com.android.personalcontext.common.utils

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.TimeZone

/** Entity utils, e.g., entity value normalization tools. */
object EntityUtils {
    private val URL_REGEX =
        Regex("((https?|ftp|file|intent)://|www\\.)[^\\s]+", RegexOption.IGNORE_CASE)

    private val PHONE_NUMBER_MAPPING =
        mapOf(
            'A' to '2',
            'B' to '2',
            'C' to '2',
            'D' to '3',
            'E' to '3',
            'F' to '3',
            'G' to '4',
            'H' to '4',
            'I' to '4',
            'J' to '5',
            'K' to '5',
            'L' to '5',
            'M' to '6',
            'N' to '6',
            'O' to '6',
            'P' to '7',
            'Q' to '7',
            'R' to '7',
            'S' to '7',
            'T' to '8',
            'U' to '8',
            'V' to '8',
            'W' to '9',
            'X' to '9',
            'Y' to '9',
            'Z' to '9',
        )

    // Time parsers.
    private val DATETIME_FORMATTER = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm")
    private val DATE_FORMATTER = DateTimeFormatter.ofPattern("MM/dd/yyyy")
    private val ZONED_FORMATTER = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm z")

    /** Normalizes a phone number to a consistent numeric format (digits only). */
    fun normalizePhoneNumber(phoneNumber: String): String {
        val cleanedPhoneNumber = phoneNumber.replace(Regex("[^\\w]"), "").uppercase()
        val normalizedBuilder = StringBuilder(cleanedPhoneNumber.length)
        var isLeadingZero = true
        for (char in cleanedPhoneNumber) {
            // Skip leading zero.
            if (char == '0' && isLeadingZero) {
                continue
            } else {
                isLeadingZero = false
            }
            // Use mapping if available, otherwise keep original char
            normalizedBuilder.append(PHONE_NUMBER_MAPPING[char] ?: char)
        }
        return normalizedBuilder.toString()
    }

    /**
     * Parse entity time.
     *
     * Valid formats: "MM/DD/YYYY HH:mm", "MM/DD/YYYY", "MM/DD/YYYY HH:mm Z". For date-only string,
     * set the time to 23:59:59 to facilitate CUJ retrieval logic.
     *
     * @return timestamp in ms, or null if parse failed.
     */
    fun parseTimeTextToMs(dateTimeText: String): Long? {
        val trimmedText = dateTimeText.trim()
        val defaultZone = TimeZone.getDefault().toZoneId()

        // Run parsers in order, if match, return the result, otherwise try the next parser.
        try {
            return LocalDateTime.parse(trimmedText, DATETIME_FORMATTER)
                .atZone(defaultZone)
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {}
        try {
            // Set to 23:59:59 as default time if time is missing
            return LocalDate.parse(trimmedText, DATE_FORMATTER)
                .atTime(23, 59, 59)
                .atZone(defaultZone)
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {}
        try {
            return ZonedDateTime.parse(trimmedText, ZONED_FORMATTER).toInstant().toEpochMilli()
        } catch (_: Exception) {}
        return null
    }

    fun isUrl(text: String): Boolean = URL_REGEX.matches(text.trim())
}
