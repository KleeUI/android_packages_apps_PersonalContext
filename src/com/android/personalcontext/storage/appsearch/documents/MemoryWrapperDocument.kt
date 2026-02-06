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

import com.android.personalcontext.common.document.Document
import com.android.personalcontext.common.document.DocumentId
import com.android.personalcontext.common.document.DocumentType

/** MemoryItem that contains MemoryDocument and list of MemoryEntityDocument */
data class MemoryWrapperDocument(
    val memoryDocument: MemoryDocument,
    val memoryEntityDocuments: List<MemoryEntityDocument> = listOf(),
    override val documentId: DocumentId<MemoryWrapperDocument> = TYPE.createId(memoryDocument.id),
) : Document<MemoryWrapperDocument> {
    fun toDebugString(): String =
        """
    MemoryWrapperDocument:
    memoryDocument: ${memoryDocument.toDebugString()}.
    memoryEntityDocuments: ${memoryEntityDocuments.map { it.toDebugString() }}.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    MemoryWrapperDocument:
    memoryDocument: ${memoryDocument.toNonPiiDebugString()}.
    memoryEntityDocuments: ${memoryEntityDocuments.map { it.toNonPiiDebugString() }}.
    """
            .trimIndent()

    /**
     * Returns a copy of the MemoryWrapperDocument with the memory entity documents' IDs sorted by
     * the order of entity IDs in the memory document.
     */
    fun withSortedEntities(): MemoryWrapperDocument {
        val orderedEntityIds = this.memoryDocument.entityIds
        if (orderedEntityIds.isNullOrEmpty()) {
            return this
        }
        val entityMap = this.memoryEntityDocuments.associateBy { it.id }
        val reorderedEntities = orderedEntityIds.mapNotNull { id -> entityMap[id] }
        return this.copy(memoryEntityDocuments = reorderedEntities)
    }

    companion object {
        val TYPE: DocumentType<MemoryWrapperDocument> =
            object :
                DocumentType<MemoryWrapperDocument>(
                    "MemoryWrapperDocument",
                    MemoryWrapperDocument::class,
                ) {}
    }
}
