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

package com.android.personalcontext.app.debug.memorygeneration

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.personalcontext.memorygeneration.annotators.AnnotatorStats
import com.android.personalcontext.memorygeneration.annotators.syncer.DataSyncer
import com.android.personalcontext.storage.config.DataSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class MemoryGenerationViewModel @Inject internal constructor(private val dataSyncer: DataSyncer) :
    ViewModel() {

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState = _syncState.asStateFlow()

    internal fun processL0Data() {
        viewModelScope.launch {
            _syncState.value = SyncState.Loading
            Log.i(TAG, "Starting MG...")

            val result = runCatching {
                dataSyncer.syncL0Data(listOf(DataSource.MESSAGE, DataSource.EMAIL))
            }

            result
                .onSuccess { (_, statsFromSyncer) ->
                    _syncState.value = SyncState.Success(statsFromSyncer)

                    Log.i(TAG, "Stats from syncer: $statsFromSyncer")
                    Log.i(TAG, "Finished MG.")
                }
                .onFailure { exception ->
                    val errorMessage = exception.message ?: "Unknown Error"

                    _syncState.value = SyncState.Error(errorMessage)

                    Log.e(TAG, "MG Failed", exception)
                }
        }
    }

    companion object {
        const val TAG = "MemoryGenerationViewModel"
    }
}

sealed class SyncState {
    data object Idle : SyncState()

    data object Loading : SyncState()

    data class Success(val stats: AnnotatorStats) : SyncState()

    data class Error(val message: String) : SyncState()
}
