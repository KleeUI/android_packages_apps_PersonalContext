/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.common.rag.agent

import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentRegistration
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.common.rag.document.StorageSchemaConfig
import com.android.personalcontext.common.rag.storage.StorageAdapter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A registry for RAG infrastructure components, such as document registrations and storage
 * adapters.
 */
@Singleton
internal class RagInfraRegistry
@Inject
constructor(
  private val registrations: Set<@JvmSuppressWildcards DocumentRegistration<*>>,
  private val storageAdapterMap: Map<String, @JvmSuppressWildcards StorageAdapter>,
) {
  private val registrationMap: Map<Pair<String, DocumentType<*>>, DocumentRegistration<*>> =
    registrations.associateBy { it.namespace to it.documentType }

  /** The set of document types supported by the registry. */
  val supportedDocumentTypes: Set<DocumentType<*>> = registrations.map { it.documentType }.toSet()

  init {
    // Sanity check for registered entries.
    for (registration in registrations) {
      val storageType = registration.documentConfig.storageSchemaConfig.storageType
      require(storageAdapterMap.containsKey(storageType)) {
        "No StorageAdapter found for $storageType"
      }
    }
  }

  /**
   * Gets the document registration for a given document type and namespace.
   *
   * @param docType The document type to get the registration for.
   * @param namespace The namespace to get the registration for.
   * @return The document registration, or null if not found.
   */
  fun <T : Document<T>> getRegistration(
    docType: DocumentType<T>,
    namespace: String,
  ): DocumentRegistration<T>? {
    val registration = registrationMap[namespace to docType]
    @Suppress("UNCHECKED_CAST")
    return registration as? DocumentRegistration<T>
  }

  /**
   * Gets the document registration for a given document type and namespace, or throws if not found.
   *
   * @param docType The document type to get the registration for.
   * @param namespace The namespace to get the registration for.
   * @return The document registration.
   * @throws IllegalArgumentException if no registration is found.
   */
  fun <T : Document<T>> getRegistrationOrThrow(
    docType: DocumentType<T>,
    namespace: String,
  ): DocumentRegistration<T> =
    getRegistration(docType, namespace)
      ?: throw IllegalArgumentException(
        "No registration found for document type $docType in namespace $namespace"
      )

  /**
   * Gets the storage adapter for a given storage schema config, or throws if not found.
   *
   * @param config The storage schema config to get the storage adapter for.
   * @return The storage adapter.
   * @throws IllegalStateException if no storage adapter is found.
   */
  fun getStorageAdapterOrThrow(config: StorageSchemaConfig): StorageAdapter =
    storageAdapterMap[config.storageType]
      ?: throw IllegalStateException("No StorageAdapter found for ${config.storageType}")
}