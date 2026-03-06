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
import com.android.personalcontext.common.utils.DeeplinkUtils
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.magicactions.util.IconInfo
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.RemoteActionUtils.buildRemoteAction
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Action for returning an email deeplink */
data class OpenEmailAction(override val appContext: Context) : Action() {

    override suspend fun buildActionData(
        actionType: ActionType,
        parameters: Parameters,
        pipelineType: PipelineType,
        trampolineActivitySessionId: Long?,
        rejectPastTime: Boolean,
        sourceDataList: List<SourceData>,
        checkAppUsage: Boolean,
    ): ActionData? {
        if (
            parameters !is Parameters.OpenEmailParameters ||
                parameters.emailAppPackage.isNullOrBlank() ||
                (pipelineType != PipelineType.TOKEN_INTENT &&
                    parameters.emailDeeplink.isNullOrEmpty())
        ) {
            Log.d(TAG, "Parameters incorrect to open email")
            return null
        }

        val openEmailIntent =
            Intent(Intent.ACTION_VIEW)
                .setPackage(parameters.emailAppPackage)
                .setData(parameters.emailDeeplink?.toUri())
        val bestMatchResolveInfo =
            RemoteActionUtils.getBestMatchResolveInfo(appContext, openEmailIntent)

        if (
            bestMatchResolveInfo == null ||
                bestMatchResolveInfo.loadLabel(appContext.packageManager).isNullOrEmpty()
        ) {
            Log.d(TAG, "Matching email app with required information not found")
            return null
        }
        val icon = iconFromResolveInfo(bestMatchResolveInfo, appContext)

        val chipTitle = appContext.getString(R.string.open_email_title)
        val emailTitle = parameters.emailTitle
        val openEmailAppName = bestMatchResolveInfo.loadLabel(appContext.packageManager).toString()
        val description =
            if (emailTitle.isNullOrBlank()) {
                appContext.getString(R.string.open_email_description_no_title, openEmailAppName)
            } else {
                appContext.getString(R.string.open_email_description, emailTitle, openEmailAppName)
            }
        val iconInfo =
            IconInfo(
                bestMatchResolveInfo.icon,
                bestMatchResolveInfo.activityInfo?.packageName ?: "",
            )
        val intent = Intent()
        val actionDataBuilder =
            ActionDataBuilder(appContext).apply {
                this.actionType = actionType
                this.text = chipTitle
                this.icon = icon
                this.description = description
                this.iconPackageName = iconInfo.packageName
                this.iconId = iconInfo.id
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

        val pendingIntent =
            DeeplinkUtils.createPendingIntent(
                appContext,
                URLDecoder.decode(parameters.emailDeeplink, StandardCharsets.UTF_8),
                DataSource.EMAIL,
            )

        if (pendingIntent == null) {
            Log.d(TAG, "failed to create pending intent for open email action")
            return null
        }

        val remoteAction = pendingIntent.buildRemoteAction(chipTitle, description, iconInfo)

        // attributionChipData using standard builder syntax
        val attributionChipDataBuilder = AttributionChipData.newBuilder()
        remoteAction?.icon?.serializeToByteString(appContext)?.let { byteString ->
            attributionChipDataBuilder.setChipImage(byteString)
        }
        val chipLabel =
            when (emailTitle.isNullOrBlank()) {
                true -> {
                    Log.d(TAG, "Email title is null or blank")
                    appContext.getString(R.string.open_email_action_chip_label_no_title)
                }

                else -> {
                    Log.d(TAG, "Email title is: $emailTitle")
                    appContext.getString(R.string.open_email_action_chip_label, emailTitle)
                }
            }
        attributionChipDataBuilder.setChipLabel(chipLabel)
        val attributionChipData = attributionChipDataBuilder.build()

        // suggestionMetadata using standard builder syntax
        val suggestionMetadata =
            SuggestionMetadata.newBuilder().addAllCandidateSourceData(sourceDataList).build()

        return ActionData(
            actionType = actionType,
            text = chipTitle,
            icon = icon,
            description = description,
            intent = intent,
            actionIntent = ActionIntent.getDefaultInstance(),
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
        const val TAG = "OpenEmailAction"
    }
}
