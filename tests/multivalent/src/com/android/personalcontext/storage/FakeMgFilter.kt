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

package com.android.personalcontext.storage

import com.android.personalcontext.memorygeneration.annotators.L0DocAndL1Metadata
import com.android.personalcontext.memorygeneration.annotators.MgFilter
import com.android.personalcontext.storage.l0data.L0Data
import javax.inject.Inject

class FakeMgFilter @Inject internal constructor() : MgFilter {
    override fun checkFilterForL0DataMg(
        l0Data: L0Data,
        queryTimeMs: Long,
        allSameSourceL0Data: List<L0Data>,
    ): MgFilter.MgFilterResult = MgFilter.MgFilterResult(false)

    override suspend fun checkFilterForMgTier2(
        l0DocAndL1Metadata: L0DocAndL1Metadata
    ): MgFilter.MgFilterResult {
        TODO("Not yet implemented")
    }
}
