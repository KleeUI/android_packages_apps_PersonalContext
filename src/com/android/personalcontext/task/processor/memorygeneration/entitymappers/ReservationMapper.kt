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

import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.search.EntityTypeUtils
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.storage.appsearch.documents.l1.Address
import com.android.personalcontext.storage.appsearch.documents.l1.Business
import com.android.personalcontext.storage.appsearch.documents.l1.CurrencyUnit
import com.android.personalcontext.storage.appsearch.documents.l1.DateTime
import com.android.personalcontext.storage.appsearch.documents.l1.EmailAddress
import com.android.personalcontext.storage.appsearch.documents.l1.Location
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.storage.appsearch.documents.l1.PhoneNumber
import com.android.personalcontext.storage.appsearch.documents.l1.Reservation

object ReservationMapper : AceDocumentMapper<Reservation> {
    override fun map(
        summary: String,
        entities: List<MgEntityData>,
        documentIdGenerator: UuidGenerator<String>,
    ): Reservation {
        var name: String? = null
        var reservationStatus: String? = null
        var businessName: String? = null
        var platform: String? = null
        var startDateTimeMillis: Long? = null
        var startDateTimeDisplayTime: String? = null
        var endDateTimeMillis: Long? = null
        var endDateTimeDisplayTime: String? = null
        var confirmationNumber: String? = null
        var groupSize: Long? = null
        var roomAssignment: String? = null
        var priceValue: String? = null
        var hotelNights: Long? = null
        var venueName: String? = null
        var venueAddress: String? = null
        var contactPhoneNum: String? = null
        var contactEmailAddr: String? = null
        var holderName: String? = null
        val contextSnippets = mutableListOf<String>()

        for (entity in entities) {
            val type = EntityTypeUtils.getNonNullEntityType(entity.entityType)
            if (type == EntityType.ENTITY_TYPE_UNKNOWN) continue

            val value = entity.entityValue
            if (value.isNullOrBlank()) continue

            entity.entityDescription?.let { contextSnippets.add(it) }

            when (type) {
                EntityType.RESERVATION_NAME -> name = name ?: value
                EntityType.HOTEL_NAME -> name = name ?: value

                EntityType.RESERVATION_STATUS ->
                    reservationStatus = reservationStatus ?: value.toReservationStatus()

                EntityType.HOTEL_STATUS ->
                    reservationStatus = reservationStatus ?: value.toReservationStatus()

                EntityType.RESERVATION_BUSINESS_ORGANIZATION -> businessName = businessName ?: value

                EntityType.RESERVATION_PLATFORM -> platform = platform ?: value

                EntityType.RESERVATION_START_DATETIME -> {
                    startDateTimeMillis = startDateTimeMillis ?: entity.entityTimeMs
                    startDateTimeDisplayTime = startDateTimeDisplayTime ?: value
                }

                EntityType.HOTEL_START_DATETIME -> {
                    startDateTimeMillis = startDateTimeMillis ?: entity.entityTimeMs
                    startDateTimeDisplayTime = startDateTimeDisplayTime ?: value
                }

                EntityType.RESERVATION_END_DATETIME -> {
                    endDateTimeMillis = endDateTimeMillis ?: entity.entityTimeMs
                    endDateTimeDisplayTime = endDateTimeDisplayTime ?: value
                }

                EntityType.HOTEL_END_DATETIME -> {
                    endDateTimeMillis = endDateTimeMillis ?: entity.entityTimeMs
                    endDateTimeDisplayTime = endDateTimeDisplayTime ?: value
                }

                EntityType.RESERVATION_CONFIRMATION_NUMBER ->
                    confirmationNumber = confirmationNumber ?: value

                EntityType.HOTEL_CONFIRMATION_NUMBER ->
                    confirmationNumber = confirmationNumber ?: value

                EntityType.RESERVATION_GROUP_SIZE -> groupSize = groupSize ?: value.toLongOrNull()
                EntityType.RESERVATION_SEAT_NUMBER -> roomAssignment = roomAssignment ?: value
                EntityType.RESERVATION_PRICE -> priceValue = priceValue ?: value
                EntityType.HOTEL_NIGHTS -> hotelNights = hotelNights ?: value.toLongOrNull()

                EntityType.RESERVATION_LOCATION -> venueName = venueName ?: value
                EntityType.RESERVATION_ADDRESS -> venueAddress = venueAddress ?: value
                EntityType.HOTEL_ADDRESS -> venueAddress = venueAddress ?: value

                EntityType.RESERVATION_PHONE -> contactPhoneNum = contactPhoneNum ?: value
                EntityType.HOTEL_PHONE -> contactPhoneNum = contactPhoneNum ?: value

                EntityType.RESERVATION_EMAIL -> contactEmailAddr = contactEmailAddr ?: value
                EntityType.HOTEL_EMAIL -> contactEmailAddr = contactEmailAddr ?: value

                EntityType.RESERVATION_HOLDER_NAME -> holderName = holderName ?: value
                EntityType.HOTEL_GUEST -> holderName = holderName ?: value

                else -> {} // Ignore other types
            }
        }

        val business =
            businessName?.let {
                Business(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    name = it,
                )
            }
        val startDateTime =
            startDateTimeMillis?.let {
                DateTime(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    timestamp = it,
                    displayTime = startDateTimeDisplayTime,
                )
            }
        val endDateTime =
            endDateTimeMillis?.let {
                DateTime(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    timestamp = it,
                    displayTime = endDateTimeDisplayTime,
                )
            }
        val price =
            priceValue?.let {
                CurrencyUnit(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    value = it.toLongOrNull(),
                )
            }
        val venue =
            if (venueName != null || venueAddress != null) {
                Location(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    name = venueName,
                    address =
                        venueAddress?.let {
                            Address(
                                id = documentIdGenerator.randomUUID(),
                                namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                                formattedAddress = it,
                            )
                        },
                )
            } else null
        val contactPhone =
            contactPhoneNum?.let {
                PhoneNumber(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    phoneNumber = it,
                    type = PhoneNumber.PHONE_NUMBER_TYPE_OTHER,
                )
            }
        val contactEmail =
            contactEmailAddr?.let {
                EmailAddress(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    emailAddress = it,
                    type = EmailAddress.EMAIL_ADDRESS_TYPE_OTHER,
                )
            }
        val holder =
            holderName?.let {
                Person(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    fullName = it,
                )
            }

        return Reservation(
            id = documentIdGenerator.randomUUID(),
            namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
            name = name ?: "Unknown Reservation",
            type = "UNKNOWN", // TODO: Unsure what to map to type
            summary = summary,
            contextSnippets = contextSnippets,
            reservationStatus = reservationStatus,
            business = business,
            platform = platform,
            startDateTime = startDateTime,
            endDateTime = endDateTime,
            confirmationNumber = confirmationNumber,
            groupSize = groupSize,
            roomAssignment = roomAssignment,
            price = price,
            hotelNights = hotelNights,
            venue = venue,
            contactPhone = contactPhone,
            contactEmail = contactEmail,
            holder = holder,
        )
    }

    private fun String.toReservationStatus(): String? {
        return when (this.uppercase()) {
            "CANCELLED" -> Reservation.RESERVATION_STATUS_CANCELLED
            "RESCHEDULED" -> Reservation.RESERVATION_STATUS_RESCHEDULED
            "ACTIVE",
            "CONFIRMED" -> Reservation.RESERVATION_STATUS_ACTIVE
            "COMPLETED" -> Reservation.RESERVATION_STATUS_COMPLETED
            else -> null
        }
    }
}
