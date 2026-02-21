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

import android.os.Trace
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Provider
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A class that manages the document data.
 *
 * This class is responsible for managing the runtime documents for the storage system. It is used
 * to cache the entities if fetched from the storage system.
 *
 * Note: The cached data in the DocumentManager needs to be explicit write to the storage system,
 * which currently is done by [TaskRunner].
 */
class CachedDocumentManagerImpl
@Inject
internal constructor(
    private val documentAccessorMap:
        Map<Class<*>, @JvmSuppressWildcards Provider<DocumentAccessor<*>>>
) : CachedDocumentManager {
    // All the readonly documents that are currently in the cache.
    private val cachedImmutableDocuments: MutableMap<DocumentId<*>, Document<*>> =
        ConcurrentHashMap<DocumentId<*>, Document<*>>()
    // Only one document is allowed to be mutated at a time.
    private var mutatingDocument: Document<*>? = null
    // The document view of the current document.
    private var currentDocumentView: DocumentView = DocumentViewWithAllFields
    // Whether has pending updates, including full update and partial update.
    private var hasPendingUpdates: Boolean = false

    private val mutex = Mutex()

    /**
     * Adds one and only one mutable document to the cache which will eventually be written to the
     * storage system. If the document already exists in the storage system, it will just be added
     * to the cache and mark it as writable and later be committed.
     */
    override suspend fun <T : Document<T>> openDocument(
        id: DocumentId<T>,
        documentView: DocumentView,
    ) {
        val accessor = getDocumentAccessor(id.documentType.kClass.java)
        currentDocumentView = documentView

        if (mutatingDocument != null) {
            Log.e(TAG, "openDocument: mutatingDocument is already created which should not happen.")
            return
        }

        var document = accessor.getDocument(id)
        if (document != null) {
            Log.i(
                TAG,
                String.format("openDocument: id: %s, document already exists in storage.", id),
            )
            mutatingDocument = document
            return
        }

        // If the document is not found in the storage system, create a default document and put it
        // in
        // the cache. This document will later be written to the storage system.
        document = accessor.getDefaultDocument(id)
        Log.i(TAG, String.format("openDocument: id: %s, document: %s", id, document))
        mutatingDocument = document
    }

    /**
     * Returns the immutable documents.
     *
     * @param ids The ids of the documents to get.
     * @return The immutable documents.
     */
    override suspend fun <T : Document<T>> getImmutableDocuments(
        ids: List<DocumentId<T>>
    ): List<T> = ids.mapNotNull { getDocument(it) }

    /**
     * Returns the writable document. Only one document is allowed to be mutated at a time.
     *
     * @return The writable document.
     */
    @Suppress("UNCHECKED_CAST")
    override suspend fun <T : Document<T>> getMutatingDocument(): T? = mutatingDocument as? T

    /**
     * Updates the writable document. The assumption is that the document is already created before
     * calling this method.
     *
     * @param documentToUpdate The document that contains the updated fields.
     */
    override suspend fun <T : Document<T>> updateDocument(documentWithUpdates: T) {
        val accessor = getDocumentAccessor(documentWithUpdates::class.java)

        mutex.withLock {
            @Suppress("UNCHECKED_CAST") val documentToUpdate = mutatingDocument as? T
            if (documentToUpdate == null) {
                Log.e(TAG, "updateDocument: documentToUpdate is null")
                return
            }
            hasPendingUpdates = true
            val updatedDocument = accessor.updateDocument(documentToUpdate, documentWithUpdates)
            mutatingDocument = updatedDocument
            Log.i(
                TAG,
                String.format(
                    "updateDocument: id: %s, documentWithUpdates: %s",
                    documentToUpdate.documentId,
                    documentWithUpdates,
                ),
            )
        }
    }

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
    override suspend fun <T : Document<T>> updateDocument(
        partialUpdate: T,
        fieldsToUpdate: Set<String>,
    ) {
        val accessor = getDocumentAccessor(partialUpdate::class.java)

        // Make sure updated fields are all in the document view.
        if (currentDocumentView !is DocumentViewWithAllFields) {
            require(currentDocumentView.fields.containsAll(fieldsToUpdate)) {
                "Document view does not contain all fields to update." +
                    "Fields in document view: ${currentDocumentView.fields}," +
                    "fields to update: $fieldsToUpdate."
            }
        }

        mutex.withLock {
            @Suppress("UNCHECKED_CAST") val documentToUpdate = mutatingDocument as? T
            if (documentToUpdate == null) {
                Log.e(TAG, "updateDocument: documentToUpdate is null")
                return
            }
            if (fieldsToUpdate.isNotEmpty()) {
                val updatedDocument =
                    accessor.updateDocument(documentToUpdate, partialUpdate, fieldsToUpdate)
                mutatingDocument = updatedDocument
                hasPendingUpdates = true
            }
            Log.i(
                TAG,
                String.format(
                    "partial updateDocument: id: %s, partialUpdate: %s, fieldsToUpdate: %s",
                    documentToUpdate.documentId,
                    partialUpdate,
                    fieldsToUpdate,
                ),
            )
        }
    }

    override suspend fun <T : Document<T>> updateDocumentsWithImmediateCommit(
        ids: List<DocumentId<T>>,
        partialUpdates: List<T>,
        fieldsToUpdate: Set<String>,
    ) {
        mutex.withLock {
            val accessor = getDocumentAccessor(partialUpdates[0]::class.java)
            for (index in ids.indices) {
                val sourceDocument =
                    accessor.getDocument(ids[index]) ?: accessor.getDefaultDocument(ids[index])
                accessor.commit(
                    accessor.updateDocument(sourceDocument, partialUpdates[index], fieldsToUpdate),
                    DocumentViewWithAllFields,
                )
            }
        }
    }

    override suspend fun commit() {
        val documentToCommit = mutatingDocument ?: return

        val traceLabel = "commit ${documentToCommit.documentId.documentType.kClass.java.name}"
        val traceCoockie = Random.nextInt()
        Trace.beginAsyncSection(traceLabel, traceCoockie)

        val accessor = getDocumentAccessor(documentToCommit.documentId.documentType.kClass.java)
        if (hasPendingUpdates) {
            commitInternal(accessor, documentToCommit)
        }

        Trace.endAsyncSection(traceLabel, traceCoockie)
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Document<T>> commitInternal(
        accessor: DocumentAccessor<T>,
        document: Document<*>,
    ) {
        accessor.commit(document as T, currentDocumentView)
    }

    override suspend fun <T : Document<T>> addToCache(document: Document<T>) {
        cachedImmutableDocuments[document.documentId] = document
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Document<T>> getDocument(id: DocumentId<T>): T? {
        // First check if the document is the mutating document, if so just return that document.
        if (mutatingDocument?.documentId == id) {
            return mutatingDocument as? T
        }
        val accessor = getDocumentAccessor(id.documentType.kClass.java)

        return if (cachedImmutableDocuments[id] != null) {
            cachedImmutableDocuments[id] as? T
        } else {
            val document = accessor.getDocument(id)
            if (document != null) {
                cachedImmutableDocuments[id] = document
                document as? T
            } else {
                null
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Document<T>> getDocumentAccessor(clazz: Class<out T>): DocumentAccessor<T> =
        requireNotNull(documentAccessorMap.get(clazz)?.get() as DocumentAccessor<T>) {
            "No document accessor found for $clazz"
        }

    private companion object {
        private const val TAG = "CachedDocumentManagerImpl"
    }
}
