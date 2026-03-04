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
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.magicactions.actions.Parameters.SharePhotoParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType

/** Action for sending sharing a photo or album. */
class SharePhotoAction(override val appContext: Context) : Action() {
    override suspend fun buildActionData(
        actionType: ActionType,
        parameters: Parameters,
        pipelineType: PipelineType,
        trampolineActivitySessionId: Long?,
        rejectPastTime: Boolean,
        sourceDataList: List<SourceData>,
        checkAppUsage: Boolean,
    ): ActionData? {
        if (parameters !is SharePhotoParameters || parameters.query?.isEmpty() ?: false) {
            return null
        }

        val intent =
            Intent(Intent.ACTION_GET_CONTENT).putExtra(Intent.EXTRA_CONTENT_QUERY, parameters.query)
        val bestMatchResolveInfo = RemoteActionUtils.getBestMatchResolveInfo(appContext, intent)

        if (bestMatchResolveInfo == null) {
            Log.d(TAG, "Matching Photos app not found")
            return null
        }
        val icon = iconFromResolveInfo(bestMatchResolveInfo, appContext)

        val title = appContext.getString(R.string.share_photo_title)
        val sharePhotosAppName =
            bestMatchResolveInfo.loadLabel(appContext.packageManager)?.toString() ?: ""
        val description = appContext.getString(R.string.share_photo_description, sharePhotosAppName)
        val actionDataBuilder =
            ActionDataBuilder(appContext).apply {
                this.actionType = actionType
                this.text = title
                this.icon = icon
                this.description = description
                this.requestCode = Intent.ACTION_VIEW.hashCode()
                this.enableOneTapForCueBar = true
                this.sourceDataList = sourceDataList
                this.parameters = parameters
            }
        val extras = Bundle()
        extras.putString(Intent.EXTRA_CONTENT_QUERY, parameters.query)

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
                requestCode = Intent.ACTION_GET_CONTENT.hashCode(),
                intent,
            )
        val attributionChipDataBuilder =
            AttributionChipData.newBuilder().let { it ->
                remoteAction?.icon?.serializeToByteString(appContext)?.let { imageBytes ->
                    it.setChipImage(imageBytes)
                }
                it.setChipLabel(
                    appContext.getString(R.string.share_photo_action_chip_label, parameters.query)
                )
            }
        val attributionChipData = attributionChipDataBuilder.build()
        return ActionData(
            actionType = actionType,
            text = title,
            icon = icon,
            description = description,
            intent = intent,
            actionIntent = ActionIntent.getDefaultInstance(),
            enableOneTapForCueBar = true,
            remoteAction = remoteAction,
            extras = extras,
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

    companion object {
        const val TAG = "SharePhotoAction"
    }
}
