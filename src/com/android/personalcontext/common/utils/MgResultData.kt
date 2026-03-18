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

import com.android.personalcontext.model.proto.MemoryGenerationProto
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationResponse
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime

/** Data wrapper for MG result data. */
data class MgResultData(
    var source: String? = null,
    var title: String? = null,
    var summary: String? = null,
    var entities: List<MgEntityData>? = null,
    var aceEntities: List<AceMgEntityWrapper>? = null,
) {
    fun toDebugString(): String =
        """
    Source: $source
    Title: $title
    Summary: $summary
    ${entities?.joinToString("\n---------------------\n") {it.toDebugString()}}
    """
            .trimIndent()

    /** Get text for MG output safety check. */
    fun getTextForSafety(): String =
        listOfNotNull(title, summary, entities?.map { it.getTextForSafety() }?.joinToString("\n"))
            .joinToString("\n")

    companion object {
        fun fromProto(proto: MemoryGenerationResponse): MgResultData =
            MgResultData(
                source = proto.source,
                title = proto.title,
                summary = proto.summary,
                entities = proto.entitiesList.map { MgEntityData.fromProto(it) },
            )
    }
}

/** Data wrapper for MG entity. */
data class MgEntityData(
    var entityType: String? = null,
    var entityValue: String? = null,
    var entityDescription: String? = null,
    var entityTag: String? = null,
    var entityTimeMs: Long? = null,
    var containsPii: Boolean? = null,
    var genericDatetime: GenericDatetime? = null,
) {
    fun toDebugString(): String =
        """
    entityType: $entityType
    entityValue: $entityValue
    entityDescription: $entityDescription
    entityTag: $entityTag
    entityTimeMs: $entityTimeMs
    """
            .trimIndent()

    /** Get text for MG output safety check. */
    fun getTextForSafety(): String =
        listOfNotNull(entityValue, entityDescription, entityTag).joinToString("\n")

    companion object {
        fun fromProto(proto: MemoryGenerationProto.MgEntityData): MgEntityData =
            MgEntityData(
                entityType = proto.entityType,
                entityValue = proto.entityValue,
                entityDescription = proto.entityDescription,
                entityTag = proto.entityTag,
                entityTimeMs = if (proto.hasEntityTimeMs()) proto.entityTimeMs else null,
                containsPii = if (proto.hasContainsPii()) proto.containsPii else null,
            )
    }
}

/**
 * A sealed class to wrap the various ACE Document types resulting from on-device MemoryGeneration.
 */
sealed class AceMgEntityWrapper {
    data class PersonEntity(val person: Person) : AceMgEntityWrapper()
}
