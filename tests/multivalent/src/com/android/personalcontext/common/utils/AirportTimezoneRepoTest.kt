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
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AirportTimezoneRepoTest {
    private val airportTimezoneRepo: AirportTimezoneRepo =
        AirportTimezoneRepo(InstrumentationRegistry.getInstrumentation().context)

    @Test
    fun getZoneIdForAirport_validCode_returnsZoneId() {
        assertThat(airportTimezoneRepo.getZoneIdForAirport("SFO"))
            .isEqualTo(ZoneId.of("America/Los_Angeles"))
        assertThat(airportTimezoneRepo.getZoneIdForAirport("TYO"))
            .isEqualTo(ZoneId.of("Asia/Tokyo"))
    }

    @Test
    fun getZoneIdForAirport_invalidCode_returnsNull() {
        assertThat(airportTimezoneRepo.getZoneIdForAirport("INVALID")).isNull()
    }
}
