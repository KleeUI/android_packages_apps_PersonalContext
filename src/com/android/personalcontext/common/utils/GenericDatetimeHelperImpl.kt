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

import android.content.Context
import android.icu.text.DateFormat
import android.icu.util.ULocale
import android.util.Log
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeDayPart
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.DAY
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.DAY_PART
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.HOUR
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.MINUTE
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.MONTH
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.WEEK
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity.YEAR
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GenericDatetimeHelperImpl @Inject internal constructor(private val timeSource: TimeSource) :
    GenericDatetimeHelper {

    override fun toDisplayString(
        genericDatetime: GenericDatetime,
        formatOption: FormatOption,
    ): String {
        val locale = formatOption.locale
        val uLocale = ULocale.forLocale(locale)
        val hourFormat = formatOption.hourFormat

        val instant = timeSource.instant()
        val currentLocalDate = LocalDate.ofInstant(instant, ZoneId.systemDefault())
        val currentTimezone = TimeZone.getDefault()
        val currentTimeZoneOffsetSecs = currentTimezone.getOffset(instant.toEpochMilli()) / 1000

        val granularity = genericDatetime.granularity
        val year = genericDatetime.year
        val month = genericDatetime.month
        val day = genericDatetime.day
        val hour = genericDatetime.hour
        val minute = genericDatetime.minute
        val second = genericDatetime.second
        val timezoneOffsetSecs = genericDatetime.timezoneOffsetSecs
        val isSameYear = year == currentLocalDate.year
        val isSameTimezone = timezoneOffsetSecs == currentTimeZoneOffsetSecs

        val formatDate = { localDate: LocalDate ->
            val skeleton = if (isSameYear) "MMMd" else "yMMMd"
            val formatter = DateFormat.getInstanceForSkeleton(skeleton, uLocale)
            formatter.format(localDate.toDate())
        }

        val formatTime = { localTime: LocalTime ->
            val skeleton =
                when (hourFormat) {
                    HourFormat.FOLLOWING_LOCALE -> "jm" // Locale default 12/24 hour
                    HourFormat.HOUR_FORMAT_12H -> "hm" // Forces 12-hour (e.g., 1:30 PM)
                    HourFormat.HOUR_FORMAT_24H -> "Hm" // Forces 24-hour (e.g., 13:30)
                }
            val formatter = DateFormat.getInstanceForSkeleton(skeleton, uLocale)
            formatter.format(localTime.toDate())
        }

        val formatDateTime = { localDateTime: LocalDateTime ->
            val skeleton = buildString {
                if (!isSameYear) {
                    append("y")
                }
                append("MMMd")
                when (hourFormat) {
                    HourFormat.HOUR_FORMAT_12H -> append("hm")
                    HourFormat.HOUR_FORMAT_24H -> append("Hm")
                    HourFormat.FOLLOWING_LOCALE -> append("jm")
                }
            }
            val formatter = DateFormat.getInstanceForSkeleton(skeleton, uLocale)
            formatter.format(localDateTime.toDate())
        }

        val datetimeString =
            when (genericDatetime.granularity) {
                GenericDatetimeGranularity.YEAR -> {
                    val formatter = DateFormat.getInstanceForSkeleton("y", uLocale)
                    formatter.format(LocalDate.of(year, 1, 1).toDate())
                }
                GenericDatetimeGranularity.MONTH -> {
                    val formatter = DateFormat.getInstanceForSkeleton("yMMMM", uLocale)
                    formatter.format(LocalDate.of(year, month, 1).toDate())
                }
                GenericDatetimeGranularity.WEEK -> {
                    val dateString = formatDate(LocalDate.of(year, month, day))
                    "Week $dateString"
                }
                GenericDatetimeGranularity.DAY -> {
                    formatDate(LocalDate.of(year, month, day))
                }
                GenericDatetimeGranularity.DAY_PART -> {
                    val dateString = formatDate(LocalDate.of(year, month, day))
                    val dayPartString =
                        if (locale == Locale.US) {
                            when (genericDatetime.dayPart) {
                                GenericDatetimeDayPart.MIDNIGHT -> ", Midnight"
                                GenericDatetimeDayPart.MORNING -> ", Morning"
                                GenericDatetimeDayPart.NOON -> ", Noon"
                                GenericDatetimeDayPart.AFTERNOON -> ", Afternoon"
                                GenericDatetimeDayPart.EVENING -> ", Evening"
                                else -> ""
                            }
                        } else {
                            val timeString =
                                when (genericDatetime.dayPart) {
                                    GenericDatetimeDayPart.MIDNIGHT ->
                                        formatTime(LocalTime.of(HOUR_OF_MIDNIGHT, 0))
                                    GenericDatetimeDayPart.MORNING ->
                                        formatTime(LocalTime.of(HOUR_OF_MORNING, 0))
                                    GenericDatetimeDayPart.NOON ->
                                        formatTime(LocalTime.of(HOUR_OF_NOON, 0))
                                    GenericDatetimeDayPart.AFTERNOON ->
                                        formatTime(LocalTime.of(HOUR_OF_AFTERNOON, 0))
                                    GenericDatetimeDayPart.EVENING ->
                                        formatTime(LocalTime.of(HOUR_OF_EVENING, 0))
                                    else -> ""
                                }
                            " ~$timeString"
                        }
                    // TODO - b/435094869: Improve the day part displaying text to different locale.
                    if (dayPartString.isEmpty()) {
                        dateString
                    } else {
                        "$dateString$dayPartString"
                    }
                }
                GenericDatetimeGranularity.HOUR -> {
                    val localDateTime = LocalDateTime.of(year, month, day, hour, 0, 0)
                    val dateTimeString = formatDateTime(localDateTime)
                    // Remove the ":00" from the end of the string for US locale since it is 12h
                    // format.
                    if (locale == Locale.US && hourFormat != HourFormat.HOUR_FORMAT_24H) {
                        dateTimeString.replace(":00", "")
                    } else {
                        dateTimeString
                    }
                }
                GenericDatetimeGranularity.MINUTE -> {
                    val localDateTime = LocalDateTime.of(year, month, day, hour, minute, 0)
                    formatDateTime(localDateTime)
                }
                GenericDatetimeGranularity.SECOND -> {
                    val localDateTime = LocalDateTime.of(year, month, day, hour, minute, second)
                    // Second level granularity in display string often not needed,
                    // but if so, add 's' to the skeleton in formatDateTime.
                    formatDateTime(localDateTime)
                }
                else -> ""
            }

        val result =
            if (isSameTimezone || granularity.number <= GenericDatetimeGranularity.DAY.number) {
                datetimeString
            } else {
                val timezoneName = genericDatetime.timezoneName
                val timezoneString =
                    if (genericDatetime.hasTimezoneName()) {
                        timezoneName
                    } else {
                        if (timezoneOffsetSecs == 0) {
                            "GMT"
                        } else {
                            val sign = if (timezoneOffsetSecs > 0) "+" else "-"
                            val absSeconds = Math.abs(timezoneOffsetSecs)
                            val hours = absSeconds / 3600
                            val minutes = (absSeconds % 3600) / 60
                            val format2d = { number: Int ->
                                String.format(Locale.US, "%02d", number)
                            }
                            if (minutes == 0) {
                                "GMT$sign${format2d(hours)}"
                            } else {
                                "GMT$sign${format2d(hours)}:${format2d(minutes)}"
                            }
                        }
                    }
                "$datetimeString $timezoneString"
            }

        Log.d(
            TAG,
            String.format(
                "toDisplayString, genericDatetime: %s, current year: %s, current timezone: %s, result: %s",
                genericDatetime,
                currentLocalDate.year,
                currentTimezone.toString(),
                result,
            ),
        )

        return result
    }

    override fun toDisplayString(genericDatetime: GenericDatetime, context: Context): String {
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val is24HourFormat = android.text.format.DateFormat.is24HourFormat(context)
        val hourFormat =
            if (is24HourFormat) HourFormat.HOUR_FORMAT_24H else HourFormat.HOUR_FORMAT_12H
        val formatOption = FormatOption(locale = locale, hourFormat = hourFormat)
        return toDisplayString(genericDatetime, formatOption)
    }

    override fun parseToGenericDatetime(
        datetimeText: String,
        baseDateTime: ZonedDateTime?,
    ): GenericDatetime {
        val baseDateTime = baseDateTime ?: timeSource.instant().atZone(ZoneId.systemDefault())
        val trimmedText = datetimeText.trim()

        val genericDatetime =
            parseAbsoluteDatetimeText(trimmedText, baseDateTime)
                ?: parseRelativeDatetimeText(trimmedText, baseDateTime)
                ?: GenericDatetime.getDefaultInstance()

        Log.i(
            TAG,
            String.format(
                "Parsed %s to generic datetime: %s",
                datetimeText,
                genericDatetime.toDebugString(),
            ),
        )
        return genericDatetime
    }

    override fun toStartTimestampInMs(genericDatetime: GenericDatetime): Long {
        val zoneOffset = ZoneOffset.ofTotalSeconds(genericDatetime.timezoneOffsetSecs)
        val year = genericDatetime.year
        val month = genericDatetime.month
        val day = genericDatetime.day
        val hour = genericDatetime.hour
        val minute = genericDatetime.minute
        val second = genericDatetime.second

        return when (genericDatetime.granularity) {
            GenericDatetimeGranularity.YEAR ->
                ZonedDateTime.of(year, 1, 1, 0, 0, 0, 0, zoneOffset).toInstant().toEpochMilli()
            GenericDatetimeGranularity.MONTH ->
                ZonedDateTime.of(year, month, 1, 0, 0, 0, 0, zoneOffset).toInstant().toEpochMilli()
            GenericDatetimeGranularity.WEEK ->
                ZonedDateTime.of(year, month, day, 0, 0, 0, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.DAY ->
                ZonedDateTime.of(year, month, day, 0, 0, 0, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.DAY_PART -> {
                val dayPartHour =
                    when (genericDatetime.dayPart) {
                        GenericDatetimeDayPart.MIDNIGHT -> HOUR_OF_MIDNIGHT
                        GenericDatetimeDayPart.MORNING -> HOUR_OF_MORNING
                        GenericDatetimeDayPart.NOON -> HOUR_OF_NOON
                        GenericDatetimeDayPart.AFTERNOON -> HOUR_OF_AFTERNOON
                        GenericDatetimeDayPart.EVENING -> HOUR_OF_EVENING
                        else -> 0
                    }
                ZonedDateTime.of(year, month, day, dayPartHour, 0, 0, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            }
            GenericDatetimeGranularity.HOUR ->
                ZonedDateTime.of(year, month, day, hour, 0, 0, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.MINUTE ->
                ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.SECOND ->
                ZonedDateTime.of(year, month, day, hour, minute, second, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            else -> 0
        }
    }

    override fun toEndTimestampInMs(genericDatetime: GenericDatetime): Long {
        val zoneOffset = ZoneOffset.ofTotalSeconds(genericDatetime.timezoneOffsetSecs)
        val year = genericDatetime.year
        val month = genericDatetime.month
        val day = genericDatetime.day
        val hour = genericDatetime.hour
        val minute = genericDatetime.minute
        val second = genericDatetime.second

        return when (genericDatetime.granularity) {
            GenericDatetimeGranularity.YEAR ->
                ZonedDateTime.of(year, 1, 1, 0, 0, 0, 0, zoneOffset)
                    .plusYears(1)
                    .minusSeconds(1)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.MONTH ->
                ZonedDateTime.of(year, month, 1, 0, 0, 0, 0, zoneOffset)
                    .plusMonths(1)
                    .minusSeconds(1)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.WEEK ->
                ZonedDateTime.of(year, month, day, 0, 0, 0, 0, zoneOffset)
                    .plusDays(7)
                    .minusSeconds(1)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.DAY ->
                ZonedDateTime.of(year, month, day, 0, 0, 0, 0, zoneOffset)
                    .plusDays(1)
                    .minusSeconds(1)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.DAY_PART -> {
                val dayPartHour =
                    when (genericDatetime.dayPart) {
                        GenericDatetimeDayPart.MIDNIGHT -> HOUR_OF_MIDNIGHT
                        GenericDatetimeDayPart.MORNING -> HOUR_OF_MORNING
                        GenericDatetimeDayPart.NOON -> HOUR_OF_NOON
                        GenericDatetimeDayPart.AFTERNOON -> HOUR_OF_AFTERNOON
                        GenericDatetimeDayPart.EVENING -> HOUR_OF_EVENING
                        else -> 0
                    }
                ZonedDateTime.of(year, month, day, dayPartHour, 0, 0, 0, zoneOffset)
                    .plusHours(2)
                    .toInstant()
                    .toEpochMilli()
            }
            GenericDatetimeGranularity.HOUR ->
                ZonedDateTime.of(year, month, day, hour, 0, 0, 0, zoneOffset)
                    .plusHours(1)
                    .minusSeconds(1)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.MINUTE ->
                ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zoneOffset)
                    .plusMinutes(1)
                    .minusSeconds(1)
                    .toInstant()
                    .toEpochMilli()
            GenericDatetimeGranularity.SECOND ->
                ZonedDateTime.of(year, month, day, hour, minute, second, 0, zoneOffset)
                    .toInstant()
                    .toEpochMilli()
            else -> 0
        }
    }

    private fun preprocessDatetimeText(dateTimeText: String, toLowerCase: Boolean = true): String {
        // Remove noisy words
        var lowerCaseText =
            if (toLowerCase) {
                dateTimeText.lowercase(Locale.US).let { NOISY_WORDS_REGEX.replace(it, " ").trim() }
            } else {
                dateTimeText.let { NOISY_WORDS_REGEX.replace(it, " ").trim() }
            }
        // replace a/one with 1
        lowerCaseText = lowerCaseText.replaceFirst(Regex("\\b(a|one)\\b"), "1")
        // replace multiple spaces with single space
        lowerCaseText = lowerCaseText.replace(Regex("\\s+"), " ")
        return lowerCaseText.trim()
    }

    private fun parseRelativeDatetimeText(
        dateTimeText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val lowerCaseText = preprocessDatetimeText(dateTimeText)
        return parseKeywordTime(lowerCaseText, baseDateTime)
            ?: parseStandaloneKeywords(lowerCaseText, baseDateTime)
            ?: parseRelativeDayOfWeek(lowerCaseText, baseDateTime)
            ?: parseNumericModifier(lowerCaseText, baseDateTime)
            ?: parseDateDayPart(lowerCaseText, baseDateTime)
            ?: parseThisMonthDayOfMonth(lowerCaseText, baseDateTime)
    }

    /**
     * Parser 1: Keyword + Day-Part or Absolute Time Parser
     *
     * Examples: "tomorrow morning", "today 10:00AM"
     */
    private fun parseKeywordTime(
        lowerCaseText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val keywordTimeMatch = KEYWORD_TIME_REGEX.matchEntire(lowerCaseText)
        if (keywordTimeMatch != null) {
            val keyword = keywordTimeMatch.groups[1]!!.value
            val timeText = keywordTimeMatch.groups[2]!!.value.trim()
            val adjustedDateTime =
                when (keyword) {
                    "today" -> baseDateTime
                    "tomorrow" -> baseDateTime.plusDays(1)
                    "yesterday" -> baseDateTime.minusDays(1)
                    "monday" -> baseDateTime.with(DayOfWeek.MONDAY)
                    "tuesday" -> baseDateTime.with(DayOfWeek.TUESDAY)
                    "wednesday" -> baseDateTime.with(DayOfWeek.WEDNESDAY)
                    "thursday" -> baseDateTime.with(DayOfWeek.THURSDAY)
                    "friday" -> baseDateTime.with(DayOfWeek.FRIDAY)
                    "saturday" -> baseDateTime.with(DayOfWeek.SATURDAY)
                    "sunday" -> baseDateTime.with(DayOfWeek.SUNDAY)
                    else -> baseDateTime
                }

            val dayPart = getDayPart(timeText)
            if (dayPart != null) {
                return toGenericDatetime(adjustedDateTime, GenericDatetimeGranularity.DAY_PART)
                    .toBuilder()
                    .setDayPart(dayPart)
                    .build()
            }
            return parseAbsoluteDatetimeText(timeText, adjustedDateTime)
        }
        return null
    }

    /**
     * Parser 2: Standalone Relative Keywords Parser
     *
     * Examples: "tonight", "next week"
     */
    private fun parseStandaloneKeywords(
        lowerCaseText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        when (lowerCaseText) {
            "today" -> return toGenericDatetime(baseDateTime, DAY)
            "tomorrow" -> return toGenericDatetime(baseDateTime.plusDays(1), DAY)
            "yesterday" -> return toGenericDatetime(baseDateTime.minusDays(1), DAY)
            "next week" ->
                return toGenericDatetime(baseDateTime.plusWeeks(1).with(DayOfWeek.MONDAY), WEEK)
            "last week" ->
                return toGenericDatetime(baseDateTime.minusWeeks(1).with(DayOfWeek.MONDAY), WEEK)
            "next month" -> return toGenericDatetime(baseDateTime.plusMonths(1), MONTH)
            "last month" -> return toGenericDatetime(baseDateTime.minusMonths(1), MONTH)
            "next year" -> return toGenericDatetime(baseDateTime.plusYears(1), YEAR)
            "last year" -> return toGenericDatetime(baseDateTime.minusYears(1), YEAR)
            "tonight" ->
                return toGenericDatetime(baseDateTime, DAY_PART)
                    .toBuilder()
                    .setDayPart(GenericDatetimeDayPart.EVENING)
                    .build()
            "this morning" ->
                return toGenericDatetime(baseDateTime, DAY_PART)
                    .toBuilder()
                    .setDayPart(GenericDatetimeDayPart.MORNING)
                    .build()
            "this afternoon" ->
                return toGenericDatetime(baseDateTime, DAY_PART)
                    .toBuilder()
                    .setDayPart(GenericDatetimeDayPart.AFTERNOON)
                    .build()
            "this evening" ->
                return toGenericDatetime(baseDateTime, DAY_PART)
                    .toBuilder()
                    .setDayPart(GenericDatetimeDayPart.EVENING)
                    .build()
            "monday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.MONDAY), DAY)
            "tuesday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.TUESDAY), DAY)
            "wednesday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.WEDNESDAY), DAY)
            "thursday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.THURSDAY), DAY)
            "friday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.FRIDAY), DAY)
            "saturday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.SATURDAY), DAY)
            "sunday" -> return toGenericDatetime(baseDateTime.with(DayOfWeek.SUNDAY), DAY)
        }
        return null
    }

    /**
     * Parser 3: Relative Day-of-Week Parser
     *
     * Example: "next Friday evening"
     */
    private fun parseRelativeDayOfWeek(
        lowerCaseText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val dayOfWeekMatch = RELATIVE_DAY_OF_WEEK_REGEX.matchEntire(lowerCaseText)
        if (dayOfWeekMatch != null) {
            val modifier = dayOfWeekMatch.groups[1]!!.value
            val dayOfWeekName = dayOfWeekMatch.groups[2]!!.value
            val remainder = dayOfWeekMatch.groups[3]?.value?.trim()
            val dayOfWeek = DayOfWeek.entries.find { it.name.lowercase() == dayOfWeekName }

            if (dayOfWeek != null) {
                var resultDate = baseDateTime
                when (modifier) {
                    "this" -> resultDate = resultDate.with(dayOfWeek)
                    "next" -> resultDate = resultDate.plusWeeks(1).with(dayOfWeek)
                    "last" -> resultDate = resultDate.minusWeeks(1).with(dayOfWeek)
                }
                if (remainder.isNullOrEmpty()) {
                    return toGenericDatetime(resultDate, DAY)
                } else {
                    // Check for day-part or parse as absolute time
                    val dayPart = getDayPart(remainder)
                    if (dayPart != null) {
                        return toGenericDatetime(resultDate, DAY_PART)
                            .toBuilder()
                            .setDayPart(dayPart)
                            .build()
                    } else {
                        return parseAbsoluteDatetimeText(remainder, resultDate)
                    }
                }
            }
        }
        return null
    }

    /**
     * Parser 4: Numeric Modifier Parser
     *
     * Example: "3 weeks ago"
     */
    private fun parseNumericModifier(
        lowerCaseText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val numericModifierMatch = NUMERIC_MODIFIER_REGEX.matchEntire(lowerCaseText)
        if (numericModifierMatch != null) {
            val amount = numericModifierMatch.groups[1]!!.value.toLong()
            val unit = numericModifierMatch.groups[2]!!.value
            val ago = numericModifierMatch.groups[3]?.value in listOf("ago", "before")
            val later = numericModifierMatch.groups[3]?.value in listOf("later", "after", "within")
            if (!ago && !later) return null
            var resultDate = baseDateTime
            val (duration, granularity) =
                when {
                    unit.startsWith("minute") -> Duration.ofMinutes(amount) to MINUTE
                    unit.startsWith("hour") -> Duration.ofHours(amount) to HOUR
                    unit.startsWith("day") -> Duration.ofDays(amount) to DAY
                    unit.startsWith("week") -> Duration.ofDays(amount * 7) to WEEK
                    unit.startsWith("month") -> Period.ofMonths(amount.toInt()) to MONTH
                    unit.startsWith("year") -> Period.ofYears(amount.toInt()) to YEAR
                    else -> null to null
                }
            if (duration != null && granularity != null) {
                if (duration is java.time.Duration) {
                    resultDate = if (ago) resultDate.minus(duration) else resultDate.plus(duration)
                } else if (duration is java.time.Period) {
                    resultDate = if (ago) resultDate.minus(duration) else resultDate.plus(duration)
                }
                if (granularity == GenericDatetimeGranularity.WEEK) {
                    resultDate = resultDate.with(DayOfWeek.MONDAY)
                }
                return toGenericDatetime(resultDate, granularity)
            }
        }
        return null
    }

    private fun parseDateDayPart(
        lowerCaseText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val dateDayPartMatch = DATE_DAYPART_REGEX.matchEntire(lowerCaseText)
        if (dateDayPartMatch != null) {
            val dateText = dateDayPartMatch.groups[1]!!.value
            val dayPartText = dateDayPartMatch.groups[2]!!.value
            val dateGenericDatetime = parseAbsoluteDatetimeText(dateText, baseDateTime)
            if (dateGenericDatetime != null) {
                return dateGenericDatetime
                    .toBuilder()
                    .setGranularity(GenericDatetimeGranularity.DAY_PART)
                    .setDayPart(
                        getDayPart(dayPartText)
                            ?: GenericDatetimeDayPart.GENERIC_DATETIME_DAY_PART_UNKNOWN
                    )
                    .build()
            }
        }
        return null
    }

    private fun parseThisMonthDayOfMonth(
        lowerCaseText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val match = THIS_MONTH_DAY_REGEX.matchEntire(lowerCaseText)
        if (match != null) {
            val dayOfMonth = match.groups[1]!!.value.toIntOrNull()
            if (dayOfMonth != null) {
                return try {
                    val date = baseDateTime.withDayOfMonth(dayOfMonth)
                    toGenericDatetime(date, GenericDatetimeGranularity.DAY)
                } catch (e: Exception) {
                    null
                }
            }
        }
        return null
    }

    private fun getDayPart(dayPartText: String): GenericDatetimeDayPart? =
        when (dayPartText) {
            "morning" -> GenericDatetimeDayPart.MORNING
            "afternoon" -> GenericDatetimeDayPart.AFTERNOON
            "evening",
            "night" -> GenericDatetimeDayPart.EVENING
            else -> null
        }

    /**
     * Parse absolute entity time.
     *
     * @return GenericDatetime if the string is a valid legacy datetime string, otherwise null.
     */
    private fun parseAbsoluteDatetimeText(
        dateTimeText: String,
        baseDateTime: ZonedDateTime,
    ): GenericDatetime? {
        val dateTimeText = preprocessDatetimeText(dateTimeText, toLowerCase = false)

        // ZonedDateTime
        for (pattern in ZONED_DATETIME_PATTERNS) {
            if (dateTimeText.length < pattern.length) continue
            try {
                val formatter = DateTimeFormatter.ofPattern(pattern, Locale.US)
                val date = ZonedDateTime.parse(dateTimeText, formatter)
                return toGenericDatetime(date, GenericDatetimeGranularity.MINUTE)
            } catch (_: Throwable) {}
        }

        // ZonedDateTime without year
        for (pattern in ZONED_DATETIME_PATTERNS_NO_YEAR) {
            if (dateTimeText.length < pattern.length) continue
            try {
                val formatter =
                    DateTimeFormatterBuilder()
                        .appendPattern(pattern)
                        .parseCaseInsensitive()
                        .parseDefaulting(ChronoField.YEAR, baseDateTime.year.toLong())
                        .toFormatter(Locale.US)
                val date = ZonedDateTime.parse(dateTimeText, formatter)
                return toGenericDatetime(date, GenericDatetimeGranularity.MINUTE)
            } catch (_: Throwable) {}
        }

        // LocalDateTime
        for (pattern in LOCAL_DATETIME_PATTERNS) {
            if (dateTimeText.length < pattern.length) continue
            try {
                val formatter =
                    DateTimeFormatterBuilder()
                        .appendPattern(pattern)
                        .parseCaseInsensitive()
                        .toFormatter(Locale.US)
                        .withZone(baseDateTime.zone)
                val date = ZonedDateTime.parse(dateTimeText, formatter)
                return toGenericDatetime(date, GenericDatetimeGranularity.MINUTE)
            } catch (_: Throwable) {}
        }

        // LocalDateTime without year
        for (pattern in LOCAL_DATETIME_PATTERNS_NO_YEAR) {
            if (dateTimeText.length < pattern.length) continue
            try {
                val formatter =
                    DateTimeFormatterBuilder()
                        .appendPattern(pattern)
                        .parseCaseInsensitive()
                        .parseDefaulting(ChronoField.YEAR, baseDateTime.year.toLong())
                        .toFormatter(Locale.US)
                        .withZone(baseDateTime.zone)
                val date = ZonedDateTime.parse(dateTimeText, formatter)
                return toGenericDatetime(date, GenericDatetimeGranularity.MINUTE)
            } catch (_: Throwable) {}
        }

        // ZonedTime without date
        for (pattern in ZONED_TIME_PATTERNS) {
            if (dateTimeText.length < pattern.length) continue
            try {
                val formatter =
                    DateTimeFormatterBuilder()
                        .parseCaseInsensitive()
                        .appendPattern(pattern)
                        .parseDefaulting(ChronoField.YEAR, baseDateTime.year.toLong())
                        .parseDefaulting(
                            ChronoField.MONTH_OF_YEAR,
                            baseDateTime.monthValue.toLong(),
                        )
                        .parseDefaulting(ChronoField.DAY_OF_MONTH, baseDateTime.dayOfMonth.toLong())
                        .toFormatter(Locale.US)
                val date = ZonedDateTime.parse(dateTimeText, formatter)
                return toGenericDatetime(date, GenericDatetimeGranularity.MINUTE)
            } catch (_: Throwable) {}
        }

        // LocalTime
        for (pattern in LOCAL_TIME_PATTERNS) {
            if (dateTimeText.length < pattern.length) continue
            try {
                val formatter =
                    DateTimeFormatterBuilder()
                        .parseCaseInsensitive()
                        .appendPattern(pattern)
                        .parseDefaulting(ChronoField.YEAR, baseDateTime.year.toLong())
                        .parseDefaulting(
                            ChronoField.MONTH_OF_YEAR,
                            baseDateTime.monthValue.toLong(),
                        )
                        .parseDefaulting(ChronoField.DAY_OF_MONTH, baseDateTime.dayOfMonth.toLong())
                        .toFormatter(Locale.US)
                        .withZone(baseDateTime.zone)
                val zonedDateTime = ZonedDateTime.parse(dateTimeText, formatter)
                return toGenericDatetime(zonedDateTime, GenericDatetimeGranularity.MINUTE)
            } catch (_: Throwable) {}
        }

        // LocalDate
        try {
            val date =
                LocalDate.parse(
                    dateTimeText,
                    DateTimeFormatter.ofPattern(LOCAL_DATE_PATTERN, Locale.US),
                )
            return toGenericDatetime(
                date.atStartOfDay(baseDateTime.zone),
                GenericDatetimeGranularity.DAY,
            )
        } catch (_: Throwable) {}

        // LocalDate without year
        try {
            val formatter =
                DateTimeFormatterBuilder()
                    .appendPattern(LOCAL_DATE_PATTERN_NO_YEAR)
                    .parseDefaulting(ChronoField.YEAR, baseDateTime.year.toLong())
                    .toFormatter(Locale.US)
            val date = LocalDate.parse(dateTimeText, formatter)
            return toGenericDatetime(
                date.atStartOfDay(baseDateTime.zone),
                GenericDatetimeGranularity.DAY,
            )
        } catch (_: Throwable) {}

        // YearMonth
        try {
            val formatter =
                DateTimeFormatterBuilder()
                    .appendPattern(YEAR_MONTH_PATTERN)
                    .parseDefaulting(ChronoField.DAY_OF_MONTH, 1)
                    .toFormatter(Locale.US)
            val date = LocalDate.parse(dateTimeText, formatter)
            return toGenericDatetime(
                date.atStartOfDay(baseDateTime.zone),
                GenericDatetimeGranularity.MONTH,
            )
        } catch (_: Throwable) {}

        // Year
        try {
            val formatter =
                DateTimeFormatterBuilder()
                    .appendPattern(YEAR_PATTERN)
                    .parseDefaulting(ChronoField.MONTH_OF_YEAR, 1)
                    .parseDefaulting(ChronoField.DAY_OF_MONTH, 1)
                    .toFormatter(Locale.US)
            val date = LocalDate.parse(dateTimeText, formatter)
            return toGenericDatetime(
                date.atStartOfDay(baseDateTime.zone),
                GenericDatetimeGranularity.YEAR,
            )
        } catch (_: Throwable) {}

        return null
    }

    private fun toGenericDatetime(
        zonedDateTime: ZonedDateTime,
        granularity: GenericDatetimeGranularity,
    ): GenericDatetime {
        val builder = GenericDatetime.newBuilder()

        builder.setGranularity(granularity)
        builder.setTimezoneOffsetSecs(zonedDateTime.offset.totalSeconds)
        builder.setTimezoneName(zonedDateTime.zone.id)

        builder.setYear(zonedDateTime.year)
        if (granularity.number >= GenericDatetimeGranularity.MONTH.number) {
            builder.setMonth(zonedDateTime.monthValue)
        }
        if (granularity.number >= GenericDatetimeGranularity.WEEK.number) {
            builder.setDay(zonedDateTime.dayOfMonth)
        }
        if (granularity.number >= GenericDatetimeGranularity.HOUR.number) {
            builder.setHour(zonedDateTime.hour)
        }
        if (granularity.number >= GenericDatetimeGranularity.MINUTE.number) {
            builder.setMinute(zonedDateTime.minute)
        }
        if (granularity.number >= GenericDatetimeGranularity.SECOND.number) {
            builder.setSecond(zonedDateTime.second)
        }

        return builder.build()
    }

    companion object {
        private const val TAG = "GenericDateTimeHelperImpl"

        fun GenericDatetime.toDebugString(): String {
            if (granularity == GenericDatetimeGranularity.GENERIC_DATETIME_GRANULARITY_UNKNOWN) {
                return "UNKNOWN"
            }
            return "${granularity.name} $year-$month-$day $hour:$minute:$second TZ$timezoneOffsetSecs $timezoneName"
        }

        // Helper extensions to convert java.time to java.util.Date for ICU DateFormat
        private fun LocalDate.toDate(): Date =
            Date.from(this.atStartOfDay(ZoneId.systemDefault()).toInstant())

        private fun LocalTime.toDate(): Date =
            Date.from(this.atDate(LocalDate.now()).atZone(ZoneId.systemDefault()).toInstant())

        private fun LocalDateTime.toDate(): Date =
            Date.from(this.atZone(ZoneId.systemDefault()).toInstant())

        // Datetime formatters
        private val ZONED_DATETIME_PATTERNS =
            listOf(
                "MM/dd/yyyy hh:mma z",
                "MM/dd/yyyy HH:mm z",
                "MM/dd/yyyy hh:mma Z",
                "MM/dd/yyyy HH:mm Z",
            )
        private val ZONED_DATETIME_PATTERNS_NO_YEAR =
            listOf("MM/dd hh:mma z", "MM/dd HH:mm z", "MM/dd hh:mma Z", "MM/dd HH:mm Z")
        private val ZONED_TIME_PATTERNS = listOf("hh:mma z", "HH:mm z", "hh:mma Z", "HH:mm Z")
        private val LOCAL_DATETIME_PATTERNS = listOf("MM/dd/yyyy hh:mma", "MM/dd/yyyy HH:mm")
        private val LOCAL_DATETIME_PATTERNS_NO_YEAR = listOf("MM/dd hh:mma", "MM/dd HH:mm")
        private const val LOCAL_DATE_PATTERN = "MM/dd/yyyy"
        private const val LOCAL_DATE_PATTERN_NO_YEAR = "MM/dd"
        private const val YEAR_MONTH_PATTERN = "MM/yyyy"
        private const val YEAR_PATTERN = "yyyy"
        private val LOCAL_TIME_PATTERNS = listOf("hh:mma", "HH:mm")

        private val NOISY_WORDS_REGEX = """\b(around|for|the|end|less|until)\b""".toRegex()
        private val KEYWORD_TIME_REGEX =
            """(?i)(today|tomorrow|yesterday|monday|tuesday|wednesday|thursday|friday|saturday|sunday) (.+)"""
                .toRegex()
        private val RELATIVE_DAY_OF_WEEK_REGEX =
            """(?i)(this|next|last) (monday|tuesday|wednesday|thursday|friday|saturday|sunday)\s?(.*)"""
                .toRegex()
        private val NUMERIC_MODIFIER_REGEX =
            """(?i)(\d+) (second|minute|hour|day|week|month|year)s? (ago|before|later|after|within)"""
                .toRegex()
        private val DATE_DAYPART_REGEX =
            """(?i)(\d{1,2}/\d{1,2}(?:/\d{2,4})?) (morning|afternoon|evening|night)""".toRegex()
        private val THIS_MONTH_DAY_REGEX = """(?i)this month (\d{1,2})(?:st|nd|rd|th)?""".toRegex()

        const val HOUR_MILLISECONDS: Int = 60 * 60 * 1000
        const val HOUR_SECONDS: Int = 60 * 60

        const val HOUR_OF_MIDNIGHT = 0
        const val HOUR_OF_MORNING = 8
        const val HOUR_OF_NOON = 12
        const val HOUR_OF_AFTERNOON = 14
        const val HOUR_OF_EVENING = 20
    }
}
