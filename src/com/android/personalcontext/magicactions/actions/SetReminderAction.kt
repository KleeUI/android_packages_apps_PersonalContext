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
import android.util.Slog
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.magicactions.actions.Parameters.SetReminderParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.Action as OsiAction
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.shared.proto.Extra
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import java.time.Instant

/** Action for setting a reminder. */
data class SetReminderAction(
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
        if (parameters !is SetReminderParameters) return null

        if (rejectPastTime) {
            val currentTime = Instant.now().toEpochMilli()
            parameters.startTimeEpochMillis?.run {
                if (this < currentTime) {
                    return null
                }
            }
        }

        // If the title is not provided, open the reminder app with no specific title.
        val reminderTitle = parameters.title ?: ""
        val title =
            if (showShortTitle) {
                appContext.getString(R.string.set_reminder_title_short)
            } else {
                appContext.getString(R.string.set_reminder_title)
            }
        val intent =
            Intent(Intent.ACTION_CREATE_REMINDER).apply {
                putExtra(Intent.EXTRA_TITLE, reminderTitle)
                if (
                    parameters.startTimeEpochMillis != null && parameters.startTimeEpochMillis > 0
                ) {
                    putExtra(Intent.EXTRA_TIME, parameters.startTimeEpochMillis)
                }
            }

        val bestMatchResolveInfo = RemoteActionUtils.getBestMatchResolveInfo(appContext, intent)

        if (bestMatchResolveInfo == null) {
            Slog.d(TAG, "No Reminder app found")
            return null
        }

        if (
            checkAppUsage &&
                isAppUsedInDuration(
                    bestMatchResolveInfo.activityInfo.packageName,
                    DEFAULT_APP_USAGE_DURATION,
                ) == false
        ) {
            Slog.d(
                TAG,
                "Reminder app is not used in the past ${DEFAULT_APP_USAGE_DURATION.toDays()} days, returning null",
            )
            return null
        }

        val bestMatchAppName = bestMatchResolveInfo.loadLabel(appContext.packageManager).toString()
        val description = appContext.getString(R.string.set_reminder_description, bestMatchAppName)
        val actionDataBuilder =
            ActionDataBuilder(appContext).apply {
                this.actionType = actionType
                this.text = title
                this.description = description
                this.enableOneTapForCueBar = true
                this.sourceDataList = sourceDataList
                this.parameters = parameters
            }

        // If a reminder app is not installed, return null.
        if (RemoteActionUtils.getBestMatchResolveInfo(appContext, intent) == null) {
            return null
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
                this.requestCode = Intent.ACTION_VIEW.hashCode()
                setIntents(
                    intent = trampolineActivityIntent,
                    packageResolveIntent = intent,
                    actionIntent = ActionIntent.getDefaultInstance(),
                )
            }
            return actionDataBuilder.build()
        }

        val remoteAction =
            RemoteActionUtils.buildRemoteAction(
                appContext,
                title,
                description,
                Intent.ACTION_CREATE_REMINDER.hashCode(),
                intent,
            )

        // Build AttributionChipData using proto builder
        val chipDataBuilder = AttributionChipData.newBuilder()
        val chipLabel =
            parameters.startTimeEpochMillis?.let {
                appContext.getString(
                    R.string.set_reminder_action_chip_label_with_time,
                    parameters.title ?: "",
                    formatDateTime(it),
                )
            }
                ?: appContext.getString(
                    R.string.set_reminder_action_chip_label_no_time,
                    parameters.title ?: "",
                )
        chipDataBuilder.setChipLabel(chipLabel)
        remoteAction?.icon?.serializeToByteString(appContext)?.let {
            chipDataBuilder.setChipImage(it)
        }
        val attributionChipData = chipDataBuilder.build()

        // Build ActionIntent using proto builder
        val actionIntentBuilder = ActionIntent.newBuilder()
        actionIntentBuilder.setAction(OsiAction.ACTION_SET_REMINDER)

        val titleExtraBuilder = Extra.newBuilder()
        titleExtraBuilder.setKey(Intent.EXTRA_TITLE)
        titleExtraBuilder.setStringValue(reminderTitle)
        actionIntentBuilder.addExtras(titleExtraBuilder.build())

        if (parameters.startTimeEpochMillis != null && parameters.startTimeEpochMillis > 0) {
            val timeExtraBuilder = Extra.newBuilder()
            timeExtraBuilder.setKey(Intent.EXTRA_TIME)
            timeExtraBuilder.setLongValue(parameters.startTimeEpochMillis)
            actionIntentBuilder.addExtras(timeExtraBuilder.build())
        }
        val actionIntent = actionIntentBuilder.build()

        // Build SuggestionMetadata using proto builder
        val metadataBuilder = SuggestionMetadata.newBuilder()
        metadataBuilder.addAllCandidateSourceData(sourceDataList)
        val suggestionMetadata = metadataBuilder.build()

        return ActionData(
            actionType = actionType,
            text = title,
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
            suggestionMetadata = suggestionMetadata,
            parameters = parameters,
        )
    }

    private companion object {
        const val TAG = "SetReminderAction"
    }
}
