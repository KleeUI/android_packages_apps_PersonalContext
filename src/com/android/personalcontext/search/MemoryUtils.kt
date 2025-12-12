/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.personalcontext.search

import android.content.Context
import android.util.Log
import com.android.personalcontext.common.utils.GenericDatetimeHelper
import com.android.personalcontext.shared.proto.DateTimeProto.DateTime
import com.android.personalcontext.shared.proto.EntityCategoryProto.MemoryEntityCategory.EntityCategory
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType
import com.android.personalcontext.storage.common.MemoryData
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.common.MemoryWrapperData
import com.android.personalcontext.storage.proto.GenericDatetimeProto.GenericDatetimeGranularity
import com.android.personalcontext.storage.proto.MemoryProto.TimeRange
import java.util.Collections.emptyList

/** Common utils for OSI Memory. */
object MemoryUtils {
  /**
   * Get the time ranges for retrieval recency reranking. Use the extracted datetime from NER model
   * as default, and fallback to query time if no time from NER model.
   */
  fun getQueryTimeRanges(queryTimeMs: Long, queryDateTimes: List<DateTime>): List<TimeRange> {
    return if (queryDateTimes.isNotEmpty()) {
      queryDateTimes.map {
        TimeRange.newBuilder().apply {
          startTimeMs = it.startMs
          endTimeMs = it.endMs
        }.build()
      }
    } else {
      listOf(
        TimeRange.newBuilder().apply {
          startTimeMs = queryTimeMs
          endTimeMs = queryTimeMs
        }.build()
      )
    }
  }

  /** Get memory time for recency rank. Use calendar start time if exists, otherwise use L0 time. */
  fun getMemoryTopLevelTime(data: MemoryData): Long? {
    val calendarStartTimeMs = data.memoryContent?.sourceContent?.calendarContent?.startTimeMs ?: 0L
    if (calendarStartTimeMs > 0) {
      return calendarStartTimeMs
    }
    return data.memoryTimeMs
  }

  /**
   * Get the time ranges for the entity. Include the entityTimeMs from the same group(have the same
   * tag) of the entities. If there are two times in the same group, return the time range,
   * otherwise, return the time points since we cannot match the time range.
   */
  fun getEntityTimeRanges(entity: MemoryEntityData, data: MemoryData?): List<TimeRange> {
    if (data == null) {
      return emptyList()
    }
    val entityTimeRanges = mutableListOf<TimeRange>()
    // Add memory creation time to the entity time ranges if exists.
    val memoryTimeMs = getMemoryTopLevelTime(data)
    if (memoryTimeMs != null && memoryTimeMs != 0L) {
      entityTimeRanges.add(
        TimeRange.newBuilder().apply {
          startTimeMs = memoryTimeMs
          endTimeMs = memoryTimeMs
        }.build()
      )
    }

    val groupName = entity.entityTag
    if (groupName == null) {
      return entityTimeRanges
    }
    val entities = data.memoryContent?.entitiesList ?: emptyList()
    val timeMsInGroup =
      entities
        .filter { it.entityTag == groupName }
        // Filter out the entities with no time.
        .filter { it.entityTimeMs > 0L }
        .map { it.entityTimeMs }
        .toSet()
    if (timeMsInGroup.size != 2) {
      // cannot match the time range, treat all times as time point.
      entityTimeRanges.addAll(
        timeMsInGroup.map {
          TimeRange.newBuilder().apply {
            startTimeMs = it
            endTimeMs = it
          }.build()
        }
      )
    } else {
      entityTimeRanges.add(
        TimeRange.newBuilder().apply {
          startTimeMs = timeMsInGroup.min()
          endTimeMs = timeMsInGroup.max()
        }.build()
      )
    }

    return entityTimeRanges
  }

  fun calculateDecay(timeDiff: Long, decayConstant: Double, decayRate: Double): Double {
    if (timeDiff <= 0 || decayConstant == 0.0) {
      return 1.0
    }
    return (decayConstant - 1 + Math.pow(Math.E, -decayRate * timeDiff / 86400000)) / decayConstant
  }

  /** Get min time diff between query times and memory's times */
  fun calcMinTimeDiff(memoryTimeRanges: List<TimeRange>, queryTimeRanges: List<TimeRange>): Long {
    var minTimeDiff = Long.MAX_VALUE
    for (memoryTimeRange in memoryTimeRanges) {
      val timeDiff =
        calculateTimeDiff(memoryTimeRange.startTimeMs, memoryTimeRange.endTimeMs, queryTimeRanges)
      if (timeDiff != Long.MAX_VALUE) {
        minTimeDiff = Math.min(minTimeDiff, timeDiff)
      }
    }
    return minTimeDiff
  }

  // TODO(b/449629060): Update the query time calculation logic.
  private fun calculateTimeDiff(
    memoryStartMs: Long,
    memoryEndMs: Long,
    queryDateTimes: List<TimeRange>,
  ): Long {
    // If both time unset, return.
    if (memoryStartMs == 0L && memoryEndMs == 0L) {
      return Long.MAX_VALUE
    }
    // If start or end of a memory event time is 0, consider it as a time point.
    val memoryStartTime = if (memoryStartMs == 0L) memoryEndMs else memoryStartMs
    val memoryEndTime = if (memoryEndMs == 0L) memoryStartMs else memoryEndMs

    var minTimeDiff = Long.MAX_VALUE
    for (queryDateTime in queryDateTimes) {
      // If startMs or endMs of a query extracted time is set to 0, meant it is parser failure,
      // ignore this field, i.e., treat the range as a time point.
      var queryStartMs =
        if (queryDateTime.hasStartTimeMs() && queryDateTime.startTimeMs == 0L) {
          queryDateTime.endTimeMs
        } else {
          queryDateTime.startTimeMs
        }
      var queryEndMs =
        if (queryDateTime.hasEndTimeMs() && queryDateTime.endTimeMs == 0L) {
          queryDateTime.startTimeMs
        } else {
          queryDateTime.endTimeMs
        }

      // If startMs is not set, treat it as 0.
      // If endMs is not set, treat it as MAX_VALUE.
      queryStartMs = if (queryDateTime.hasStartTimeMs()) queryStartMs else 0L
      queryEndMs = if (queryDateTime.hasEndTimeMs()) queryEndMs else Long.MAX_VALUE
      // Have time overlap, the timeDiff is 0.
      if (queryStartMs <= memoryEndTime && memoryStartTime <= queryEndMs) {
        return 0
      }

      if (memoryStartTime < queryStartMs) {
        minTimeDiff = Math.min(minTimeDiff, Math.abs(queryStartMs - memoryEndTime))
      } else {
        minTimeDiff = Math.min(minTimeDiff, Math.abs(memoryStartTime - queryEndMs))
      }
    }
    return minTimeDiff
  }

  /**
   * Get min time diff between query times and candidate's times, consider past and future times.
   */
  fun calcPastFutureMinTimeDiff(
    candidateTimeRanges: List<TimeRange>,
    queryTimeRanges: List<TimeRange>,
  ): Pair<Long, Long> {
    var minPastDiff = Long.MAX_VALUE
    var minFutureDiff = Long.MAX_VALUE
    for (candidateTimeRange in candidateTimeRanges) {
      val (pastTimeDiff, futureTimeDiff) =
        calculatePastFutureTimeDiff(
          candidateTimeRange.startTimeMs,
          candidateTimeRange.endTimeMs,
          queryTimeRanges,
        )
      minPastDiff = Math.min(pastTimeDiff, minPastDiff)
      minFutureDiff = Math.min(futureTimeDiff, minFutureDiff)
    }
    return Pair(minPastDiff, minFutureDiff)
  }

  private fun normalizeQueryTimeRange(queryTimeRange: TimeRange): Pair<Long, Long> {
    val hasStart = queryTimeRange.hasStartTimeMs()
    val hasEnd = queryTimeRange.hasEndTimeMs()
    val startMs = queryTimeRange.startTimeMs
    val endMs = queryTimeRange.endTimeMs
    // If startMs is not set, treat it as 0.
    // If endMs is not set, treat it as MAX_VALUE.
    // If startMs or endMs of a query extracted time is set to 0, meant it is parser failure,
    // ignore this field, i.e., treat the range as a time point.
    val queryStartMs =
      when {
        hasStart && startMs != 0L -> startMs
        hasStart && startMs == 0L && hasEnd && endMs != 0L -> endMs // Fallback to endMs
        else -> 0L
      }

    val queryEndMs =
      when {
        hasEnd && endMs != 0L -> endMs
        hasEnd && endMs == 0L && hasStart && startMs != 0L -> startMs // Fallback to startMs
        else -> Long.MAX_VALUE
      }

    return Pair(queryStartMs, queryEndMs)
  }

  private fun calculatePastFutureTimeDiff(
    candidateStartMs: Long,
    candidateEndMs: Long,
    queryTimeRanges: List<TimeRange>,
  ): Pair<Long, Long> {
    // If both time unset, return.
    if (candidateStartMs == 0L && candidateEndMs == 0L) {
      return Pair(Long.MAX_VALUE, Long.MAX_VALUE)
    }
    // If start or end of a candidate event time is 0, consider it as a time point.
    val candidateStartTime = if (candidateStartMs == 0L) candidateEndMs else candidateStartMs
    val candidateEndTime = if (candidateEndMs == 0L) candidateStartMs else candidateEndMs

    var pastMinTimeDiff = Long.MAX_VALUE
    var futureMinTimeDiff = Long.MAX_VALUE
    for (queryTimeRange in queryTimeRanges) {
      // If startMs or endMs of a query extracted time is set to 0, meant it is parser failure,
      // ignore this field, i.e., treat the range as a time point.
      val (queryStartMs, queryEndMs) = normalizeQueryTimeRange(queryTimeRange)
      // Have time overlap, the timeDiff is 0.
      if (queryStartMs <= candidateEndTime && candidateStartTime <= queryEndMs) {
        return Pair(0, 0)
      }

      // candidate is in the past of the query
      if (candidateEndTime < queryStartMs) {
        val pastCurrentDiff = queryStartMs - candidateEndTime
        pastMinTimeDiff = Math.min(pastMinTimeDiff, pastCurrentDiff)
      }

      // candidate is entirely in the future of the query
      if (candidateStartTime > queryEndMs) {
        val futureCurrentDiff = candidateStartTime - queryEndMs
        futureMinTimeDiff = Math.min(futureCurrentDiff, futureMinTimeDiff)
      }
    }
    return Pair(pastMinTimeDiff, futureMinTimeDiff)
  }

  fun getIntentDataTypesFromEntityTypeFilters(
    entityTypeFilters: List<EntityTypeFilter>
  ): List<IntentDataType> {
    return entityTypeFilters.map { it.intentDataType }
  }

  private const val TAG = "MemoryUtils"
}