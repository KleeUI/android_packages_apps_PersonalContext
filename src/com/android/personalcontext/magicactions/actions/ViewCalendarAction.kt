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
import android.util.Log
import androidx.core.net.toUri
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
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType

/** Action for viewing a calendar. */
class ViewCalendarAction(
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
        if (parameters !is CalendarEventParameters) return null

        // If the start time is not provided, open the calendar app with no specific date.
        val startTimeEpochMillis = parameters.startTimeEpochMillis ?: 0L
        val data = "content://com.android.calendar/time/$startTimeEpochMillis"
        val mimeType = "time/epoch"

        val title =
            if (showShortTitle) {
                appContext.getString(R.string.view_calendar_title_short)
            } else {
                appContext.getString(R.string.view_calendar_title)
            }
        val calendarIntent =
            Intent(Intent.ACTION_VIEW).apply { setDataAndType(data.toUri(), mimeType) }
        val bestMatchResolveInfo =
            RemoteActionUtils.getBestMatchResolveInfo(appContext, calendarIntent)

        if (bestMatchResolveInfo == null) {
            Log.d(TAG, "No matching Calendar app found")
            return null
        }
        val icon = iconFromResolveInfo(bestMatchResolveInfo, appContext)

        if (
            checkAppUsage &&
                !isAppUsedInDuration(
                    bestMatchResolveInfo.activityInfo.packageName,
                    DEFAULT_APP_USAGE_DURATION,
                )
        ) {
            Log.d(TAG, "Calendar app not used recently")
            return null
        }

        val appActionIntent =
            ActionIntent.newBuilder()
                .setAction(OsiAction.ACTION_VIEW)
                .setDataUri(data)
                .setType(mimeType)
                .build()
        val intent = calendarIntent
        val actionIntent = appActionIntent
        val bestMatchAppName = bestMatchResolveInfo.loadLabel(appContext.packageManager).toString()
        val description = appContext.getString(R.string.view_calendar_description, bestMatchAppName)
        val actionDataBuilder =
            ActionDataBuilder(appContext).apply {
                this.actionType = actionType
                this.text = title
                this.icon = icon
                this.description = description
                this.enableOneTapForCueBar = true
                this.requestCode = Intent.ACTION_VIEW.hashCode()
                this.sourceDataList = sourceDataList
                this.parameters = parameters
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
            actionDataBuilder.setIntents(
                intent = trampolineActivityIntent,
                packageResolveIntent = intent,
                actionIntent = ActionIntent.getDefaultInstance(),
            )
            return actionDataBuilder.build()
        }

        val remoteAction =
            RemoteActionUtils.buildRemoteAction(
                appContext,
                title,
                description,
                Intent.ACTION_VIEW.hashCode(),
                intent,
            )
        val attributionChipDataBuilder = AttributionChipData.newBuilder()
        remoteAction?.icon?.serializeToByteString(appContext)?.let {
            attributionChipDataBuilder.setChipImage(it)
        }
        attributionChipDataBuilder.setChipLabel(
            parameters.startTimeEpochMillis?.let {
                appContext.getString(
                    R.string.view_calendar_action_chip_label_with_time,
                    formatDateTime(it),
                )
            } ?: appContext.getString(R.string.view_calendar_action_chip_label_no_time)
        )
        val attributionChipData = attributionChipDataBuilder.build()

        return ActionData(
            actionType = actionType,
            text = title,
            icon = icon,
            description = description,
            intent = intent,
            actionIntent = actionIntent,
            enableOneTapForCueBar = true,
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
            parameters = parameters,
        )
    }

    private companion object {
        const val TAG = "ViewCalendarAction"
    }
}
