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

package com.android.personalcontext.task.document.testing

import android.util.Log
import com.android.personalcontext.common.document.Document
import com.android.personalcontext.common.document.DocumentAccessor
import com.android.personalcontext.common.document.DocumentId
import com.android.personalcontext.common.document.DocumentView
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeDocumentAccessor @Inject internal constructor() : DocumentAccessor<FakeDocument> {
    private val documents = mutableMapOf<DocumentId<FakeDocument>, FakeDocument>()
    private val getDocumentCount = mutableMapOf<DocumentId<FakeDocument>, Int>()

    fun getDocumentCount(id: DocumentId<FakeDocument>): Int {
        return getDocumentCount.getOrDefault(id, 0)
    }

    suspend fun createDocument(document: Document<FakeDocument>): FakeDocument {
        require(document is FakeDocument) { "Document must be a FakeDocument." }
        Log.d(TAG, String.format("addDocument: %s", document))
        documents[document.documentId] = document
        return document
    }

    override suspend fun getDocument(documentId: DocumentId<FakeDocument>): FakeDocument? {
        Log.d(TAG, String.format("getDocument: %s", documentId))
        if (documents.containsKey(documentId)) {
            getDocumentCount.put(documentId, getDocumentCount.getOrDefault(documentId, 0) + 1)
        }
        return documents[documentId]
    }

    override suspend fun getDocuments(
        documentIds: List<DocumentId<FakeDocument>>
    ): List<FakeDocument> {
        Log.d(TAG, String.format("getDocuments: %s", documentIds))
        return documentIds.map { documents[it] }.filterNotNull()
    }

    override suspend fun deleteDocument(documentId: DocumentId<FakeDocument>) {
        documents.remove(documentId)
    }

    override suspend fun updateDocument(
        sourceDocument: FakeDocument,
        partialUpdate: FakeDocument,
        fieldsToUpdate: Set<String>,
    ): FakeDocument {
        Log.d(
            TAG,
            String.format(
                "updateDocument: %s, %s, %s",
                sourceDocument,
                partialUpdate,
                fieldsToUpdate,
            ),
        )
        require(sourceDocument is FakeDocument && partialUpdate is FakeDocument) {
            "Document must be a FakeDocument."
        }
        if (fieldsToUpdate.isEmpty()) {
            return partialUpdate
        } else if (fieldsToUpdate == setOf(CONTENT_FIELD)) {
            return sourceDocument.copy(content = partialUpdate.content)
        }

        throw IllegalArgumentException("Unsupported field to update: $fieldsToUpdate")
    }

    override suspend fun commit(document: FakeDocument, documentView: DocumentView) {
        Log.d(TAG, String.format("commit: %s", document))
        documents.put(document.documentId, document)
    }

    override fun getDefaultDocument(documentId: DocumentId<FakeDocument>): FakeDocument =
        FakeDocument(id = documentId.id, content = "")

    companion object {
        private const val TAG = "FakeDocumentAccessor"
        const val CONTENT_FIELD = "content"
    }
}
