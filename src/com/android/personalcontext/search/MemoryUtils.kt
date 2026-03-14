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
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.common.MemoryEntityData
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

  /**
   * Get the time ranges for the entity. Include lastUpdateTimeMs and the
   * relevant property times
   */
  fun getEntityTimeRanges(
    data: L1Data,
  ): List<TimeRange> {
    val memoryTimeRanges = mutableListOf<TimeRange>()
    val memoryTimeMs = data.lastUpdateTimeMs
    if (memoryTimeMs != null && memoryTimeMs != 0L) {
      memoryTimeRanges.add(
        TimeRange.newBuilder().apply {
          this.startTimeMs = memoryTimeMs
          this.endTimeMs = memoryTimeMs
        }.build()
      )
    }

    val startTimePropertyName = memoryDateTimeMapping[data.schemaType]?.getOrNull(0) ?: ""
    val startTimeMsValue = data.getFieldLong(startTimePropertyName)
    val endTimePropertyName = memoryDateTimeMapping[data.schemaType]?.getOrNull(1) ?: ""
    val endTimeMsValue = data.getFieldLong(endTimePropertyName)
    val startTimeMs = startTimeMsValue ?: endTimeMsValue
    val endTimeMs = endTimeMsValue ?: startTimeMsValue
    if (startTimeMs != null && endTimeMs != null) {
      memoryTimeRanges.add(
          TimeRange.newBuilder().apply {
            this.startTimeMs = startTimeMs
            this.endTimeMs = endTimeMs
          }.build()
      )
    }

    return memoryTimeRanges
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

  fun calculateDecay(timeDiff: Long, decayConstant: Double, decayRate: Double): Double {
    if (timeDiff <= 0 || decayConstant == 0.0) {
      return 1.0
    }
    return (decayConstant - 1 + Math.pow(Math.E, -decayRate * timeDiff / 86400000)) / decayConstant
  }

  /**
   * Determines whether time-based scoring decay should be applied to a search result.
   *
   * @param entityTypeFilters The list of entity type filters associated with the search result
   *   (memory).
   * @param decayRules The base list of `(EntityCategory, IntentDataType)` pairs for which decay
   *   should be applied. Defaults to `defaultTimeDecayPairs`.
   * @param updatedTimeDecayRules If not empty, this list of pairs will be used instead of
   *   `decayRules`.
   */
  fun shouldApplyTimeDecay(
    entityTypeFilters: List<EntityTypeFilter>,
    updatedTimeDecayRules: List<Pair<EntityCategory, IntentDataType>> = emptyList(),
  ): Boolean {
    val rules =
      if (updatedTimeDecayRules.isNotEmpty()) updatedTimeDecayRules else defaultTimeDecayPairs
    val rulesSet = rules.toSet()
    return entityTypeFilters.any { filter ->
      val currentPair = Pair(filter.entityCategory, filter.intentDataType)
      rulesSet.contains(currentPair)
    }
  }

  /**
   * Calculate the two-phase decay rate for a memory.
   *
   * If time decay is not applicable for the given entity categories and intent data types, it
   * returns 1.0. Otherwise, it calculates past and future decay rates and returns the maximum.
   */
  fun calculateTwoPhaseDecayRate(
    entityTypeFilters: List<EntityTypeFilter>,
    candidateTimeRanges: List<TimeRange>,
    queryTimeRanges: List<TimeRange>,
    recencyDecayConstant: Double,
    recencyPastDecayRate: Double,
    recencyFutureDecayRate: Double,
    updatedTimeDecayRules: List<Pair<EntityCategory, IntentDataType>> = emptyList(),
  ): Double {
    // Add flag per entity category and intent type
    val applyTimeDecay =
      shouldApplyTimeDecay(entityTypeFilters, updatedTimeDecayRules = updatedTimeDecayRules)
    Log.i(TAG, "should apply time decay: $applyTimeDecay")
    if (applyTimeDecay) {
      val (minPastTimeDiff, minFutureTimeDiff) =
        calcPastFutureMinTimeDiff(candidateTimeRanges, queryTimeRanges)
      val pastDecayRate =
        calculateDecay(minPastTimeDiff, recencyDecayConstant, recencyPastDecayRate)
      val futureDecayRate =
        calculateDecay(minFutureTimeDiff, recencyDecayConstant, recencyFutureDecayRate)
      val decayRate = Math.max(pastDecayRate, futureDecayRate)
      Log.i(TAG, "minPastTimeDiff : $minPastTimeDiff, minFutureTimeDiff: $minFutureTimeDiff in time decay")
      Log.i(TAG, "Applied time decay rate: $decayRate")
      return decayRate
    } else {
      // If time decay is not applied, return 1.0.
      return 1.0
    }
  }

  fun getIntentDataTypesFromEntityTypeFilters(
    entityTypeFilters: List<EntityTypeFilter>
  ): List<IntentDataType> {
    return entityTypeFilters.map { it.intentDataType }
  }

  private val defaultTimeDecayPairs: List<Pair<EntityCategory, IntentDataType>> =
    listOf(
      Pair(EntityCategory.BUSINESS, IntentDataType.LOCATION_NAME),
      Pair(EntityCategory.BUSINESS, IntentDataType.BUSINESS_NAME),
      Pair(EntityCategory.BUSINESS, IntentDataType.URL),
      Pair(EntityCategory.BUSINESS, IntentDataType.ADDRESS),
      Pair(EntityCategory.BUSINESS, IntentDataType.EMAIL),
      Pair(EntityCategory.BUSINESS, IntentDataType.MEMBERSHIP_NUMBER),
      Pair(EntityCategory.BUSINESS, IntentDataType.COUPON_CODE),
      Pair(EntityCategory.EVENT, IntentDataType.EVENT_NAME),
      Pair(EntityCategory.EVENT, IntentDataType.BUSINESS_NAME),
      Pair(EntityCategory.EVENT, IntentDataType.START_DATETIME),
      Pair(EntityCategory.EVENT, IntentDataType.END_DATETIME),
      Pair(EntityCategory.EVENT, IntentDataType.LOCATION_NAME),
      Pair(EntityCategory.EVENT, IntentDataType.ADDRESS),
      Pair(EntityCategory.EVENT, IntentDataType.PERSON_NAME),
      Pair(EntityCategory.EVENT, IntentDataType.EMAIL),
      Pair(EntityCategory.RESERVATION, IntentDataType.BUSINESS_NAME),
      Pair(EntityCategory.RESERVATION, IntentDataType.SEAT_NUMBER),
      Pair(EntityCategory.RESERVATION, IntentDataType.CONFIRMATION_NUMBER),
      Pair(EntityCategory.RESERVATION, IntentDataType.PLATFORM),
      Pair(EntityCategory.RESERVATION, IntentDataType.START_DATETIME),
      Pair(EntityCategory.RESERVATION, IntentDataType.END_DATETIME),
      Pair(EntityCategory.RESERVATION, IntentDataType.LOCATION_NAME),
      Pair(EntityCategory.RESERVATION, IntentDataType.ADDRESS),
      Pair(EntityCategory.RESERVATION, IntentDataType.EMAIL),
      Pair(EntityCategory.RESERVATION, IntentDataType.PERSON_NAME),
      Pair(EntityCategory.RESERVATION, IntentDataType.PRICE),
      Pair(EntityCategory.RESERVATION, IntentDataType.QUANTITY),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.BUSINESS_NAME),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_TYPE),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.FLIGHT_NUMBER),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.CONFIRMATION_NUMBER),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_DEPARTURE_LOCATION),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_ARRIVAL_LOCATION),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.START_DATETIME),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.END_DATETIME),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.SEAT_NUMBER),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_DEPARTURE_GATE),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_ARRIVAL_GATE),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_DEPARTURE_TERMINAL),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.TRANSPORTATION_ARRIVAL_TERMINAL),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.PERSON_NAME),
      Pair(EntityCategory.TRANSPORTATION, IntentDataType.VEHICLE_LICENSE_PLATE),
      Pair(EntityCategory.HOTEL, IntentDataType.LOCATION_NAME),
      Pair(EntityCategory.HOTEL, IntentDataType.ADDRESS),
      Pair(EntityCategory.HOTEL, IntentDataType.START_DATETIME),
      Pair(EntityCategory.HOTEL, IntentDataType.END_DATETIME),
      Pair(EntityCategory.HOTEL, IntentDataType.DURATION),
      Pair(EntityCategory.HOTEL, IntentDataType.CONFIRMATION_NUMBER),
      Pair(EntityCategory.HOTEL, IntentDataType.EMAIL),
      Pair(EntityCategory.HOTEL, IntentDataType.PERSON_NAME),
      Pair(EntityCategory.PRODUCT, IntentDataType.PRODUCT_NAME),
      Pair(EntityCategory.ORDER, IntentDataType.BUSINESS_NAME),
      Pair(EntityCategory.ORDER, IntentDataType.START_DATETIME),
      Pair(EntityCategory.ORDER, IntentDataType.END_DATETIME),
      Pair(EntityCategory.ORDER, IntentDataType.PRODUCT_NAME),
      Pair(EntityCategory.ORDER, IntentDataType.CONFIRMATION_NUMBER),
      Pair(EntityCategory.ORDER, IntentDataType.PRICE),
      Pair(EntityCategory.ORDER, IntentDataType.TRACKING_NUMBER),
      Pair(EntityCategory.ORDER, IntentDataType.ORDER_CARRIER),
      Pair(EntityCategory.ORDER, IntentDataType.EMAIL),
    )

  private val memoryDateTimeMapping: Map<String, List<String>> =
    mapOf(
      "Reservation_ANDROID_CONTEXT_ENGINE" to listOf("startDateTime.timestamp", "endDateTime.timestamp"),
      "Transportation_ANDROID_CONTEXT_ENGINE" to listOf("departureDateTime.timestamp", "arrivalDateTime.timestamp"),
      "Order_ANDROID_CONTEXT_ENGINE" to listOf("orderDateTime.timestamp", "deliveryDateTime.timestamp"),
      "Event_ANDROID_CONTEXT_ENGINE" to listOf("startDateTime.timestamp", "endDateTime.timestamp"),
    )

  private const val TAG = "MemoryUtils"
}