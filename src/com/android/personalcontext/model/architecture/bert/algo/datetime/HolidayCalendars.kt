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

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjuster
import java.time.temporal.TemporalAdjusters

/** Defines the holiday calendars based on locale. */
object HolidayCalendars {
    fun getUSHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "new year's day",
            "new year" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "martin luther king jr day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val january = date.withMonth(1).withDayOfMonth(1)
                        january.with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY))
                    })
                )
            "president day",
            "president's day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val february = date.withMonth(2).withDayOfMonth(1)
                        february.with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY))
                    })
                )
            "memorial day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val june = date.withMonth(6).withDayOfMonth(1)
                        june.with(TemporalAdjusters.previous(DayOfWeek.MONDAY))
                    })
                )
            "juneteenth" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 6, 19) })
                )
            "independence day" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 7, 4) }))
            "labor day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val september = date.withMonth(9).withDayOfMonth(1)
                        september.with(TemporalAdjusters.dayOfWeekInMonth(1, DayOfWeek.MONDAY))
                    })
                )
            "columbus day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val october = date.withMonth(10).withDayOfMonth(1)
                        october.with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY))
                    })
                )
            "veterans day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 11, 11) })
                )
            "thanksgiving",
            "thanksgiving day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val november = date.withMonth(11).withDayOfMonth(1)
                        november.with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY))
                    })
                )
            "christmas",
            "christmas day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            else -> null
        }

    fun getCANHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "new year's day",
            "new year" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "victoria day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val may25 = date.withMonth(5).withDayOfMonth(25)
                        may25.with(TemporalAdjusters.previous(DayOfWeek.MONDAY))
                    })
                )
            "canada day" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 7, 1) }))
            "labor day",
            "labour day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val september = date.withMonth(9).withDayOfMonth(1)
                        september.with(TemporalAdjusters.dayOfWeekInMonth(1, DayOfWeek.MONDAY))
                    })
                )
            "national day for truth and reconciliation" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 9, 30) })
                )
            "thanksgiving",
            "thanksgiving day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val october = date.withMonth(10).withDayOfMonth(1)
                        october.with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY))
                    })
                )
            "remembrance day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 11, 11) })
                )
            "christmas",
            "christmas day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            "boxing day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 26) })
                )
            else -> null
        }

    fun getUKHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "new year's day",
            "new year" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "early may bank holiday" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val may = date.withMonth(5).withDayOfMonth(1)
                        may.with(TemporalAdjusters.dayOfWeekInMonth(1, DayOfWeek.MONDAY))
                    })
                )
            "spring bank holiday" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date ->
                        val june = date.withMonth(6).withDayOfMonth(1)
                        june.with(TemporalAdjusters.previous(DayOfWeek.MONDAY))
                    })
                )
            "christmas",
            "christmas day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            "boxing day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 26) })
                )
            else -> null
        }

    fun getAUSHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "new year's day",
            "new year" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "australia day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 1, 26) })
                )
            "anzac day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 4, 25) })
                )
            "christmas",
            "christmas day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            "boxing day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 26) })
                )
            else -> null
        }

    fun getINHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "republic day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 1, 26) })
                )
            "independence day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 8, 15) })
                )
            "gandhi jayanti" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 10, 2) })
                )
            "christmas",
            "christmas day" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            else -> null
        }

    fun getJAHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "新年" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "元日" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "成人の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 1, 13) })
                )
            "建国記念の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 2, 11) })
                )
            "バレンタインデー" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 2, 14) })
                )
            "天皇誕生日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 2, 23) })
                )
            "ひな祭り" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 3, 3) }))
            "ホワイトデー" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 3, 14) })
                )
            "春分の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 3, 20) })
                )
            "昭和の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 4, 29) })
                )
            "憲法記念日" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 3) }))
            "みどりの日" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 4) }))
            "こどもの日" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 5) }))
            "七夕" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 7, 7) }))
            "海の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 7, 15) })
                )
            "山の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 8, 11) })
                )
            "お盆" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 8, 10) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 8, 20) }),
                )
            "敬老の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 9, 16) })
                )
            "秋分の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 9, 22) })
                )
            "都民の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 10, 1) })
                )
            "スポーツの日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 10, 14) })
                )
            "ハロウィン" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 10, 31) })
                )
            "文化の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 11, 3) })
                )
            "勤労感謝の日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 11, 23) })
                )
            "クリスマス" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            "大晦日" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 31) })
                )
            else -> null
        }

    fun getDEHolidayAdjuster(phrase: String): Array<TemporalAdjuster>? =
        when (phrase) {
            "neujahr" -> arrayOf(TemporalAdjusters.firstDayOfYear())
            "heilige drei könige" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 1, 4) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 1, 10) }),
                )
            "internationaler frauentag" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 3, 8) }))
            "karfreitag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 3, 29) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 4, 18) }),
                )
            "ostersonntag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 3, 31) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 4, 20) }),
                )
            "ostermontag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 4, 1) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 4, 21) }),
                )
            "tag der arbeit" ->
                arrayOf(TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 1) }))
            "christi himmelfahrt" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 9) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 29) }),
                )
            "pfingstsonntag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 20) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 6, 9) }),
                )
            "pfingstmontag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 21) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 6, 10) }),
                )
            "fronleichnam" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 5, 30) }),
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 6, 19) }),
                )
            "mariä himmelfahrt",
            "maria himmelfahrt" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 8, 15) })
                )
            "weltkindertag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 9, 20) })
                )
            "tag der deutschen einheit" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 10, 3) })
                )
            "reformationstag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 10, 31) })
                )
            "allerheiligen" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 11, 1) })
                )
            "heilig abend" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 24) })
                )
            "1. weihnachtsfeiertag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 25) })
                )
            "2. weihnachtsfeiertag" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 26) })
                )
            "silvester" ->
                arrayOf(
                    TemporalAdjusters.ofDateAdjuster({ date -> LocalDate.of(date.year, 12, 31) })
                )
            else -> null
        }
}
