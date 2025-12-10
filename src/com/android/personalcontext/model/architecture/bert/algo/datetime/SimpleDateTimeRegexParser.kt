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

import android.icu.util.Calendar
import android.util.Slog
import java.text.ParseException
import java.text.SimpleDateFormat
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale

/** Simple date/time parsers */
object SimpleDateTimeRegexParser {
    private const val TAG = "SimpleDateTimeRegexParser"

    data class TimeRange(val startDateTime: LocalDateTime, val endDateTime: LocalDateTime)

    private val matchers =
        listOf(
            SingleRelativeDateParser(),
            RelativeDatetimeRangeParser(),
            RelativeDatetimePointParser(),
            RelativeMonthOfYearParser(),
            RelativeDayOfWeekParser(),
            RelativePartOfDayParser(),
            AbsoluteDatetimePatternParser(),
            JASingleRelativeDateParser(),
            DESingleRelativeDateParser(),
            JARelativeDatetimeRangeParser(),
            DERelativeDatetimeRangeParser(),
            JARelativeMonthOfYearParser(),
            DERelativeMonthOfYearParser(),
            JAAbsoluteDatetimePatternParser(),
            DEAbsoluteDatetimePatternParser(),
            JARelativeDayOfWeekParser(),
            DERelativeDayOfWeekParser(),
            HolidayDateParser(),
            JAHolidayDateParser(),
            DEHolidayDateParser(),
            // Add more matchers here
        )

    /**
     * Parse and return the startMs and endMs in epoch ms time from a given phrase. Default zone id
     * uses system default.
     *
     * Phrase examples: "yesterday", "last 2 days", "this weekend", etc . If the phrase doesn't
     * match any of patterns, return null.
     */
    fun parse(
        phrase: String,
        referenceEpochMs: Long?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): TimeRangeMs? {
        val referenceDateTime = getReferenceDateTimeOrNow(referenceEpochMs, zoneId)
        val timeRange =
            try {
                matchers.firstNotNullOfOrNull { parser ->
                    if (parser is RelativeDayOfWeekParser) {
                        parser.locale = locale
                    } else if (parser is RelativeMonthOfYearParser) {
                        parser.zoneId = zoneId
                    } else if (parser is AbsoluteDatetimePatternParser) {
                        parser.zoneId = zoneId
                    } else if (parser is HolidayDateParser) {
                        parser.locale = locale
                    }
                    parser.parse(phrase.lowercase(), referenceDateTime)?.also {
                        Slog.d(
                            TAG,
                            "Parsed successfully. phrase: $phrase, matcher:  $parser.javaClass.simpleName",
                        )
                    }
                }
            } catch (e: DateTimeException) {
                Slog.e(TAG, "Failed to parse $phrase, Exception: $e.toString()")
                null
            }
        if (timeRange != null) {
            return adjustTimeRange(timeRange, zoneId)
        }
        return null
    }

    // The output is potentially extended to accommodate modifiers like "after" that adjust the
    // calculated time range.
    private fun adjustTimeRange(timeRange: TimeRange, zoneId: ZoneId): TimeRangeMs {
        val startTimeMs = timeRange.startDateTime.toEpochMilli(zoneId)
        val endTimeMs = timeRange.endDateTime.toEpochMilli(zoneId)
        return TimeRangeMs(startTimeMs, endTimeMs)
    }

    // last, past, next, etc.
    private object Direction {
        const val PRESENT = 0
        const val FUTURE = 1
        const val PAST = 2
        val directionVocab =
            mapOf(
                "ago" to PAST,
                "prior" to PAST,
                "back" to PAST,
                "past" to PAST,
                "last" to PAST,
                "過去" to PAST,
                "過去の" to PAST,
                "直近" to PAST,
                "直近の" to PAST,
                "ここ" to PAST,
                "この" to PAST,
                "最近の" to PAST,
                "この前の" to PAST,
                "昨年の" to PAST,
                "昨年" to PAST,
                "去年" to PAST,
                "去年の" to PAST,
                "先週の" to PAST,
                "前の" to PAST,
                "今年の" to PRESENT,
                "今年" to PRESENT,
                "来年の" to FUTURE,
                "来年" to FUTURE,
                "今から" to FUTURE,
                "これからの" to FUTURE,
                "次の" to FUTURE,
                "今後" to FUTURE,
                "この先" to FUTURE,
                "来週" to FUTURE,
                "来週の" to FUTURE,
                "next" to FUTURE,
                "after" to FUTURE,
                "this" to PRESENT,
                "the" to PRESENT,
                "letzten" to PAST,
                "letzte" to PAST,
                "letztes" to PAST,
                "letzter" to PAST,
                "die letzten" to PAST,
                "vergangene" to PAST,
                "vergangenen" to PAST,
                "vergangenes" to PAST,
                "diesem" to PRESENT,
                "diesen" to PRESENT,
                "dieser" to PRESENT,
                "diese" to PRESENT,
                "dieses" to PRESENT,
                "nächste" to FUTURE,
                "nächstes" to FUTURE,
                "nächster" to FUTURE,
                "nächsten" to FUTURE,
                "die nächsten" to FUTURE,
                "nachste" to FUTURE,
                "nachster" to FUTURE,
                "nachstes" to FUTURE,
                "nachsten" to FUTURE,
                "die nachsten" to FUTURE,
            )

        /** @throws DateTimeException if the value of any field is out of range. */
        fun fromString(text: String): Int =
            directionVocab[text]
                ?: try {
                    text.toInt()
                } catch (e: NumberFormatException) {
                    throw DateTimeException("Failed to parse direction '$text'", e)
                }
    }

    // days, weeks, months, years, etc.
    private object DateTimeUnit {
        const val DAY = 0
        const val WEEK = 1
        const val MONTH = 3
        const val YEAR = 4
        const val MINUTE = 5
        const val HOUR = 6
        const val QUARTER = 7

        val dateTimeUnitVocab =
            mapOf(
                "day" to DAY,
                "days" to DAY,
                "week" to WEEK,
                "weeks" to WEEK,
                "month" to MONTH,
                "months" to MONTH,
                "year" to YEAR,
                "years" to YEAR,
                "minute" to MINUTE,
                "minutes" to MINUTE,
                "hour" to HOUR,
                "hours" to HOUR,
                "quarter" to QUARTER,
                "quarters" to QUARTER,
                "日間" to DAY,
                "週間" to WEEK,
                "ヶ月" to MONTH,
                "四半期" to QUARTER,
                "年間" to YEAR,
                "tag" to DAY,
                "tage" to DAY,
                "tagen" to DAY,
                "woche" to WEEK,
                "wochen" to WEEK,
                "monat" to MONTH,
                "monate" to MONTH,
                "quartal" to QUARTER,
                "quartale" to QUARTER,
                "jahr" to YEAR,
                "jahre" to YEAR,
            )

        /** @throws DateTimeException if the value of any field is out of range. */
        fun fromString(text: String): Int =
            dateTimeUnitVocab[text]
                ?: try {
                    text.toInt()
                } catch (e: NumberFormatException) {
                    throw DateTimeException("Failed to parse datetime unit '$text'", e)
                }
    }

    // monday, tuesday, wednesday, etc.
    private object WeekDay {
        val dayOfWeekVocab =
            mapOf(
                "mon" to DayOfWeek.MONDAY,
                "monday" to DayOfWeek.MONDAY,
                "月曜" to DayOfWeek.MONDAY,
                "月曜日" to DayOfWeek.MONDAY,
                "montag" to DayOfWeek.MONDAY,
                "tue" to DayOfWeek.TUESDAY,
                "tues" to DayOfWeek.TUESDAY,
                "tuesday" to DayOfWeek.TUESDAY,
                "火曜" to DayOfWeek.TUESDAY,
                "火曜日" to DayOfWeek.TUESDAY,
                "dienstag" to DayOfWeek.TUESDAY,
                "wed" to DayOfWeek.WEDNESDAY,
                "wednesday" to DayOfWeek.WEDNESDAY,
                "水曜" to DayOfWeek.WEDNESDAY,
                "水曜日" to DayOfWeek.WEDNESDAY,
                "mittwoch" to DayOfWeek.WEDNESDAY,
                "thu" to DayOfWeek.THURSDAY,
                "thur" to DayOfWeek.THURSDAY,
                "thurs" to DayOfWeek.THURSDAY,
                "thursday" to DayOfWeek.THURSDAY,
                "木曜" to DayOfWeek.THURSDAY,
                "木曜日" to DayOfWeek.THURSDAY,
                "donnerstag" to DayOfWeek.THURSDAY,
                "fri" to DayOfWeek.FRIDAY,
                "friday" to DayOfWeek.FRIDAY,
                "金曜" to DayOfWeek.FRIDAY,
                "金曜日" to DayOfWeek.FRIDAY,
                "freitag" to DayOfWeek.FRIDAY,
                "sat" to DayOfWeek.SATURDAY,
                "saturday" to DayOfWeek.SATURDAY,
                "土曜" to DayOfWeek.SATURDAY,
                "土曜日" to DayOfWeek.SATURDAY,
                "samstag" to DayOfWeek.SATURDAY,
                "sun" to DayOfWeek.SUNDAY,
                "sunday" to DayOfWeek.SUNDAY,
                "日曜" to DayOfWeek.SUNDAY,
                "日曜日" to DayOfWeek.SUNDAY,
                "sonntag" to DayOfWeek.SUNDAY,
            )

        /** @throws DateTimeException if the value of any field is out of range. */
        fun fromString(text: String): DayOfWeek =
            dayOfWeekVocab[text] ?: throw DateTimeException("Failed to parse day of week '$text'")

        /** @throws DateTimeException if the value of any field is out of range. */
        fun fromCalendarInt(value: Int): DayOfWeek =
            when (value) {
                Calendar.MONDAY -> DayOfWeek.MONDAY
                Calendar.TUESDAY -> DayOfWeek.TUESDAY
                Calendar.WEDNESDAY -> DayOfWeek.WEDNESDAY
                Calendar.THURSDAY -> DayOfWeek.THURSDAY
                Calendar.FRIDAY -> DayOfWeek.FRIDAY
                Calendar.SATURDAY -> DayOfWeek.SATURDAY
                Calendar.SUNDAY -> DayOfWeek.SUNDAY
                else -> throw DateTimeException("Failed to parse day of week '$value'")
            }
    }

    // one, two, few, a few, recent, etc.... Assumptions here, "recent" means 2, "[a] few", "[a]
    // couple [of]" means 4.
    private object Amount {
        val amountPhraseVocab =
            mapOf(
                "a" to 1,
                "one" to 1,
                "recent" to 2,
                "two" to 2,
                "three" to 3,
                "few" to 4,
                "a few" to 4,
                "a few of" to 4,
                "a couple of" to 4,
                "a couple" to 4,
                "four" to 4,
                "five" to 5,
                "six" to 6,
                "seven" to 7,
                "eight" to 8,
                "nine" to 9,
                "ten" to 10,
                "eleven" to 11,
                "twelve" to 12,
                "thirteen" to 13,
                "fourteen" to 14,
                "fifteen" to 15,
                "一" to 1,
                "二" to 2,
                "三" to 3,
                "四" to 4,
                "五" to 5,
                "六" to 6,
                "七" to 7,
                "八" to 8,
                "九" to 9,
                "十" to 10,
                "十一" to 11,
                "十二" to 12,
                "十三" to 13,
                "十四" to 14,
                "十五" to 15,
                "eins" to 1,
                "zwei" to 2,
                "drei" to 3,
                "vier" to 4,
                "fünf" to 5,
                "funf" to 5,
                "sechs" to 6,
                "sieben" to 7,
                "acht" to 8,
                "neun" to 9,
                "zehn" to 10,
                "elf" to 11,
                "zwölf" to 12,
                "zwolf" to 12,
                "dreizehn" to 13,
                "vierzehn" to 14,
                "fünfzehn" to 15,
                "funfzehn" to 16,
            )

        /** @throws DateTimeException if the value of any field is out of range. */
        fun fromString(text: String): Int =
            amountPhraseVocab[text]
                ?: try {
                    text.toInt()
                } catch (e: NumberFormatException) {
                    throw DateTimeException("Failed to parse amount '$text'", e)
                }
    }

    /** The interface for a matcher of specific pattern in regex. */
    private interface PatternParser {
        /**
         * Parse a phrase into a TimeRange according to given `referenceDateTime`. Return null if no
         * such pattern found.
         */
        fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange?
    }

    /**
     * This matches a single date phrase like "yesterday", "today", "tomorrow", and convert to a
     * time range.
     */
    class SingleRelativeDateParser : PatternParser {

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            return when (phrase) {
                "yesterday" -> calculateDayRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "earlier today",
                "later today",
                "today" -> calculateDayRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "tomorrow" ->
                    calculateDayRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "the day after tomorrow" ->
                    TimeRange(
                        referenceDateTime.plusDays(2).toLocalDate().atStartOfDay(),
                        referenceDateTime.plusDays(2).toLocalDate().atEndOfDay(),
                    )
                "the day before yesterday" ->
                    TimeRange(
                        referenceDateTime.minusDays(2).toLocalDate().atStartOfDay(),
                        referenceDateTime.minusDays(2).toLocalDate().atEndOfDay(),
                    )
                "near future" ->
                    calculateDayRange(Direction.FUTURE, 30, referenceDateTime.toLocalDate())
                "tonight",
                "at night" ->
                    TimeRange(
                        referenceDateTime.toLocalDate().atEvening(),
                        referenceDateTime.toLocalDate().atEndOfDay(),
                    )
                "recently",
                "recent",
                "now",
                "latest",
                "soon" -> TimeRange(referenceDateTime, referenceDateTime)
                else -> null
            }
        }
    }

    /**
     * This matches a single date phrase like "yesterday", "today", "tomorrow" in JA, and convert to
     * a time range.
     */
    class JASingleRelativeDateParser : PatternParser {

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val phraseWithoutSpace = phrase.replace(" ", "")
            return when (phraseWithoutSpace) {
                "昨日" -> // yesterday
                calculateDayRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "あとで", // later today
                "残りの日", // rest of the day
                "今日の残り時間",
                "今日のあと",
                "今日", // today
                "本日" -> calculateDayRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "明日", // tomorrow
                "翌日" -> calculateDayRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "一昨日" -> // the day before yesterday
                TimeRange(
                        referenceDateTime.minusDays(2).toLocalDate().atStartOfDay(),
                        referenceDateTime.minusDays(2).toLocalDate().atEndOfDay(),
                    )
                "近い将来", // near future
                "近い未来" -> calculateDayRange(Direction.FUTURE, 30, referenceDateTime.toLocalDate())
                "こんばん", // tonight
                "今晩",
                "今夜",
                "この夜",
                "本日の夜",
                "夜には",
                "夜中には",
                "夜",
                "夜間",
                "夜下がり" ->
                    TimeRange(
                        referenceDateTime.toLocalDate().atEvening(),
                        referenceDateTime.toLocalDate().atEndOfDay(),
                    )
                "昨夜" -> // last night
                TimeRange(
                        referenceDateTime.minusDays(1).toLocalDate().atEvening(),
                        referenceDateTime.minusDays(1).toLocalDate().atEndOfDay(),
                    )
                "今朝",
                "今日の朝" -> // this morning
                TimeRange(
                        referenceDateTime.toLocalDate().atStartOfDay(),
                        referenceDateTime.toLocalDate().atNoon(),
                    )
                "午後",
                "昼間",
                "昼過ぎ",
                "昼下がり" -> // this afternoon
                TimeRange(
                        referenceDateTime.toLocalDate().atNoon(),
                        referenceDateTime.toLocalDate().atEvening(),
                    )
                "現在",
                "最近", // recent
                "この間",
                "近頃",
                "今",
                "ただ今",
                "目下", // now
                "最新",
                "ニュー",
                "新しい", // latest
                "最近の",
                "まもなく", // soon
                "間もなく",
                "もうすぐ",
                "すぐに",
                "ほどなく" -> TimeRange(referenceDateTime, referenceDateTime)
                "数日以内" -> // last few days
                calculateDayRange(Direction.PAST, 4, referenceDateTime.toLocalDate())
                "数日後" -> // next few days
                calculateDayRange(Direction.FUTURE, 4, referenceDateTime.toLocalDate())
                "先週",
                "一週間前" -> // last week
                calculateWeekRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "今週" -> // this week
                calculateWeekRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "来週",
                "翌週",
                "週明け",
                "次週" -> // next week
                calculateWeekRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "週末",
                "土日",
                "週の終わり",
                "今週末",
                "今週の終わり",
                "今週の週末" -> // this weekend
                calculateWeekendRange(
                        Direction.PRESENT,
                        referenceDateTime.toLocalDate(),
                        Locale.getDefault(),
                    )
                "来週末",
                "次の週末",
                "今度の週末",
                "翌週末" -> // next weekend
                calculateWeekendRange(
                        Direction.FUTURE,
                        referenceDateTime.toLocalDate(),
                        Locale.getDefault(),
                    )
                "先週末" -> // last weekend
                calculateWeekendRange(
                        Direction.PAST,
                        referenceDateTime.toLocalDate(),
                        Locale.getDefault(),
                    )
                "先月",
                "一ヶ月前",
                "ひと月前",
                "前月",
                "過去１ヶ月",
                "ここ１ヶ月" -> // last month
                calculateMonthRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "今月" -> // this month
                calculateMonthRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "来月" -> // next month
                calculateMonthRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "直近の四半期",
                "この前の四半期",
                "最後の四半期",
                "前四半期",
                "先四半期",
                "前の四半期",
                "過去の四半期",
                "以前の四半期",
                "過ぎた四半期" -> // last quarter
                calculateQuarterRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "今四半期",
                "この四半期" -> // this quarter
                calculateQuarterRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "次の四半期",
                "今からの四半期" -> // next quarter
                calculateQuarterRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "去年",
                "この１年",
                "昨年",
                "過去１年" -> // last year
                calculateYearRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "今年",
                "本年" -> // this year
                calculateYearRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "来年",
                "次の年",
                "翌年" -> // next year
                calculateYearRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "一昨年" -> // last two years
                calculateYearRange(Direction.PAST, 2, referenceDateTime.toLocalDate())
                else -> null
            }
        }
    }

    /**
     * This matches a single date phrase like "yesterday", "today", "tomorrow" in DE, and convert to
     * a time range.
     */
    class DESingleRelativeDateParser : PatternParser {
        private val matchRegex =
            Regex(
                """^(am|im|in|um|fur)?\s*(den|dei)?\s*(?<phrase>.*)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = matchRegex.find(phrase) ?: return null
            val matchedPhrase = matchResult.groups["phrase"]?.value ?: return null
            return when (matchedPhrase) {
                "gestern" -> // yesterday
                calculateDayRange(Direction.PAST, 1, referenceDateTime.toLocalDate())
                "früher heute",
                "fruher heute", // earlier today
                "später heute",
                "spater heute", // later today
                "rest des tages", // rest of the day
                "der rest des tages",
                "heute" -> // today
                calculateDayRange(Direction.PRESENT, 1, referenceDateTime.toLocalDate())
                "morgen" -> // tomorrow
                calculateDayRange(Direction.FUTURE, 1, referenceDateTime.toLocalDate())
                "übermorgen",
                "ubermorgen" -> // the day after tomorrow
                TimeRange(
                        referenceDateTime.plusDays(2).toLocalDate().atStartOfDay(),
                        referenceDateTime.plusDays(2).toLocalDate().atEndOfDay(),
                    )
                "vorgestern" -> // the day before yesterday
                TimeRange(
                        referenceDateTime.minusDays(2).toLocalDate().atStartOfDay(),
                        referenceDateTime.minusDays(2).toLocalDate().atEndOfDay(),
                    )
                "nahe zukunft", // near future
                "nahen zukunft" ->
                    calculateDayRange(Direction.FUTURE, 30, referenceDateTime.toLocalDate())
                "heute abend" -> // tonight
                TimeRange(
                        referenceDateTime.toLocalDate().atEvening(),
                        referenceDateTime.toLocalDate().atEndOfDay(),
                    )
                "heute morgen" -> // this morning
                TimeRange(
                        referenceDateTime.toLocalDate().atStartOfDay(),
                        referenceDateTime.toLocalDate().atNoon(),
                    )
                "heute nachmittag" -> // this afternoon
                TimeRange(
                        referenceDateTime.toLocalDate().atNoon(),
                        referenceDateTime.toLocalDate().atEvening(),
                    )
                "neuester", // new
                "neueste",
                "jüngste", // recent
                "jüngstes",
                "jüngster",
                "kurzlich",
                "aktueller", // current
                "aktuelle",
                "jetzt", // now
                "letzte", // latest
                "letztes",
                "letzter",
                "bald" -> // soon
                TimeRange(referenceDateTime, referenceDateTime)
                "nächsten tage",
                "nächsten tagen",
                "nachsten tagen",
                "nachsten tage" -> // next few days
                calculateDayRange(Direction.FUTURE, 4, referenceDateTime.toLocalDate())
                "die nächsten wochen",
                "die nachsten wochen" -> // next few weeks
                calculateWeekRange(Direction.FUTURE, 4, referenceDateTime.toLocalDate())
                "das wochenende",
                "dieses wochenende" -> // this weekend
                calculateWeekendRange(
                        Direction.PRESENT,
                        referenceDateTime.toLocalDate(),
                        Locale.getDefault(),
                    )
                "nächstes wochenende",
                "nachstes wochenende" -> // next weekend
                calculateWeekendRange(
                        Direction.FUTURE,
                        referenceDateTime.toLocalDate(),
                        Locale.getDefault(),
                    )
                "letzten wochenende",
                "letztes wochenende" -> // last weekend
                calculateWeekendRange(
                        Direction.PAST,
                        referenceDateTime.toLocalDate(),
                        Locale.getDefault(),
                    )
                "die nächsten monate",
                "die nachsten monate",
                "kommende monate" -> // next few months
                calculateMonthRange(Direction.FUTURE, 4, referenceDateTime.toLocalDate())
                // next few quarters
                "die nächsten quartal",
                "die nachsten quartal" ->
                    calculateQuarterRange(Direction.FUTURE, 4, referenceDateTime.toLocalDate())
                // next few years
                "die nächsten jahren",
                "die nachsten jahren" ->
                    calculateYearRange(Direction.FUTURE, 4, referenceDateTime.toLocalDate())
                else -> null
            }
        }
    }

    /** This matches a datetime phrase like "n days ago", "few weeks back", etc */
    class RelativeDatetimePointParser() : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val amountGroup = "\\d{0,9}|${Amount.amountPhraseVocab.keys.joinToString("|")}|"
        private val timeUnitGroup = "year[s]?|month[s]?|week[s]?|day[s]?"
        private val directionGroup = "back|ago|prior|after"
        private val rangeRegex =
            Regex(
                """^(?<amount>$amountGroup)\s*(?<timeunit>$timeUnitGroup)\s*(?<direction>$directionGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    return null
                }
            val amount =
                Amount.fromString(matchResult.groups["amount"]?.value?.ifBlank { "1" } ?: "1")
            val adjustAmount = if (direction == Direction.PAST) -amount else amount
            val dateTimeUnit =
                matchResult.groups["timeunit"]?.value?.let { DateTimeUnit.fromString(it) }
                    ?: return null
            val targetDate =
                when (dateTimeUnit) {
                    DateTimeUnit.YEAR ->
                        referenceDateTime.plusYears(adjustAmount.toLong()).toLocalDate()
                    DateTimeUnit.MONTH ->
                        referenceDateTime.plusMonths(adjustAmount.toLong()).toLocalDate()
                    DateTimeUnit.WEEK -> {
                        referenceDateTime.plusWeeks(adjustAmount.toLong()).toLocalDate()
                    }
                    DateTimeUnit.DAY -> {
                        referenceDateTime.plusDays(adjustAmount.toLong()).toLocalDate()
                    }
                    else -> {
                        Slog.d(TAG, "Unrecognized date time unit")
                        return null
                    }
                }
            return TimeRange(targetDate.atStartOfDay(), targetDate.atEndOfDay())
        }
    }

    /**
     * This matches a datetime phrase like "past n year" or "next n quarter" and convert to a time
     * range. n is optional delta of unit.
     */
    class RelativeDatetimeRangeParser() : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val directionGroup = "past|next|this|last"
        private val amountGroup = "\\d{0,9}|${Amount.amountPhraseVocab.keys.joinToString("|")}|"
        private val timeUnitGroup = "year[s]?|quarter[s]?|month[s]?|week[s]?|day[s]?"
        private val rangeRegex =
            Regex(
                """^(?<direction>$directionGroup)\s*(?<amount>$amountGroup)\s*(?<timeunit>$timeUnitGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.FUTURE
                }
            val amount =
                Amount.fromString(matchResult.groups["amount"]?.value?.ifBlank { "1" } ?: "1")
            val dateTimeUnit =
                matchResult.groups["timeunit"]?.value?.let { DateTimeUnit.fromString(it) }
                    ?: return null
            val timeRange =
                when (dateTimeUnit) {
                    DateTimeUnit.YEAR ->
                        calculateYearRange(direction, amount, referenceDateTime.toLocalDate())
                    DateTimeUnit.QUARTER ->
                        calculateQuarterRange(direction, amount, referenceDateTime.toLocalDate())
                    DateTimeUnit.MONTH ->
                        calculateMonthRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    DateTimeUnit.WEEK ->
                        calculateWeekRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    DateTimeUnit.DAY ->
                        calculateDayRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    else -> {
                        Slog.e(TAG, "Unrecognized date time unit: $dateTimeUnit")
                        null
                    }
                }
            return timeRange
        }
    }

    /**
     * This matches a datetime phrase in JA like "過去n年間"(i.e., "past n years"), "次のn四半期" or "next n
     * quarters", etc and convert to a time range. n is optional delta of unit.
     */
    class JARelativeDatetimeRangeParser() : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val directionGroup = "過去|過去の|直近|直近の|ここ|この|最近の|今から|これからの|次の|今後|この先"
        private val amountGroup = "\\d{0,9}"
        private val timeUnitGroup = "年間|四半期|ヶ月|週間||日間"
        private val rangeRegex =
            Regex(
                """^(?<direction>$directionGroup)(?<amount>$amountGroup)(?<timeunit>$timeUnitGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val phraseWithoutSpace = phrase.replace(" ", "")
            val matchResult = rangeRegex.find(phraseWithoutSpace) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.FUTURE
                }
            val amount =
                Amount.fromString(matchResult.groups["amount"]?.value?.ifBlank { "1" } ?: "1")
            val dateTimeUnit =
                matchResult.groups["timeunit"]?.value?.let { DateTimeUnit.fromString(it) }
                    ?: return null
            val timeRange =
                when (dateTimeUnit) {
                    DateTimeUnit.YEAR ->
                        calculateYearRange(direction, amount, referenceDateTime.toLocalDate())
                    DateTimeUnit.QUARTER ->
                        calculateQuarterRange(direction, amount, referenceDateTime.toLocalDate())
                    DateTimeUnit.MONTH ->
                        calculateMonthRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    DateTimeUnit.WEEK ->
                        calculateWeekRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    DateTimeUnit.DAY ->
                        calculateDayRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    else -> {
                        Slog.e(TAG, "Unrecognized date time unit: $dateTimeUnit")
                        null
                    }
                }
            return timeRange
        }
    }

    /**
     * This matches a datetime phrase in DE like "die letzten fünf jahre" (i.e., "the last five
     * years"), "nächste 12 monat" (i.e, "next 12 months") and convert to a time range. Amount of
     * unit is optional.
     */
    class DERelativeDatetimeRangeParser() : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val directionGroup =
            "letzten|letzte|letztes|letzter|die letzten|vergangenen|vergangenes|diese|dieses|diesem|nächste|nächstes|nächsten|die nächsten|nächster|nachste|nachstes|nachsten|die nachsten|nachster|diesen|dieser"
        private val amountGroup = "\\d{0,9}|${Amount.amountPhraseVocab.keys.joinToString("|")}|"
        private val timeUnitGroup = "jahr[e]?|quartal[e]?|monat[e]?|woche[n]?|tag[e]?|tagen"
        private val rangeRegex =
            Regex(
                """^(am|im|in|um|fur)?\s*(den|dei)?\s*(?<direction>$directionGroup)\s*(?<amount>$amountGroup)\s*(?<timeunit>$timeUnitGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.FUTURE
                }
            val amount =
                Amount.fromString(matchResult.groups["amount"]?.value?.ifBlank { "1" } ?: "1")
            val dateTimeUnit =
                matchResult.groups["timeunit"]?.value?.let { DateTimeUnit.fromString(it) }
                    ?: return null
            val timeRange =
                when (dateTimeUnit) {
                    DateTimeUnit.YEAR ->
                        calculateYearRange(direction, amount, referenceDateTime.toLocalDate())
                    DateTimeUnit.QUARTER ->
                        calculateQuarterRange(direction, amount, referenceDateTime.toLocalDate())
                    DateTimeUnit.MONTH ->
                        calculateMonthRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    DateTimeUnit.WEEK ->
                        calculateWeekRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    DateTimeUnit.DAY ->
                        calculateDayRange(
                            direction,
                            amount.toLong(),
                            referenceDateTime.toLocalDate(),
                        )
                    else -> {
                        Slog.e(TAG, "Unrecognized date time unit: $dateTimeUnit")
                        null
                    }
                }
            return timeRange
        }
    }

    /**
     * This matches a date phrase like "this morning" or "last evening", and convert to a time
     * range.
     */
    class RelativePartOfDayParser : PatternParser {
        private val directionGroup = "past|next|this|last"
        private val partOfDayGroup = "morning|afternoon|evening|night"
        private val rangeRegex =
            Regex(
                """\b(?<direction>$directionGroup)\s*(?<partOfDay>$partOfDayGroup)\b""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val partOfDayTerm = matchResult.groups["partOfDay"]?.value ?: return null
            val direction = Direction.fromString(directionTerm)
            val date =
                calculateDayRange(direction, 1, referenceDateTime.toLocalDate())
                    .startDateTime
                    .toLocalDate() ?: return null
            return when (partOfDayTerm) {
                "morning" -> TimeRange(date.atMorning(), date.atNoon())
                "afternoon" -> TimeRange(date.atNoon(), date.atEvening())
                "evening",
                "night" -> TimeRange(date.atEvening(), date.atEndOfDay())
                else -> null
            }
        }
    }

    class RelativeMonthOfYearParser : PatternParser {
        var zoneId: ZoneId = ZoneId.systemDefault()
        private val directionGroup = "past|next|this|last|"
        private val monthGroup =
            "jan(uary)?|feb(ruary)?|mar(ch)?|apr(il)?|may|jun|june|jul(y)?|aug(ust)?|sep(tember)?|oct(ober)?|nov(ember)?|dec(ember)?"
        private val rangeRegex =
            Regex(
                """^(?<direction>$directionGroup)\s*(?<month>$monthGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val monthTerm = matchResult.groups["month"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.PRESENT
                }

            val parsedDate =
                try {
                    SimpleDateFormat("MMMM", Locale.ENGLISH).parse(monthTerm)
                } catch (ex: ParseException) {
                    throw DateTimeException("Failed to parse month '$monthTerm'", ex)
                }

            val calendar = Calendar.getInstance()
            calendar.time = parsedDate
            calendar.set(Calendar.YEAR, referenceDateTime.year)

            val date = calendar.time.toLocalDate(zoneId)
            when (direction) {
                Direction.PRESENT -> {
                    return with(date) { TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay()) }
                }
                Direction.PAST -> {
                    return with(date.minusYears(1)) {
                        TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay())
                    }
                }
                Direction.FUTURE -> {
                    return with(date.plusYears(1)) {
                        TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay())
                    }
                }
                else -> {
                    return null
                }
            }
        }
    }

    class JARelativeMonthOfYearParser : PatternParser {
        var zoneId: ZoneId = ZoneId.systemDefault()
        private val directionGroup = "昨年の|昨年|去年|去年の|過去の|過去|今年の|今年|来年の|来年|"
        private val monthGroup = "1月|2月|3月|4月|5月|6月|7月|8月|9月|10月|11月|12月"
        private val rangeRegex =
            Regex(
                """^(?<direction>$directionGroup)\s*(?<month>$monthGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val phraseWithoutSpace = phrase.replace(" ", "")
            val matchResult = rangeRegex.find(phraseWithoutSpace) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val monthTerm = matchResult.groups["month"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.PRESENT
                }

            val parsedDate =
                try {
                    SimpleDateFormat("MMMM", Locale.JAPANESE).parse(monthTerm)
                } catch (ex: ParseException) {
                    throw DateTimeException("Failed to parse month '$monthTerm'", ex)
                }

            val calendar = Calendar.getInstance()
            calendar.time = parsedDate
            calendar.set(Calendar.YEAR, referenceDateTime.year)

            val date = calendar.time.toLocalDate(zoneId)
            when (direction) {
                Direction.PRESENT -> {
                    return with(date) { TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay()) }
                }
                Direction.PAST -> {
                    return with(date.minusYears(1)) {
                        TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay())
                    }
                }
                Direction.FUTURE -> {
                    return with(date.plusYears(1)) {
                        TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay())
                    }
                }
                else -> {
                    return null
                }
            }
        }
    }

    class DERelativeMonthOfYearParser : PatternParser {
        var zoneId: ZoneId = ZoneId.systemDefault()
        private val directionGroup = "nächsten|nachsten|dieser|letzter|letzten|das|"
        private val monthGroup =
            "januar|februar|märz|marz|april|mai|juni|juli|august|september|oktober|november|dezember"
        private val rangeRegex =
            Regex(
                """^(am|im|in|um|fur)?\s*(den|dei)?(?<direction>$directionGroup)\s*(?<month>$monthGroup)$""",
                setOf(RegexOption.IGNORE_CASE),
            )

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val monthTerm = matchResult.groups["month"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.PRESENT
                }

            val parsedDate =
                try {
                    SimpleDateFormat("MMMM", Locale.GERMAN).parse(monthTerm.replace("marz", "märz"))
                } catch (ex: ParseException) {
                    throw DateTimeException("Failed to parse month '$monthTerm'", ex)
                }

            val calendar = Calendar.getInstance()
            calendar.time = parsedDate
            calendar.set(Calendar.YEAR, referenceDateTime.year)

            val date = calendar.time.toLocalDate(zoneId)
            when (direction) {
                Direction.PRESENT -> {
                    return with(date) { TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay()) }
                }
                Direction.PAST -> {
                    return with(date.minusYears(1)) {
                        TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay())
                    }
                }
                Direction.FUTURE -> {
                    return with(date.plusYears(1)) {
                        TimeRange(atStartOfDay(), atEndOfMonth().atEndOfDay())
                    }
                }
                else -> {
                    return null
                }
            }
        }
    }

    /**
     * This matches a date phrase in JA like "past monday" or "next friday", and convert to a time
     * range.
     */
    class RelativeDayOfWeekParser : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val directionGroup = "past|next|this|last|the|"
        private val weekdayGroup =
            "mon|monday|tue(s)?|tuesday|wed|wednesday|thu|thur(s)?|thursday|fri(day)?|sat(urday)?|sun(day)?|weekend"
        private val rangeRegex =
            Regex(
                """\b(?<direction>$directionGroup)\s*(?<weekday>$weekdayGroup)\b""",
                setOf(RegexOption.IGNORE_CASE),
            )

        /** @throws */
        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val weekdayTerm = matchResult.groups["weekday"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.PRESENT
                }
            val dayOfWeek =
                runCatching { WeekDay.fromString(weekdayTerm) }
                    .getOrElse {
                        if (weekdayTerm != "weekend") {
                            throw DateTimeException("Failed to parse weekday '$weekdayTerm'")
                        }
                        return calculateWeekendRange(
                            direction,
                            referenceDateTime.toLocalDate(),
                            locale,
                        )
                    }
            return calculateWeekDayRange(direction, dayOfWeek, referenceDateTime.toLocalDate())
        }
    }

    /**
     * This matches a date phrase in JA like "past monday" or "next friday", and convert to a time
     * range.
     */
    class JARelativeDayOfWeekParser : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val directionGroup = "先週の|前の|次の|来週|来週の|"
        private val weekdayGroup = "(月|火|水|木|金|土|日)曜(日)?"
        private val rangeRegex =
            Regex(
                """(?<direction>$directionGroup)(?<weekday>$weekdayGroup)""",
                setOf(RegexOption.IGNORE_CASE),
            )

        /** @throws */
        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val phraseWithoutSpace = phrase.replace(" ", "")
            val matchResult = rangeRegex.find(phraseWithoutSpace) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val weekdayTerm = matchResult.groups["weekday"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.PRESENT
                }
            val dayOfWeek =
                runCatching { WeekDay.fromString(weekdayTerm) }
                    .getOrElse {
                        return calculateWeekendRange(
                            direction,
                            referenceDateTime.toLocalDate(),
                            locale,
                        )
                    }
            return calculateWeekDayRange(direction, dayOfWeek, referenceDateTime.toLocalDate())
        }
    }

    /**
     * This matches a date phrase in DE like "past monday" or "next friday", and convert to a time
     * range.
     */
    class DERelativeDayOfWeekParser : PatternParser {
        var locale: Locale = Locale.getDefault()
        private val directionGroup = "nächsten|nachsten|dieser|letzter|das|letzten|"
        private val weekdayGroup = "montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag"
        private val rangeRegex =
            Regex(
                """\b(?<direction>$directionGroup)\s*(?<weekday>$weekdayGroup)\b""",
                setOf(RegexOption.IGNORE_CASE),
            )

        /** @throws */
        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = rangeRegex.find(phrase) ?: return null
            val directionTerm = matchResult.groups["direction"]?.value ?: return null
            val weekdayTerm = matchResult.groups["weekday"]?.value ?: return null
            val direction =
                try {
                    Direction.fromString(directionTerm)
                } catch (ex: DateTimeException) {
                    Direction.PRESENT
                }
            val dayOfWeek =
                runCatching { WeekDay.fromString(weekdayTerm) }
                    .getOrElse {
                        return calculateWeekendRange(
                            direction,
                            referenceDateTime.toLocalDate(),
                            locale,
                        )
                    }
            return calculateWeekDayRange(direction, dayOfWeek, referenceDateTime.toLocalDate())
        }
    }

    /** This matches a datetime phrase that can be expressed in Date format pattern. */
    class AbsoluteDatetimePatternParser : PatternParser {
        var zoneId: ZoneId = ZoneId.systemDefault()

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val referenceYear = referenceDateTime.year
            val parsedDate =
                calculateAbsoluteDate(phrase, referenceYear, Locale.ENGLISH)?.toLocalDate(zoneId)
                    ?: return null
            return TimeRange(parsedDate.atStartOfDay(), parsedDate.atEndOfDay())
        }
    }

    class JAAbsoluteDatetimePatternParser : PatternParser {
        var zoneId: ZoneId = ZoneId.systemDefault()

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val referenceYear = referenceDateTime.year
            val parsedDate =
                calculateAbsoluteDate(phrase, referenceYear, Locale.JAPANESE)?.toLocalDate(zoneId)
                    ?: return null
            return TimeRange(parsedDate.atStartOfDay(), parsedDate.atEndOfDay())
        }
    }

    class DEAbsoluteDatetimePatternParser : PatternParser {
        private val matchRegex =
            Regex(
                """^(am|im|in|um|fur)?\s*(den|dei)?\s*(?<phrase>.*)$""",
                setOf(RegexOption.IGNORE_CASE),
            )
        var zoneId: ZoneId = ZoneId.systemDefault()

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val matchResult = matchRegex.find(phrase) ?: return null
            val matchedPhrase = matchResult.groups["phrase"]?.value ?: return null
            val referenceYear = referenceDateTime.year
            val parsedDate =
                calculateAbsoluteDate(
                        matchedPhrase.replace("marz", "märz"),
                        referenceYear,
                        Locale.GERMAN,
                    )
                    ?.toLocalDate(zoneId) ?: return null
            return TimeRange(parsedDate.atStartOfDay(), parsedDate.atEndOfDay())
        }
    }

    class HolidayDateParser : PatternParser {
        var locale: Locale = Locale.getDefault()

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val holidayDateAdjusters =
                when (locale.country) {
                    "US" -> HolidayCalendars.getUSHolidayAdjuster(phrase)
                    "CA" -> HolidayCalendars.getCANHolidayAdjuster(phrase)
                    "GB" -> HolidayCalendars.getUKHolidayAdjuster(phrase)
                    "AU" -> HolidayCalendars.getAUSHolidayAdjuster(phrase)
                    "IN" -> HolidayCalendars.getINHolidayAdjuster(phrase)
                    else ->
                        throw DateTimeException("HolidayDateParser: Unsupported locale: $locale")
                }
            if (holidayDateAdjusters == null || holidayDateAdjusters.isEmpty()) {
                return null
            }

            val minDateAdjuster = referenceDateTime.with(holidayDateAdjusters[0])
            val maxDateAdjuster =
                referenceDateTime.with(holidayDateAdjusters[holidayDateAdjusters.size - 1])
            return TimeRange(
                referenceDateTime.with(minDateAdjuster).toLocalDate().atStartOfDay(),
                referenceDateTime.with(maxDateAdjuster).toLocalDate().atEndOfDay(),
            )
        }
    }

    class JAHolidayDateParser : PatternParser {

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val holidayDateAdjusters = HolidayCalendars.getJAHolidayAdjuster(phrase)
            if (holidayDateAdjusters == null || holidayDateAdjusters.isEmpty()) {
                return null
            }

            val minDateAdjuster = referenceDateTime.with(holidayDateAdjusters[0])
            val maxDateAdjuster =
                referenceDateTime.with(holidayDateAdjusters[holidayDateAdjusters.size - 1])
            return TimeRange(
                referenceDateTime.with(minDateAdjuster).toLocalDate().atStartOfDay(),
                referenceDateTime.with(maxDateAdjuster).toLocalDate().atEndOfDay(),
            )
        }
    }

    class DEHolidayDateParser : PatternParser {

        override fun parse(phrase: String, referenceDateTime: LocalDateTime): TimeRange? {
            val holidayDateAdjusters = HolidayCalendars.getDEHolidayAdjuster(phrase)
            if (holidayDateAdjusters == null || holidayDateAdjusters.isEmpty()) {
                return null
            }

            val minDateAdjuster = referenceDateTime.with(holidayDateAdjusters[0])
            val maxDateAdjuster =
                referenceDateTime.with(holidayDateAdjusters[holidayDateAdjusters.size - 1])
            return TimeRange(
                referenceDateTime.with(minDateAdjuster).toLocalDate().atStartOfDay(),
                referenceDateTime.with(maxDateAdjuster).toLocalDate().atEndOfDay(),
            )
        }
    }

    private fun calculateAbsoluteDate(
        dateString: String,
        referenceYear: Int,
        locale: Locale,
    ): Date? {
        val patterns =
            listOf(
                "MMMM d yyyy", // e.g., June 21 2024
                "MMMM d'st' yyyy", // e.g., June 21st 2024
                "MMMM d'nd' yyyy",
                "MMMM d'rd' yyyy",
                "MMMM d'th' yyyy",
                "M / d / yyyy", // e.g. 6/21/2024
                "d . M . yyyy", // e.g. 21.6.2024
                "yyyy 年 MM 月 dd 日", // e.g., 2024年6月21日
                "dd . MMMM yyyy", // e.g., 21.Juni 2023
                "MMMM d", // e.g., June 21
                "MMMM d'st'", // e.g., June 21st
                "MMMM d'nd'",
                "MMMM d'rd'",
                "MMMM d'th'",
                "M / d", // e.g. 6/21
                "MM 月 dd 日", // e.g., 6月21日
                "dd . MMMM", // e.g., 21.Juni
                "d . M .", // e.g., 21.6
            )

        for (pattern in patterns) {
            try {
                val formatter = SimpleDateFormat(pattern, locale)
                val parsedDate = formatter.parse(dateString)
                val calendar = Calendar.getInstance()
                calendar.time = parsedDate
                return if (calendar.get(Calendar.YEAR) == 1970) {
                    calendar.set(Calendar.YEAR, referenceYear)
                    calendar.time
                } else {
                    parsedDate!!
                }
            } catch (e: ParseException) {
                // Ignore and try the next pattern
            }
        }

        return null
    }

    private fun getReferenceDateTimeOrNow(referenceEpochMs: Long?, zoneId: ZoneId): LocalDateTime {
        val instant = referenceEpochMs?.let { Instant.ofEpochMilli(it) } ?: Instant.now()
        return instant.atZone(zoneId).toLocalDateTime()
    }

    // Helper functions for each time unit calculation
    /**
     * @param amount of day. Minimum value is 1.
     * @throws DateTimeException if the value of any field is out of range.
     */
    private fun calculateDayRange(
        direction: Int,
        amount: Long,
        referenceDate: LocalDate,
    ): TimeRange {
        if (amount <= 0) {
            throw DateTimeException(
                "CalculateDayRange: amount of day shall be strictly positive, $amount"
            )
        }
        return when (direction) {
            Direction.PRESENT ->
                TimeRange(
                    referenceDate.atStartOfDay(),
                    referenceDate.plusDays(amount - 1).atEndOfDay(),
                )
            Direction.PAST ->
                TimeRange(
                    referenceDate.minusDays(amount).atStartOfDay(),
                    referenceDate.minusDays(1).atEndOfDay(),
                )
            Direction.FUTURE ->
                TimeRange(
                    referenceDate.plusDays(1).atStartOfDay(),
                    referenceDate.plusDays(amount).atEndOfDay(),
                )
            else -> throw DateTimeException("CalculateDayRange: unrecognized direction, $direction")
        }
    }

    /** @throws DateTimeException if the value of any field is out of range. */
    private fun calculateYearRange(
        direction: Int,
        amount: Int,
        referenceDate: LocalDate,
    ): TimeRange {
        if (amount <= 0) {
            throw DateTimeException(
                "CalculateYearRange: amount of year shall be strictly positive, $amount"
            )
        }
        val referenceYear = referenceDate.year
        return when (direction) {
            Direction.PRESENT ->
                TimeRange(
                    LocalDate.of(referenceYear, 1, 1).atStartOfDay(),
                    LocalDate.of(referenceYear + amount - 1, 12, 31).atEndOfDay(),
                )
            Direction.PAST -> {
                TimeRange(
                    LocalDate.of(referenceYear - amount, 1, 1).atStartOfDay(),
                    LocalDate.of(referenceYear - 1, 12, 31).atEndOfDay(),
                )
            }
            Direction.FUTURE ->
                TimeRange(
                    LocalDate.of(referenceYear + 1, 1, 1).atStartOfDay(),
                    LocalDate.of(referenceYear + amount, 12, 31).atEndOfDay(),
                )
            else ->
                throw DateTimeException("CalculateYearRange: unrecognized direction, $direction")
        }
    }

    /** @throws DateTimeException if the value of any field is out of range. */
    private fun calculateMonthRange(
        direction: Int,
        amount: Long,
        referenceDate: LocalDate,
    ): TimeRange {
        if (amount <= 0) {
            throw DateTimeException("amount of month shall be strictly positive, $amount")
        }

        return when (direction) {
            Direction.PRESENT -> {
                val futureMonth = referenceDate.plusMonths(amount - 1)
                TimeRange(
                    referenceDate.withDayOfMonth(1).atStartOfDay(),
                    futureMonth.withDayOfMonth(futureMonth.lengthOfMonth()).atEndOfDay(),
                )
            }
            Direction.PAST -> {
                val lastMonth = referenceDate.minusMonths(1)
                val pastMonth = referenceDate.minusMonths(amount)
                TimeRange(
                    pastMonth.withDayOfMonth(1).atStartOfDay(),
                    lastMonth.withDayOfMonth(lastMonth.lengthOfMonth()).atEndOfDay(),
                )
            }
            Direction.FUTURE -> {
                val nextMonth = referenceDate.plusMonths(1)
                val futureMonth = referenceDate.plusMonths(amount)
                TimeRange(
                    nextMonth.withDayOfMonth(1).atStartOfDay(),
                    futureMonth.withDayOfMonth(futureMonth.lengthOfMonth()).atEndOfDay(),
                )
            }
            else ->
                throw DateTimeException("CalculateMonthRange: unrecognized direction, $direction")
        }
    }

    /** @throws DateTimeException if the value of any field is out of range. */
    private fun calculateQuarterRange(
        direction: Int,
        amount: Int,
        referenceDate: LocalDate,
    ): TimeRange {
        if (amount <= 0) {
            throw DateTimeException("amount of quarter shall be strictly positive, $amount")
        }
        val startQuarterMonth =
            referenceDate.withMonth((referenceDate.monthValue - 1) / 3 * 3 + 1).withDayOfMonth(1)

        return when (direction) {
            Direction.PRESENT -> {
                calculateMonthRange(direction, amount.toLong() * 3, startQuarterMonth)
            }
            Direction.PAST -> {
                calculateMonthRange(direction, amount.toLong() * 3, startQuarterMonth)
            }
            Direction.FUTURE -> {
                calculateMonthRange(direction, amount.toLong() * 3, startQuarterMonth.plusMonths(2))
            }
            else ->
                throw DateTimeException("CalculateQuarterRange: unrecognized direction, $direction")
        }
    }

    /** @throws DateTimeException if the value of any field is out of range. */
    private fun calculateWeekRange(
        direction: Int,
        amount: Long,
        referenceDate: LocalDate,
    ): TimeRange {
        if (amount <= 0) {
            throw DateTimeException("amount of week shall be strictly positive, $amount")
        }
        val dayOfWeek = WeekFields.ISO.dayOfWeek()
        val startWeek = referenceDate.with(dayOfWeek, dayOfWeek.range().minimum)
        val endWeek = referenceDate.with(dayOfWeek, dayOfWeek.range().maximum)

        return when (direction) {
            Direction.PRESENT -> {
                TimeRange(startWeek.atStartOfDay(), endWeek.plusWeeks(amount - 1).atEndOfDay())
            }
            Direction.PAST -> {
                TimeRange(
                    startWeek.minusWeeks(amount).atStartOfDay(),
                    startWeek.minusDays(1).atEndOfDay(),
                )
            }
            Direction.FUTURE -> {
                TimeRange(
                    startWeek.plusWeeks(1).atStartOfDay(),
                    endWeek.plusWeeks(amount).atEndOfDay(),
                )
            }
            else ->
                throw DateTimeException("CalculateWeekRange: unrecognized direction, $direction")
        }
    }

    // weekday: monday, tuesday, etc.
    /** @throws DateTimeException if the value of any field is out of range. */
    private fun calculateWeekDayRange(
        direction: Int,
        weekday: DayOfWeek,
        referenceDate: LocalDate,
    ): TimeRange {
        val dayOfWeek = WeekFields.ISO.dayOfWeek()
        val startWeek = referenceDate.with(dayOfWeek, dayOfWeek.range().minimum)
        return when (direction) {
            Direction.PAST -> {
                val pastWeekday =
                    startWeek.minusWeeks(1).with(TemporalAdjusters.nextOrSame(weekday))
                TimeRange(pastWeekday.atStartOfDay(), pastWeekday.atEndOfDay())
            }
            Direction.PRESENT -> {
                val currentWeekday = startWeek.with(TemporalAdjusters.nextOrSame(weekday))
                TimeRange(currentWeekday.atStartOfDay(), currentWeekday.atEndOfDay())
            }
            Direction.FUTURE -> {
                val futureWeekday =
                    startWeek.plusWeeks(1).with(TemporalAdjusters.nextOrSame(weekday))
                TimeRange(futureWeekday.atStartOfDay(), futureWeekday.atEndOfDay())
            }
            else ->
                throw DateTimeException("CalculateWeekDayRange: unrecognized direction, $direction")
        }
    }

    // weekend
    /** @throws DateTimeException if the value of any field is out of range. */
    private fun calculateWeekendRange(
        direction: Int,
        referenceDate: LocalDate,
        locale: Locale,
    ): TimeRange {
        val calendar = Calendar.getInstance(locale)
        val firstDayInWeekend = WeekDay.fromCalendarInt(calendar.weekData.weekendOnset)
        val deltaDay = (calendar.weekData.weekendCease - calendar.weekData.weekendOnset + 7) % 7
        val firstDay = calculateWeekDayRange(direction, firstDayInWeekend, referenceDate)

        return TimeRange(firstDay.startDateTime, firstDay.endDateTime.plusDays(deltaDay.toLong()))
    }

    fun Date.toLocalDate(zoneId: ZoneId): LocalDate = LocalDate.ofInstant(toInstant(), zoneId)

    fun LocalDateTime.toEpochMilli(zoneId: ZoneId): Long =
        this.atZone(zoneId).toInstant().toEpochMilli()

    fun LocalDate.atMorning(): LocalDateTime = LocalDateTime.of(this, LocalTime.of(6, 0))

    fun LocalDate.atEvening(): LocalDateTime = LocalDateTime.of(this, LocalTime.of(18, 0))

    fun LocalDate.atNoon(): LocalDateTime = LocalDateTime.of(this, LocalTime.NOON)

    fun LocalDate.atEndOfDay(): LocalDateTime = LocalDateTime.of(this, LocalTime.MAX)

    fun LocalDate.atEndOfMonth(): LocalDate = with(TemporalAdjusters.lastDayOfMonth())
}

typealias TimeRangeMs = Pair<Long?, Long?>
