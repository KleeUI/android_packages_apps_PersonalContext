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

import android.util.Log
import com.android.personalcontext.search.EntityTypeUtils
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** Util to sanitize MG result. */
class MemoryGenerationSanitizer
@Inject
internal constructor(
    private val genericDatetimeHelper: GenericDatetimeHelper,
    private val airportTimezoneRepo: AirportTimezoneRepo,
) {
    /**
     * Sanitize entities in MgResultData in place. Drop if the entity doesn't follow required
     * format. And then de-duplicate the same entities. Apply it to all MG outputs.
     */
    fun sanitizeEntitiesInMgResultData(mgResultData: MgResultData?, sourceDataTimeMs: Long) {
        if (mgResultData == null) return
        val entities = mgResultData.entities ?: return
        mgResultData.entities = sanitizeEntities(entities, sourceDataTimeMs)
    }

    /**
     * Sanitize entities, drop entity with format error.
     * 1) Convert time-type entities to timestamp.
     * 2) Drop if entity text is empty or entity type is invalid.
     * 3) Drop url entity types, drop entities with url like values as PSI can't identify phishing
     *    websites (b/429297067).
     * 4) Drop location entities if the entity value is TBD or N/A.
     */
    fun sanitizeEntities(entities: List<MgEntityData>, sourceDataTimeMs: Long): List<MgEntityData> {
        return entities
            .mapNotNull { sanitizeEntity(it, sourceDataTimeMs, entities) }
            .distinctBy { it.hashCode() }
    }

    private fun sanitizeEntity(
        entity: MgEntityData,
        sourceDataTimeMs: Long,
        allEntities: List<MgEntityData>,
    ): MgEntityData? {
        if (null == entity.entityType || entity.entityValue.isNullOrBlank()) return null
        val entityTypeEnum = EntityTypeUtils.getEntityTypeValue(entity.entityType!!)
        if (entityTypeEnum == null) return null
        if (EntityTypeUtils.allUrlEntityTypes().contains(entityTypeEnum)) return null
        val entityValue = entity.entityValue!!
        if (EntityTypeUtils.allTimeEntityTypes().contains(entityTypeEnum)) {
            val baseDatetime =
                ZonedDateTime.ofInstant(
                    Instant.ofEpochMilli(sourceDataTimeMs),
                    getBaseTimezone(entityTypeEnum, entity, allEntities),
                )
            val genericDatetime =
                genericDatetimeHelper.parseToGenericDatetime(entityValue, baseDatetime)
            if (
                genericDatetime.granularity ==
                    GenericDatetimeGranularity.GENERIC_DATETIME_GRANULARITY_UNKNOWN
            ) {
                Log.d(
                    TAG,
                    String.format("Drop entity with type %s: time parse error", entityTypeEnum.name),
                )
                return null
            }

            // Subzero CUJ use the entityTimeMs in retrieval for get all incoming event. So if the
            // datetime is a day, we need to use the end time point to make sure it shows in subzero
            // during the day.
            val endTimestampMs = genericDatetimeHelper.toEndTimestampInMs(genericDatetime)

            return entity.copy(genericDatetime = genericDatetime, entityTimeMs = endTimestampMs)
        }
        if (EntityTypeUtils.allLocationEntityTypes().contains(entityTypeEnum)) {
            if (entityValue.lowercase() == "tbd" || entityValue.lowercase() == "n/a") {
                return null
            }
        }
        if (EntityUtils.isUrl(entityValue)) {
            Log.d(
                TAG,
                String.format(
                    "Drop entity with type %s: text is url but entity is not url type",
                    entityTypeEnum.name,
                ),
            )
            return null
        }

        return entity
    }

    private fun getBaseTimezone(
        entityTypeEnum: MemoryEntityType.EntityType,
        entity: MgEntityData,
        allEntities: List<MgEntityData>,
    ): ZoneId {
        val zoneId =
            when (entityTypeEnum) {
                MemoryEntityType.EntityType.TRANSPORTATION_DEPARTURE_DATETIME ->
                    getAirportZoneIdFromEntities(
                        allEntities,
                        MemoryEntityType.EntityType.TRANSPORTATION_DEPARTURE,
                    )
                MemoryEntityType.EntityType.TRANSPORTATION_ARRIVAL_DATETIME ->
                    getAirportZoneIdFromEntities(
                        allEntities,
                        MemoryEntityType.EntityType.TRANSPORTATION_ARRIVAL,
                    )
                else -> null
            }

        return zoneId ?: ZoneId.systemDefault()
    }

    private fun getAirportZoneIdFromEntities(
        allEntities: List<MgEntityData>,
        entityType: MemoryEntityType.EntityType,
    ): ZoneId? {
        val airportEntity =
            allEntities.find {
                EntityTypeUtils.getEntityTypeValue(it.entityType ?: "") == entityType
            }
        if (airportEntity?.entityValue != null) {
            return airportTimezoneRepo.getZoneIdForAirport(airportEntity.entityValue!!)
        }
        return null
    }

    companion object {
        private const val TAG = "MemoryGenerationSanitizer"
    }
}
