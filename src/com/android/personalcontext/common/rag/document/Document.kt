/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.personalcontext.common.rag.document

import kotlin.reflect.KClass

/**
 * The "Type" for a Document. It links a stable 'name' to the compile-time type 'T'. This is a
 * stable key for in-memory collections.
 *
 * Define a new type of document by extending this class:
 * ```
 *   val MyDocumentType = object : DocumentType<MyDocument>(name = "MyDocument", kClass = MyDocument::class)
 * ```
 */
abstract class DocumentType<T : Document<T>>(val name: String, val kClass: KClass<T>) {
    fun createId(id: String, namespace: String = ""): DocumentId<T> {
        return DocumentId(id = id, documentType = this, namespace = namespace)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DocumentType<*>) return false
        return this.name == other.name
    }

    override fun hashCode(): Int = name.hashCode()

    override fun toString(): String = name
}

/**
 * The generic, runtime identifier for a specific document. This is a stable key for in-memory
 * collections
 */
class DocumentId<T : Document<T>>(
    val id: String,
    val documentType: DocumentType<T>, // The generic "Type Token"
    val namespace: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DocumentId<*>) return false
        return id == other.id &&
            documentType.name == other.documentType.name &&
            namespace == other.namespace
    }

    override fun hashCode(): Int = java.util.Objects.hash(id, documentType.name, namespace)

    override fun toString(): String {
        return "DocumentId(id=$id, type=${documentType.name}, namespace=$namespace)"
    }
}

/** The base interface for all documents. */
interface Document<T : Document<T>> {
    val documentId: DocumentId<T>
}
