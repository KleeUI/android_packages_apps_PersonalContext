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

import android.util.Log
import com.android.personalcontext.storage.appsearch.documents.l1.DateTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

/** Helper functions related to time */
object TimeUtils {
    fun formatDateTimeFromMills(instant: Long, format: String = "EEEE, MM/dd/yyyy HH:mm"): String {
        val formatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern(format).withZone(ZoneId.of("UTC"))

        return formatter.format(Instant.ofEpochMilli(instant))
    }

    /**
     * Takes a birthday for a contact and converts it to a DateTime object. Format for a birthday is
     * either yyyy-MM-dd or --MM-dd e.g. 1990-03-01 or 03-01.
     */
    private val BIRTHDAY_FORMATTER =
        DateTimeFormatterBuilder()
            .appendOptional(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            .appendOptional(DateTimeFormatter.ofPattern("--MM-dd"))
            .toFormatter()

    fun parseBirthdayToDateTime(birthday: String?): DateTime? {
        if (birthday.isNullOrBlank()) return null

        return runCatching {
                val currentLocale = Locale.getDefault()

                val localizedFormatter = BIRTHDAY_FORMATTER.withLocale(currentLocale)
                val parsed = localizedFormatter.parse(birthday)

                val isYearMissing = !parsed.isSupported(ChronoField.YEAR)
                val year = if (isYearMissing) 2000 else parsed.get(ChronoField.YEAR)
                val month = parsed.get(ChronoField.MONTH_OF_YEAR)
                val day = parsed.get(ChronoField.DAY_OF_MONTH)

                val localDate = LocalDate.of(year, month, day)

                val pattern = if (isYearMissing) "d MMMM" else "d MMMM yyyy"
                val displayTime =
                    localDate.format(DateTimeFormatter.ofPattern(pattern, currentLocale))

                DateTime(
                    id = birthday,
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    timestamp =
                        localDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    displayTime = displayTime,
                )
            }
            .onFailure { Log.w("DateTimeUtils", "Failed to parse birthday string: $birthday", it) }
            .getOrNull()
    }
}
