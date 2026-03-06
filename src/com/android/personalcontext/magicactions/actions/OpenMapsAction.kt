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
import androidx.core.net.toUri
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.magicactions.actions.Parameters.OpenMapsParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.Action as OsiAction
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType

/** Action for opening a mapping application. */
data class OpenMapsAction(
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
        // If the query is not provided, do not show the Open Maps action
        if (parameters !is OpenMapsParameters || parameters.query.isNullOrBlank()) return null

        val queryLocation = "geo:0,0?q=${parameters.query}"

        val title =
            if (showShortTitle) {
                appContext.getString(R.string.open_map_title_short)
            } else {
                appContext.getString(R.string.open_map_title)
            }
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                data = queryLocation.toUri()
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        val bestMatchResolveInfo = RemoteActionUtils.getBestMatchResolveInfo(appContext, intent)

        if (bestMatchResolveInfo == null) {
            return null
        }
        val icon = iconFromResolveInfo(bestMatchResolveInfo, appContext)
        val bestMatchAppName = bestMatchResolveInfo.loadLabel(appContext.packageManager).toString()

        val description = appContext.getString(R.string.open_map_description, bestMatchAppName)

        val actionDataBuilder =
            ActionDataBuilder(appContext).apply {
                this.actionType = actionType
                this.text = title
                this.icon = icon
                this.description = description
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

        val builder = AttributionChipData.newBuilder()
        // Set the chip label
        builder.setChipLabel(
            appContext.getString(R.string.open_maps_action_chip_label, parameters.query ?: "")
        )

        // Serialize the icon and set the chip image if available
        val imageByteString = remoteAction?.icon?.serializeToByteString(appContext)
        if (imageByteString != null) {
            builder.setChipImage(imageByteString)
        }
        val attributionChipData = builder.build()

        return ActionData(
            actionType = actionType,
            text = title,
            icon = icon,
            description = description,
            intent = intent,
            actionIntent =
                ActionIntent.newBuilder()
                    .setAction(OsiAction.ACTION_VIEW)
                    .setDataUri(queryLocation)
                    .build(),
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
}
