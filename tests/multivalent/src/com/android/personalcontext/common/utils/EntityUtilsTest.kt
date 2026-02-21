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
import com.google.common.truth.Truth.assertThat
import java.util.TimeZone
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntityUtilsTest {
    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    fun normalizePhoneNumber() {
        assertThat(EntityUtils.normalizePhoneNumber("8007109939")).isEqualTo("8007109939")
        assertThat(EntityUtils.normalizePhoneNumber("(408) 333-9750")).isEqualTo("4083339750")
        assertThat(EntityUtils.normalizePhoneNumber("31 0222 390112")).isEqualTo("310222390112")
        assertThat(EntityUtils.normalizePhoneNumber("353 71 9622 222")).isEqualTo("353719622222")
        assertThat(EntityUtils.normalizePhoneNumber("408-737-8587")).isEqualTo("4087378587")
        assertThat(EntityUtils.normalizePhoneNumber("1.888.758.4389")).isEqualTo("18887584389")
        assertThat(EntityUtils.normalizePhoneNumber("1-866-BERKLEE")).isEqualTo("18662375533")
        assertThat(EntityUtils.normalizePhoneNumber("+1-408-737-8587")).isEqualTo("14087378587")
    }

    @Test
    fun parseDatetimeTextToTimestamp() {
        assertThat(EntityUtils.parseTimeTextToMs("11/09/2024")).isEqualTo(1731196799000L)
        assertThat(EntityUtils.parseTimeTextToMs("10/14/2024 10:30")).isEqualTo(1728901800000L)
        assertThat(EntityUtils.parseTimeTextToMs("10:30")).isNull()
        assertThat(EntityUtils.parseTimeTextToMs("11/09/2024 test")).isNull()
        assertThat(EntityUtils.parseTimeTextToMs("10/14/2024 10:30 PST")).isEqualTo(1728927000000L)
    }

    @Test
    fun isUrl() {
        val textIsUrl =
            listOf(
                "http://www.example.com",
                "HTTP://WWW.EXAMPLE.COM",
                "https://sub.domain.co.uk/path/to/page?query=1&param=2#fragment",
                "ftp://ftp.server.org/file.zip",
                "file:///C:/Users/User/document.txt",
                "http://localhost:8080/api/data",
                "http://example.com",
                "www.example.com",
                "https://logs.red/xyz",
                "intent://maps.google.com/maps",
            )

        val textIsNotUrl =
            listOf(
                "(408) 333-9750",
                "not a url",
                "123432",
                "xyz@google.com",
                "xyz@gmail.com",
                "10/14/2024 10:30",
                "has url but not only url http://www.example.com",
            )

        for (url in textIsUrl) {
            assertThat(EntityUtils.isUrl(url)).isTrue()
        }
        for (url in textIsNotUrl) {
            assertThat(EntityUtils.isUrl(url)).isFalse()
        }
    }
}
