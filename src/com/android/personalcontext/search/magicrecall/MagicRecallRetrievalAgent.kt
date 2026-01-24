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

package com.android.personalcontext.search.magicrecall

interface MagicRecallRetrievalAgent {
    /**
     * This retrieval agent behaves similarly to `MagicRecallRetrievalFlow`, with the following
     * differences:
     * * `request.skipRetrieval` will not be honored by this agent.
     * * Mini-RG functionality is not supported in this agent.
     *
     * This agent is a temporary solution to facilitate the migration of MagicAction's Magic Recall
     * retrieval flow calls to RAG v2. Eventually, this agent will be deprecated, and the
     * `MagicRecallRetrievalFlow` will be used directly within the MagicAction CUJ processor.
     */
    suspend fun retrieve(request: MagicRecallRetrievalRequest): MagicRecallRetrievalResponse
}
