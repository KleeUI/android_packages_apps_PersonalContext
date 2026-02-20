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

/** A interface for managing the document data. */
interface CachedDocumentManager {

    /**
     * Adds one and only one mutable document to the cache which will eventually be written to the
     * storage system. If the document already exists in the storage system, it will just be added
     * to the cache and mark it as writable and later be committed.
     *
     * @param id The id of the document to open.
     * @param documentView The document view of the document. If not null, the fields in the
     *   [DocumentView] will be updated to the storage system.
     */
    suspend fun <T : Document<T>> openDocument(
        id: DocumentId<T>,
        documentView: DocumentView = DocumentViewWithAllFields,
    )

    /**
     * Returns the immutable documents.
     *
     * @param ids The ids of the documents to get.
     * @return The immutable documents.
     */
    suspend fun <T : Document<T>> getImmutableDocuments(ids: List<DocumentId<T>>): List<T>

    /**
     * Returns the writable document. Only one document is allowed to be mutated at a time.
     *
     * @return The writable document.
     */
    suspend fun <T : Document<T>> getMutatingDocument(): T?

    /**
     * Updates the writable document. The assumption is that the document is already created before
     * calling this method.
     *
     * @param documentToUpdate The document that contains the updated fields.
     */
    suspend fun <T : Document<T>> updateDocument(documentWithUpdates: T)

    /**
     * Updates the writable document with the given fields. The assumption is that the document is
     * already created before calling this method.
     *
     * This method will update the document with the given fields. The fields are specified as a
     * list of field names, for example:
     * ```
     * val fields = listOf("name", "description")
     * ```
     *
     * @param partialUpdate The document that contains the updated fields.
     * @param fieldsToUpdate The fields to update.
     */
    suspend fun <T : Document<T>> updateDocument(partialUpdate: T, fieldsToUpdate: Set<String>)

    /**
     * Updates the writable documents with the given fields. Note: only call this method if you are
     * not updating the documents inside DAG infra as we are still migrating the DocumentManager
     * usage in DAG infra. Once the migration is done, this method will be used within DAG infra as
     * well. And for this reason, we are not using any cache for this method. All the updates will
     * go immediately to the storage system with commit.
     *
     * This method will update the documents with the given fields. The fields are specified as a
     * list of field names, for example:
     * ```
     * val fields = listOf("name", "description")
     * ```
     *
     * @param ids The ids of the documents to update.
     * @param partialUpdates The documents that contains the updated fields.
     * @param fieldsToUpdate The fields to update.
     */
    suspend fun <T : Document<T>> updateDocumentsWithImmediateCommit(
        ids: List<DocumentId<T>>,
        partialUpdates: List<T>,
        fieldsToUpdate: Set<String>,
    )

    /** Commits the writable document to the storage system. */
    suspend fun commit()

    /** Adds the document to the cache. */
    suspend fun <T : Document<T>> addToCache(document: Document<T>)
}
