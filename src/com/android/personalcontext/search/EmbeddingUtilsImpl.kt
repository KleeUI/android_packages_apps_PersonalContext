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

import android.content.Context
import android.util.Log
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.common.rag.shared.EmbeddingTaskType
import com.google.android.apps.aicore.client.api.AiCoreClient
import com.google.android.apps.aicore.client.api.AiCoreClientOptions
import com.google.android.apps.aicore.client.api.AiFeature
import com.google.android.apps.aicore.client.api.textembedding.TextEmbeddingMessage
import com.google.android.apps.aicore.client.api.textembedding.TextEmbeddingRequest
import com.google.android.apps.aicore.client.api.textembedding.TextEmbeddingService
import com.google.android.apps.aicore.client.api.textembedding.TextEmbeddingServiceOptions
import com.google.common.collect.ImmutableList
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

/** The util class for embedding text. */
@Singleton
class EmbeddingUtilsImpl @Inject constructor(@ApplicationContext private val context: Context) :
    EmbeddingUtils {

    private val deferred = CompletableDeferred<Pair<TextEmbeddingService, String>>()

    init {
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            try {
                val clientOptions = AiCoreClientOptions.builder(context).build()
                val client = AiCoreClient.create(clientOptions)
                val features = client.listFeatures().await()
                val feature = features.find { it.type == AiFeature.Type.TEXT_EMBEDDING }

                if (feature == null) {
                    val e = IllegalStateException("Text embedding feature not found")
                    Log.e(TAG, "Failed to initialize TextEmbeddingService", e)
                    deferred.completeExceptionally(e)
                    return@launch
                }
                val serviceOptions =
                    TextEmbeddingServiceOptions.builder(client).setFeature(feature).build()
                val service = TextEmbeddingService.create(serviceOptions)
                deferred.complete(service to feature.name)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize TextEmbeddingService", e)
                deferred.completeExceptionally(e)
            }
        }
    }

    override suspend fun embedText(
        taskType: EmbeddingTaskType,
        text: String,
        title: String?,
        isInteractive: Boolean,
    ): EmbeddingData? {
        try {
            val (service, modelName) = deferred.await()
            val request =
                TextEmbeddingRequest.builder(ImmutableList.of(TextEmbeddingMessage.create(text)))
                    .build()
            val result = service.runInference(request).await()
            for (entry in result.responses) {
                return EmbeddingData(entry.embedding.toList(), modelName)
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
