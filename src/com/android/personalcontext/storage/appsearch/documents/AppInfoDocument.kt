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

import androidx.appsearch.annotation.Document
import androidx.appsearch.app.EmbeddingVector

/**
 * Document to save app description and their embeddings.
 *
 * They are used for embedding retrieval in non-chat app search (context info based search). see
 * go/sia_ltm_v1 for more details.
 */
@Document
data class AppInfoDocument(
    // Required field for a document class. All documents MUST have a namespace.
    @Document.Namespace val namespace: String = NAMESPACE,

    // Required field for a document class. All documents MUST have an Id.
    // Use app name as unique id.
    @Document.Id val id: String,

    // The text of app category.
    @Document.StringProperty val appCategory: List<String> = emptyList(),

    // The text of the app description.
    @Document.StringProperty val appDescription: String? = null,

    // Generated embeddings for this document's text.
    @Document.EmbeddingProperty val contentEmbeddings: List<EmbeddingVector>? = null,
) {
    companion object {
        const val NAMESPACE = "AppInfoDocument"
        const val SCHEMA_NAME = "AppInfoDocument"
    }
}
