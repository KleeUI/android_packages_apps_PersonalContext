/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.common.rag.agent

import android.util.Log
import com.android.personalcontext.common.utils.CoroutineSequence
import com.android.personalcontext.common.utils.sequenceAsync
import com.android.personalcontext.dagger.BackgroundExecutor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class EventDispatcherImpl
@Inject
internal constructor(
  private val listeners: Set<@JvmSuppressWildcards EventListener>,
  @BackgroundExecutor private val backgroundScope: CoroutineScope,
) : EventDispatcher {
  private val asyncEventListeners = listeners.filterIsInstance<AsyncEventListener>()
  private val syncEventListeners = listeners.filterIsInstance<SyncEventListener>()
  private val coroutineSequences = asyncEventListeners.associateWith { CoroutineSequence() }

  init {
    val unsupportedListeners =
      listeners.filterNot { it is AsyncEventListener || it is SyncEventListener }
    if (unsupportedListeners.isNotEmpty()) {
      val classes = unsupportedListeners.joinToString { it::class.java.simpleName }
      throw IllegalArgumentException("Unsupported listener types: $classes")
    }
  }

  override suspend fun dispatch(event: RagEvent) {
    for (listener in asyncEventListeners) {
      val coroutineSequence =
        coroutineSequences[listener]
          ?: throw IllegalStateException("CoroutineSequence not found for AsyncEventListener")
      val unused =
        backgroundScope.sequenceAsync(coroutineSequence) {
          try {
            processEvent(listener, event)
          } catch (e: Exception) {
            Log.w(TAG, "Failed to process event (async): $event", e)
          }
        }
    }

    if (syncEventListeners.isNotEmpty()) {
      coroutineScope {
        for (listener in syncEventListeners) {
          launch {
            try {
              processEvent(listener, event)
            } catch (e: Exception) {
              Log.w(TAG, "Failed to process event (sync): $event", e)
            }
          }
        }
      }
    }
  }

  private suspend fun processEvent(listener: EventListener, event: RagEvent) {
    when (event) {
      is RetrieveStartEvent -> listener.onRetrieveStart(event)
      is RetrieveEndEvent -> listener.onRetrieveEnd(event)
      is SearchStartEvent -> listener.onSearchStart(event)
      is SearchEndEvent -> listener.onSearchEnd(event)
      is RefinementStartEvent -> listener.onRefinementStart(event)
      is RefinementEndEvent -> listener.onRefinementEnd(event)
      is RefinementStepStartEvent -> listener.onRefinementStepStart(event)
      is RefinementStepEndEvent -> listener.onRefinementStepEnd(event)
      is GenerateQueryEmbeddingStartEvent -> listener.onGenerateQueryEmbeddingStart(event)
      is GenerateQueryEmbeddingEndEvent -> listener.onGenerateQueryEmbeddingEnd(event)
    }
  }

  private companion object {
    const val TAG = "EventDispatcherImpl"
  }
}