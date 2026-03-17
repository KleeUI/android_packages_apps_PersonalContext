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

package com.android.personalcontext.storage.appsearch

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.search.EntityResultData
import com.android.personalcontext.search.MemoryResult
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.common.MemoryWrapperData
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeMemoryAppSearchManager @Inject constructor() : MemoryAppSearchManager {
    // In-memoty storage for memory metadata
    private val memoryMetadata = mutableListOf<MemoryMetadata>()

    // In-memory storage for entities
    private val memoryEntities = mutableListOf<MemoryEntityData>()

    // In-memory storage for memory documents
    private val memoryDocuments = mutableListOf<MemoryDocument>()

    // In-memory storage for person documents
    private val personDocuments = mutableListOf<GenericDocument>()

    fun seedMemoryMetadata(documents: List<MemoryMetadata>) {
        memoryMetadata.clear()
        memoryMetadata.addAll(documents)
    }

    fun seedMemoryDocuments(documents: List<MemoryDocument>) {
        memoryDocuments.clear()
        memoryDocuments.addAll(documents)
    }

    fun seedMemoryEntities(entities: List<MemoryEntityData>) {
        memoryEntities.clear()
        memoryEntities.addAll(entities)
    }

    fun seedPersonDocuments(documents: List<GenericDocument>) {
        personDocuments.clear()
        personDocuments.addAll(documents)
    }

    fun getPersonDocuments(): List<GenericDocument> = personDocuments.toList()

    override suspend fun getAllMemoryMetadata(): List<MemoryMetadata> = memoryMetadata

    override suspend fun getAllMemoryEntityMetadata(): List<MemoryEntityData> =
        memoryEntities.toList()

    override suspend fun deleteMemory(memoryIds: List<String>) {
        val idsToDelete = memoryIds.toSet()
        val entityIdsToDelete = mutableSetOf<String>()

        // Find entityIds linked to the memories being deleted
        memoryDocuments
            .filter { it.id in idsToDelete }
            .forEach { doc -> doc.entityIds?.let { entityIdsToDelete.addAll(it) } }

        // Remove the memory documents
        memoryDocuments.removeAll { it.id in idsToDelete }

        // Remove the related legacy memory entities
        memoryEntities.removeAll { it.id in entityIdsToDelete }

        // Remove the associated ACE entities
        personDocuments.removeAll { it.id in entityIdsToDelete }
    }

    override suspend fun deleteEntityByEntityIDs(entityIds: List<String>) {
        val idsToDelete = entityIds.toSet()

        // Remove the entities from the legacy memoryEntities list
        memoryEntities.removeAll { it.id in idsToDelete }

        // Remove the associated ACE entities
        personDocuments.removeAll { it.id in idsToDelete }

        // Update memoryDocuments to remove references to the deleted entities
        val updatedDocuments =
            memoryDocuments.map { doc ->
                val updatedEntityIds = doc.entityIds?.filterNot { it in idsToDelete }
                if (updatedEntityIds?.size != doc.entityIds?.size) {
                    doc.copy(entityIds = updatedEntityIds)
                } else {
                    doc
                }
            }
        memoryDocuments.clear()
        memoryDocuments.addAll(updatedDocuments)
    }

    override suspend fun deleteAll() {
        memoryMetadata.clear()
        memoryDocuments.clear()
        memoryEntities.clear()
        personDocuments.clear()
    }

    override suspend fun deleteMemoryByGenerationTag(generationTag: String) {
        // Find documents with the matching generation tag.
        val docsToDelete =
            memoryDocuments.filter { doc -> doc.memoryGenerationTag == generationTag }

        val memoryIdsToDelete = docsToDelete.map { it.id }

        if (memoryIdsToDelete.isNotEmpty()) {
            deleteMemory(memoryIdsToDelete)
        }
    }

    override suspend fun updateMemoryMetadata(
        id: String,
        toUpdatedMemoryMetadata: (MemoryDocument) -> MemoryMetadata,
    ) {
        val documentIndex = memoryDocuments.indexOfFirst { it.id == id }
        if (documentIndex == -1) {
            // Document not found, do nothing
            return
        }

        val originalDocument = memoryDocuments[documentIndex]
        val updatedMemoryMetadata = toUpdatedMemoryMetadata(originalDocument)

        // Create the updated document based on the original and the new metadata.
        // **Adapt the fields in copy() to match your actual MemoryDocument properties
        // and how they map from MemoryMetadata.**
        val updatedDocument =
            originalDocument.copy(
                servingState =
                    updatedMemoryMetadata.servingState.map { it.name }, // Example mapping
                memoryInfoBytes =
                    updatedMemoryMetadata.toMemoryInfo().toByteArray(), // Example mapping
            )

        memoryDocuments[documentIndex] = updatedDocument
    }

    override suspend fun searchOnMemory(
        query: String?,
        queryEmbedding: EmbeddingData?,
        querySpec: TwoStepSearchQuerySpec,
    ): List<MemoryResult> {
        TODO("Not yet implemented")
    }

    override suspend fun searchOnEntity(
        query: String?,
        queryEmbedding: EmbeddingData?,
        relatedMemoryIds: List<String>,
        querySpec: TwoStepSearchQuerySpec,
    ): List<EntityResultData> {
        TODO("Not yet implemented")
    }

    override suspend fun entityTextMatchWithFilters(
        query: List<String>?,
        querySpec: EntityTextMatchQuerySpec,
    ): List<GenericDocument> {
        TODO("Not yet implemented")
    }

    override suspend fun publishEntities(entities: List<GenericDocument>) {
        TODO("Not yet implemented")
    }

    override suspend fun insertMemory(memoryWrapperDocument: MemoryWrapperDocument) {
        TODO("Not yet implemented")
    }

    override suspend fun getById(id: String): MemoryWrapperDocument? {
        TODO("Not yet implemented")
    }

    override suspend fun getByIdV2(id: String): MemoryWrapperData? {
        TODO("Not yet implemented")
    }

    override suspend fun getAll(fillEmbeddings: Boolean): List<MemoryWrapperDocument> {
        TODO("Not yet implemented")
    }
}
