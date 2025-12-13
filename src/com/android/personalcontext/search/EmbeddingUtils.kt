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

package com.android.personalcontext.search

import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType

/** The util class for embedding text. */
interface EmbeddingUtils {
  suspend fun embedText(
    taskType: EmbeddingTaskType,
    text: String,
    title: String? = null,
    isInteractive: Boolean = false,
  ): EmbeddingData?

  companion object {
    // Use the real embedding model version when it's ready.
    const val MODEL_VERSION = "test_embedding_v1"
  }
}