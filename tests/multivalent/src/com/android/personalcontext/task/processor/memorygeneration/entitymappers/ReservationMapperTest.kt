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

package com.android.personalcontext.task.processor.memorygeneration.entitymappers

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.storage.appsearch.documents.l1.Reservation
import com.android.personalcontext.storage.proto.GenericDatetimeProto
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReservationMapperTest {

    private val documentIdGenerator =
        object : UuidGenerator<String> {
            override fun randomUUID(): String = RANDOM_ID
        }
    private val mapper = ReservationMapper

    @Test
    fun map_emptyEntities_returnsDefaultReservation() {
        val reservation = mapper.map("", emptyList(), documentIdGenerator)

        assertThat(reservation).isNotNull()
        assertThat(reservation.id).isEqualTo(RANDOM_ID)
        assertThat(reservation.namespace)
            .isEqualTo(Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME)
        assertThat(reservation.name).isEqualTo("Unknown Reservation")
        assertThat(reservation.type).isEqualTo("UNKNOWN")
        assertThat(reservation.business).isNull()
        assertThat(reservation.startDateTime).isNull()
    }

    @Test
    fun map_allReservationFields_populatedCorrectly() {
        val entities =
            listOf(
                MgEntityData(
                    entityType = "RESERVATION_NAME",
                    entityValue = "Dinner at Noma",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_STATUS",
                    entityValue = "CONFIRMED",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_BUSINESS_ORGANIZATION",
                    entityValue = "Noma",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_PLATFORM",
                    entityValue = "OpenTable",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_START_DATETIME",
                    entityValue = "03/14/2026 08:30PM",
                    entityTimeMs = 1773520259000,
                    entityTag = "Dinner at Noma",
                    genericDatetime =
                        GenericDatetime.newBuilder()
                            .setDay(14)
                            .setMonth(3)
                            .setYear(2026)
                            .setHour(8)
                            .setMinute(30)
                            .setDayPart(GenericDatetimeProto.GenericDatetimeDayPart.EVENING)
                            .build(),
                ), // 14th March, 2026
                MgEntityData(
                    entityType = "RESERVATION_CONFIRMATION_NUMBER",
                    entityValue = "ABC123",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_GROUP_SIZE",
                    entityValue = "4",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_LOCATION",
                    entityValue = "Noma Restaurant",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_ADDRESS",
                    entityValue = "Refshalevej 96, Copenhagen",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_PHONE",
                    entityValue = "+45 3296 3297",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_EMAIL",
                    entityValue = "booking@noma.dk",
                    entityTag = "Dinner at Noma",
                ),
                MgEntityData(
                    entityType = "RESERVATION_HOLDER_NAME",
                    entityValue = "John Doe",
                    entityTag = "Dinner at Noma",
                ),
            )

        val reservation =
            mapper.map(
                "A table for 4 people has been booked at Noma - Refshalevej on Saturday, March 14, 2026, at 8:30 PM. The reservation was made via the OpenTable platform.",
                entities,
                documentIdGenerator,
            )

        assertThat(reservation).isNotNull()
        assertThat(reservation.id).isEqualTo(RANDOM_ID)
        assertThat(reservation.name).isEqualTo("Dinner at Noma")
        assertThat(reservation.reservationStatus).isEqualTo(Reservation.RESERVATION_STATUS_ACTIVE)
        assertThat(reservation.summary)
            .isEqualTo(
                "A table for 4 people has been booked at Noma - Refshalevej on Saturday, March 14, 2026, at 8:30 PM. The reservation was made via the OpenTable platform."
            )
        assertThat(reservation.business?.name).isEqualTo("Noma")
        assertThat(reservation.platform).isEqualTo("OpenTable")
        assertThat(reservation.startDateTime?.timestamp).isEqualTo(1773520259000L)
        assertThat(reservation.startDateTime?.displayTime).isEqualTo("03/14/2026 08:30PM")
        assertThat(reservation.confirmationNumber).isEqualTo("ABC123")
        assertThat(reservation.groupSize).isEqualTo(4L)
        assertThat(reservation.venue?.name).isEqualTo("Noma Restaurant")
        assertThat(reservation.venue?.address?.formattedAddress)
            .isEqualTo("Refshalevej 96, Copenhagen")
        assertThat(reservation.contactPhone?.phoneNumber).isEqualTo("+45 3296 3297")
        assertThat(reservation.contactEmail?.emailAddress).isEqualTo("booking@noma.dk")
        assertThat(reservation.holder?.fullName).isEqualTo("John Doe")
    }

    @Test
    fun map_hotelFields_mappedToReservation() {
        val entities =
            listOf(
                MgEntityData(
                    entityType = "HOTEL_NAME",
                    entityValue = "The Grand Hotel",
                    entityTag = "The Grand Hotel",
                ),
                MgEntityData(
                    entityType = "HOTEL_STATUS",
                    entityValue = "CANCELLED",
                    entityTag = "The Grand Hotel",
                ),
                MgEntityData(
                    entityType = "HOTEL_START_DATETIME",
                    entityValue = "03/14/2026 08:30PM",
                    entityTimeMs = 1773520259000,
                    entityTag = "The Grand Hotel",
                    genericDatetime =
                        GenericDatetime.newBuilder()
                            .setDay(14)
                            .setMonth(3)
                            .setYear(2026)
                            .setHour(8)
                            .setMinute(30)
                            .setDayPart(GenericDatetimeProto.GenericDatetimeDayPart.EVENING)
                            .build(),
                ), // 14th March, 2026
                MgEntityData(
                    entityType = "HOTEL_NIGHTS",
                    entityValue = "3",
                    entityTag = "The Grand Hotel",
                ),
                MgEntityData(
                    entityType = "HOTEL_GUEST",
                    entityValue = "Jane Doe",
                    entityTag = "The Grand Hotel",
                ),
            )
        val reservation =
            mapper.map(
                "A hotel stay has been booked at The Grand Hotel on Saturday, March 14, 2026, at 8:30 PM. The reservation was made via the Booking.com platform.",
                entities,
                documentIdGenerator,
            )

        assertThat(reservation).isNotNull()
        assertThat(reservation.name).isEqualTo("The Grand Hotel")
        assertThat(reservation.reservationStatus)
            .isEqualTo(Reservation.RESERVATION_STATUS_CANCELLED)
        assertThat(reservation.summary)
            .isEqualTo(
                "A hotel stay has been booked at The Grand Hotel on Saturday, March 14, 2026, at 8:30 PM. The reservation was made via the Booking.com platform."
            )
        assertThat(reservation.startDateTime?.timestamp).isEqualTo(1773520259000L)
        assertThat(reservation.hotelNights).isEqualTo(3L)
        assertThat(reservation.holder?.fullName).isEqualTo("Jane Doe")
        assertThat(reservation.type).isEqualTo("UNKNOWN") // Still default
    }

    @Test
    fun map_mixedHotelReservation_firstInListTakesPrecedence() {
        val entities =
            listOf(
                MgEntityData(
                    entityType = "RESERVATION_NAME",
                    entityValue = "Reservation Precedence",
                    entityTag = "Reservation Precedence",
                ),
                MgEntityData(
                    entityType = "HOTEL_NAME",
                    entityValue = "Hotel Precedence",
                    entityTag = "Reservation Precedence",
                ),
                MgEntityData(
                    entityType = "RESERVATION_STATUS",
                    entityValue = "ACTIVE",
                    entityTag = "Reservation Precedence",
                ),
                MgEntityData(
                    entityType = "HOTEL_STATUS",
                    entityValue = "COMPLETED",
                    entityTag = "Reservation Precedence",
                ),
            )
        val reservation =
            mapper.map(
                "A reservation has been made at Hotel Precedence.",
                entities,
                documentIdGenerator,
            )
        assertThat(reservation.name).isEqualTo("Reservation Precedence")
        assertThat(reservation.reservationStatus).isEqualTo(Reservation.RESERVATION_STATUS_ACTIVE)
        assertThat(reservation.summary)
            .isEqualTo("A reservation has been made at Hotel Precedence.")
    }

    companion object {
        private const val RANDOM_ID = "RANDOM_ID"
    }
}
