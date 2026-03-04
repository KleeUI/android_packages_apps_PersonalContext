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

package com.android.personalcontext.magicactions.actions

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.CalendarContract
import android.util.Log
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.magicactions.actions.Parameters.CalendarEventParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.Action as OsiAction
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.shared.proto.Extra
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType
import java.time.Instant

/** Action for creating an event on a calendar. */
class CreateCalendarEventAction(
    override val appContext: Context,
    private val showShortTitle: Boolean = false,
) : Action() {
    override suspend fun buildActionData(
        actionType: ActionType,
        parameters: Parameters,
        pipelineType: PipelineType,
        trampolineActivitySessionId: Long?,
        rejectPastTime: Boolean,
        sourceDataList: List<SourceData>,
        checkAppUsage: Boolean,
    ): ActionData? {
        if (parameters !is CalendarEventParameters) {
            Log.d(TAG, "Invalid params(incorrect type) for create calendar event")
            return null
        }

        // Determine start and end times. If one is missing, default it to be one hour
        // apart from the provided time. Default to 0 if both are missing.
        val validStartTime = parameters.startTimeEpochMillis?.takeIf { it != 0L }
        val validEndTime = parameters.endTimeEpochMillis?.takeIf { it != 0L }

        val startEpochTime = validStartTime ?: validEndTime?.let { it - HOUR_IN_MILLISECONDS }
        val endEpochTime = validEndTime ?: validStartTime?.let { it + HOUR_IN_MILLISECONDS }

        if (rejectPastTime) {
            val currentTime = Instant.now().toEpochMilli()
            if (startEpochTime != null && startEpochTime < currentTime) {
                Log.d(TAG, "Invalid params(start time in the past) for create calendar event")
                return null
            }
        }

        val title =
            if (showShortTitle) {
                appContext.getString(R.string.create_calendar_event_title_short)
            } else {
                appContext.getString(R.string.create_calendar_event_title)
            }
        val calendarIntent =
            Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                if (!parameters.title.isNullOrBlank()) {
                    putExtra(CalendarContract.Events.TITLE, parameters.title)
                }
                if (startEpochTime != null && endEpochTime != null) {
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startEpochTime)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endEpochTime)
                }
                if (!parameters.location.isNullOrBlank()) {
                    putExtra(CalendarContract.Events.EVENT_LOCATION, parameters.location)
                }
            }

        val bestMatchResolveInfo =
            RemoteActionUtils.getBestMatchResolveInfo(appContext, calendarIntent)

        if (bestMatchResolveInfo == null) {
            Log.d(TAG, "Unable to find matching app to handle Calendar action")
            return null
        }
        val icon = iconFromResolveInfo(bestMatchResolveInfo, appContext)

        if (
            checkAppUsage &&
                isAppUsedInDuration(
                    bestMatchResolveInfo.activityInfo.packageName,
                    DEFAULT_APP_USAGE_DURATION,
                ) == false
        ) {
            Log.d(TAG, "Calendar app not used recently, not creating calendar event.")
            return null
        }

        val actionIntentBuilder = ActionIntent.newBuilder()

        actionIntentBuilder.setAction(OsiAction.ACTION_INSERT)
        actionIntentBuilder.setDataUri(CalendarContract.Events.CONTENT_URI.toString())

        val titleExtraBuilder = Extra.newBuilder()
        titleExtraBuilder.setKey(CalendarContract.Events.TITLE)
        titleExtraBuilder.setStringValue(parameters.title ?: "")
        actionIntentBuilder.addExtras(titleExtraBuilder.build())

        if (startEpochTime != null && endEpochTime != null) {
            val beginTimeExtraBuilder = Extra.newBuilder()
            beginTimeExtraBuilder.setKey(CalendarContract.EXTRA_EVENT_BEGIN_TIME)
            beginTimeExtraBuilder.setLongValue(startEpochTime)
            actionIntentBuilder.addExtras(beginTimeExtraBuilder.build())

            val endTimeExtraBuilder = Extra.newBuilder()
            endTimeExtraBuilder.setKey(CalendarContract.EXTRA_EVENT_END_TIME)
            endTimeExtraBuilder.setLongValue(endEpochTime)
            actionIntentBuilder.addExtras(endTimeExtraBuilder.build())
        }

        if (parameters.location != null) {
            val locationExtraBuilder = Extra.newBuilder()
            locationExtraBuilder.setKey(CalendarContract.Events.EVENT_LOCATION)
            locationExtraBuilder.setStringValue(parameters.location)
            actionIntentBuilder.addExtras(locationExtraBuilder.build())
        }

        val (intent, actionIntent) = calendarIntent to actionIntentBuilder.build()

        val bestMatchAppName = RemoteActionUtils.getBestMatchAppName(appContext, intent) ?: ""
        val description =
            appContext.getString(R.string.create_calendar_event_description, bestMatchAppName)

        val actionDataBuilder =
            ActionDataBuilder(appContext).apply {
                this.actionType = actionType
                this.text = title
                this.icon = icon
                this.description = description
                this.sourceDataList = sourceDataList
            }

        if (pipelineType == PipelineType.TOKEN_INTENT) {
            if (trampolineActivitySessionId == null) return null
            val trampolineActivityIntent =
                buildTrampolineActivityIntentWithExtras(
                    appContext,
                    Bundle().apply {
                        putLong(SESSION_ID_KEY, trampolineActivitySessionId)
                        putLong(ACTION_KEY, actionType.number.toLong())
                    },
                )
            actionDataBuilder.apply {
                this.requestCode = Intent.ACTION_INSERT.hashCode()
                setIntents(
                    intent = trampolineActivityIntent,
                    packageResolveIntent = intent,
                    actionIntent = ActionIntent.newBuilder().build(),
                )
            }
            return actionDataBuilder.build()
        }
        val remoteAction =
            RemoteActionUtils.buildRemoteAction(
                appContext,
                title,
                description,
                intent.hashCode(),
                intent,
            )

        val builder = AttributionChipData.newBuilder()

        // Set chipImage
        remoteAction?.icon?.serializeToByteString(appContext)?.let { imageByteString ->
            builder.setChipImage(imageByteString)
        }

        // Determine chipLabel value
        val actualTitle = parameters.title?.takeIf { it.isNotBlank() }
        val actualLocation = parameters.location?.takeIf { it.isNotBlank() }

        val timeRangeStr =
            validStartTime?.let { startTime ->
                val startStr = formatDateTime(startTime)
                validEndTime?.let { endTime -> "$startStr - ${formatDateTime(endTime)}" }
                    ?: startStr
            }

        val chipLabelValue =
            when {
                actualTitle != null && timeRangeStr != null && actualLocation != null ->
                    appContext.getString(
                        R.string.create_calendar_event_chip_title_time_location,
                        actualTitle,
                        timeRangeStr,
                        actualLocation,
                    )

                actualTitle != null && timeRangeStr != null ->
                    appContext.getString(
                        R.string.create_calendar_event_chip_title_time,
                        actualTitle,
                        timeRangeStr,
                    )

                actualTitle != null && actualLocation != null ->
                    appContext.getString(
                        R.string.create_calendar_event_chip_title_location,
                        actualTitle,
                        actualLocation,
                    )

                timeRangeStr != null && actualLocation != null ->
                    appContext.getString(
                        R.string.create_calendar_event_chip_time_location,
                        timeRangeStr,
                        actualLocation,
                    )

                actualTitle != null ->
                    appContext.getString(R.string.create_calendar_event_chip_title, actualTitle)

                timeRangeStr != null ->
                    appContext.getString(R.string.create_calendar_event_chip_time, timeRangeStr)

                actualLocation != null ->
                    appContext.getString(
                        R.string.create_calendar_event_chip_location,
                        actualLocation,
                    )

                else -> appContext.getString(R.string.create_calendar_event_chip_basic)
            }

        builder.setChipLabel(chipLabelValue)

        val attributionChipData = builder.build()

        return ActionData(
            actionType = actionType,
            text = title,
            icon = icon,
            description = description,
            intent = intent,
            actionIntent = actionIntent,
            remoteAction = remoteAction,
            attributionDialogData =
                emptyList<AttributionInfo>()
                    .toAttributionDialogDataProto(appContext, clientSessionId = ""),
            attributionChipData = attributionChipData,
            attributionPendingIntent =
                createAttributionPendingIntent(
                    appContext,
                    emptyList<AttributionInfo>(),
                    clientSessionId = "",
                    attributionChipData = attributionChipData,
                    requestCode = actionType.number,
                ),
            suggestionMetadata =
                SuggestionMetadata.newBuilder().addAllCandidateSourceData(sourceDataList).build(),
        )
    }

    private companion object {
        const val TAG = "CreateCalendarEventAction"
        const val HOUR_IN_MILLISECONDS = 3600000L
    }
}
