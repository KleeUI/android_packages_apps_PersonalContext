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
import com.android.personalcontext.memorygeneration.annotators.syncer.MessageGrouperImplTest.FakeTimeSource
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.util.TimeZone
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class MemoryGenerationSanitizerTest {
    private lateinit var timeSource: FakeTimeSource
    private val airportTimezoneRepo: AirportTimezoneRepo =
        AirportTimezoneRepo(InstrumentationRegistry.getInstrumentation().context)
    // TODO(b/485478805): Ideally use real generic date time helper once the impl is done
    private val genericDatetimeHelper = mock<GenericDatetimeHelper>()
    private val memoryGenerationSanitizer =
        MemoryGenerationSanitizer(genericDatetimeHelper, airportTimezoneRepo)

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        timeSource = FakeTimeSource()
        timeSource.setNow(Instant.ofEpochMilli(1000L))
        whenever(genericDatetimeHelper.parseToGenericDatetime(any(), any()))
            .thenReturn(GenericDatetime.getDefaultInstance())
    }

    @Test
    fun sanitizeEntity_dropEntityIfEntityTypeInvalid() {
        val entity =
            MgEntityData(
                entityType = "INVALID_TYPE",
                entityValue = "text",
                entityDescription = "description",
                entityTag = "tag",
            )
        val mgResultData = MgResultData(entities = listOf(entity))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, SOURCE_DATA_TIME_MS)
        assertThat(mgResultData.entities).isEmpty()
    }

    @Test
    fun sanitizeEntity_dropUrlValueAndUrlEntityType() {
        val entity =
            MgEntityData(
                entityType = "PERSON_PHONE",
                entityValue = "https://www.google.com",
                entityDescription = "description",
                entityTag = "tag",
            )
        val mgResultData = MgResultData(entities = listOf(entity))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, SOURCE_DATA_TIME_MS)
        assertThat(mgResultData.entities).isEmpty()

        val urlEntity =
            MgEntityData(
                entityType = "PRODUCT_URL",
                entityValue = "https://www.google.com",
                entityDescription = "description",
                entityTag = "tag",
            )
        val urlMgResultData = MgResultData(entities = listOf(urlEntity))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(
            urlMgResultData,
            SOURCE_DATA_TIME_MS,
        )
        assertThat(urlMgResultData.entities).isEmpty()
    }

    @Test
    fun sanitizeEntity_addsTimeMsForDateTimeEntity() {
        val genericDatetime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setYear(2024)
                .setMonth(10)
                .setDay(14)
                .setHour(10)
                .setMinute(30)
                .setTimezoneOffsetSecs(0)
                .setTimezoneName("UTC")
                .build()
        whenever(genericDatetimeHelper.parseToGenericDatetime(any(), any()))
            .thenReturn(genericDatetime)
        whenever(genericDatetimeHelper.toEndTimestampInMs(genericDatetime))
            .thenReturn(1728901859000L)
        val entity =
            MgEntityData(
                entityType = "EVENT_START_DATETIME",
                entityValue = "10/14/2024 10:30",
                entityDescription = "The start time of the basketball game.",
                entityTag = "Golden State Warriors Game",
            )
        val mgResultData = MgResultData(entities = listOf(entity))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, SOURCE_DATA_TIME_MS)
        assertThat(mgResultData.entities)
            .containsExactly(
                MgEntityData(
                    entityType = "EVENT_START_DATETIME",
                    entityValue = "10/14/2024 10:30",
                    entityTimeMs = 1728901859000L,
                    entityDescription = "The start time of the basketball game.",
                    entityTag = "Golden State Warriors Game",
                    genericDatetime = genericDatetime,
                )
            )
    }

    @Test
    fun sanitizeEntity_dropDateTimeEntityIfTimeParserFailed() {
        val entity =
            MgEntityData(
                entityType = "EVENT_START_DATETIME",
                entityValue = "100/14/2024",
                entityDescription = "The start time of the basketball game.",
                entityTag = "Golden State Warriors Game",
            )
        val mgResultData = MgResultData(entities = listOf(entity))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, SOURCE_DATA_TIME_MS)
        assertThat(mgResultData.entities).isEmpty()
    }

    @Test
    fun sanitizeEntity_dropLocationIfIsTBDOrNA() {
        val entity =
            MgEntityData(
                entityType = "EVENT_LOCATION",
                entityValue = "TBD",
                entityDescription = "The location of the event is not specified.",
                entityTag = "Golden State Warriors Game",
            )
        val mgResultData = MgResultData(entities = listOf(entity))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, SOURCE_DATA_TIME_MS)
        assertThat(mgResultData.entities).isEmpty()

        val entity2 =
            MgEntityData(
                entityType = "EVENT_LOCATION",
                entityValue = "N/A",
                entityDescription = "The location of the event is not specified.",
                entityTag = "Golden State Warriors Game",
            )
        val mgResultData2 = MgResultData(entities = listOf(entity2))
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData2, SOURCE_DATA_TIME_MS)
        assertThat(mgResultData2.entities).isEmpty()
    }

    @Test
    fun sanitizeEntity_transportationDateTimeEntity_usesAirportTimezone() {
        val departureDatetime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setYear(2024)
                .setMonth(10)
                .setDay(14)
                .setHour(10)
                .setMinute(30)
                .setTimezoneOffsetSecs(-25200)
                .setTimezoneName("America/Los_Angeles")
                .build()
        whenever(genericDatetimeHelper.parseToGenericDatetime(eq("10/14/2024 10:30"), any()))
            .thenReturn(departureDatetime)
        whenever(genericDatetimeHelper.toEndTimestampInMs(departureDatetime))
            .thenReturn(1728927059000L)
        val arrivalDatetime =
            GenericDatetime.newBuilder()
                .setGranularity(GenericDatetimeGranularity.MINUTE)
                .setYear(2024)
                .setMonth(10)
                .setDay(14)
                .setHour(18)
                .setMinute(0)
                .setTimezoneOffsetSecs(-14400)
                .setTimezoneName("America/New_York")
                .build()
        whenever(genericDatetimeHelper.parseToGenericDatetime(eq("10/14/2024 18:00"), any()))
            .thenReturn(arrivalDatetime)
        whenever(genericDatetimeHelper.toEndTimestampInMs(arrivalDatetime))
            .thenReturn(1728943259000L)
        val departureAirport =
            MgEntityData(entityType = "TRANSPORTATION_DEPARTURE", entityValue = "SFO")
        val arrivalAirport =
            MgEntityData(entityType = "TRANSPORTATION_ARRIVAL", entityValue = "JFK")
        val departureTime =
            MgEntityData(
                entityType = "TRANSPORTATION_DEPARTURE_DATETIME",
                entityValue = "10/14/2024 10:30",
            )
        val arrivalTime =
            MgEntityData(
                entityType = "TRANSPORTATION_ARRIVAL_DATETIME",
                entityValue = "10/14/2024 18:00",
            )
        val allEntities = listOf(departureAirport, arrivalAirport, departureTime, arrivalTime)
        val mgResultData = MgResultData(entities = allEntities)
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(mgResultData, SOURCE_DATA_TIME_MS)

        assertThat(mgResultData.entities)
            .containsExactly(
                departureAirport,
                arrivalAirport,
                MgEntityData(
                    entityType = "TRANSPORTATION_DEPARTURE_DATETIME",
                    entityValue = "10/14/2024 10:30",
                    entityTimeMs = 1728927059000L,
                    genericDatetime = departureDatetime,
                ),
                MgEntityData(
                    entityType = "TRANSPORTATION_ARRIVAL_DATETIME",
                    entityValue = "10/14/2024 18:00",
                    entityTimeMs = 1728943259000L,
                    genericDatetime = arrivalDatetime,
                ),
            )
    }

    companion object {
        private const val SOURCE_DATA_TIME_MS = 1000L
    }
}
