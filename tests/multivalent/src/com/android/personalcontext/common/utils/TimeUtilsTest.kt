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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.storage.appsearch.documents.l1.DateTime
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import kotlin.test.Test
import org.junit.Before
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimeUtilsTest {
    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun formatDateTimeFromMills_returnResult() {
        assertThat(TimeUtils.formatDateTimeFromMills(1761672720000L))
            .isEqualTo("Tuesday, 10/28/2025 17:32")
        assertThat(TimeUtils.formatDateTimeFromMills(1724200000000L))
            .isEqualTo("Wednesday, 08/21/2024 00:26")
    }

    @Test
    fun parseBirthdayToDateTime_withYear_returnsDateTime() {
        val birthday = "1990-03-01"
        assertThat(TimeUtils.parseBirthdayToDateTime(birthday))
            .isEqualTo(
                DateTime(id = birthday, "ANDROID_CONTEXT_ENGINE", 636249600000, "1 March 1990")
            )
    }

    @Test
    fun parseBirthdayToDateTime_noYear_returnsDateTime() {
        val birthday = "--03-01"
        assertThat(TimeUtils.parseBirthdayToDateTime(birthday))
            .isEqualTo(DateTime(id = birthday, "ANDROID_CONTEXT_ENGINE", 951868800000, "1 March"))
    }

    @Test
    fun parseBirthdayToDateTime_leapDayNoYear_returnsDateTime() {
        val birthday = "--02-29"
        val result = TimeUtils.parseBirthdayToDateTime(birthday)
        assertThat(result).isNotNull()
        assertThat(result?.displayTime).isEqualTo("29 February")
    }

    @Test
    fun parseBirthdayToDateTime_emptyString_returnsNull() {
        val birthday = ""
        assertThat(TimeUtils.parseBirthdayToDateTime(birthday)).isEqualTo(null)
    }

    @Test
    fun parseBirthdayToDateTime_invalidInput_returnsNull() {
        val birthday = "not-a-date"
        assertThat(TimeUtils.parseBirthdayToDateTime(birthday)).isNull()
    }
}
