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

import com.android.personalcontext.memorygeneration.annotators.DocumentSnapshotDiff
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.l0data.MessageL0Data
import javax.inject.Inject

class MessageGrouperImpl @Inject internal constructor() : MessageGrouper {

    override fun groupMessages(
        messages: List<MessageL0Data>,
        l1MetadataList: List<MemoryMetadata>,
        syncerConfig: SyncerConfig,
    ): DocumentSnapshotDiff {
        return DocumentSnapshotDiff(dataSource = DataSource.UNKNOWN)
    }
}
