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

package com.android.personalcontext.storage.common

import androidx.appsearch.app.EmbeddingVector
import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.config.L0DataTypeUtils
import com.android.personalcontext.storage.proto.EmbeddingProto
import com.android.personalcontext.storage.proto.MemoryProto.MemoryEntity
import com.android.personalcontext.storage.proto.MemoryProto.MemoryEntityInfo
import com.android.personalcontext.storage.proto.MemoryProto.ServingState
import java.util.UUID

object MemoryConverter {
    fun MemoryDocument.toData(): MemoryData {
        val memory = this@toData
        return MemoryData(
            id = memory.id,
            sourceDataType =
                L0DataTypeUtils.getDataSourceFromNamespaceText(memory.sourceNamespace ?: ""),
            sourceNamespace = L0DataNamespace.safeValueOf(memory.sourceNamespace ?: ""),
            sourceDataIds = memory.sourceDataIds,
            sourceDataHashes = memory.sourceDataHashes,
            memoryTimeMs = memory.memoryTimeMs,
            title = memory.title,
            summary = memory.summary,
            rawText = memory.rawText,
            entityIds = memory.entityIds,
            memoryInfo = memory.getMemoryInfo(),
            servingState = memory.servingState?.map { item -> getServingStateFromString(item) },
        )
    }

    fun MemoryDocument.toWrapperDocument(
        aceEntities: List<GenericDocument> = emptyList()
    ): MemoryWrapperDocument {
        val legacyEmbeddedEntities =
            this.getMemoryContent()?.entitiesList?.map {
                it.toDocument(sourceNamespace = this.sourceNamespace)
            } ?: emptyList()

        return MemoryWrapperDocument(
            memoryDocument = this,
            memoryEntityDocuments = legacyEmbeddedEntities + aceEntities,
        )
    }

    fun MemoryWrapperData.toDocument(): MemoryWrapperDocument =
        MemoryWrapperDocument(
            memoryDocument = this@toDocument.memoryData.toDocument(),
            // Merge both the legacy entities and the new ACE entities into one list for AppSearch
            memoryEntityDocuments =
                this@toDocument.memoryEntityDataList.map { it.toDocument() } +
                    this@toDocument.aceEntities,
        )

    fun MemoryWrapperDocument.toData(): MemoryWrapperData {
        val legacyEntities = mutableListOf<MemoryEntityData>()
        val aceDocs = mutableListOf<GenericDocument>()

        // Split them back apart based on their Schema Type when reading from AppSearch
        this@toData.memoryEntityDocuments.forEach { doc ->
            if (doc.schemaType == "MemoryEntityDocument") {
                legacyEntities.add(doc.toEntityData())
            } else {
                aceDocs.add(doc)
            }
        }

        return MemoryWrapperData(
            memoryData = this@toData.memoryDocument.toData(),
            memoryEntityDataList = legacyEntities,
            aceEntities = aceDocs,
        )
    }

    fun MemoryData.toDocument(): MemoryDocument {
        val memory = this@toDocument
        return MemoryDocument(
            id = memory.id,
            sourceNamespace = memory.sourceNamespace.name,
            sourceDataIds = memory.sourceDataIds,
            sourceDataHashes = memory.sourceDataHashes,
            memoryTimeMs = memory.memoryTimeMs,
            title = memory.title,
            summary = memory.summary,
            rawText = memory.rawText,
            entityIds = memory.entityIds,
            memoryInfoBytes = memory.memoryInfo?.toByteArray(),
            servingState = memory.servingState?.map { it.name },
            contentEmbeddings = memory.contentEmbeddings?.map { it.toEmbeddingVector() },
            chunkEmbeddings = memory.chunkEmbeddings?.map { it.toEmbeddingVector() },
        )
    }

    fun MemoryEntityData.toDocument(): GenericDocument {
        val entity = this@toDocument

        val builder =
            GenericDocument.Builder<GenericDocument.Builder<*>>(
                entity.id.ifEmpty { UUID.randomUUID().toString() },
                MemoryDocument.NAMESPACE,
                "MemoryEntityDocument", // Legacy generic schema type for fallback entities
            )

        entity.sourceNamespace?.let { builder.setPropertyString("sourceNamespace", it) }

        if (entity.entityType != EntityType.ENTITY_TYPE_UNKNOWN) {
            builder.setPropertyString("entityType", entity.entityType.name)
        }

        entity.entityText?.let { builder.setPropertyString("entityText", it) }
        entity.entityDescription?.let { builder.setPropertyString("entityDescription", it) }
        entity.entityTag?.let { builder.setPropertyString("entityTag", it) }

        entity.entityTimeMs?.let { builder.setPropertyLong("entityTimeMs", it) }
        entity.containsPii?.let { builder.setPropertyBoolean("containsPii", it) }

        entity.entityInfo?.let { builder.setPropertyBytes("entityInfoBytes", it.toByteArray()) }

        entity.contentEmbeddings?.let { embeddings ->
            if (embeddings.isNotEmpty()) {
                val embeddingsArray = embeddings.map { it.toEmbeddingVector() }.toTypedArray()
                builder.setPropertyEmbedding("contentEmbeddings", *embeddingsArray)
            }
        }

        return builder.build()
    }

    fun GenericDocument.toEntityData(): MemoryEntityData {
        val doc = this@toEntityData

        val timeMsArray = doc.getPropertyLongArray("entityTimeMs")
        val containsPiiArray = doc.getPropertyBooleanArray("containsPii")
        val infoBytesArray = doc.getPropertyBytesArray("entityInfoBytes")

        return MemoryEntityData(
            id = doc.id,
            parentMemoryId = doc.getPropertyString("parentMemoryId") ?: "",
            sourceNamespace = doc.getPropertyString("sourceNamespace"),
            entityType = getEntityTypeFromString(doc.getPropertyString("entityType")),
            entityText = doc.getPropertyString("entityText"),
            entityDescription = doc.getPropertyString("entityDescription"),
            entityTag = doc.getPropertyString("entityTag"),
            entityTimeMs =
                if (timeMsArray != null && timeMsArray.isNotEmpty()) timeMsArray[0] else null,
            containsPii =
                if (containsPiiArray != null && containsPiiArray.isNotEmpty()) containsPiiArray[0]
                else null,
            entityInfo =
                if (!infoBytesArray.isNullOrEmpty()) MemoryEntityInfo.parseFrom(infoBytesArray[0])
                else null,
        )
    }

    fun MemoryEntity.toDocument(
        defaultEntityId: String = "",
        sourceNamespace: String? = null,
    ): GenericDocument {
        val entity = this@toDocument

        val builder =
            GenericDocument.Builder<GenericDocument.Builder<*>>(
                entity.entityId.ifEmpty { defaultEntityId },
                MemoryDocument.NAMESPACE,
                "MemoryEntityDocument", // Legacy generic schema type for fallback entities
            )

        sourceNamespace?.let { builder.setPropertyString("sourceNamespace", it) }

        builder.setPropertyString("entityType", entity.entityType)
        builder.setPropertyString("entityText", entity.entityValue)
        builder.setPropertyString("entityDescription", entity.entityDescription)
        builder.setPropertyString("entityTag", entity.entityTag)

        if (entity.entityTimeMs != 0L) {
            builder.setPropertyLong("entityTimeMs", entity.entityTimeMs)
        }

        builder.setPropertyBoolean("containsPii", entity.containsPii)

        if (entity.hasEntityInfo()) {
            builder.setPropertyBytes("entityInfoBytes", entity.entityInfo.toByteArray())
        }

        if (entity.contentEmbeddingsList.isNotEmpty()) {
            val embeddingsArray =
                entity.contentEmbeddingsList.map { it.toEmbeddingVector() }.toTypedArray()
            builder.setPropertyEmbedding("contentEmbeddings", *embeddingsArray)
        }

        return builder.build()
    }

    private fun getEntityTypeFromString(typeStr: String?): EntityType {
        if (typeStr.isNullOrEmpty()) return EntityType.ENTITY_TYPE_UNKNOWN
        return try {
            EntityType.valueOf(typeStr)
        } catch (e: IllegalArgumentException) {
            EntityType.ENTITY_TYPE_UNKNOWN
        }
    }

    private fun EmbeddingProto.Embedding.toEmbeddingVector(): EmbeddingVector =
        EmbeddingVector(
            this@toEmbeddingVector.valuesList.toFloatArray(),
            this@toEmbeddingVector.modelSignature,
        )

    private fun EmbeddingVector.toProto(): EmbeddingProto.Embedding {
        return EmbeddingProto.Embedding.newBuilder()
            .addAllValues(this.values.toList())
            .setModelSignature(this.modelSignature)
            .build()
    }

    private fun getServingStateFromString(servingStateText: String) =
        try {
            ServingState.valueOf(servingStateText)
        } catch (e: IllegalArgumentException) {
            ServingState.STATE_INVALID
        }
}
