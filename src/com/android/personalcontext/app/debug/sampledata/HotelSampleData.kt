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

import com.android.personalcontext.storage.appsearch.documents.Hotel
import com.android.personalcontext.storage.appsearch.documents.PhoneNumber
import java.time.Instant
import java.time.Duration

object HotelSampleData {
  val hotel: Hotel =
    Hotel(
      id = "hotel_test_data",
      namespace = "ANDROID_CONTEXT_ENGINE",
      name = "Hyatt Regency",
      address = "123 Park Ave, Anytown USA",
      status = Hotel.HOTEL_STATUS_ACTIVE,
      startDatetime = Instant.now().plus(Duration.ofHours(1)).toEpochMilli(),
      endDatetime = Instant.now().plus(Duration.ofHours(3)).toEpochMilli(),
      nights = 4,
      confirmationNumber = "HGF789JKL",
      phoneNumbers = listOf(PhoneNumber(id = "hotel_test_data_phone", namespace = "ANDROID_CONTEXT_ENGINE", phoneNumber = "5556667777", type = PhoneNumber.PHONE_NUMBER_TYPE_OTHER)),
    )
}