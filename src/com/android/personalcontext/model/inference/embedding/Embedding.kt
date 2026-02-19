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

package com.android.personalcontext.model.inference.embedding

import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.TextEmbedding
import com.android.personalcontext.aicore.textembedding.OverrideRequestKind
import com.android.personalcontext.aicore.textembedding.TextEmbeddingMessage
import com.android.personalcontext.aicore.textembedding.TextEmbeddingRequest
import com.android.personalcontext.aicore.textembedding.TextEmbeddingResponse
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.proto.EmbedProto.EmbedRequest
import com.android.personalcontext.model.proto.EmbedProto.EmbedResponse
import com.android.personalcontext.model.proto.EmbedProto.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Embedding
@Inject
constructor(
    @TextEmbedding
    private val textEmbedder: ApiEndpoint<TextEmbeddingRequest, TextEmbeddingResponse>
) : GenericModelInferenceRunner {

    override suspend fun download() {
        textEmbedder.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "textEmbedder download progress=$status")
            } else {
                Log.i(TAG, "textEmbedder download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            textEmbedder.warmup()
            Log.i(TAG, "textEmbedder warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "textEmbedder warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? {
        return textEmbedder.getBaseModelName()
    }

    override suspend fun checkStatus(): Int {
        return textEmbedder.checkStatus()
    }

    suspend fun runInference(
        request: EmbedRequest,
        @OverrideRequestKind requestKind: Int,
    ): EmbedResponse {
        val featureStatus = textEmbedder.checkStatus()
        Log.d(TAG, "textEmbedder featureStatus=$featureStatus")

        val textEmbeddingRequest =
            TextEmbeddingRequest(
                request.inputTextList.map { TextEmbeddingMessage(it) },
                requestKind,
            )
        val rawResult = textEmbedder.runInference(textEmbeddingRequest)
        Log.d(TAG, "textEmbedder raw response=$rawResult")

        return postprocess(rawResult)
    }

    // embedding/ModelAdapterImplV1
    suspend fun postprocess(rawModelOutput: TextEmbeddingResponse?): EmbedResponse {
        return EmbedResponse.newBuilder()
            .addAllEmbeddingResponse(
                rawModelOutput?.results?.map { entry ->
                    Response.newBuilder().addAllEmbedding(entry.embedding.toList()).build()
                }
            )
            .build()
    }

    private companion object {
        const val TAG = "Embedding"
    }
}
