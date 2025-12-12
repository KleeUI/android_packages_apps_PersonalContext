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
package com.android.personalcontext.search

import android.service.personalcontext.hint.CapturedText;
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage

/** Search Agent. */
interface MemorySearchAgent {
  /**
   * Retrieves memory entities. May fetch data from L1 memory and/or ephemeral memory based on the
   * search config.
   *
   * Using the incoming query to perform text and embedding matching to find the most relevant data.
   * Also apply post-filtering and recency-based reranking to get the most accurate result. Details
   * see [MemorySearchRequest].
   */
  suspend fun search(request: MemorySearchRequest): MemorySearchResponse

  /**
   * Post processes the memory results. Only triggered when the mini RG is skipped by MR on
   * chat-apps.
   *
   * @param request the post process memory results request.
   * @param entityResultRelatedInfos the entity result related infos before post processing.
   * @return the search response after post processing.
   */
  suspend fun postProcessMemoryResults(
    request: PostProcessMemoryResultsRequest,
    entityResultRelatedInfos: List<EntityResultRelatedInfo>,
  ): MemorySearchResponse

  /**
   * Checks if the same Ephemeral view node text has been processed.
   *
   * This is used in Ephemeral Memory Capturing to avoid processing the same view node text multiple
   * times.
   *
   * @param capturedText the captured text of the view node.
   * @return true if the view node has been processed, false otherwise.
   */
  suspend fun checkIfEphemeralCapturedTextProcessed(capturedText: CapturedText): Boolean

  /**
   * Checks if the same Ephemeral chat message has been processed.
   *
   * This is used in Ephemeral Memory Capturing to avoid processing the same chat message.
   *
   * @param chatMessage the captured chat message.
   * @return true if the view node has been processed, false otherwise.
   */
  suspend fun checkIfEphemeralChatMessageProcessed(chatMessage: ChatMessage): Boolean

  /**
   * Warm up by init AppSearchSessions. These sessions only needs to init once per app lifecycle.
   * Already catch exceptions internally.
   */
  suspend fun warmUp()
}