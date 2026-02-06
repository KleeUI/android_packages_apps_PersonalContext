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

package com.android.personalcontext.memorygeneration.annotators

import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.l0data.L0Data

/** L0 data, and associated L1 metadata if exists. */
data class L0DocAndL1Metadata(
    val l0DataList: List<L0Data>,
    // If null, means no associated L1 is found.
    val l1Metadata: MemoryMetadata? = null,
    // Whether this is to run the second round MG if this data needs multi-round MG.
    val multiRoundMg: Boolean = false,
    // Whether the message group is opening If this pairing is message grouping.
    val messageGroupIsOpening: Boolean? = null,
)

/**
 * The diff between the L0 (raw) data snapshot and the L1 memory snapshot.
 *
 * @property toAdd the L0 data that are not in the L1 memory snapshot, needs to be added.
 * @property toUpdate the L0 data that are in the L1 memory snapshot but may need to update, and its
 *   corresponding L1 memory unique ID.
 * @property toUpdateL1Metadata the L1 metadata that need to be updated.
 * @property toDelete the L1 memories that are not in the L0 data snapshot, needs to be deleted.
 * @property toKeep the number of L1 memory ids to keep, which doesn't need to be updated.
 * @property filtered the number of L0 data that are filtered out, which doesn't need to run MG.
 * @property filteredToday the number of L0 data that are created or updated today but filtered out.
 * @property l0MemoryCount the number of L0 memories.
 * @property l0MemoryCountToday the number of L0 data that are created or updated today.
 * @property l1MemoryCount the number of L1 memories.
 * @property latestToBeProcessedL0Time the latest L0 creation or update time of all toAdd and
 *   toUpdate.
 */
data class DocumentSnapshotDiff(
    val dataSource: DataSource,
    var toAdd: List<L0DocAndL1Metadata> = emptyList(),
    var toUpdate: List<L0DocAndL1Metadata> = emptyList(),
    var toUpdateL1Metadata: List<L0DocAndL1Metadata> = emptyList(),
    var toDelete: List<String> = emptyList(),
    var toKeep: Int = 0,
    var filtered: Int = 0,
    var filteredToday: Int = 0,
    var l0MemoryCount: Int = 0,
    var l0MemoryCountToday: Int = 0,
    var l1MemoryCount: Int = 0,
    var latestToBeProcessedL0Time: Long = 0L,
    var isEligible: Boolean = false,
) {
    fun toDebugString() =
        "DocumentSnapshotDiff for $dataSource: ${toAdd.size} toAdd, ${toUpdate.size} toUpdate, ${toDelete.size} toDelete, $toKeep toKeep, $filtered filtered"

    fun toDetailedString(): String {
        var text =
            "DocumentSnapshotDiff for $dataSource: ${toAdd.size} toAdd, ${toUpdate.size} toUpdate, ${toDelete.size} toDelete, $toKeep toKeep, $filtered filtered"
        if (toAdd.isNotEmpty()) {
            text += "\ntoAdd: $toAdd"
        }
        if (toUpdate.isNotEmpty()) {
            text += "\ntoUpdate: $toUpdate"
        }
        if (toUpdateL1Metadata.isNotEmpty()) {
            text += "\ntoUpdateL1Metadata: $toUpdateL1Metadata"
        }
        if (toDelete.isNotEmpty()) {
            text += "\ntoDelete: $toDelete"
        }
        return text
    }

    fun addSnapshotDiff(another: DocumentSnapshotDiff) {
        toAdd = this.toAdd + another.toAdd
        toUpdate = this.toUpdate + another.toUpdate
        toUpdateL1Metadata = this.toUpdateL1Metadata + another.toUpdateL1Metadata
        toDelete = this.toDelete + another.toDelete
        toKeep += another.toKeep
        filtered += another.filtered
        filteredToday += another.filteredToday
        l0MemoryCount += another.l0MemoryCount
        l0MemoryCountToday += another.l0MemoryCountToday
        l1MemoryCount += another.l1MemoryCount
        latestToBeProcessedL0Time =
            maxOf(latestToBeProcessedL0Time, another.latestToBeProcessedL0Time)
    }
}
