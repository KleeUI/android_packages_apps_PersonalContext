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

package com.android.personalcontext.app.debug.sampledata

import com.android.personalcontext.storage.appsearch.documents.Transportation
import com.android.personalcontext.storage.appsearch.documents.Person
import java.time.Instant
import java.time.Duration

object TransportationSampleData {
  val transportation: Transportation =
    Transportation(
      id = "123456789",
      namespace = "ANDROID_CONTEXT_ENGINE",
      provider = "United Airlines",
      type = "Flight",
      status = "ACTIVE",
      flightNumber = "UA123",
      seatNumber = "22A",
      confirmationNumber = "ABC123",
      travelers = listOf(Person(
        id = "123456789",
        namespace = "ANDROID_CONTEXT_ENGINE",
        displayName = "John Doe"
      )),
      departure = "SFO",
      departureTerminal = "International Terminal",
      departureGate = "A24",
      departureTime = Instant.now().plus(Duration.ofHours(1)).toEpochMilli(),
      arrival = "LAX",
      arrivalTerminal = "Terminal 3",
      arrivalGate = "B25",
      arrivalTime = Instant.now().plus(Duration.ofHours(4)).toEpochMilli(),
    )
}
