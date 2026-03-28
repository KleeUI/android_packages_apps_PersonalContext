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
import com.android.personalcontext.common.rag.shared.EmbeddingData.Companion.toEmbeddingData
import com.android.personalcontext.search.EntityTypeUtils
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.config.L0DataTypeUtils
import com.android.personalcontext.storage.proto.EmbeddingProto
import com.android.personalcontext.storage.proto.MemoryProto.MemoryEntity
import com.android.personalcontext.storage.proto.MemoryProto.ServingState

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
            memoryEntityDocuments = legacyEmbeddedEntities,
            aceEntityDocuments = aceEntities,
        )
    }

    fun MemoryWrapperData.toDocument(): MemoryWrapperDocument =
        MemoryWrapperDocument(
            memoryDocument = this@toDocument.memoryData.toDocument(),
            memoryEntityDocuments = this@toDocument.memoryEntityDataList.map { it.toDocument() },
            aceEntityDocuments = this@toDocument.aceEntities,
        )

    fun MemoryEntityData.toDocument(
        sourceNamespace: L0DataNamespace? = null
    ): MemoryEntityDocument =
        MemoryEntityDocument(
            id = this@toDocument.id,
            parentMemoryId = this@toDocument.parentMemoryId ?: "",
            sourceNamespace = sourceNamespace?.name,
            entityType = this@toDocument.entityType.name,
            entityText = this@toDocument.entityText,
            entityDescription = this@toDocument.entityDescription,
            entityTag = this@toDocument.entityTag,
            entityTimeMs = this@toDocument.entityTimeMs,
            containsPii = this@toDocument.containsPii,
            entityInfoBytes = this@toDocument.entityInfo?.toByteArray(),
            contentEmbeddings = this@toDocument.contentEmbeddings?.map { it.toEmbeddingVector() },
        )

    fun MemoryWrapperDocument.toData(): MemoryWrapperData =
        MemoryWrapperData(
            memoryData = this@toData.memoryDocument.toData(),
            memoryEntityDataList = this@toData.memoryEntityDocuments.map { it.toData() },
            aceEntities = this@toData.aceEntityDocuments,
        )

    fun MemoryEntityDocument.toData(): MemoryEntityData =
        MemoryEntityData(
            id = this@toData.id,
            parentMemoryId = this@toData.parentMemoryId,
            sourceDataType = this@toData.sourceDataType,
            sourceNamespace =
                L0DataNamespace.safeValueOf(this@toData.sourceNamespace ?: "").toString(),
            entityType = EntityTypeUtils.getNonNullEntityType(this@toData.entityType),
            entityText = this@toData.entityText,
            entityDescription = this@toData.entityDescription,
            entityTag = this@toData.entityTag,
            entityTimeMs = this@toData.entityTimeMs,
            containsPii = this@toData.containsPii,
            entityInfo = this@toData.entityInfo,
            contentEmbeddings = this@toData.contentEmbeddings?.map { it.toEmbeddingData() },
        )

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

    fun MemoryEntity.toDocument(
        defaultEntityId: String = "",
        relatedMemoryId: String = "",
        sourceNamespace: String? = null,
    ): MemoryEntityDocument {
        val entity = this@toDocument
        return MemoryEntityDocument(
            id = entity.entityId.ifEmpty { defaultEntityId },
            parentMemoryId = relatedMemoryId,
            sourceNamespace = sourceNamespace,
            entityType = entity.entityType,
            entityText = entity.entityValue,
            entityDescription = entity.entityDescription,
            entityTag = entity.entityTag,
            entityTimeMs = entity.entityTimeMs,
            containsPii = entity.containsPii,
            entityInfoBytes = if (entity.hasEntityInfo()) entity.entityInfo.toByteArray() else null,
            contentEmbeddings =
                if (entity.contentEmbeddingsList.isNotEmpty()) {
                    entity.contentEmbeddingsList.map { it.toEmbeddingVector() }
                } else {
                    null
                },
        )
    }

    private fun EmbeddingProto.Embedding.toEmbeddingVector(): EmbeddingVector =
        EmbeddingVector(
            this@toEmbeddingVector.valuesList.toFloatArray(),
            this@toEmbeddingVector.modelSignature,
        )

    private fun getServingStateFromString(servingStateText: String) =
        try {
            ServingState.valueOf(servingStateText)
        } catch (e: IllegalArgumentException) {
            ServingState.STATE_INVALID
        }
}
