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
import android.content.res.Resources
import android.util.Log
import com.android.personalcontext.R
import com.android.personalcontext.dagger.ApplicationContext
import java.io.IOException
import java.time.DateTimeException
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AirportTimezoneRepo
@Inject
internal constructor(@param:ApplicationContext private val context: Context) {

    private val timezoneMap: Map<String, ZoneId> by lazy { loadTimezones() }

    fun getZoneIdForAirport(iataCode: String): ZoneId? = timezoneMap[iataCode.uppercase()]

    private fun loadTimezones(): Map<String, ZoneId> {
        val map = mutableMapOf<String, ZoneId>()
        try {
            context.resources.openRawResource(R.raw.airport_timezones).bufferedReader().useLines {
                lines ->
                lines
                    .filter { it.isNotBlank() && !it.startsWith("#") }
                    .forEach { line ->
                        val parts = line.split(',', limit = 2)
                        if (parts.size == 2) {
                            val iata = parts[0].trim()
                            val tz = parts[1].trim()
                            try {
                                map[iata] = ZoneId.of(tz)
                            } catch (e: DateTimeException) {
                                Log.e(
                                    TAG,
                                    String.format("Failed to parse timezone '%s' for %s", tz, iata),
                                )
                            }
                        }
                    }
            }
            Log.i(TAG, String.format("Loaded %d airport timezones.", map.size))
        } catch (e: IOException) {
            Log.e(TAG, "Failed to load airport_timezones.csv from raw resources")
        } catch (e: Resources.NotFoundException) {
            Log.e(TAG, "Failed to find airport_timezones.csv in raw resources")
        }
        return map
    }

    companion object {
        private const val TAG = "AirportTimezoneRepo"
    }
}
