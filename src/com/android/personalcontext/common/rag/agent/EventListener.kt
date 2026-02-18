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

/** A listener interface to monitor the execution of DocumentRetriever. */
interface EventListener {
  /** Called at the beginning of [DocumentRetriever.retrieve]. */
  suspend fun onRetrieveStart(event: RetrieveStartEvent) {}

  /** Called at the end of [DocumentRetriever.retrieve]. */
  suspend fun onRetrieveEnd(event: RetrieveEndEvent) {}

  /** Called at the beginning of [DocumentRetriever.generateQueryEmbedding]. */
  suspend fun onGenerateQueryEmbeddingStart(event: GenerateQueryEmbeddingStartEvent) {}

  /** Called at the end of [DocumentRetriever.generateQueryEmbedding]. */
  suspend fun onGenerateQueryEmbeddingEnd(event: GenerateQueryEmbeddingEndEvent) {}

  /** Called at the beginning of [DocumentRetriever.search]. */
  suspend fun onSearchStart(event: SearchStartEvent) {}

  /** Called at the end of [DocumentRetriever.search]. */
  suspend fun onSearchEnd(event: SearchEndEvent) {}

  /** Called at the beginning of [DocumentRetriever.refineScoredDocuments]. */
  suspend fun onRefinementStart(event: RefinementStartEvent) {}

  /** Called at the end of [DocumentRetriever.refineScoredDocuments]. */
  suspend fun onRefinementEnd(event: RefinementEndEvent) {}

  /**
   * Called at the beginning of each refinement step in [DocumentRetriever.refineScoredDocuments].
   */
  suspend fun onRefinementStepStart(event: RefinementStepStartEvent) {}

  /** Called at the end of each refinement step in [DocumentRetriever.refineScoredDocuments]. */
  suspend fun onRefinementStepEnd(event: RefinementStepEndEvent) {}
}

/** Interface for asynchronous event listeners. */
interface AsyncEventListener : EventListener

/** Interface for synchronous event listeners. */
interface SyncEventListener : EventListener