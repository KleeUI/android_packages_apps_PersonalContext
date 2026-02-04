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
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.android.personalcontext.storage.proto.EmbeddingProto
import com.android.personalcontext.storage.proto.MemoryProto

object MemoryConverter {
    fun MemoryDocument.toWrapperDocument(): MemoryWrapperDocument =
        MemoryWrapperDocument(
            memoryDocument = this@toWrapperDocument,
            memoryEntityDocuments =
                this@toWrapperDocument.getMemoryContent()?.entitiesList?.map {
                    it.toDocument(
                        relatedMemoryId = this@toWrapperDocument.id,
                        sourceNamespace = this@toWrapperDocument.sourceNamespace,
                    )
                } ?: emptyList(),
        )

    fun MemoryProto.MemoryEntity.toDocument(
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

    /**
     * Converts a MemoryEntityDocument to a MemoryEntity proto.
     *
     * @param fillEmbeddings If true, also copy entity embeddings to the proto. If false, drop
     *   embeddings in conversion.
     */
    fun MemoryEntityDocument.toProto(fillEmbeddings: Boolean = false): MemoryProto.MemoryEntity {
        val builder = MemoryProto.MemoryEntity.newBuilder()

        builder.entityId = this.id
        builder.entityType = this.entityType ?: ""
        builder.entityValue = this.entityText ?: ""
        builder.entityDescription = this.entityDescription ?: ""
        builder.entityTag = this.entityTag ?: ""

        this.entityTimeMs?.let { builder.entityTimeMs = it }

        this.containsPii?.let { builder.containsPii = it }

        this.entityInfo?.let { builder.entityInfo = it }

        if (fillEmbeddings) {
            val protos = this.contentEmbeddings?.map { it.toProto() } ?: emptyList()
            builder.addAllContentEmbeddings(protos)
        }

        return builder.build()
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
}
