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

package com.android.personalcontext.storage.appsearch

import androidx.annotation.VisibleForTesting
import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType
import com.android.personalcontext.search.EmbeddingUtils
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemoryIndexManagerImpl
@Inject
constructor(
    private val embeddingUtils: EmbeddingUtils,
    private val memoryAppSearchManager: MemoryAppSearchManager,
) : MemoryIndexManager {

    override suspend fun indexMemory(genericDocument: GenericDocument) {
        val convertedDocument = generateEmbedding(genericDocument)
        memoryAppSearchManager.publishEntities(listOf(convertedDocument))
    }

    @VisibleForTesting
    suspend fun generateEmbedding(document: GenericDocument): GenericDocument {
        val builder = GenericDocument.Builder<GenericDocument.Builder<*>>(document)

        // TODO(b/468324765): Chunk contextSnippets to generate embeddings

        val summary = document.getPropertyString(PROP_SUMMARY)
        if (!summary.isNullOrEmpty()) {
            embeddingUtils.embedText(EmbeddingTaskType.RETRIEVAL_DOCUMENT, summary)?.let { emb ->
                builder.setPropertyEmbedding(PROP_SUMMARY_EMBEDDING, emb.toEmbeddingVector())
            }
        }
        // TODO(b/469330580): This loop only processes properties that are already present in the
        //  original document. If a "PropertyMetadata" document is not created in the original
        //  document, the embedding for the content it refers to will not be generated.
        for (propName in document.propertyNames) {
            val propValue = document.getProperty(propName)
            if (propValue is GenericDocument) {
                var converted = generateEmbedding(propValue)
                if (propValue.schemaType == "PropertyMetadata") {
                    val contentPropName = propValue.id
                    val contentValue = document.getPropertyString(contentPropName)
                    if (!contentValue.isNullOrEmpty()) {
                        embeddingUtils
                            .embedText(EmbeddingTaskType.RETRIEVAL_DOCUMENT, contentValue)
                            ?.let { emb ->
                                converted =
                                    GenericDocument.Builder<GenericDocument.Builder<*>>(converted)
                                        .setPropertyEmbedding(
                                            "contentEmbedding",
                                            emb.toEmbeddingVector(),
                                        )
                                        .build()
                            }
                    }
                }
                builder.setPropertyDocument(propName, converted)
            } else if (
                propValue is Array<*> && propValue.isNotEmpty() && propValue[0] is GenericDocument
            ) {
                val convertedList =
                    (propValue as Array<GenericDocument>)
                        .map { generateEmbedding(it) }
                        .toTypedArray()
                builder.setPropertyDocument(propName, *convertedList)
            }
        }

        return builder.build()
    }

    private companion object {
        private const val TAG = "MemoryIndexManager"
        private const val PROP_CONTEXT_SNIPPETS = "contextSnippets"
        private const val PROP_CONTEXT_EMBEDDINGS = "contextEmbeddings"
        private const val PROP_SUMMARY = "summary"
        private const val PROP_SUMMARY_EMBEDDING = "summaryEmbedding"
    }
}
