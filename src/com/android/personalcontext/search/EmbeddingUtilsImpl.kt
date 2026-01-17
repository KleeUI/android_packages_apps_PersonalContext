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

import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.TextEmbedding
import com.android.personalcontext.aicore.textembedding.OverrideRequestKind
import com.android.personalcontext.aicore.textembedding.TextEmbeddingMessage
import com.android.personalcontext.aicore.textembedding.TextEmbeddingRequest
import com.android.personalcontext.aicore.textembedding.TextEmbeddingResponse
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType
import javax.inject.Inject
import javax.inject.Singleton

/** The util class for embedding text. */
@Singleton
class EmbeddingUtilsImpl
@Inject
constructor(
    @TextEmbedding
    private val textEmbedder: ApiEndpoint<TextEmbeddingRequest, TextEmbeddingResponse>
) : EmbeddingUtils {

    override suspend fun embedText(
        taskType: EmbeddingTaskType,
        text: String,
        title: String?,
        isInteractive: Boolean,
    ): EmbeddingData? {
        try {
            val overrideRequestKind =
                if (isInteractive) {
                    OverrideRequestKind.INTERACTIVE
                } else {
                    OverrideRequestKind.NON_INTERACTIVE
                }
            val request =
                TextEmbeddingRequest(listOf(TextEmbeddingMessage(text)), overrideRequestKind)
            val result = textEmbedder.runInference(request) ?: return null
            for (entry in result.results) {
                return EmbeddingData(
                    entry.embedding.toList(),
                    textEmbedder.getBaseModelName() ?: EmbeddingUtils.MODEL_VERSION,
                )
            }
            return null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run inference", e)
            return null
        }
    }

    companion object {
        private const val TAG = "EmbeddingUtils"
    }
}
