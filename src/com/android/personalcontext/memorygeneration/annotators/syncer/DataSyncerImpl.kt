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

import android.os.Trace
import android.util.Log
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.AnnotatorStats
import com.android.personalcontext.memorygeneration.annotators.AnnotatorUtils
import com.android.personalcontext.memorygeneration.annotators.DocumentSnapshotDiff
import com.android.personalcontext.memorygeneration.annotators.L0DocAndL1Metadata
import com.android.personalcontext.memorygeneration.annotators.MgFilter
import com.android.personalcontext.storage.appsearch.L0DataReader
import com.android.personalcontext.storage.appsearch.MemoryAppSearchManager
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.DataSourceMode
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.config.L0DataTypeUtils
import com.android.personalcontext.storage.l0data.L0DataAdapter
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.android.personalcontext.systrace.SysTraceConstants
import com.android.personalcontext.task.processor.memorygeneration.MemoryGenerationUtils.doesL1NeedToBeUpdated
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DataSyncerImpl
@Inject
constructor(
    private val memoryAppSearchManager: MemoryAppSearchManager,
    private val mgConfigReader: MemoryGenerationConfig,
    private val mgFilter: MgFilter,
    private val l0DataReader: L0DataReader,
    private val messageGrouper: MessageGrouper,
    private val timeSource: TimeSource,
) : DataSyncer {
    private val mutex = Mutex()

    /** Delete obsoleted L1 memories and update L1 metadata. */
    private suspend fun updateL1Memory(diffs: List<DocumentSnapshotDiff>) {
        for (diff in diffs) {
            // There are create/update/delete operations in diff. We don't save L1 metadata in
            // Syncer now.
            // - create: Ignore
            // - update: Ignore
            // - updateL1Metadata: Update L1 metadata.
            // - delete: Delete the obsoleted L1 memory.
            val idsToDelete = diff.toDelete
            if (idsToDelete.isNotEmpty()) {
                memoryAppSearchManager.deleteMemory(idsToDelete)
                Log.i(TAG, String.format("Deleted %s L1 memories", idsToDelete.size))
            }

            for (l0DocAndL1Metadata in diff.toUpdateL1Metadata) {
                updateL1Metadata(l0DocAndL1Metadata)
            }
        }
    }

    /** Update the messageGroupingIsOpening flag in memory metadata. */
    private suspend fun updateL1Metadata(l0docAndL1Metadata: L0DocAndL1Metadata) {
        val l1Metadata = l0docAndL1Metadata.l1Metadata
        if (l1Metadata == null) return
        memoryAppSearchManager.updateMemoryMetadata(l1Metadata.id) { memoryDocument ->
            val metadata = memoryDocument.getMemoryMetadata()
            val messageGroup = metadata.messageGroup
            if (messageGroup != null) {
                metadata.copy(
                    messageGroup =
                        messageGroup.copy(
                            isOpening = l0docAndL1Metadata.messageGroupIsOpening ?: false
                        )
                )
            } else {
                metadata
            }
        }
    }

    /**
     * Rectify the L1 memories and entities, now only delete orphan L1 entities that its parent L1
     * memory doesn't exist. Later shall also include index ensurer and reindex for L1 memories.
     */
    private suspend fun memoryRectifier(allL1Metadata: List<MemoryMetadata>) {
        val allL1MemoryIds = allL1Metadata.map { it.id }.toSet()
        val allL1EntityMetadata = memoryAppSearchManager.getAllMemoryEntityMetadata()
        val orphanL1EntityIds =
            allL1EntityMetadata.filter { !allL1MemoryIds.contains(it.parentMemoryId) }.map { it.id }
        if (orphanL1EntityIds.isNotEmpty()) {
            Log.i(TAG, String.format("Deleting %s orphan L1 entities.", orphanL1EntityIds.size))
            memoryAppSearchManager.deleteEntityByEntityIDs(orphanL1EntityIds)
        }
    }

    override suspend fun syncL0Data(
        dataSources: List<DataSource>?
    ): Pair<List<L0DocAndL1Metadata>, AnnotatorStats> {
        mutex.withLock {
            Trace.beginAsyncSection(
                SysTraceConstants.ANNOTATOR_DOCUMENT_SYNC_LABEL,
                SysTraceConstants.ANNOTATOR_DOCUMENT_SYNC_COOKIE,
            )
            val syncStartMillis = timeSource.instant().toEpochMilli()

            // TODO(b/412870012) Streaming the L0 data diff process and truncate the result if the
            // RAM
            // usage is too high caused by too much L0 data.
            // Usually an L0 data is less than 10KB and the L1Metadata is typically less than 1KB,
            // so the
            // RAM usage should be within 10MB for 1000 L0 data. So the peak RAM usage should be
            // within
            // 100MB for 10K L0 data.
            val allL1Metadata = memoryAppSearchManager.getAllMemoryMetadata()
            val diffs = computeL0DataDiff(allL1Metadata, dataSources)
            updateL1Memory(diffs)
            memoryRectifier(allL1Metadata)
            val dataToRunMg = diffs.flatMap { it.toAdd + it.toUpdate }

            Trace.endAsyncSection(
                SysTraceConstants.ANNOTATOR_DOCUMENT_SYNC_LABEL,
                SysTraceConstants.ANNOTATOR_DOCUMENT_SYNC_COOKIE,
            )

            val l1SlotToCount =
                allL1Metadata
                    .map { L1Slot(it.dataSource, it.annotationState, it.annotationErrorCount) }
                    .groupBy { it }
                    .mapValues { it.value.size }
            val l1SlotsDataSource = mutableListOf<DataSource>()
            val l1SlotsAnnotationState = mutableListOf<AnnotationState>()
            val l1SlotsErrorCount = mutableListOf<Int>()
            val l1CountPerSlot = mutableListOf<Int>()
            for ((slot, count) in l1SlotToCount) {
                l1SlotsDataSource.add(slot.dataSource)
                l1SlotsAnnotationState.add(slot.annotationState)
                l1SlotsErrorCount.add(slot.errorCount)
                l1CountPerSlot.add(count)
            }

            val stats =
                AnnotatorStats(
                    l0MemoryCount = diffs.sumOf { it.l0MemoryCount },
                    l0MemoryCountToday = diffs.sumOf { it.l0MemoryCountToday },
                    tier1FilterCount = diffs.sumOf { it.filtered },
                    tier1FilterCountToday = diffs.sumOf { it.filteredToday },
                    l1MemoryCount = diffs.sumOf { it.l1MemoryCount },
                    toBeAddedL0Count =
                        diffs.sumOf {
                            it.toAdd.sumOf { l0DocAndL1Metadata ->
                                l0DocAndL1Metadata.l0DataList.size
                            }
                        },
                    toBeAddedMemoryCount = diffs.sumOf { it.toAdd.size },
                    toBeUpdatedL0Count =
                        diffs.sumOf {
                            it.toUpdate.sumOf { l0DocAndL1Metadata ->
                                l0DocAndL1Metadata.l0DataList.size
                            }
                        },
                    toBeUpdatedMemoryCount = diffs.sumOf { it.toUpdate.size },
                    toBeDeletedMemoryCount = diffs.sumOf { it.toDelete.size },
                    syncStartMillis = syncStartMillis,
                    syncEndMillis = timeSource.instant().toEpochMilli(),
                    sourceTypes = diffs.map { it.dataSource },
                    isDataSourceEligible = diffs.map { it.isEligible },
                    l0MemoryCountPerSource = diffs.map { it.l0MemoryCount },
                    l0MemoryCountTodayPerSource = diffs.map { it.l0MemoryCountToday },
                    tier1FilterCountPerSource = diffs.map { it.filtered },
                    tier1FilterCountTodayPerSource = diffs.map { it.filteredToday },
                    l1MemoryCountPerSource = diffs.map { it.l1MemoryCount },
                    toBeAddedL0CountPerSource =
                        diffs.map {
                            it.toAdd.sumOf { l0DocAndL1Metadata ->
                                l0DocAndL1Metadata.l0DataList.size
                            }
                        },
                    toBeAddedMemoryCountPerSource = diffs.map { it.toAdd.size },
                    toBeUpdatedL0CountPerSource =
                        diffs.map {
                            it.toUpdate.sumOf { l0DocAndL1Metadata ->
                                l0DocAndL1Metadata.l0DataList.size
                            }
                        },
                    toBeUpdatedMemoryCountPerSource = diffs.map { it.toUpdate.size },
                    toBeDeletedMemoryCountPerSource = diffs.map { it.toDelete.size },
                    minL0TimeDiffMillisPerSource =
                        diffs.map {
                            if (it.latestToBeProcessedL0Time > 0L) {
                                timeSource.instant().toEpochMilli() - it.latestToBeProcessedL0Time
                            } else {
                                // If the latestToBeProcessedL0Time is 0L, it means there is no L0
                                // data to be
                                // processed or the L0 data does not have creation or updated time,
                                // so we set the
                                // time diff to Long.MAX_VALUE.
                                Long.MAX_VALUE
                            }
                        },
                    l1SlotsDataSource = l1SlotsDataSource,
                    l1SlotsAnnotationState = l1SlotsAnnotationState,
                    l1SlotsErrorCount = l1SlotsErrorCount,
                    l1CountPerSlot = l1CountPerSlot,
                )

            return Pair(dataToRunMg, stats)
        }
    }

    override suspend fun computeL0DataDiff(
        l1MetaList: List<MemoryMetadata>?,
        dataSources: List<DataSource>?,
    ): List<DocumentSnapshotDiff> {
        val diffs = mutableListOf<DocumentSnapshotDiff>()

        // Reads all L1 memory metadata and group them by source type.
        val l1MetaListUsed = l1MetaList ?: memoryAppSearchManager.getAllMemoryMetadata()
        Log.i(TAG, String.format("Read all L1 data, size %s", l1MetaListUsed.size))
        val namespaceToL1MetaList =
            l1MetaListUsed
                // Ignore preloaded L1 memories, even if the corresponding (preloaded) L0 data is
                // updated.
                //                .filter { !it.isPreload() }
                .groupBy { it.sourceNamespace }

        for (dataSource in DataSource.entries) {
            if (dataSources != null && !dataSources.contains(dataSource)) continue
            Log.i(TAG, String.format("Sync for L0 data source: %s", dataSource))
            // NOTE: Need to update PsiMemoryGeneration__enabled_data_sources when enable new data
            // source.
            when (dataSource) {
                DataSource.UNKNOWN -> {
                    // Delete L1 memories with unknown source type, in case any MG errors happened
                    // and store
                    // invalid source type, or any previous source type was deprecated.
                    val l1DataIds =
                        namespaceToL1MetaList.getOrDefault(L0DataNamespace.UNKNOWN, listOf()).map {
                            it.id
                        }
                    diffs.add(
                        DocumentSnapshotDiff(dataSource = DataSource.UNKNOWN, toDelete = l1DataIds)
                    )
                }
                // Adds L0 data types after MG is ready to generate valid L1 memories.
                DataSource.EMAIL,
                DataSource.MESSAGE,
                DataSource.CONTACT -> {
                    diffs.add(getSnapshotDiff(namespaceToL1MetaList, dataSource))
                }
                else -> {
                    Log.i(
                        TAG,
                        String.format("L0 data source unsupported for MG yet: %s", dataSource),
                    )
                }
            }
        }

        return diffs
    }

    /** Get snapshot diff for given L0 data type. This function is read-only. */
    private suspend fun getSnapshotDiff(
        namespaceToL1MetaList: Map<L0DataNamespace, List<MemoryMetadata>>,
        dataSource: DataSource,
    ): DocumentSnapshotDiff {
        val namespaces =
            L0DataTypeUtils.getValidNamespaceForL0DataType(dataSource, DataSourceMode.REAL_ONLY)
        val snapshotDiff = DocumentSnapshotDiff(dataSource = dataSource)
        val isDataSourceEligible = true
        snapshotDiff.isEligible = isDataSourceEligible
        for (namespace in namespaces) {
            // TODO - b/427090938: drop N:1 or 1:N mapping for Wonder_cards.
            val diff = getSnapshotDiff(namespace, namespaceToL1MetaList[namespace] ?: listOf())
            diff.latestToBeProcessedL0Time =
                (diff.toAdd + diff.toUpdate)
                    .flatMap { it.l0DataList }
                    .maxOfOrNull { it.updateTimeMs } ?: 0L
            snapshotDiff.addSnapshotDiff(diff)
            Log.i(
                TAG,
                String.format("L0 Diff for namespace %s: %s", namespace, diff.toDebugString()),
            )
        }
        return snapshotDiff
    }

    private suspend fun getSnapshotDiff(
        l0DataNamespace: L0DataNamespace,
        memoryMetadataList: List<MemoryMetadata>,
    ): DocumentSnapshotDiff {
        val dataSource = L0DataTypeUtils.getDataSourceFromNamespace(l0DataNamespace)
        val syncerConfig =
            SyncerConfig(
                queryTimeMs = timeSource.instant().toEpochMilli(),
                useLegion = false,
                enableMultiRoundCalendarMg = mgConfigReader.enableMultiRoundCalendarMg,
                maxTryCountForMgFatalError = mgConfigReader.maxTryCountForMgFatalError,
            )
        if (dataSource == DataSource.MESSAGE) {
            if (mgConfigReader.enableMessageGroupMg) {
                return getSnapshotDiffForMessageGroup(
                    l0DataNamespace,
                    memoryMetadataList,
                    syncerConfig,
                )
            } else {
                // If the message group MG is disabled, we will filter out the grouped message L1
                // metadata
                // and mark the grouped message L1 memories to be deleted.
                val isGroupedl1Metadata: (MemoryMetadata) -> Boolean = {
                    it.dataSource == DataSource.MESSAGE && it.sourceDataIds.size > 1
                }
                val filteredL1Metadata = memoryMetadataList.filter { !isGroupedl1Metadata(it) }
                val snapshotDiff =
                    getSnapshotDiffForNonGroupL0(l0DataNamespace, filteredL1Metadata, syncerConfig)
                snapshotDiff.toDelete +=
                    memoryMetadataList.filter { isGroupedl1Metadata(it) }.map { it.id }
                return snapshotDiff
            }
        } /*else if (
              dataSource == DataSource.WONDER_CARD && mgConfigReader.config.enableGroupingForWonderCard
          ) {
              return getSnapshotDiffForWonderCardGroupL0(l0DataNamespace, memoryMetadataList, syncerConfig)
          }*/ else {
            return getSnapshotDiffForNonGroupL0(l0DataNamespace, memoryMetadataList, syncerConfig)
        }
    }

    private suspend fun getSnapshotDiffForMessageGroup(
        l0DataNamespace: L0DataNamespace,
        memoryMetadataList: List<MemoryMetadata>,
        syncerConfig: SyncerConfig,
    ): DocumentSnapshotDiff {
        val queryTimeMs = timeSource.instant().toEpochMilli()
        val isPreloadDataNamespace = L0DataTypeUtils.isPreload(l0DataNamespace)

        val l0GenericDocuments = l0DataReader.getAll(l0DataNamespace)
        val messages =
            l0GenericDocuments.mapNotNull { L0DataAdapter.toL0Data(it) as MessageL0Data? }

        val messagesFilteredBeforeGrouping =
            messages.filter {
                val filterResult = mgFilter.checkFilterForL0DataMg(it, queryTimeMs)
                // Keep the message if the filter result is not exclude or the namespace is
                // preloaded.
                !filterResult.isExcludedBeforeGrouping || isPreloadDataNamespace
            }

        val snapshotDiff =
            messageGrouper.groupMessages(
                messagesFilteredBeforeGrouping.mapNotNull { it },
                memoryMetadataList,
                syncerConfig,
            )

        // Keep preloaded data to avoid preloaded data getting filtered due to old creation date.
        // Otherwise filter out the single message using tier 1 filter
        if (!isPreloadDataNamespace) {
            val toAddFiltered =
                snapshotDiff.toAdd.filter {
                    if (it.l0DataList.size > 1) {
                        true
                    } else {
                        // If the message is not grouped, use the original tier 1 filter.
                        val tier1FilterResult =
                            mgFilter.checkFilterForL0DataMg(it.l0DataList.first(), queryTimeMs)
                        !tier1FilterResult.isExcluded
                    }
                }

            val filterOutCountBeforeGrouping = messages.size - messagesFilteredBeforeGrouping.size
            val filterOutCountAfterGrouping = snapshotDiff.toAdd.l0Count() - toAddFiltered.l0Count()

            val l0FromToday = AnnotatorUtils.filterInL0DataFromToday(messages)
            val l0FromTodayBeforeGrouping =
                AnnotatorUtils.filterInL0DataFromToday(messagesFilteredBeforeGrouping)
            val l0FromTodayFilterOutCountBeforeGrouping =
                l0FromToday.size - l0FromTodayBeforeGrouping.size

            val l0FromTodayInToAdd =
                AnnotatorUtils.filterInL0DataFromToday(snapshotDiff.toAdd.flatMap { it.l0DataList })
            val l0FromTodayInToAddFiltered =
                AnnotatorUtils.filterInL0DataFromToday(toAddFiltered.flatMap { it.l0DataList })
            val l0FromTodayFilterOutCountAfterGrouping =
                l0FromTodayInToAdd.size - l0FromTodayInToAddFiltered.size

            // Update the snapshot diff with the computed counts
            snapshotDiff.l0MemoryCount = messages.size
            snapshotDiff.l0MemoryCountToday = l0FromToday.size
            snapshotDiff.l1MemoryCount = memoryMetadataList.size

            // Compute the toKeep count, which is the number of L1 memories that are not updated or
            // deleted. It equals to the number of non-filtered L0 data - toAdd count - toUpdate
            // count.
            snapshotDiff.toKeep =
                messagesFilteredBeforeGrouping.size -
                    snapshotDiff.toAdd.l0Count() -
                    snapshotDiff.toUpdate.l0Count()

            // The filtered out count
            snapshotDiff.filtered = filterOutCountBeforeGrouping + filterOutCountAfterGrouping

            // The filtered out count today
            snapshotDiff.filteredToday =
                l0FromTodayFilterOutCountBeforeGrouping + l0FromTodayFilterOutCountAfterGrouping

            // Update the toAdd count to the filtered toAdd
            snapshotDiff.toAdd = toAddFiltered
        }

        return snapshotDiff
    }

    private suspend fun getSnapshotDiffForNonGroupL0(
        l0DataNamespace: L0DataNamespace,
        memoryMetadataList: List<MemoryMetadata>,
        syncerConfig: SyncerConfig,
    ): DocumentSnapshotDiff {
        Log.i(TAG, String.format("getSnapshotDiffForNonGroupL0: %s", syncerConfig.toDebugString()))
        // Load L0 data
        val l0GenericDocuments = l0DataReader.getAll(l0DataNamespace)
        val l0DataList = l0GenericDocuments.mapNotNull { L0DataAdapter.toL0Data(it) }
        val l0FromToday = AnnotatorUtils.getL0DataListFromToday(l0DataList)
        val queryTimeMs = timeSource.instant().toEpochMilli()

        // Skip filtering preloaded data as a workaround to avoid preloaded data getting filtered
        // due
        // to old creation date.
        val isPreload = L0DataTypeUtils.isPreload(l0DataNamespace)
        val l0DataListFiltered =
            l0DataList.filter {
                isPreload ||
                    !mgFilter.checkFilterForL0DataMg(it, queryTimeMs, l0DataList).isExcluded
            }
        val l0FromTodayFiltered = AnnotatorUtils.getL0DataListFromToday(l0DataListFiltered)

        // Group L1 metadata and L0 Data by L0 id.
        val l0IdToL1Meta = memoryMetadataList.associateBy { it.getSourceDataId() }
        val l0IdToL0Data = l0DataListFiltered.associateBy { it.id }

        // Calculate the differences between L0 and L1 data.
        val l0IdsToAdd = l0IdToL0Data.keys - l0IdToL1Meta.keys
        val l0IdsToDelete = l0IdToL1Meta.keys - l0IdToL0Data.keys
        val l0IdsExisting = l0IdToL0Data.keys.intersect(l0IdToL1Meta.keys)
        val l0IdsToUpdate = mutableSetOf<String>()
        val l0IdsToRunMultiRoundMg = mutableSetOf<String>()

        for (l0Id in l0IdsExisting) {
            val l0Data = l0IdToL0Data[l0Id]!!
            val l1Meta = l0IdToL1Meta[l0Id]!!
            val results = L1UpdateSignal(needToUpdate = true, multiRoundMg = false)
            doesL1NeedToBeUpdated(listOf(l0Data), l1Meta, syncerConfig)
            if (results.needToUpdate) {
                if (results.multiRoundMg) {
                    l0IdsToRunMultiRoundMg.add(l0Id)
                } else {
                    l0IdsToUpdate.add(l0Id)
                }
            }
        }
        val l0IdsToKeep = l0IdsExisting - l0IdsToUpdate - l0IdsToRunMultiRoundMg

        // Build the snapshot diff.
        return DocumentSnapshotDiff(
            dataSource = L0DataTypeUtils.getDataSourceFromNamespace(l0DataNamespace),
            toAdd = l0IdsToAdd.map { L0DocAndL1Metadata(listOf(l0IdToL0Data[it]!!), null) },
            toUpdate =
                l0IdsToUpdate.map {
                    L0DocAndL1Metadata(listOf(l0IdToL0Data[it]!!), l0IdToL1Meta[it]!!)
                } +
                    l0IdsToRunMultiRoundMg.map {
                        L0DocAndL1Metadata(
                            listOf(l0IdToL0Data[it]!!),
                            l0IdToL1Meta[it]!!,
                            multiRoundMg = true,
                        )
                    },
            toDelete = l0IdsToDelete.map { l0IdToL1Meta[it]!!.id },
            toKeep = l0IdsToKeep.size,
            filtered = l0DataList.size - l0DataListFiltered.size,
            filteredToday = l0FromToday.size - l0FromTodayFiltered.size,
            l0MemoryCount = l0DataList.size,
            l0MemoryCountToday = l0FromToday.size,
            l1MemoryCount = memoryMetadataList.size,
        )
    }

    private data class L1Slot(
        val dataSource: DataSource,
        val annotationState: AnnotationState,
        val errorCount: Int,
    )

    companion object {
        const val TAG = "DataSyncerImpl"

        private fun List<L0DocAndL1Metadata>.l0Count(): Int = this.sumOf { it.l0Count() }

        private fun L0DocAndL1Metadata.l0Count(): Int = l0DataList.size
    }
}
