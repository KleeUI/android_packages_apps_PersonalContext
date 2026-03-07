/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.personalcontext.common.rag.document

/**
 * The interface that client used to register the document / document config to RAG inra.
 *
 * RAG lib will inject Set<@JvmSuppressWildcards DocumentRegistration> as all the registered
 * document types.
 *
 * Clients could use @Provides @IntoSet to provide the DocumentRegistration.
 */
class DocumentRegistration<T : Document<T>>(
  val namespace: String,
  val documentType: DocumentType<T>,
  val documentConfig: DocumentConfig<T>,
) {
  // Manually implement equals and hashCode based on stable identifiers
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is DocumentRegistration<*>) return false

    // Two registrations are the same if they are for the same
    // document type in the same namespace.
    return namespace == other.namespace && documentType == other.documentType
  }

  override fun hashCode(): Int {
    // Use only the stable properties for the hash code.
    return java.util.Objects.hash(namespace, documentType)
  }
}