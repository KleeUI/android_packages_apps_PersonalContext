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
import com.android.personalcontext.storage.appsearch.documents.l1.Business
import com.android.personalcontext.storage.appsearch.documents.l1.DateTime
import com.android.personalcontext.storage.appsearch.documents.l1.Location
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.storage.appsearch.documents.l1.Transportation
import com.android.personalcontext.storage.appsearch.documents.l1.Vehicle

object TransportationMapper : AceDocumentMapper<Transportation> {
    override fun map(
        summary: String,
        entities: List<MgEntityData>,
        documentIdGenerator: UuidGenerator<String>,
    ): Transportation {
        var providerName: String? = null
        var type: String? = null
        var status: String? = null
        var flightNumber: String? = null
        var confirmationNumber: String? = null
        var departureLocationName: String? = null
        var arrivalLocationName: String? = null
        var departureDateTimeMs: Long? = null
        var departureDateTimeString: String? = null
        var arrivalDateTimeMs: Long? = null
        var arrivalDateTimeString: String? = null
        val seatNumbers = mutableListOf<String>()
        var departureGate: String? = null
        var arrivalGate: String? = null
        var departureTerminal: String? = null
        var arrivalTerminal: String? = null
        val travelerNames = mutableListOf<String>()
        var licensePlate: String? = null
        val contextSnippets = mutableListOf<String>()

        for (entity in entities) {
            val entityType = EntityTypeUtils.getNonNullEntityType(entity.entityType)
            if (entityType == EntityType.ENTITY_TYPE_UNKNOWN) continue

            val value = entity.entityValue
            if (value.isNullOrBlank()) continue

            entity.entityDescription?.let { contextSnippets.add(it) }

            when (entityType) {
                EntityType.TRANSPORTATION_PROVIDER -> providerName = providerName ?: value
                EntityType.TRANSPORTATION_TYPE -> type = type ?: value
                EntityType.TRANSPORTATION_STATUS ->
                    status = status ?: value.toTransportationStatus()

                EntityType.TRANSPORTATION_FLIGHT_NUMBER -> flightNumber = flightNumber ?: value
                EntityType.TRANSPORTATION_CONFIRMATION_NUMBER ->
                    confirmationNumber = confirmationNumber ?: value

                EntityType.TRANSPORTATION_DEPARTURE ->
                    departureLocationName = departureLocationName ?: value

                EntityType.TRANSPORTATION_ARRIVAL ->
                    arrivalLocationName = arrivalLocationName ?: value

                EntityType.TRANSPORTATION_DEPARTURE_DATETIME -> {
                    departureDateTimeMs = departureDateTimeMs ?: entity.entityTimeMs
                    departureDateTimeString = departureDateTimeString ?: value
                }

                EntityType.TRANSPORTATION_ARRIVAL_DATETIME -> {
                    arrivalDateTimeMs = arrivalDateTimeMs ?: entity.entityTimeMs
                    arrivalDateTimeString = arrivalDateTimeString ?: value
                }

                EntityType.TRANSPORTATION_SEAT_NUMBER -> seatNumbers.add(value)
                EntityType.TRANSPORTATION_DEPARTURE_GATE -> departureGate = departureGate ?: value
                EntityType.TRANSPORTATION_ARRIVAL_GATE -> arrivalGate = arrivalGate ?: value
                EntityType.TRANSPORTATION_DEPARTURE_TERMINAL ->
                    departureTerminal = departureTerminal ?: value

                EntityType.TRANSPORTATION_ARRIVAL_TERMINAL ->
                    arrivalTerminal = arrivalTerminal ?: value

                EntityType.TRANSPORTATION_TRAVELER -> travelerNames.add(value)
                EntityType.TRANSPORTATION_VEHICLE_LICENSE_PLATE ->
                    licensePlate = licensePlate ?: value

                else -> {} // Ignore other types
            }
        }

        val provider =
            providerName?.let {
                Business(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    name = it,
                )
            }
                ?: Business(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    name = "UNKNOWN",
                )

        val departureLocation =
            departureLocationName?.let {
                Location(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    name = it,
                )
            }

        val arrivalLocation =
            arrivalLocationName?.let {
                Location(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    name = it,
                )
            }

        val departureDateTime =
            departureDateTimeMs?.let {
                DateTime(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    timestamp = it,
                    displayTime = departureDateTimeString,
                )
            }

        val arrivalDateTime =
            arrivalDateTimeMs?.let {
                DateTime(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    timestamp = it,
                    displayTime = arrivalDateTimeString,
                )
            }

        val vehicle =
            licensePlate?.let {
                Vehicle(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    licensePlate = it,
                )
            }

        val travelers =
            travelerNames.map {
                Person(
                    id = documentIdGenerator.randomUUID(),
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    fullName = it,
                )
            }

        return Transportation(
            id = documentIdGenerator.randomUUID(),
            namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
            summary = summary,
            contextSnippets = contextSnippets,
            provider = provider,
            type = type,
            status = status,
            transportationNumber = flightNumber,
            confirmationNumber = confirmationNumber,
            departureLocation = departureLocation,
            arrivalLocation = arrivalLocation,
            departureDateTime = departureDateTime,
            arrivalDateTime = arrivalDateTime,
            seatNumber = seatNumbers,
            departureGatePlatform = departureGate,
            arrivalGatePlatform = arrivalGate,
            departureTerminal = departureTerminal,
            arrivalTerminal = arrivalTerminal,
            travelers = travelers,
            vehicle = vehicle,
        )
    }

    private fun String.toTransportationStatus(): String? {
        return when (this.uppercase()) {
            "CANCELLED" -> Transportation.TRANSPORTATION_STATUS_CANCELLED
            "RESCHEDULED" -> Transportation.TRANSPORTATION_STATUS_RESCHEDULED
            "ACTIVE" -> Transportation.TRANSPORTATION_STATUS_ACTIVE
            "COMPLETED" -> Transportation.TRANSPORTATION_STATUS_COMPLETED
            "NON_USER_TRAVEL" -> Transportation.TRANSPORTATION_STATUS_NON_USER_TRAVEL
            else -> null
        }
    }
}
