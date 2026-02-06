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

import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState

/** The triggering source of the annotator. */
enum class AnnotatorTriggeringSource {
    UNKNOWN,
    OBSERVER,
    MANUAL,
    WORKER,
    LIGHTWEIGHT_WORKER,
}

/**
 * The annotator stats for logging.
 *
 * @property l0MemoryCount the number of L0 memories.
 * @property l0MemoryCountToday the number of L0 memories created or updated on the day of the
 *   annotation.
 * @property tier1FilterCount the number of L0 memories that are filtered out by tier1 filter.
 * @property tier1FilterCountToday the number of L0 memories created or updated on the day of the
 *   annotation but are filtered out by tier1 filter.
 * @property tier2FilterCount the number of L0 memories that are filtered by tier2 filter.
 * @property l1MemoryCount the number of L1 memories.
 * @property toBeAddedL0Count the number of original L0 memories to be added.
 * @property toBeAddedMemoryCount the number of L1 memories to be added. This could be different
 *   from toBeAddedL0Count because the L0 memories can be grouped together to generate one L1
 *   memory.
 * @property toBeUpdatedL0Count the number of original L0 memories that are in the L1 memory
 *   snapshot but need to be updated.
 * @property toBeUpdatedMemoryCount the number of L1 memories that need to be updated.
 * @property toBeDeletedMemoryCount the number of L1 memories that are not in the L0 data snapshot,
 *   needs to be deleted.
 * @property syncStartMillis the start time of syncing L0 data.
 * @property syncEndMillis the end time of syncing L0 data.
 * @property priorityClassificationStartMillis the start time of priority classification.
 * @property priorityClassificationEndMillis the end time of priority classification.
 * @property runMgStartMillis the start time of running MG.
 * @property runMgEndMillis the end time of running MG.
 * @property triggeringSource the triggering source of the annotator.
 * @property sourceTypes the source types of the L0 memories.
 * @property isDataSourceEligible the eligibility of the source type.
 * @property l0MemoryCountPerSource the number of L0 memories per source type.
 * @property l0MemoryCountTodayPerSource the number of L0 memories created or updated on the day of
 *   the annotation per source type.
 * @property tier1FilterCountPerSource the number of L0 memories that are filtered out by tier1
 *   filter per source type.
 * @property tier1FilterCountTodayPerSource the number of L0 memories created or updated on the day
 *   of the annotation but are filtered out by tier1 filter per source type.
 * @property tier2FilterCountPerSource the number of L0 memories that are filtered by tier2 filter
 *   per source type.
 * @property l1MemoryCountPerSource the number of L1 memories per source type.
 * @property toBeAddedL0CountPerSource the number of original L0 memories to be added per source
 *   type.
 * @property toBeAddedMemoryCountPerSource the number of L1 memories to be added per source type.
 * @property toBeUpdatedL0CountPerSource the number of original L0 memories that are in the L1
 *   memory snapshot but need to be updated per source type.
 * @property toBeUpdatedMemoryCountPerSource the number of L1 memories that need to be updated per
 *   source type.
 * @property toBeDeletedMemoryCountPerSource the number of L1 memories that are not in the L0 data
 *   snapshot, needs to be deleted per source type.
 * @property minL0TimeDiffMillisPerSource The min time diff between the creation or update time of
 *   the L0 memories to be processed and the processing time in milliseconds per source type.
 * @property skippedSessionTypesToL0Count the mapping of skipped session type to the number of L0
 *   memories are skipped.
 * @property skippedSessionTypesToMgCount the mapping of skipped session type to the number of times
 *   the session type is skipped.
 * @property finishedSessionTypesToL0Count the mapping of finished session type to the number of L0
 *   memories are processed.
 * @property finishedSessionTypesToMgCount the mapping of finished session type to the number of
 *   times the session type is finished.
 * @property sessionTypeToSystemHealthCode the mapping of session type to the system health code.
 * @property l1SlotsDataSource the data source of the L1 slots.
 * @property l1SlotsAnnotationState the annotation state of the L1 slots.
 * @property l1SlotsErrorCount the error count of the L1 slots.
 * @property l1CountPerSlot the number of L1 memories per slot.
 */
data class AnnotatorStats(
    var l0MemoryCount: Int = 0,
    var l0MemoryCountToday: Int = 0,
    var tier1FilterCount: Int = 0,
    var tier1FilterCountToday: Int = 0,
    var tier2FilterCount: Int = 0,
    var l1MemoryCount: Int = 0,
    var toBeAddedL0Count: Int = 0,
    var toBeAddedMemoryCount: Int = 0,
    var toBeUpdatedL0Count: Int = 0,
    var toBeUpdatedMemoryCount: Int = 0,
    var toBeDeletedMemoryCount: Int = 0,
    var syncStartMillis: Long = 0,
    var syncEndMillis: Long = 0,
    var priorityClassificationStartMillis: Long = 0,
    var priorityClassificationEndMillis: Long = 0,
    var runMgStartMillis: Long = 0,
    var runMgEndMillis: Long = 0,
    var triggeringSource: AnnotatorTriggeringSource = AnnotatorTriggeringSource.UNKNOWN,
    val sourceTypes: List<DataSource> = emptyList(),
    val isDataSourceEligible: List<Boolean> = emptyList(),
    val l0MemoryCountPerSource: List<Int> = emptyList(),
    val l0MemoryCountTodayPerSource: List<Int> = emptyList(),
    val tier1FilterCountPerSource: List<Int> = emptyList(),
    val tier1FilterCountTodayPerSource: List<Int> = emptyList(),
    val tier2FilterCountPerSource: List<Int> = emptyList(),
    val l1MemoryCountPerSource: List<Int> = emptyList(),
    val toBeAddedL0CountPerSource: List<Int> = emptyList(),
    val toBeAddedMemoryCountPerSource: List<Int> = emptyList(),
    val toBeUpdatedL0CountPerSource: List<Int> = emptyList(),
    val toBeUpdatedMemoryCountPerSource: List<Int> = emptyList(),
    val toBeDeletedMemoryCountPerSource: List<Int> = emptyList(),
    val minL0TimeDiffMillisPerSource: List<Long> = emptyList(),
    val skippedSessionTypesToL0Count: MutableMap<SessionType, Int> = mutableMapOf(),
    val skippedSessionTypesToMgCount: MutableMap<SessionType, Int> = mutableMapOf(),
    val finishedSessionTypesToL0Count: MutableMap<SessionType, Int> = mutableMapOf(),
    val finishedSessionTypesToMgCount: MutableMap<SessionType, Int> = mutableMapOf(),
    val sessionTypeToSystemHealthCode: MutableMap<SessionType, Int> = mutableMapOf(),
    val l1SlotsDataSource: List<DataSource> = emptyList(),
    val l1SlotsAnnotationState: List<AnnotationState> = emptyList(),
    val l1SlotsErrorCount: List<Int> = emptyList(),
    val l1CountPerSlot: List<Int> = emptyList(),
)
