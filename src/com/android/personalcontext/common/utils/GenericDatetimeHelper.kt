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

package com.android.personalcontext.common.utils


import android.content.Context
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import java.time.ZonedDateTime
import java.util.Locale

/** Helper class for generic datetime paring and displaying. */
interface GenericDatetimeHelper {
  /**
   * Format the generic datetime to a human readable string. Following rules:
   * - Date and time formatting should reflect user/locale preference
   * - Year:
   *     - Use yyyy (eg 2026)
   *     - Drop if same calendar year
   * - Month:
   *     - Use mmm (eg Jan, Feb) following locale
   * - Day:
   *     - Use dd (eg 1, 2)
   * - Time should reflect user’s device preference (HH vs hh),
   *     - if they are using 24h: 13:30
   *     - If they are using 12h: 1:30pm
   *     - Drop minutes if on the hour: 1pm
   *
   * Example: (current date at 2024-10-01, timezone at UTC+8)
   *
   * | GenericDatetime           | Locale | Output                |
   * |---------------------------|--------|-----------------------|
   * | 2025                      | US     | 2025                  |
   * | 2025-01                   | US     | Jan 2025              |
   * | 2025-08-04 Week           | US     | Week Aug 4, 2025      |
   * | 2025-08-15                | US     | Aug 15, 2025          |
   * | 2024-08-14                | US     | Aug 14                |
   * | 2025-08-15 Morning        | US     | Aug 15, 2025, Morning |
   * | 2025-08-15T14             | US     | Aug 15, 2025, 2 PM    |
   * | 2025-08-15T14:30          | US     | Aug 15, 2025, 2:30 PM |
   * | 2025-08-15T14:30:25       | US     | Aug 15, 2025, 2:30 PM |
   * | 2024-08-14T14:30:25 UTC-7 | US     | Aug 15, 2:30 PM GMT-7 |
   * | 2025                      | UK     | 2025                  |
   * | 2025-01                   | UK     | Jan 2025              |
   * | 2025-08-04 Week           | UK     | Week 4 Aug 2025       |
   * | 2025-08-15                | UK     | 15 Aug 2025           |
   * | 2024-08-14                | UK     | 14 Aug                |
   * | 2025-08-15 Morning        | UK     | 15 Aug 2025 ~08:00    |
   * | 2025-08-15T14             | UK     | 15 Aug 2025, 14:00    |
   * | 2025-08-15T14:30          | UK     | 15 Aug 2025, 14:30    |
   * | 2025-08-15T14:30:25       | UK     | 15 Aug 2025, 14:30    |
   * | 2024-08-14T14:30:25 UTC-7 | UK     | 14 Aug, 14:30 GMT-7   |
   * | 2025                      | JAPAN  | 2025年                 |
   * | 2025-01                   | JAPAN  | 2025年1月               |
   * | 2025-08-04 Week           | JAPAN  | Week 2025年8月4日        |
   * | 2025-08-15                | JAPAN  | 2025年8月15日            |
   * | 2024-08-14                | JAPAN  | 8月14日                 |
   * | 2025-08-15 Morning        | JAPAN  | 2025年8月15日 ~8:00      |
   * | 2025-08-15T14             | JAPAN  | 2025年8月15日 14:00      |
   * | 2025-08-15T14:30          | JAPAN  | 2025年8月15日 14:30      |
   * | 2025-08-15T14:30:25       | JAPAN  | 2025年8月15日 14:30      |
   * | 2024-08-14T14:30:25 UTC-7 | JAPAN  | 8月15日 14:30 GMT-7     |
   */
  fun toDisplayString(genericDatetime: GenericDatetime, formatOption: FormatOption): String

  // Format the generic datetime to a human readable string using the option in the context.
  fun toDisplayString(genericDatetime: GenericDatetime, context: Context): String

  // Converts the generic datetime to a timestamp in milliseconds by the start time.
  fun toStartTimestampInMs(genericDatetime: GenericDatetime): Long

  // Converts the generic datetime to a timestamp in milliseconds by the end time.
  fun toEndTimestampInMs(genericDatetime: GenericDatetime): Long

  // Parse the generic datetime from a string.
  // The baseDateTime is used to calculate the relative datetime, e.g. "Next Friday". All relative
  // datetime will be calculated based on the baseDateTime. If baseDateTime is null, the current
  // time will be used.
  fun parseToGenericDatetime(
    datetimeText: String,
    baseDateTime: ZonedDateTime? = null,
  ): GenericDatetime
}

enum class HourFormat {
  FOLLOWING_LOCALE,
  HOUR_FORMAT_12H,
  HOUR_FORMAT_24H,
}

data class FormatOption(
  // The locale to format the datetime.
  val locale: Locale = Locale.getDefault(),
  // The hour format to format the datetime. Currently only FOLLOWING_LOCALE is supported.
  val hourFormat: HourFormat = HourFormat.FOLLOWING_LOCALE,
)
