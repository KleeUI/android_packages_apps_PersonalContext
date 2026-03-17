/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.personalcontext.storage.common

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentId
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.MessageGroupMetadata
import com.android.personalcontext.storage.appsearch.documents.l1.PropertyMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.MemoryProto
import com.android.personalcontext.storage.proto.MemoryProto.MemoryEntityInfo
import com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo

/**
 * Memory chunk data class.
 *
 * @property text the text of the chunk.
 * @property embedding the embedding of the chunk.
 */
data class MemoryChunk(val text: String, val embedding: EmbeddingData) {
    fun toDebugString(): String =
        """
    MemoryChunk:
      text: $text,
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
        MemoryChunk:
        """
            .trimIndent()

    override fun toString(): String = toDebugString()
}

/**
 * Memory data, shall keep in sync with
 * [com.android.personalcontext.storage.appsearch.documents.MemoryDocument],
 * [com.android.personalcontext.preload.proto.MemoryWrapper].
 */
data class MemoryData(
    val id: String,
    val sourceDataType: DataSource = DataSource.UNKNOWN,
    val sourceNamespace: L0DataNamespace = L0DataNamespace.UNKNOWN,
    val sourceDataIds: List<String>? = null,
    val sourceDataHashes: List<Long>? = null,
    // The time representing the source data creation time or last update time.
    // Set to 0 or null if the source data time is not available (CALENDAR, CONTACT).
    val memoryTimeMs: Long? = null,
    val title: String? = null,
    val summary: String? = null,
    val rawText: List<String>? = null,
    val entityIds: List<String>? = null,
    val servingState: List<MemoryProto.ServingState>? = null,
    val memoryInfo: MemoryInfo? = null,
    val memoryContent: L1Data? = null,
    val schemaName: String? = null,
    // Embeddings fields are not always filled. Only fill when necessary, e.g. build search results
    // for full RG, or get full data to dump.
    val contentEmbeddings: List<EmbeddingData>? = null,
    val chunkEmbeddings: List<EmbeddingData>? = null,
) : Document<MemoryData> {
    companion object {
        val TYPE: DocumentType<MemoryData> =
            object : DocumentType<MemoryData>("MemoryData", MemoryData::class) {}
    }

    override val documentId: DocumentId<MemoryData>
        get() = TYPE.createId(id)

    val modelVersion: String?
        get() = memoryInfo?.modelVersion

    val sourceL0Namespace: L0DataNamespace
        get() = sourceNamespace

    fun getMemoryMetadata(): MemoryMetadata {
        return MemoryMetadata(
            id = id,
            sourceNamespace = sourceNamespace,
            dataSource = sourceDataType,
            sourceDataIds = sourceDataIds ?: emptyList(),
            sourceDataHashes = sourceDataHashes ?: emptyList(),
            // Annotation state default to COMPLETE if not existing
            annotationState =
                memoryInfo?.annotationState ?: MemoryProto.AnnotationState.ANNOTATION_COMPLETE,
            annotationErrorCount = memoryInfo?.annotationErrorCount ?: 0,
            annotationFatalErrorCount = memoryInfo?.annotationFatalErrorCount ?: 0,
            stateReasons = memoryInfo?.stateReasonsList ?: emptyList(),
            servingState = servingState ?: listOf(),
            useLegion = memoryInfo?.useLegion ?: false,
            groupingKey = memoryInfo?.groupingKey ?: "",
            messageGroup =
                if (memoryInfo != null && memoryInfo.hasMessageGroup()) {
                    MessageGroupMetadata.fromProto(memoryInfo.messageGroup!!)
                } else {
                    null
                },
        )
    }

    fun toDebugString(): String =
        """
      MemoryData:
      id: $id,
      sourceNamespace: $sourceNamespace,
      sourceDataIds: $sourceDataIds,
      title: $title,
      summary: $summary,
      memoryTimeMs: $memoryTimeMs,
      rawText: ${rawText?.joinToString(separator = "\n")?.take(3)},
      entityIds: $entityIds,
      entities: ${memoryContent?.toString()},
      modelVersion: $modelVersion,
      contextSnippets: ${memoryContent?.getContextSnippets()?.map { it.take(30) }},
      """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
      MemoryData:
      id: $id,
      sourceNamespace: $sourceNamespace,
      memoryTimeMs: $memoryTimeMs,
      entityIds: $entityIds,
      modelVersion: $modelVersion,
      servingState: $servingState,
      contextSnippets size: ${memoryContent?.getContextSnippets()?.size},
      """
            .trimIndent()
}

/**
 * Memory entity data, shall keep in sync with
 * [com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument],
 * [com.android.personalcontext.storage.proto.MemoryProto.MemoryEntity]
 */
data class MemoryEntityData(
    val id: String,
    val parentMemoryId: String = "",
    val sourceDataType: DataSource = DataSource.UNKNOWN,
    val sourceNamespace: String? = null,
    val entityType: EntityType = EntityType.ENTITY_TYPE_UNKNOWN,
    val entityText: String? = null,
    val entityDescription: String? = null,
    val entityTag: String? = null,
    val entityTimeMs: Long? = null,
    val containsPii: Boolean? = null,
    val entityInfo: MemoryEntityInfo? = null,
    val contentEmbeddings: List<EmbeddingData>? = null,
) : Document<MemoryEntityData> {
    companion object {
        val TYPE: DocumentType<MemoryEntityData> =
            object : DocumentType<MemoryEntityData>("MemoryEntityData", MemoryEntityData::class) {}
    }

    override val documentId: DocumentId<MemoryEntityData>
        get() = TYPE.createId(id)

    fun toDebugString(): String =
        """
    MemoryEntityData:
    id: $id,
    parentMemoryId: $parentMemoryId,
    entityType: $entityType,
    entityText: $entityText,
    entityDescription: $entityDescription,
    entityTag: $entityTag,
    sourceDataType: $sourceDataType
    entityTimeMs: $entityTimeMs
    containsPii: $containsPii
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryEntityData:
    id: $id,
    parentMemoryId: $parentMemoryId,
    entityType: $entityType,
    sourceDataType: $sourceDataType
    entityTimeMs: $entityTimeMs
    containsPii: $containsPii
    """
            .trimIndent()

    val genericDatetime: GenericDatetime?
        get() = entityInfo?.genericDatetime
}

data class EntityWrapperData(
    val entityData: L1Data,
    val propertyMetadata: List<PropertyMetadata> = emptyList(),
) {
  fun toDebugString(): String =
        """
    EntityWrapperData:
    entityData: ${entityData.toDebugString()}.
    propertyMetadata: $propertyMetadata.
    """
            .trimIndent()

  fun toNonPiiDebugString(): String =
        """
    EntityWrapperData:
    entityData: ${entityData.toNonPiiDebugString()}.
    propertyMetadata: $propertyMetadata.
    """
            .trimIndent()
}


/**
 * Memory wrapper data, shall keep in sync with
 * [com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument].
 */
data class MemoryWrapperData(
    val memoryData: MemoryData,
    // Holds the legacy generic entities
    val memoryEntityDataList: List<MemoryEntityData> = listOf(),
    // Holds the specific AppSearch schemas (Person, Reservation, etc.)
    val aceEntities: List<GenericDocument> = listOf(),
    override val documentId: DocumentId<MemoryWrapperData> = TYPE.createId(memoryData.id),
) : Document<MemoryWrapperData> {
    override fun toString(): String = toDebugString()

    fun toDebugString(): String =
        """
    MemoryWrapperData:
    memoryData: ${memoryData.toDebugString()}.
    memoryEntityData: ${memoryEntityDataList.map { it.toDebugString() }}.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryWrapperData:
    memoryData: ${memoryData.toNonPiiDebugString()}.
    memoryEntityData: ${memoryEntityDataList.map { it.toNonPiiDebugString() }}.
    """
            .trimIndent()

    /**
     * Returns a copy of the MemoryWrapperData with the memory entity documents' IDs sorted by the
     * order of entity IDs in the memory data.
     */
    fun withSortedEntities(): MemoryWrapperData {
        val orderedEntityIds = this.memoryData.entityIds
        if (orderedEntityIds.isNullOrEmpty()) {
            return this
        }
        val entityMap = this.memoryEntityDataList.associateBy { it.id }
        val reorderedEntities = orderedEntityIds.mapNotNull { id -> entityMap[id] }
        return this.copy(memoryEntityDataList = reorderedEntities)
    }

    companion object {
        val TYPE: DocumentType<MemoryWrapperData> =
            object :
                DocumentType<MemoryWrapperData>("MemoryWrapperData", MemoryWrapperData::class) {}
    }
}
