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

package com.android.personalcontext.search.shared.filter

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.common.rag.agent.retrieve.refinement.DocumentFilter
import com.android.personalcontext.common.rag.agent.retrieve.refinement.FilterRule
import com.android.personalcontext.storage.L1Data

class MemoryDynamicThresholdFilter(
    private val embeddingDynamicThresholdFactor: Double?,
    private val embeddingDisableDtThreshold: Double? = null,
) : FilterRule<L1Data> {

    override val name: String = "MemoryDynamicThresholdFilter"

    override fun createFilter(items: List<ScoredDocument<L1Data>>): DocumentFilter<L1Data> =
        FilterUtils.createDynamicThresholdFilter(
            embeddingDynamicThresholdFactor,
            embeddingDisableDtThreshold,
            items,
        )
}
