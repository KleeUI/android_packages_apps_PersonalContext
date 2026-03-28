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

package com.android.personalcontext.task.processor.memorygeneration

import android.util.Log
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.search.EntityTypeUtils
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.task.processor.memorygeneration.entitymappers.AceDocumentMapper
import com.android.personalcontext.task.processor.memorygeneration.entitymappers.MapperType
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

interface AceDocumentConverter {
    fun convertMgEntitiesToAceDocuments(summary: String, mgEntities: List<MgEntityData>): List<Any>
}

/**
 * Orchestrates the conversion of MgEntityData to ACE AppSearch documents using injected mappers.
 */
@Singleton
class AceDocumentConverterImpl
@Inject
constructor(
    private val mappers: Map<MapperType, @JvmSuppressWildcards Provider<AceDocumentMapper<Any>>>,
    private val documentIdGenerator: UuidGenerator<String>,
) : AceDocumentConverter {
    override fun convertMgEntitiesToAceDocuments(
        summary: String,
        mgEntities: List<MgEntityData>,
    ): List<Any> {
        if (mgEntities.isEmpty()) return emptyList()

        val entitiesByTag = mgEntities.groupBy { it.entityTag }
        val aceDocuments = mutableListOf<Any>()

        for ((tag, entitiesInGroup) in entitiesByTag) {
            if (tag.isNullOrBlank()) {
                Log.d(TAG, "Skipping entities with blank tag: $entitiesInGroup")
                continue
            }

            val entityTypes =
                entitiesInGroup.map { EntityTypeUtils.getNonNullEntityType(it.entityType) }.toSet()
            if (entityTypes.isEmpty() || entityTypes.all { it == EntityType.ENTITY_TYPE_UNKNOWN }) {
                Log.d(TAG, "Skipping group with no known entity types for tag: $tag")
                continue
            }

            val mapperType = determineMapperType(entityTypes)
            val mapperProvider = mappers[mapperType]

            if (mapperProvider != null) {
                val mapper = mapperProvider.get()
                try {
                    mapper.map(summary, entitiesInGroup, documentIdGenerator)?.let { document ->
                        aceDocuments.add(document)
                        Log.d(
                            TAG,
                            "Successfully mapped entities for tag: $tag to ${document::class.simpleName}. Document: $document",
                        )
                    }
                        ?: Log.w(
                            TAG,
                            "Mapper ${mapper::class.simpleName} returned null for tag: $tag",
                        )
                } catch (e: Exception) {
                    Log.e(
                        TAG,
                        "Error mapping entities for tag: $tag with mapper ${mapper::class.simpleName}",
                        e,
                    )
                }
            } else {
                Log.w(TAG, "No suitable mapper found for tag: $tag with entity types: $entityTypes")
            }
        }
        return aceDocuments
    }

    private fun determineMapperType(entityTypes: Set<EntityType>): MapperType? {
        if (
            entityTypes.any {
                it.name.startsWith("PERSON_") || it.name.startsWith("PERSONAL_INFO_")
            }
        ) {
            return MapperType.PERSON
        }
        if (
            entityTypes.any { it.name.startsWith("RESERVATION_") || it.name.startsWith("HOTEL_") }
        ) {
            return MapperType.RESERVATION
        }

        if (entityTypes.any { it.name.startsWith("TRANSPORTATION_") }) {
            return MapperType.TRANSPORTATION
        }
        return null
    }

    companion object {
        private const val TAG = "AceDocumentConverter"
    }
}
