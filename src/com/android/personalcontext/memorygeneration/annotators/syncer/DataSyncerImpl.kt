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
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataSyncerImpl @Inject internal constructor() : DataSyncer {
    override suspend fun syncL0Data(
        dataSources: List<DataSource>?
    ): Pair<List<L0DocAndL1Metadata>, AnnotatorStats> =
        emptyList<L0DocAndL1Metadata>() to AnnotatorStats()

    override suspend fun computeL0DataDiff(
        l1MetaList: List<MemoryMetadata>?,
        dataSources: List<DataSource>?,
    ): List<DocumentSnapshotDiff> = emptyList()
}
