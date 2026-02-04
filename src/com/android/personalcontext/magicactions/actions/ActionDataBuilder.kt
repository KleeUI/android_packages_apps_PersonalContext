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

import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Bundle
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.attribution.proto.AttributionDialogData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData

/** The builder class to build intent for magic actions. */
class ActionDataBuilder(private val appContext: Context) {
    var actionType: ActionType? = null
    var text: String = ""
    var icon: Icon? = null
    var description: String = ""
    var intent: Intent? = null
    var packageResolveIntent: Intent? = null
    var actionIntent: ActionIntent? = null
    var remoteAction: RemoteAction? = null
    var enableOneTapForCueBar: Boolean = false
    var extras: Bundle? = null
    var attributionDialogData: AttributionDialogData? = null
    var attributionChipData: AttributionChipData? = null
    var requestCode: Int = 0
    var actionChipLabel: String = ""
    var iconId: Int = 0
    var iconPackageName: String = ""
    var sourceDataList: List<SourceData> = emptyList()
    var parameters: Parameters? = null

    /** Sets all the intents and remote action associated with the action. */
    fun setIntents(
        intent: Intent,
        packageResolveIntent: Intent? = null,
        actionIntent: ActionIntent,
    ) {
        this.intent = intent
        this.packageResolveIntent = packageResolveIntent
        this.actionIntent = actionIntent
    }

    /**
     * Constructs the final, immutable [ActionData] object and validates that all required fields
     * have been set.
     *
     * @return The fully configured [ActionData] object.
     * @throws IllegalStateException if a required field (like text or intent) was not set.
     */
    fun build(): ActionData {
        // Use requireNotNull for clean, concise validation of required fields
        val confirmedActionType = requireNotNull(actionType) { "actionType must be set." }
        val confirmedText = requireNotNull(text) { "text must be set." }
        val confirmedIcon = requireNotNull(icon) { "Icon must be set" }
        val confirmedDescription = requireNotNull(description) { "description must be set." }
        val confirmedIntent = requireNotNull(intent) { "intent must be set." }
        val confirmedActionIntent = requireNotNull(actionIntent) { "actionIntent must be set." }
        val confirmedPackageResolveIntent =
            requireNotNull(packageResolveIntent) { "packageResolveIntent must be set." }
        remoteAction =
            RemoteActionUtils.buildRemoteAction(
                appContext,
                confirmedText,
                confirmedDescription,
                requestCode,
                confirmedIntent,
                confirmedPackageResolveIntent,
                iconId = iconId,
                iconPackageName = iconPackageName,
            )

        attributionDialogData =
            emptyList<AttributionInfo>()
                .toAttributionDialogDataProto(appContext, clientSessionId = "")

        val builder = AttributionChipData.newBuilder()

        remoteAction?.icon?.serializeToByteString(appContext)?.let { imageByteString ->
            builder.setChipImage(imageByteString)
        }

        builder.setChipLabel(actionChipLabel)

        val attributionChipData = builder.build()

        return ActionData(
            actionType = confirmedActionType,
            text = confirmedText,
            icon = confirmedIcon,
            description = confirmedDescription,
            intent = confirmedIntent,
            actionIntent = confirmedActionIntent,
            remoteAction = this.remoteAction,
            enableOneTapForCueBar = this.enableOneTapForCueBar,
            extras = this.extras,
            attributionDialogData = this.attributionDialogData,
            attributionChipData = this.attributionChipData,
            attributionPendingIntent =
                createAttributionPendingIntent(
                    appContext,
                    emptyList<AttributionInfo>(),
                    clientSessionId = "",
                    attributionChipData = this.attributionChipData,
                    requestCode = confirmedActionType.number,
                ),
            suggestionMetadata =
                SuggestionMetadata.newBuilder().addAllCandidateSourceData(sourceDataList).build(),
            parameters = this.parameters,
        )
    }
}
