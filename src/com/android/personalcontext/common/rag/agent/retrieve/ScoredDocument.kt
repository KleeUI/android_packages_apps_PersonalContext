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

package com.android.personalcontext.common.rag.agent.retrieve

import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentId

/**
 * A document with a score and additional information about the match. This will be used as the
 * intermediate result and the final output of the [DocumentRetriever].
 *
 * @param document The document.
 * @param score The overall score of the document.
 * @param textMatchScore The score of the text match.
 * @param embeddingMatchScores The scores of the embedding match for multiple embedding inputs.
 * @param extraInfo An attribute store for storing any additional information about the document.
 */
data class ScoredDocument<T : Document<T>>(
    val document: T,
    val score: Double,
    val textMatchScore: Double? = null,
    val embeddingMatchScores: List<Double>? = null,
    val extraInfo: AttributeStore = AttributeStore(),
) {
    val documentId: DocumentId<T>
        get() = document.documentId

    fun getEmbeddingMatchScore(): Double = embeddingMatchScores?.maxOrNull() ?: 0.0

    fun toSimpleString(): String =
    "ScoredDocument(document_id=${document.documentId.id}, type=${document.documentId.documentType.name})"
}
