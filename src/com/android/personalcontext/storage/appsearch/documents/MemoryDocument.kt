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
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.config.L0DataTypeUtils
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.android.personalcontext.storage.proto.MemoryProto.MemoryContent
import com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo
import com.android.personalcontext.storage.proto.MemoryProto.ServingState

/** An AppSearch document for L1 Memory. */
@Document
data class MemoryDocument(
    // Required field for a document class. All documents MUST have a namespace.
    @Document.Namespace val namespace: String = NAMESPACE,

    // Required field for a document class. Each document MUST have unique Id.
    @Document.Id val id: String,

    // The source data namespace. Used as enum.
    // Values are from com.android.personalcontext.storage.config.L0DataNamespace.
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val sourceNamespace: String? = null,

    // The source data (l0 data) IDs it links to.
    // Now it is single value.
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val sourceDataIds: List<String>? = null,

    // Record hash of the source l0 data to check freshness.
    // Now it is single value.
    @Document.LongProperty val sourceDataHashes: List<Long>? = null,
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val title: String? = null,
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val summary: String? = null,

    // The time representing the source data creation time or last update time.
    // It is based on different fields for the L0 data types:
    // - Email: dateReceived
    // - Message: dateReceived
    // - Screenshot: screenshotCreationTimeMs, the time when the screenshot is captured.
    // - Keep Note: dateModified
    // - Calendar: 0, Calendar doesn't fill this field.
    // - Other timeless data types: 0
    @Document.LongProperty(indexingType = AppSearchSchema.LongPropertyConfig.INDEXING_TYPE_RANGE)
    val memoryTimeMs: Long? = 0,

    // Generated embeddings for this document's content. Make it a list so that:
    // - Support flexibly chunking text to generate embeddings list.
    // - Support multiple embedding model versions.
    @Document.EmbeddingProperty(
        indexingType = AppSearchSchema.EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY
    )
    val contentEmbeddings: List<EmbeddingVector>? = null,

    // The raw text of the memory, mostly copied from L0 data.
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val rawText: List<String>? = null,

    // Generated embeddings for this document's raw text chunks. The chunks will be saved in
    // memoryContentBytes. The order of the embeddings should match the order of the raw text
    // chunks.
    @Document.EmbeddingProperty(
        indexingType = AppSearchSchema.EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY
    )
    val chunkEmbeddings: List<EmbeddingVector>? = null,

    // The list of entity IDs, use to facilitate getting child entities.
    @Document.StringProperty val entityIds: List<String>? = null,

    // Non-indexed memory content details in bytes payload.
    // Converted from [com.android.personalcontext.storage.proto.MemoryProto.MemoryContent].
    @Document.BytesProperty val memoryContentBytes: ByteArray? = null,

    // Non-indexed memory metadata info in bytes payload.
    // Converted from [com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo].
    // This field is used for MG sync, please only store small metadata here, its size will affect
    // the RAM usage in MG sync.
    @Document.BytesProperty val memoryInfoBytes: ByteArray? = null,

    // The serving state of the memory.
    // It is the enum name of
    // [com.android.personalcontext.storage.proto.MemoryProto.ServingState].
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val servingState: List<String>? = null,

    /**
     * A tag to identify the entities created by memory generation. Indexed for exact matching to
     * allow deletion by tag.
     */
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS,
        tokenizerType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM,
    )
    val memoryGenerationTag: String = Constants.MEMORY_GENERATION_TAG,
) {

    fun toDebugString(shouldRemovePii: Boolean = false): String =
        """
      MemoryDocument:
      id: $id,
      sourceDataIds: $sourceDataIds,
      sourceNamespace: $sourceNamespace,
      title: $title,
      summary: $summary,
      memoryTimeMs: $memoryTimeMs,
      rawText: ${rawText?.joinToString(separator = "\n")?.take(30)},
      entityIds: $entityIds,
      servingState: $servingState,
      """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryDocument:
    id: $id,
    sourceNamespace: $sourceNamespace,
    memoryTimeMs: $memoryTimeMs,
    entityIds: $entityIds,
    servingState: $servingState,
    """
            .trimIndent()

    // For TF, 1 L1 is only linked to 1 L0 source data.
    fun getSourceDataId(): String? = sourceDataIds?.firstOrNull()

    // The source data type.
    val sourceDataType: DataSource
        get() = L0DataTypeUtils.getDataSourceFromNamespaceText(sourceNamespace ?: "")

    fun getMemoryInfo(): MemoryInfo? =
        if (memoryInfoBytes != null) {
            MemoryInfo.parseFrom(memoryInfoBytes)
        } else {
            null
        }

    fun getMemoryContent(): MemoryContent? =
        if (memoryContentBytes != null) {
            MemoryContent.parseFrom(memoryContentBytes)
        } else {
            null
        }

    // LINT.IfChange(getMemoryMetadata)
    fun getMemoryMetadata(): MemoryMetadata {
        val memoryInfo = getMemoryInfo()
        val sourceNamespaceEnum = L0DataNamespace.safeValueOf(sourceNamespace ?: "")
        return MemoryMetadata(
            id = id,
            sourceNamespace = sourceNamespaceEnum,
            dataSource = L0DataTypeUtils.getDataSourceFromNamespace(sourceNamespaceEnum),
            sourceDataIds = sourceDataIds ?: emptyList(),
            sourceDataHashes = sourceDataHashes ?: emptyList(),
            // Annotation state default to COMPLETE if not existing
            annotationState = memoryInfo?.annotationState ?: AnnotationState.ANNOTATION_COMPLETE,
            annotationErrorCount = memoryInfo?.annotationErrorCount ?: 0,
            annotationFatalErrorCount = memoryInfo?.annotationFatalErrorCount ?: 0,
            stateReasons = memoryInfo?.stateReasonsList ?: emptyList(),
            servingState =
                servingState?.let { stateList ->
                    stateList.map { state -> ServingState.valueOf(state) }
                } ?: listOf(),
            useLegion = memoryInfo?.useLegion ?: false,
            groupingKey = memoryInfo?.groupingKey ?: "",
            messageGroup =
                if (memoryInfo != null && memoryInfo.hasMessageGroup()) {
                    MessageGroupMetadata.fromProto(memoryInfo.messageGroup!!)
                } else {
                    null
                },
        )
        // LINT.ThenChange()
    }

    companion object {
        const val NAMESPACE = "MemoryDocument"
        const val SCHEMA_NAME = "MemoryDocument"

        const val SOURCE_NAMESPACE_FIELD = "sourceNamespace"
        const val SOURCE_DATA_IDS_FIELD = "sourceDataIds"
        const val SOURCE_DATA_HASHES_FIELD = "sourceDataHashes"
        const val MEMORY_TIME_MS_FIELD = "memoryTimeMs"
        const val TITLE_FIELD = "title"
        const val SUMMARY_FIELD = "summary"
        const val RAW_TEXT_FIELD = "rawText"
        const val ENTITY_IDS_FIELD = "entityIds"
        const val MEMORY_INFO_BYTES_FIELD = "memoryInfoBytes"
        const val MEMORY_CONTENT_BYTES_FIELD = "memoryContentBytes"
        const val CHUNK_EMBEDDINGS_FIELD = "chunkEmbeddings"
        const val CONTENT_EMBEDDINGS_FIELD = "contentEmbeddings"
        const val SERVING_STATE_FIELD = "servingState"

        // The fields to serve for L1 memory retrieval or display (exclude embeddings).
        @Suppress("TikTok.ApiTypeInference")
        val FIELDS_TO_SERVE =
            listOf(
                SOURCE_NAMESPACE_FIELD,
                SOURCE_DATA_IDS_FIELD,
                SOURCE_DATA_HASHES_FIELD,
                MEMORY_TIME_MS_FIELD,
                TITLE_FIELD,
                SUMMARY_FIELD,
                RAW_TEXT_FIELD,
                ENTITY_IDS_FIELD,
                MEMORY_INFO_BYTES_FIELD,
                MEMORY_CONTENT_BYTES_FIELD,
                SERVING_STATE_FIELD,
            )

        // The fields to serve for response generation.
        @Suppress("TikTok.ApiTypeInference")
        val FIELDS_TO_SERVE_RG =
            listOf(CONTENT_EMBEDDINGS_FIELD, MEMORY_CONTENT_BYTES_FIELD, CHUNK_EMBEDDINGS_FIELD)
    }

    /** Override equals to compare the content, default equal doesn't work for ByteArray. */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemoryDocument) return false

        if (memoryTimeMs != other.memoryTimeMs) return false
        if (namespace != other.namespace) return false
        if (id != other.id) return false
        if (sourceNamespace != other.sourceNamespace) return false
        if (sourceDataIds != other.sourceDataIds) return false
        if (sourceDataHashes != other.sourceDataHashes) return false
        if (title != other.title) return false
        if (summary != other.summary) return false
        if (contentEmbeddings != other.contentEmbeddings) return false
        if (rawText != other.rawText) return false
        if (chunkEmbeddings != other.chunkEmbeddings) return false
        if (entityIds != other.entityIds) return false
        if (!memoryContentBytes.contentEquals(other.memoryContentBytes)) return false
        if (!memoryInfoBytes.contentEquals(other.memoryInfoBytes)) return false
        if (servingState != other.servingState) return false
        if (sourceDataType != other.sourceDataType) return false

        return true
    }
}
