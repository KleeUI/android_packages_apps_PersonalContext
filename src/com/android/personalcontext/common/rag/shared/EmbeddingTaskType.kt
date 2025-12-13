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

package com.android.personalcontext.common.rag.shared

/** Text Embedding Instruction Type. See go/cloud-next-24-text-embedding-instructions. */
enum class EmbeddingTaskType {
  RETRIEVAL_QUERY,
  RETRIEVAL_DOCUMENT,
  SEMANTIC_SIMILARITY,
  CLASSIFICATION,
  QUESTION_ANSWERING,
  FACT_VERIFICATION,
  // Plain text embedding without any prefix.
  PLAIN;

  companion object {
    /**
     * Formats [content] based on the [taskType].
     *
     * @param content the text content to format
     * @param taskType the Text Embedding task type
     * @param title the optional title of the document
     * @return the formatted text instruction.
     */
    fun formatText(taskType: EmbeddingTaskType, content: String, title: String? = null): String =
      when (taskType) {
        RETRIEVAL_QUERY -> "task: search result | query: $content"
        RETRIEVAL_DOCUMENT -> "title: ${title ?: "none"} | text: $content"
        SEMANTIC_SIMILARITY -> "task: sentence similarity | query: $content"
        CLASSIFICATION -> "task: classification | query: $content"
        QUESTION_ANSWERING -> "task: question answering | query: $content"
        FACT_VERIFICATION -> "task: fact checking | query: $content"
        PLAIN -> content
      }
  }
}