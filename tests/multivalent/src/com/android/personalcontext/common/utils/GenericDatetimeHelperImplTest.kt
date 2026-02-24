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
import android.provider.Settings
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.memorygeneration.annotators.syncer.FakeTimeSource
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeDayPart
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity
import com.google.common.truth.Truth.assertThat
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class GenericDatetimeHelperImplTest {
    private lateinit var timeSource: FakeTimeSource
    private lateinit var helper: GenericDatetimeHelperImpl

    @Before
    fun setUp() {
        timeSource = FakeTimeSource()
        // Current time is 2024-08-15T18:00:00 in GMT+8 timezone
        timeSource.setNow(Instant.parse("2024-08-15T10:00:00Z"))
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"))
        helper = GenericDatetimeHelperImpl(timeSource)
    }

    @Test
    fun parseToGenericDatetime_validLegacyDateTimeWithTimezone() {
        val dateTimeText = "08/15/2024 14:30 PDT"
        val result = helper.parseToGenericDatetime(dateTimeText)

        assertThat(result.year).isEqualTo(2024)
        assertThat(result.month).isEqualTo(8)
        assertThat(result.day).isEqualTo(15)
        assertThat(result.hour).isEqualTo(14)
        assertThat(result.minute).isEqualTo(30)
        assertThat(result.granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
        assertThat(result.timezoneOffsetSecs).isEqualTo(-25200) // PDT is UTC-7
        assertThat(result.timezoneName).isEqualTo("America/Los_Angeles")

        val timestamp = helper.toStartTimestampInMs(result)
        assertThat(timestamp).isEqualTo(1723757400000)
    }

    @Test
    fun parseToGenericDatetime_validLegacyDateTimeWithAnotherFormatTimezone() {
        val dateTimeText = "08/05/2020 16:00 -0700"
        val result = helper.parseToGenericDatetime(dateTimeText)

        assertThat(result.year).isEqualTo(2020)
        assertThat(result.month).isEqualTo(8)
        assertThat(result.day).isEqualTo(5)
        assertThat(result.hour).isEqualTo(16)
        assertThat(result.minute).isEqualTo(0)
        assertThat(result.granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
        assertThat(result.timezoneOffsetSecs).isEqualTo(-25200)

        val timestamp = helper.toStartTimestampInMs(result)
        assertThat(timestamp).isEqualTo(1596668400000)
    }

    @Test
    fun parseToGenericDatetime_validLegacyDateTime() {
        val dateTimeText = "08/15/2024 14:30"
        val result = helper.parseToGenericDatetime(dateTimeText)

        assertThat(result.year).isEqualTo(2024)
        assertThat(result.month).isEqualTo(8)
        assertThat(result.day).isEqualTo(15)
        assertThat(result.hour).isEqualTo(14)
        assertThat(result.minute).isEqualTo(30)
        assertThat(result.granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
        assertThat(result.timezoneOffsetSecs).isEqualTo(28800) // Default to UTC+8

        val timestamp = helper.toStartTimestampInMs(result)
        assertThat(timestamp).isEqualTo(1723703400000)
    }

    @Test
    fun parseToGenericDatetime_validLegacyDateOnly() {
        val dateTimeText = "08/15/2024"
        val result = helper.parseToGenericDatetime(dateTimeText)

        assertThat(result.year).isEqualTo(2024)
        assertThat(result.month).isEqualTo(8)
        assertThat(result.day).isEqualTo(15)
        assertThat(result.granularity).isEqualTo(GenericDatetimeGranularity.DAY)
        assertThat(result.timezoneOffsetSecs).isEqualTo(28800) // Default to UTC+8

        val timestamp = helper.toStartTimestampInMs(result)
        assertThat(timestamp).isEqualTo(1723651200000)
    }

    @Test
    fun parseToGenericDatetime_invalidFormat() {
        val dateTimeText = "2024-08-15 14:30"
        val result = helper.parseToGenericDatetime(dateTimeText)
        assertThat(result.granularity)
            .isEqualTo(GenericDatetimeGranularity.GENERIC_DATETIME_GRANULARITY_UNKNOWN)
    }

    @Test
    fun parseToGenericDatetime_emptyString() {
        val dateTimeText = ""
        val result = helper.parseToGenericDatetime(dateTimeText)
        assertThat(result.granularity)
            .isEqualTo(GenericDatetimeGranularity.GENERIC_DATETIME_GRANULARITY_UNKNOWN)
    }

    @Test
    fun toTimestampInMs_year() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.YEAR)
                .setYear(2024)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1704038400000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1735660799000)
    }

    @Test
    fun toTimestampInMs_month() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MONTH)
                .setYear(2024)
                .setMonth(8)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1722441600000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1725119999000)
    }

    @Test
    fun toTimestampInMs_week() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.WEEK)
                .setYear(2024)
                .setMonth(8)
                .setDay(12)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723392000000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723996799000)
    }

    @Test
    fun toTimestampInMs_day() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723651200000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723737599000)
    }

    @Test
    fun toTimestampInMs_dayPart_morning() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.MORNING)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723680000000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723687200000)
    }

    @Test
    fun toTimestampInMs_dayPart_afternoon() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.AFTERNOON)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723701600000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723708800000)
    }

    @Test
    fun toTimestampInMs_hour() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.HOUR)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723701600000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723705199000)
    }

    @Test
    fun toTimestampInMs_minute() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723703400000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723703459000)
    }

    @Test
    fun toTimestampInMs_second() {
        val dateTime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.SECOND)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setSecond(25)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(1723703425000)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(1723703425000)
    }

    @Test
    fun toDisplayString_correct() {
        val dateTime2025 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.YEAR)
                .setYear(2025)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime202501 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MONTH)
                .setYear(2025)
                .setMonth(1)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20250804Week =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.WEEK)
                .setYear(2025)
                .setMonth(8)
                .setDay(4)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20250815 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY)
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20240814 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY)
                .setYear(2024)
                .setMonth(8)
                .setDay(14)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20250815Morning =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.MORNING)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20250815T14 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.HOUR)
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20250815T1430 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20250815T143025 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.SECOND)
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setSecond(25)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTime20240814T143025PDT =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.SECOND)
                .setYear(2024)
                .setMonth(8)
                .setDay(14)
                .setHour(14)
                .setMinute(30)
                .setSecond(25)
                .setTimezoneOffsetSecs(-25200)
                .setTimezoneName("America/Los_Angeles")
                .build()

        val toDisplayString = { dateTime: GenericDatetime, locale: Locale ->
            helper.toDisplayString(dateTime, FormatOption(locale))
        }

        // US
        assertThat(toDisplayString(dateTime2025, Locale.US)).isEqualTo("2025")
        assertThat(toDisplayString(dateTime202501, Locale.US)).isEqualTo("January 2025")
        assertThat(toDisplayString(dateTime20250804Week, Locale.US)).isEqualTo("Week Aug 4, 2025")
        assertThat(toDisplayString(dateTime20250815, Locale.US)).isEqualTo("Aug 15, 2025")
        assertThat(toDisplayString(dateTime20240814, Locale.US)).isEqualTo("Aug 14")
        assertThat(toDisplayString(dateTime20250815Morning, Locale.US))
            .isEqualTo("Aug 15, 2025, Morning")
        assertThat(toDisplayString(dateTime20250815T14, Locale.US)).isEqualTo("Aug 15, 2025, 2 PM")
        assertThat(toDisplayString(dateTime20250815T1430, Locale.US))
            .isEqualTo("Aug 15, 2025, 2:30 PM")
        assertThat(toDisplayString(dateTime20250815T143025, Locale.US))
            .isEqualTo("Aug 15, 2025, 2:30 PM")
        assertThat(toDisplayString(dateTime20240814T143025PDT, Locale.US))
            .isEqualTo("Aug 14, 2:30 PM America/Los_Angeles")

        // UK
        assertThat(toDisplayString(dateTime2025, Locale.UK)).isEqualTo("2025")
        assertThat(toDisplayString(dateTime202501, Locale.UK)).isEqualTo("January 2025")
        assertThat(toDisplayString(dateTime20250804Week, Locale.UK)).isEqualTo("Week 4 Aug 2025")
        assertThat(toDisplayString(dateTime20250815, Locale.UK)).isEqualTo("15 Aug 2025")
        assertThat(toDisplayString(dateTime20240814, Locale.UK)).isEqualTo("14 Aug")
        assertThat(toDisplayString(dateTime20250815Morning, Locale.UK))
            .isEqualTo("15 Aug 2025 ~08:00")
        assertThat(toDisplayString(dateTime20250815T14, Locale.UK)).isEqualTo("15 Aug 2025, 14:00")
        assertThat(toDisplayString(dateTime20250815T1430, Locale.UK))
            .isEqualTo("15 Aug 2025, 14:30")
        assertThat(toDisplayString(dateTime20250815T143025, Locale.UK))
            .isEqualTo("15 Aug 2025, 14:30")
        assertThat(toDisplayString(dateTime20240814T143025PDT, Locale.UK))
            .isEqualTo("14 Aug, 14:30 America/Los_Angeles")

        // JAPAN
        assertThat(toDisplayString(dateTime2025, Locale.JAPAN)).isEqualTo("2025年")
        assertThat(toDisplayString(dateTime202501, Locale.JAPAN)).isEqualTo("2025年1月")
        assertThat(toDisplayString(dateTime20250804Week, Locale.JAPAN)).isEqualTo("Week 2025年8月4日")
        assertThat(toDisplayString(dateTime20250815, Locale.JAPAN)).isEqualTo("2025年8月15日")
        assertThat(toDisplayString(dateTime20240814, Locale.JAPAN)).isEqualTo("8月14日")
        assertThat(toDisplayString(dateTime20250815Morning, Locale.JAPAN))
            .isEqualTo("2025年8月15日 ~8:00")
        assertThat(toDisplayString(dateTime20250815T14, Locale.JAPAN)).isEqualTo("2025年8月15日 14:00")
        assertThat(toDisplayString(dateTime20250815T1430, Locale.JAPAN))
            .isEqualTo("2025年8月15日 14:30")
        assertThat(toDisplayString(dateTime20250815T143025, Locale.JAPAN))
            .isEqualTo("2025年8月15日 14:30")
        assertThat(toDisplayString(dateTime20240814T143025PDT, Locale.JAPAN))
            .isEqualTo("8月14日 14:30 America/Los_Angeles")
    }

    @Test
    fun toDisplayString_dayPart() {
        val dateTimeMidnight =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.MIDNIGHT)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTimeMorning =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.MORNING)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTimeAfternoon =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.AFTERNOON)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTimeNoon =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.NOON)
                .setTimezoneOffsetSecs(28800)
                .build()

        val dateTimeEvening =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.DAY_PART)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setDayPart(GenericDatetimeDayPart.EVENING)
                .setTimezoneOffsetSecs(28800)
                .build()
        assertThat(helper.toDisplayString(dateTimeMidnight, FormatOption(Locale.US)))
            .isEqualTo("Aug 15, Midnight")

        assertThat(helper.toDisplayString(dateTimeMidnight, FormatOption(Locale.JAPAN)))
            .isEqualTo("8月15日 ~0:00")
        assertThat(helper.toDisplayString(dateTimeMorning, FormatOption(Locale.JAPAN)))
            .isEqualTo("8月15日 ~8:00")
        assertThat(helper.toDisplayString(dateTimeNoon, FormatOption(Locale.JAPAN)))
            .isEqualTo("8月15日 ~12:00")
        assertThat(helper.toDisplayString(dateTimeAfternoon, FormatOption(Locale.JAPAN)))
            .isEqualTo("8月15日 ~14:00")
        assertThat(helper.toDisplayString(dateTimeEvening, FormatOption(Locale.JAPAN)))
            .isEqualTo("8月15日 ~20:00")
    }

    @Test
    fun toTimestampInMs_unknown() {
        val dateTime = GenericDatetime.newBuilder().build()
        assertThat(helper.toStartTimestampInMs(dateTime)).isEqualTo(0)
        assertThat(helper.toEndTimestampInMs(dateTime)).isEqualTo(0)
    }

    @Test
    fun toDisplayString_hourFormat_us_12h() {
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20250815T143025,
                    FormatOption(Locale.US, HourFormat.HOUR_FORMAT_12H),
                )
            )
            .isEqualTo("Aug 15, 2025, 2:30 PM")
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20240815T143025,
                    FormatOption(Locale.US, HourFormat.HOUR_FORMAT_12H),
                )
            )
            .isEqualTo("Aug 15, 2:30 PM")
    }

    @Test
    fun toDisplayString_hourFormat_us_24h() {
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20250815T143025,
                    FormatOption(Locale.US, HourFormat.HOUR_FORMAT_24H),
                )
            )
            .isEqualTo("Aug 15, 2025, 14:30")
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20240815T143025,
                    FormatOption(Locale.US, HourFormat.HOUR_FORMAT_24H),
                )
            )
            .isEqualTo("Aug 15, 14:30")
    }

    @Test
    fun toDisplayString_hourFormat_uk_12h() {
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20250815T143025,
                    FormatOption(Locale.UK, HourFormat.HOUR_FORMAT_12H),
                )
            )
            .isEqualTo("15 Aug 2025, 2:30 pm")
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20240815T143025,
                    FormatOption(Locale.UK, HourFormat.HOUR_FORMAT_12H),
                )
            )
            .isEqualTo("15 Aug, 2:30 pm")
    }

    @Test
    fun toDisplayString_hourFormat_uk_24h() {
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20250815T143025,
                    FormatOption(Locale.UK, HourFormat.HOUR_FORMAT_24H),
                )
            )
            .isEqualTo("15 Aug 2025, 14:30")
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20240815T143025,
                    FormatOption(Locale.UK, HourFormat.HOUR_FORMAT_24H),
                )
            )
            .isEqualTo("15 Aug, 14:30")
    }

    @Test
    fun toDisplayString_hourFormat_japan_12h() {
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20250815T143025,
                    FormatOption(Locale.JAPAN, HourFormat.HOUR_FORMAT_12H),
                )
            )
            .isEqualTo("2025年8月15日 午後2:30")
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20240815T143025,
                    FormatOption(Locale.JAPAN, HourFormat.HOUR_FORMAT_12H),
                )
            )
            .isEqualTo("8月15日 午後2:30")
    }

    @Test
    fun toDisplayString_hourFormat_japan_24h() {
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20250815T143025,
                    FormatOption(Locale.JAPAN, HourFormat.HOUR_FORMAT_24H),
                )
            )
            .isEqualTo("2025年8月15日 14:30")
        assertThat(
                helper.toDisplayString(
                    DATE_TIME_20240815T143025,
                    FormatOption(Locale.JAPAN, HourFormat.HOUR_FORMAT_24H),
                )
            )
            .isEqualTo("8月15日 14:30")
    }

    @Test
    @Config(qualifiers = "en-rUS")
    fun toDisplayString_withContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Test with 24-hour format
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
        assertThat(helper.toDisplayString(DATE_TIME_20250815T143025, context))
            .isEqualTo("Aug 15, 2025, 14:30")
        assertThat(helper.toDisplayString(DATE_TIME_20240815T143025, context))
            .isEqualTo("Aug 15, 14:30")

        // Test with 12-hour format
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
        assertThat(helper.toDisplayString(DATE_TIME_20250815T143025, context))
            .isEqualTo("Aug 15, 2025, 2:30 PM")
        assertThat(helper.toDisplayString(DATE_TIME_20240815T143025, context))
            .isEqualTo("Aug 15, 2:30 PM")
    }

    @Test
    fun parseAbsoluteDateTime_zonedDateTime() {
        val result = helper.parseToGenericDatetime("08/15/2025 02:30PM PST")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(-25200)
                .setTimezoneName("America/Los_Angeles")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_zonedDateTime_24h() {
        val dateTimeText = "08/15/2024 14:30 PDT"
        val result = helper.parseToGenericDatetime(dateTimeText)

        assertThat(result.year).isEqualTo(2024)
        assertThat(result.month).isEqualTo(8)
        assertThat(result.day).isEqualTo(15)
        assertThat(result.hour).isEqualTo(14)
        assertThat(result.minute).isEqualTo(30)
        assertThat(result.granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
        assertThat(result.timezoneOffsetSecs).isEqualTo(-25200) // PDT is UTC-7
        assertThat(result.timezoneName).isEqualTo("America/Los_Angeles")

        val timestamp = helper.toStartTimestampInMs(result)
        assertThat(timestamp).isEqualTo(1723757400000)
    }

    @Test
    fun parseAbsoluteDateTime_zonedDateTime_noYear() {
        val result = helper.parseToGenericDatetime("03/10 10:00AM EDT")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2024)
                .setMonth(3)
                .setDay(10)
                .setHour(10)
                .setMinute(0)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(-14400)
                .setTimezoneName("America/New_York")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_localDateTime() {
        val result = helper.parseToGenericDatetime("11/20/2025 09:00PM")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2025)
                .setMonth(11)
                .setDay(20)
                .setHour(21)
                .setMinute(0)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_localDateTime_noYear() {
        val result = helper.parseToGenericDatetime("01/05 08:30AM")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2024)
                .setMonth(1)
                .setDay(5)
                .setHour(8)
                .setMinute(30)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_zonedTime_noDate() {
        val result = helper.parseToGenericDatetime("07:22PM CDT")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setHour(19)
                .setMinute(22)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(-18000)
                .setTimezoneName("America/Chicago")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_localTime() {
        val result = helper.parseToGenericDatetime("05:45PM")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setHour(17)
                .setMinute(45)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_localDate() {
        val result = helper.parseToGenericDatetime("12/25/2025")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2025)
                .setMonth(12)
                .setDay(25)
                .setGranularity(GenericDatetimeGranularity.DAY)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_localDate_noYear() {
        val result = helper.parseToGenericDatetime("10/31")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2024)
                .setMonth(10)
                .setDay(31)
                .setGranularity(GenericDatetimeGranularity.DAY)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_yearMonth() {
        val result = helper.parseToGenericDatetime("02/2026")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2026)
                .setMonth(2)
                .setGranularity(GenericDatetimeGranularity.MONTH)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseAbsoluteDateTime_year() {
        val result = helper.parseToGenericDatetime("2027")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2027)
                .setGranularity(GenericDatetimeGranularity.YEAR)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseRelativeDateTime_keywordWithTime() {
        val result = helper.parseToGenericDatetime("tomorrow 10:00PM")
        val expected =
            GenericDatetime.newBuilder()
                .setYear(2024)
                .setMonth(8)
                .setDay(16)
                .setHour(22)
                .setMinute(0)
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun parseRelativeDateTime_standaloneKeywords() {
        assertThat(helper.parseToGenericDatetime("today").day).isEqualTo(15)
        assertThat(helper.parseToGenericDatetime("Sunday").day).isEqualTo(18)
        assertThat(helper.parseToGenericDatetime("tonight").dayPart)
            .isEqualTo(GenericDatetimeDayPart.EVENING)
    }

    @Test
    fun parseRelativeDateTime_dayOfWeek() {
        // Base date is Thursday, Aug 15, 2024
        assertThat(helper.parseToGenericDatetime("this monday").day).isEqualTo(12)
        assertThat(helper.parseToGenericDatetime("this friday").day).isEqualTo(16)
        assertThat(helper.parseToGenericDatetime("next monday").day).isEqualTo(19)
        assertThat(helper.parseToGenericDatetime("last wednesday").day).isEqualTo(7)
    }

    @Test
    fun parseRelativeDateTime_keywordWithDayPart() {
        val result1 = helper.parseToGenericDatetime("today morning")
        assertThat(result1.day).isEqualTo(15)
        assertThat(result1.granularity).isEqualTo(GenericDatetimeGranularity.DAY_PART)
        assertThat(result1.dayPart).isEqualTo(GenericDatetimeDayPart.MORNING)

        val result2 = helper.parseToGenericDatetime("yesterday afternoon")
        assertThat(result2.day).isEqualTo(14)
        assertThat(result1.granularity).isEqualTo(GenericDatetimeGranularity.DAY_PART)
        assertThat(result2.dayPart).isEqualTo(GenericDatetimeDayPart.AFTERNOON)

        val result3 = helper.parseToGenericDatetime("tomorrow evening")
        assertThat(result3.day).isEqualTo(16)
        assertThat(result1.granularity).isEqualTo(GenericDatetimeGranularity.DAY_PART)
        assertThat(result3.dayPart).isEqualTo(GenericDatetimeDayPart.EVENING)

        val result4 = helper.parseToGenericDatetime("today night")
        assertThat(result4.day).isEqualTo(15)
        assertThat(result1.granularity).isEqualTo(GenericDatetimeGranularity.DAY_PART)
        assertThat(result4.dayPart).isEqualTo(GenericDatetimeDayPart.EVENING)
    }

    @Test
    fun parseRelativeDateTime_standaloneKeywords_timeUnits() {
        assertThat(helper.parseToGenericDatetime("yesterday").day).isEqualTo(14)
        with(helper.parseToGenericDatetime("next week")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.WEEK)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(8)
            assertThat(day).isEqualTo(19)
        }
        with(helper.parseToGenericDatetime("last week")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.WEEK)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(8)
            assertThat(day).isEqualTo(5)
        }
        with(helper.parseToGenericDatetime("next month")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.MONTH)
            assertThat(month).isEqualTo(9)
        }
        with(helper.parseToGenericDatetime("last month")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.MONTH)
            assertThat(month).isEqualTo(7)
        }
        with(helper.parseToGenericDatetime("next year")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.YEAR)
            assertThat(year).isEqualTo(2025)
        }
        with(helper.parseToGenericDatetime("last year")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.YEAR)
            assertThat(year).isEqualTo(2023)
        }
    }

    @Test
    fun parseRelativeDateTime_standaloneKeywords_dayParts() {
        with(helper.parseToGenericDatetime("this morning")) {
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.MORNING)
            assertThat(day).isEqualTo(15)
        }
        with(helper.parseToGenericDatetime("this afternoon")) {
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.AFTERNOON)
            assertThat(day).isEqualTo(15)
        }
        with(helper.parseToGenericDatetime("this evening")) {
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.EVENING)
            assertThat(day).isEqualTo(15)
        }
    }

    @Test
    fun parseRelativeDateTime_dayOfWeek_withTimeOrDayPart() {
        with(helper.parseToGenericDatetime("this tuesday morning")) {
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.MORNING)
            assertThat(day).isEqualTo(13)
        }
        with(helper.parseToGenericDatetime("next friday 10:00pm")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
            assertThat(day).isEqualTo(23)
            assertThat(hour).isEqualTo(22)
        }
        with(helper.parseToGenericDatetime("last tuesday evening")) {
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.EVENING)
            assertThat(day).isEqualTo(6)
        }
    }

    @Test
    fun parseRelativeDateTime_numericModifier_variousUnits() {
        with(helper.parseToGenericDatetime("10 minutes ago")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
            assertThat(day).isEqualTo(15)
            assertThat(hour).isEqualTo(17)
            assertThat(minute).isEqualTo(50)
            assertThat(timezoneOffsetSecs).isEqualTo(28800)
        }
        with(helper.parseToGenericDatetime("2 hours later")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.HOUR)
            assertThat(day).isEqualTo(15)
            assertThat(hour).isEqualTo(20)
        }
        with(helper.parseToGenericDatetime("1 week ago")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.WEEK)
            assertThat(day).isEqualTo(5) // previous week Monday
        }
        with(helper.parseToGenericDatetime("2 months later")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.MONTH)
            assertThat(month).isEqualTo(10)
        }
        with(helper.parseToGenericDatetime("1 year ago")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.YEAR)
            assertThat(year).isEqualTo(2023)
        }
    }

    @Test
    fun parseRelativeDateTime_extraFormats() {
        with(helper.parseToGenericDatetime("04/24 morning")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.DAY_PART)
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.MORNING)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(4)
            assertThat(day).isEqualTo(24)
        }
        with(helper.parseToGenericDatetime("07/31/2024 morning")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.DAY_PART)
            assertThat(dayPart).isEqualTo(GenericDatetimeDayPart.MORNING)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(7)
            assertThat(day).isEqualTo(31)
        }
        with(helper.parseToGenericDatetime("Saturday 05:30PM")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.MINUTE)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(8)
            assertThat(day).isEqualTo(17) // Saturday after base date 2024-08-15 Thursday
            assertThat(hour).isEqualTo(17)
            assertThat(minute).isEqualTo(30)
        }
        with(helper.parseToGenericDatetime("this month 28th")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.DAY)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(8)
            assertThat(day).isEqualTo(28)
        }
        with(helper.parseToGenericDatetime("this month 1st")) {
            assertThat(granularity).isEqualTo(GenericDatetimeGranularity.DAY)
            assertThat(year).isEqualTo(2024)
            assertThat(month).isEqualTo(8)
            assertThat(day).isEqualTo(1)
        }
    }

    @Test
    fun parseMgDatetime() {
        val resourcePath = "mg_datetime.txt"
        val inputStream: InputStream? =
            this.javaClass.classLoader?.getResourceAsStream(resourcePath)

        assertNotNull("Failed to load resource: $resourcePath", inputStream)

        val dateTimeStrings =
            BufferedReader(InputStreamReader(inputStream!!)).use { reader -> reader.readLines() }

        var supportedCount = 0
        var unsupportedCount = 0
        val unsupportedStrings = mutableListOf<String>()

        for (dateTimeText in dateTimeStrings) {
            val result = helper.parseToGenericDatetime(dateTimeText)
            if (
                result.granularity ==
                    GenericDatetimeGranularity.GENERIC_DATETIME_GRANULARITY_UNKNOWN
            ) {
                unsupportedCount++
                unsupportedStrings.add(dateTimeText)
            } else {
                supportedCount++
            }
        }
        unsupportedStrings.sort()

        assertThat(supportedCount).isAtLeast(1153)

        Log.i(TAG, String.format("Supported count: %d", supportedCount))
        Log.i(TAG, String.format("Unsupported count: %d", unsupportedCount))
        Log.i(
            TAG,
            String.format(
                "Unsupported strings: %s",
                unsupportedStrings.map { "\"" + it.trim() + "\"" },
            ),
        )
    }

    companion object {
        private const val TAG = "GenericDateTimeHelperImplTest"
        private val DATE_TIME_20250815T143025 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.SECOND)
                .setYear(2025)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setSecond(25)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()

        private val DATE_TIME_20240815T143025 =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.SECOND)
                .setYear(2024)
                .setMonth(8)
                .setDay(15)
                .setHour(14)
                .setMinute(30)
                .setSecond(25)
                .setTimezoneOffsetSecs(28800)
                .setTimezoneName("Asia/Shanghai")
                .build()
    }
}
