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

package com.android.personalcontext.model.inference.actionparamextraction.datetimeconverter

import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeDayPart
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

object DateTimeConverter {

    private const val EXPECTED_DATE_FORMAT = "00/00/0000"
    // for non English input, model will output relative time in English and handle the same way as
    // English.
    private val RELATIVE_TIME_MAPPING =
        mapOf<String, String>(
            "morning" to "08:00 AM",
            "afternoon" to "02:00 PM",
            "evening" to "08:00 PM",
            "night" to "08:00 PM",
            "tonight" to "08:00 PM",
            "next week" to "Next Monday",
            "noon" to "12:00 PM",
        )

    /**
     * Replaces the placeholder date in the given string with the actual date. Checks if the date
     * contains the format of "MM/dd/yyyy". If so, replaces the zeros with the current date.
     *
     * Example:
     * ```
     * Input: "00/00/0000"
     * Output: "08/15/2024"
     *
     * Input: "00/00/0000 10:00"
     * Output: "08/15/2024 10:00"
     * ```
     *
     * @param dateFromModel The date from a model output.
     * @return The date with zeros replaced with the current date. Or null if the date is invalid.
     *   (e.g. month is greater than 12)
     */
    fun replacePlaceHolderDate(dateFromModel: String, timeSource: TimeSource): String? {
        if (dateFromModel.isEmpty()) return dateFromModel

        var replacedDate = replaceRelativeTime(dateFromModel)

        replacedDate = replaceHolidayNamesWithDates(replacedDate)

        replacedDate = addDefaultTime(replacedDate, timeSource)

        replacedDate = addHeuristicBasedAmPm(replacedDate)

        if (replacedDate.length < EXPECTED_DATE_FORMAT.length) return replacedDate
        // Check if the date contains the format of "MM/dd/yyyy".
        if (!requiresReplacing(replacedDate.substring(0, EXPECTED_DATE_FORMAT.length))) {
            return replacedDate
        }

        val dateWithZeros = replacedDate.substring(0, EXPECTED_DATE_FORMAT.length)
        val currentDate = LocalDate.now()

        val parts = dateWithZeros.split("/")

        var month =
            when (parts[0]) {
                "00" -> currentDate.monthValue.toString().padStart(2, '0')
                else -> parts[0]
            }

        var day =
            when (parts[1]) {
                "00" -> currentDate.dayOfMonth.toString().padStart(2, '0')
                else -> parts[1]
            }

        val year =
            when (parts[2]) {
                "0000" -> currentDate.year.toString()
                else -> parts[2]
            }

        // Check if month value is greater than 12 and try to invert MM and DD
        if (month.toInt() > 12) {
            day = month.also { month = day }
        }

        // Validate the date and return null if it is invalid.
        if (month.toInt() > 12) return null
        when (month.toInt()) {
            1,
            3,
            5,
            7,
            8,
            10,
            12 -> {
                if (day.toInt() > 31) return null
            }
            4,
            6,
            9,
            11 -> {
                if (day.toInt() > 30) return null
            }
            2 -> {
                val yearInt = year.toInt()
                val daysInFeb =
                    if (yearInt % 4 != 0 || (yearInt % 100 == 0 && yearInt % 400 != 0)) {
                        // Not a leap year, 28 days in February
                        28
                    } else {
                        // Leap year, 29 days in February
                        29
                    }
                if (day.toInt() > daysInFeb) return null
            }
        }

        if (replacedDate.length > EXPECTED_DATE_FORMAT.length) {
            return "$month/$day/$year${replacedDate.substring(EXPECTED_DATE_FORMAT.length)}"
        } else {
            return "$month/$day/$year"
        }
    }

    fun addDefaultTime(input: String, timeSource: TimeSource): String {
        val timeRegex = Regex("""\b([01]?\d|2[0-3]):[0-5]\d\b""")
        return if (timeRegex.containsMatchIn(input)) {
            input
        } else {
            val currentTime = timeSource.instant().atZone(ZoneId.systemDefault()).toLocalTime()
            val oneHourLater =
                currentTime.plusHours(1).format(DateTimeFormatter.ofPattern("hh:mm a"))
            if (input.isBlank()) oneHourLater else "$input $oneHourLater"
        }
    }

    private fun replaceRelativeTime(date: String): String {
        fun toRegex(word: String) = ("""\b""" + word + """\b""").toRegex()

        fun toCapital(word: String) = word.replaceFirstChar { it.uppercase() }
        var replacedDate = date
        for (entry in RELATIVE_TIME_MAPPING.entries) {
            replacedDate = toRegex(entry.key).replace(replacedDate, entry.value)
            replacedDate = toRegex(entry.key.uppercase()).replace(replacedDate, entry.value)
            replacedDate = toRegex(toCapital(entry.key)).replace(replacedDate, entry.value)
        }
        return replacedDate
    }

    /**
     * Adds heuristic based AM/PM to the given time string if it is missing. When the time string is
     * in the format of "HH:MM" and no AM/PM is present, this function will add AM/PM based on the
     * hour. IF HH is [8, 12) default to AM; IF HH is [12, 8) default to PM; Example:
     * ```
     * Input: "08:00"
     * Output: "08:00 AM"
     *
     * Input: "01:00"
     * Output: "01:00 PM"
     * ```
     *
     * @param input The time string to check.
     * @return The time string with AM/PM added if it is missing.
     */
    private fun addHeuristicBasedAmPm(input: String): String {
        val regexWithAmPm =
            Regex("""\b([0-9]{1,2}):([0-5][0-9])\s?(AM|PM)\b""", RegexOption.IGNORE_CASE)
        val regexWithoutAmPm = Regex("""\b([0-9]{1,2}):([0-5][0-9])\b""")

        // Check if time already has AM/PM
        val matchWithAmPm = regexWithAmPm.find(input)
        if (matchWithAmPm != null) {
            return input // Return original if AM/PM exists
        }

        // Check for HH:MM format without AM/PM
        val matchWithoutAmPm = regexWithoutAmPm.find(input)
        if (matchWithoutAmPm == null) {
            return input // Return original if no "HH:MM" time exists in the input
        }

        val (hourStr, minuteStr) = matchWithoutAmPm.destructured
        val hour = hourStr.toInt()
        val minute = minuteStr.toInt()

        val period =
            when {
                hour in 8..11 -> "AM"
                hour == 12 || hour in 0..7 -> "PM"
                else -> "AM"
            }

        val newTime =
            "%02d:%02d %s"
                .format(if (hour == 0) 12 else if (hour <= 12) hour else hour - 12, minute, period)

        return input.replace(matchWithoutAmPm.value, newTime)
    }

    fun getThanksgiving(year: Int): LocalDate {
        // Calculate the first day of November.
        val firstOfNovember = LocalDate.of(year, 11, 1)

        // Find the date of the fourth Thursday of November.
        return firstOfNovember.with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY))
    }

    /**
     * This function calculates the date of Black Friday for a given year. Black Friday is the day
     * after Thanksgiving.
     *
     * @param year The year for which to calculate Black Friday.
     * @return LocalDate representing Black Friday date.
     */
    fun getBlackFriday(year: Int): LocalDate {
        // Black Friday is always the day after Thanksgiving.
        return getThanksgiving(year).plusDays(1)
    }

    /**
     * This function calculates the date of Labor Day for a given year. Labor Day is the first
     * Monday of September.
     *
     * @param year The year for which to calculate Labor Day.
     * @return LocalDate representing Labor Day date.
     */
    fun getLaborDay(year: Int): LocalDate {
        // Calculate the first day of September.
        val firstOfSeptember = LocalDate.of(year, 9, 1)

        // Find the date of the first Monday of September.
        return firstOfSeptember.with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY))
    }

    /**
     * Calculates the date of Memorial Day (last Monday in May) for a given year.
     *
     * @param year The year for which to calculate Memorial Day.
     * @return The LocalDate representing Memorial Day for the given year.
     */
    fun getMemorialDayForYear(year: Int): LocalDate {
        // Start with the first day of May in the given year
        val firstDayOfMay = LocalDate.of(year, 5, 1)

        // Use TemporalAdjusters to find the last Monday of that month
        return firstDayOfMay.with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY))
    }

    fun replaceHolidayNamesWithDates(inputText: String): String {
        val currentYear = LocalDate.now().year
        val formatter = DateTimeFormatter.ofPattern("MM/dd/yyyy")
        // Calculate the dates for the given year and format them.
        val holidayDates =
            mapOf(
                "Thanksgiving Day" to getThanksgiving(currentYear).format(formatter),
                "Black Friday" to getBlackFriday(currentYear).format(formatter),
                "Labor Day" to getLaborDay(currentYear).format(formatter),
                "Memorial Day" to getMemorialDayForYear(currentYear).format(formatter),
            )

        var resultText = inputText

        // Iterate through the calculated holiday dates and replace names in the text.
        // Use ignoreCase = true for case-insensitive replacement.
        for ((holidayName, dateString) in holidayDates) {
            resultText = resultText.replace(holidayName, dateString, ignoreCase = true)
        }

        return resultText
    }

    private fun requiresReplacing(date: String): Boolean {
        // This matches the format of "MM/dd/yyyy" where MM is a two digit number, dd is a two digit
        // number, and yyyy is a four digit number.
        val pattern = Regex("""^(\d{2})\/(\d{2})\/(\d{4})$""")
        val matches = pattern.matches(date)
        return matches
    }
}

/**
 * Converts a [GenericDatetime] object to a formatted string. The format is "MM/dd/yyyy HH:mm AM/PM"
 * if the granularity is at least HOUR, or "MM/dd/yyyy morning/noon/afternoon/evening" if the
 * granularity is DAY_PART. otherwise, it is "MM/dd/yyyy".
 *
 * If the datetime object is invalid, an empty string will be returned.
 *
 * @param datetime The [GenericDatetime] object to convert.
 * @return The formatted string.
 */
fun GenericDatetime.toFormattedString(): String =
    when (granularity) {
        GenericDatetimeGranularity.YEAR -> {
            "00/00/${year.toStringPadded(4)}"
        }
        GenericDatetimeGranularity.MONTH -> {
            "${month.toStringPadded(2)}/00/${year.toStringPadded(4)}"
        }
        GenericDatetimeGranularity.WEEK,
        GenericDatetimeGranularity.DAY -> {
            "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)}"
        }
        GenericDatetimeGranularity.DAY_PART -> {
            when (dayPart) {
                GenericDatetimeDayPart.MIDNIGHT -> {
                    "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} 00:00 AM"
                }
                GenericDatetimeDayPart.MORNING -> {
                    "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} morning"
                }
                GenericDatetimeDayPart.NOON -> {
                    "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} noon"
                }
                GenericDatetimeDayPart.AFTERNOON -> {
                    "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} afternoon"
                }
                GenericDatetimeDayPart.EVENING -> {
                    "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} evening"
                }
                GenericDatetimeDayPart.UNRECOGNIZED,
                GenericDatetimeDayPart.GENERIC_DATETIME_DAY_PART_UNKNOWN -> {
                    "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)}"
                }
            }
        }
        GenericDatetimeGranularity.HOUR -> {
            val twelveHourNumber = if (hour % 12 == 0) "12" else (hour % 12).toString()
            val amPm = if (hour < 12) "AM" else "PM"
            "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} $twelveHourNumber:00 $amPm"
        }
        GenericDatetimeGranularity.MINUTE -> {
            val twelveHourNumber = if (hour % 12 == 0) "12" else (hour % 12).toString()
            val amPm = if (hour < 12) "AM" else "PM"
            "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} $twelveHourNumber:${minute.toStringPadded(2)} $amPm"
        }
        GenericDatetimeGranularity.SECOND -> {
            val twelveHourNumber = if (hour % 12 == 0) "12" else (hour % 12).toString()
            val amPm = if (hour < 12) "AM" else "PM"
            "${month.toStringPadded(2)}/${day.toStringPadded(2)}/${year.toStringPadded(4)} $twelveHourNumber:${minute.toStringPadded(2)}:${second.toStringPadded(2)} $amPm"
        }
        GenericDatetimeGranularity.UNRECOGNIZED,
        GenericDatetimeGranularity.GENERIC_DATETIME_GRANULARITY_UNKNOWN -> {
            ""
        }
    }

private fun Int.toStringPadded(width: Int = 2): String = this.toString().padStart(width, '0')
