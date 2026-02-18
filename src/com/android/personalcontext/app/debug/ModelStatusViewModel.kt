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

package com.android.personalcontext.app.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.personalcontext.aicore.ActionClassification
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.IntentClassification
import com.android.personalcontext.aicore.IntentExtraction
import com.android.personalcontext.aicore.IntentKeywordExtraction as IntentKeywordExtractionAnnotation
import com.android.personalcontext.aicore.Status
import com.android.personalcontext.aicore.TextEmbedding
import com.android.personalcontext.aicore.contextclassification.ContextClassificationRequest
import com.android.personalcontext.aicore.contextclassification.ContextClassificationResponse
import com.android.personalcontext.aicore.intentextraction.IntentExtractionRequest
import com.android.personalcontext.aicore.intentextraction.IntentExtractionResponse
import com.android.personalcontext.aicore.keywordextraction.KeywordExtractionRequest
import com.android.personalcontext.aicore.keywordextraction.KeywordExtractionResponse
import com.android.personalcontext.aicore.textembedding.TextEmbeddingRequest
import com.android.personalcontext.aicore.textembedding.TextEmbeddingResponse
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ModelStatus(val name: String, val statusCode: @Status Int)

class ModelStatusViewModel
@Inject
constructor(
    @IntentClassification
    private val intentClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>,
    @IntentExtraction
    private val intentExtractor: ApiEndpoint<IntentExtractionRequest, IntentExtractionResponse>,
    @IntentKeywordExtractionAnnotation
    private val keywordExtractor: ApiEndpoint<KeywordExtractionRequest, KeywordExtractionResponse>,
    @ActionClassification
    private val actionClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>,
    @TextEmbedding
    private val textEmbedder: ApiEndpoint<TextEmbeddingRequest, TextEmbeddingResponse>,
) : ViewModel() {

    private val _statuses = MutableStateFlow<List<ModelStatus>>(emptyList())
    val statuses: StateFlow<List<ModelStatus>> = _statuses.asStateFlow()

    init {
        fetchStatus()
    }

    fun fetchStatus() {
        viewModelScope.launch {
            val list =
                listOf(
                    ModelStatus("Intent Classification", intentClassifier.checkStatus()),
                    ModelStatus("Intent Extraction", intentExtractor.checkStatus()),
                    ModelStatus("Keyword Extraction", keywordExtractor.checkStatus()),
                    ModelStatus("Action Classification", actionClassifier.checkStatus()),
                    ModelStatus("Text Embedding", textEmbedder.checkStatus()),
                )
            _statuses.value = list
        }
    }
}
