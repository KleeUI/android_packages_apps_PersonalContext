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

package com.android.personalcontext.memorygeneration.annotators.syncer

import com.android.personalcontext.memorygeneration.annotators.AnnotatorStats
import com.android.personalcontext.memorygeneration.annotators.DocumentSnapshotDiff
import com.android.personalcontext.memorygeneration.annotators.L0DocAndL1Metadata
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.config.DataSource

/**
 * DataSyncer is responsible for maintaining consistency between raw data (L0) and its processed
 * representation (L1), and for identifying which data needs to be processed to generate or update
 * new memories, or delete old ones.
 */
interface DataSyncer {
    /**
     * Reads all L0 data, compares them with L1 memories, updates L1 memories for updated L0 data,
     * and returns list of [L0DocAndL1Metadata] that needs to be processed by MG.
     *
     * @param dataSources The data sources to sync the diff. If null, sync the diff for all eligible
     *   data sources.
     */
    suspend fun syncL0Data(
        dataSources: List<DataSource>? = null
    ): Pair<List<L0DocAndL1Metadata>, AnnotatorStats>

    /**
     * Read all L0 data compare them with L1 memories, returns a [DocumentSnapshotDiff].
     *
     * This function is read-only and doesn't update storage.
     *
     * @param l1MetaList The L1 metadata list to compute the diff. If null, read all L1 metadata
     *   from storage.
     * @param dataSources The data sources to compute the diff. If null, compute the diff for all
     *   eligible data sources.
     */
    suspend fun computeL0DataDiff(
        l1MetaList: List<MemoryMetadata>? = null,
        dataSources: List<DataSource>? = null,
    ): List<DocumentSnapshotDiff>
}
