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

package com.android.personalcontext.app.debug

import android.util.Log
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.SearchSpec
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.personalcontext.app.debug.sampledata.HotelSampleData
import com.android.personalcontext.app.debug.sampledata.TransportationSampleData
import com.android.personalcontext.search.MemorySearchAgent
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.QuerySearchInfo
import com.android.personalcontext.storage.appsearch.AppSearchSessionProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

@HiltViewModel
class EntityDebugViewModel
@Inject
internal constructor(
    private val appSearchSessionProvider: AppSearchSessionProvider,
    private val memorySearchAgent: MemorySearchAgent,
) : ViewModel() {
    private val _entities = MutableStateFlow<List<String>>(emptyList())
    val entities = _entities.asStateFlow()

    fun readEntities(query: String = "") {
        viewModelScope.launch { readEntitiesFromAppSearch(query) }
    }

    fun search(query: String = "") {
        viewModelScope.launch { searchMemories(query) }
    }

    fun publishEntities() {
        val entities = listOf(TransportationSampleData.transportation, HotelSampleData.hotel)
        viewModelScope.launch { publishEntitiesToAppSearch(entities) }
    }

    private suspend fun readEntitiesFromAppSearch(query: String) {
        val globalSearchSession = appSearchSessionProvider.getGlobalSearchSession()
        val searchSpec =
            SearchSpec.Builder()
                .setRankingStrategy(SearchSpec.RANKING_STRATEGY_RELEVANCE_SCORE)
                .setResultCountPerPage(100)
                .addFilterNamespaces("ANDROID_CONTEXT_ENGINE")
                .build()
        val searchResults = globalSearchSession.search(query, searchSpec)
        val results = searchResults.nextPageAsync.await()
        _entities.value = results.map { it.genericDocument.toString() }
        Log.i("EntityDebugViewModel", "Found ${results?.size} entities")
        Log.i("EntityDebugViewModel", "Entities: ${results.map { it.genericDocument.toString() }}")
    }

    private suspend fun searchMemories(query: String) {
        val response =
            memorySearchAgent.search(
                MemorySearchRequest(querySearchInfo = QuerySearchInfo(query = query))
            )
        _entities.value = response.results.map { it.resultText ?: "[empty result]" }
    }

    private suspend fun publishEntitiesToAppSearch(entities: List<Any>) {
        val appSearchSession = appSearchSessionProvider.getAppSearchSession()
        val putDocumentsRequestBuilder = PutDocumentsRequest.Builder()
        for (entity in entities) {
            putDocumentsRequestBuilder.addDocuments(entity)
        }
        appSearchSession.putAsync(putDocumentsRequestBuilder.build()).await()
    }

    companion object {
        const val TAG = "EntityDebugViewModel"
    }
}
