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

package com.android.personalcontext.common.document

/**
 * Provides an instance of [DocumentAccessor]. All the data that will be accessed by
 * [DocumentManager] should implement its CRUD methods.
 */
interface DocumentAccessor<T : Document<T>> {
    /** Returns the [Document] with the given id if exists. */
    suspend fun getDocument(documentId: DocumentId<T>): T?

    /**
     * Returns the [Document]s with the given [documentIds] that exist. If some ids don't exist,
     * those ids would be ignored.
     */
    suspend fun getDocuments(documentIds: List<DocumentId<T>>): List<T>

    /** Deletes the [Document] with the given id. */
    suspend fun deleteDocument(documentId: DocumentId<T>)

    /**
     * Updates the source document with the given new document. Returns the updated [Document].
     *
     * @param sourceDocument the source document to be updated.
     * @param newDocument the new document to be updated to.
     * @return the updated [Document].
     */
    suspend fun updateDocument(sourceDocument: T, newDocument: T): T =
        updateDocument(sourceDocument, newDocument, fieldsToUpdate = emptySet())

    /**
     * Updates the source document with the given partial update with fields to update in [Document]
     * and fieldsToUpdate. Returns the updated [Document].
     */
    suspend fun updateDocument(sourceDocument: T, partialUpdate: T, fieldsToUpdate: Set<String>): T

    /**
     * Indexes and commits the [Document] to the storage. If [documentView] is provided, updates and
     * indexes all fields in the [documentView]. Otherwise, updates and indexes all fields in the
     * [Document].
     */
    suspend fun commit(document: T, documentView: DocumentView = DocumentViewWithAllFields)

    /** Returns the an instance of default empty [Document] with the given [documentId]. */
    fun getDefaultDocument(documentId: DocumentId<T>): T
}
