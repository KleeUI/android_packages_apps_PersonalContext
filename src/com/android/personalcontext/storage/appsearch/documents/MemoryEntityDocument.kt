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
package com.android.personalcontext.storage.appsearch.documents

import androidx.appsearch.annotation.Document
import androidx.appsearch.app.AppSearchSchema
import androidx.appsearch.app.EmbeddingVector
import androidx.appsearch.util.DocumentIdUtil
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataTypeUtils
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetime
import com.android.personalcontext.storage.proto.MemoryProto.MemoryEntityInfo

/** An AppSearch document for L1 Memory entities. */
@Document
data class MemoryEntityDocument(
    // Required field for a document class. All documents MUST have a namespace.
    @Document.Namespace val namespace: String = NAMESPACE,

    // Required field for a document class. Each document MUST have an unique Id.
    @Document.Id val id: String,

    // The parent memory ID it links to.
    // This field is copied from parent memory during index.
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val parentMemoryId: String = "",

    // The qualified ID of the entity, used to join with memory document.
    // This field is generated from parent memory ID during index.
    @Document.StringProperty(joinableValueType = 1) val memoryQualifiedId: String = "",

    // The source data namespace. Used as enum.
    // Values are from com.android.personalcontext.storage.config.L0DataNamespace.
    // This field is copied from parent memory during index.
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val sourceNamespace: String? = null,

    // The entity type, treat as enum to make it exact match.
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val entityType: String? = null,
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val entityText: String? = null,
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val entityDescription: String? = null,
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val entityTag: String? = null,

    // If an entity is DATETIME types(e.g: EVENT_START_DATETIME), MG will convert its text value to
    // genericDatetime. The timestampInMs will be the end point timestamp of the generic date time,
    // and be indexed as a LongProperty for range search.
    @Document.LongProperty(indexingType = AppSearchSchema.LongPropertyConfig.INDEXING_TYPE_RANGE)
    val entityTimeMs: Long? = null,

    // The proto bytes of non-indexed info of the entity.
    @Document.BytesProperty val entityInfoBytes: ByteArray? = null,

    // Generated embeddings for this document's content. Make it a list so that:
    // - Support flexibly chunking text to generate embeddings list.
    // - Support multiple embedding model versions.
    @Document.EmbeddingProperty(
        indexingType = AppSearchSchema.EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY
    )
    val contentEmbeddings: List<EmbeddingVector>? = null,

    // Whether the entity contains PII.
    @Document.BooleanProperty val containsPii: Boolean? = null,
) {
    val sourceDataType: DataSource
        get() = L0DataTypeUtils.getDataSourceFromNamespaceText(sourceNamespace ?: "")

    val entityInfo: MemoryEntityInfo?
        get() = entityInfoBytes?.let { MemoryEntityInfo.parseFrom(entityInfoBytes) }

    val genericDatetime: GenericDatetime? = entityInfo?.genericDatetime

    fun toDebugString(): String =
        """
      MemoryEntityDocument:
      id: $id,
      parentMemoryId: $parentMemoryId,
      sourceNamespace: $sourceNamespace,
      entityType: $entityType,
      entityText: $entityText,
      entityDescription: $entityDescription,
      entityTag: $entityTag,
      entityTimeMs: $entityTimeMs,
      containsPii: $containsPii,
      """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryEntityDocument:
    id: $id,
    parentMemoryId: $parentMemoryId,
    sourceNamespace: $sourceNamespace,
    entityType: $entityType,
    entityTimeMs: $entityTimeMs,
    containsPii: $containsPii,
    """
            .trimIndent()

    companion object {
        const val NAMESPACE = "MemoryEntityDocument"
        const val SCHEMA_NAME = "MemoryEntityDocument"

        const val PSI_MEMORY_PACKAGE_NAME = "com.google.android.apps.pixel.psi"
        const val PSI_MEMORY_DB_NAME = "psi_memory_db"
        const val SOURCE_NAMESPACE_FIELD = "sourceNamespace"
        const val ENTITY_TYPE_FIELD = "entityType"
        const val PARENT_MEMORY_ID_FIELD = "parentMemoryId"
        const val ENTITY_TAG_FIELD = "entityTag"
        const val ENTITY_TEXT_FIELD = "entityText"
        const val ENTITY_DESCRIPTION_FIELD = "entityDescription"
        const val ENTITY_TIME_MS_FIELD = "entityTimeMs"
        const val ENTITY_INFO_BYTES_FIELD = "entityInfoBytes"
        const val MEMORY_QUALIFIED_ID_FIELD = "memoryQualifiedId"
        const val CONTAINS_PII_FIELD = "containsPii"

        // The fields to serve for L1 memory entity retrieval, other fields are for indexing and
        // search
        // only.
        @Suppress("TikTok.ApiTypeInference")
        val FIELDS_TO_SERVE =
            listOf(
                SOURCE_NAMESPACE_FIELD,
                ENTITY_TYPE_FIELD,
                ENTITY_TYPE_FIELD,
                PARENT_MEMORY_ID_FIELD,
                ENTITY_TAG_FIELD,
                ENTITY_TEXT_FIELD,
                ENTITY_DESCRIPTION_FIELD,
                ENTITY_TIME_MS_FIELD,
                MEMORY_QUALIFIED_ID_FIELD,
                ENTITY_INFO_BYTES_FIELD,
                CONTAINS_PII_FIELD,
            )

        fun createQualifiedId(parentMemoryId: String) =
            DocumentIdUtil.createQualifiedId(
                PSI_MEMORY_PACKAGE_NAME,
                PSI_MEMORY_DB_NAME,
                MemoryDocument.NAMESPACE,
                parentMemoryId,
            )
    }

    /** Override equals to compare the content, default equal doesn't work for ByteArray. */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemoryEntityDocument) return false

        if (entityTimeMs != other.entityTimeMs) return false
        if (containsPii != other.containsPii) return false
        if (namespace != other.namespace) return false
        if (id != other.id) return false
        if (parentMemoryId != other.parentMemoryId) return false
        if (sourceNamespace != other.sourceNamespace) return false
        if (entityType != other.entityType) return false
        if (entityText != other.entityText) return false
        if (entityDescription != other.entityDescription) return false
        if (entityTag != other.entityTag) return false
        if (!entityInfoBytes.contentEquals(other.entityInfoBytes)) return false
        if (contentEmbeddings != other.contentEmbeddings) return false
        return true
    }
}
