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

package com.android.personalcontext.task.document

import android.util.Log
import com.android.personalcontext.common.document.DocumentAccessor
import com.android.personalcontext.common.document.DocumentId
import com.android.personalcontext.common.document.DocumentView
import com.android.personalcontext.storage.appsearch.MemoryAppSearchManager
import com.android.personalcontext.storage.common.MemoryConverter.toDocument
import com.android.personalcontext.storage.common.MemoryData
import com.android.personalcontext.storage.common.MemoryWrapperData
import javax.inject.Inject

/** Accessor for Memory data wrapper. */
class MemoryWrapperDataAccessor
@Inject
internal constructor(private val memoryAppSearchManager: MemoryAppSearchManager) :
    DocumentAccessor<MemoryWrapperData> {
    override suspend fun getDocument(
        documentId: DocumentId<MemoryWrapperData>
    ): MemoryWrapperData? {
        Log.i(TAG, String.format("getDocument: %s", documentId))
        return memoryAppSearchManager.getByIdV2(documentId.id)
    }

    override suspend fun getDocuments(
        documentIds: List<DocumentId<MemoryWrapperData>>
    ): List<MemoryWrapperData> {
        Log.i(TAG, String.format("getDocuments: %s", documentIds))
        return TODO()
    }

    override suspend fun deleteDocument(documentId: DocumentId<MemoryWrapperData>) {
        Log.i(TAG, String.format("deleteDocument: %s", documentId))
        return TODO()
    }

    // MemoryWrapperData only supports full update.
    override suspend fun updateDocument(
        sourceDocument: MemoryWrapperData,
        partialUpdate: MemoryWrapperData,
        fieldsToUpdate: Set<String>,
    ): MemoryWrapperData {
        Log.i(TAG, String.format("updateDocument: %s, %s", sourceDocument, partialUpdate))
        require(partialUpdate is MemoryWrapperData) { "Document must be a MemoryWrapperData." }
        return partialUpdate
    }

    override suspend fun commit(document: MemoryWrapperData, documentView: DocumentView) {
        Log.i(TAG, String.format("commit: %s", document))
        require(document is MemoryWrapperData)
        // TODO(b/490341521): Add Indexing. PSI Call the index manager here, which eventually calls
        // this method, we're bypassing for now.
        memoryAppSearchManager.insertMemory(document.toDocument())
    }

    override fun getDefaultDocument(documentId: DocumentId<MemoryWrapperData>): MemoryWrapperData =
        MemoryWrapperData(memoryData = MemoryData(id = documentId.id))

    private companion object {
        const val TAG = "MemoryWrapperDataAccessor"
    }
}
