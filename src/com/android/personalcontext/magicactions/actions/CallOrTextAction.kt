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
import android.telephony.PhoneNumberUtils
import android.util.Log
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.common.utils.SerializableBitmap.serializeToByteString
import com.android.personalcontext.magicactions.actions.Parameters.CallOrTextParameters
import com.android.personalcontext.magicactions.util.IconInfo
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.RemoteActionUtils
import com.android.personalcontext.shared.RemoteActionUtils.buildRemoteAction
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.Action as OsiAction
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType

/** Action for calling or texting someone. */
class CallOrTextAction(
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
        if (parameters !is CallOrTextParameters) return null
        val (title, description) =
            when (parameters.method) {
                CallOrTextMethod.CALL -> {
                    Pair(
                        if (showShortTitle || parameters.personName.isNullOrBlank()) {
                            appContext.getString(R.string.call_title_short)
                        } else {
                            appContext.getString(R.string.call_title, parameters.personName)
                        },
                        appContext.getString(R.string.call_description, parameters.personName),
                    )
                }
                CallOrTextMethod.TEXT -> {
                    Pair(
                        if (showShortTitle || parameters.personName.isNullOrBlank()) {
                            appContext.getString(R.string.text_title_short)
                        } else {
                            appContext.getString(R.string.text_title, parameters.personName)
                        },
                        appContext.getString(R.string.text_description, parameters.personName),
                    )
                }
            }

        val targetIntent =
            when (parameters.method) {
                CallOrTextMethod.CALL -> {
                    Intent(Intent.ACTION_DIAL)
                }
                CallOrTextMethod.TEXT -> {
                    Intent(Intent.ACTION_SENDTO).apply { data = "smsto:".toUri() }
                }
            }

        val bestMatchResolveInfo =
            RemoteActionUtils.getBestMatchResolveInfo(appContext, targetIntent)
        if (bestMatchResolveInfo == null) {
            return null
        }
        val icon = iconFromResolveInfo(bestMatchResolveInfo, appContext)

        // Set trampoline activity intent for PipelineType.TOKEN_INTENT.
        if (pipelineType == PipelineType.TOKEN_INTENT) {
            if (trampolineActivitySessionId == null) return null
            val trampolineActivityIntent =
                buildTrampolineActivityIntentWithExtras(
                    appContext,
                    Bundle().apply {
                        putLong(Action.SESSION_ID_KEY, trampolineActivitySessionId)
                        putLong(Action.ACTION_KEY, actionType.number.toLong())
                    },
                )

            return ActionData(
                actionType = actionType,
                text = title,
                icon = icon,
                description = description,
                intent = trampolineActivityIntent,
                actionIntent = ActionIntent.newBuilder().build(),
                remoteAction =
                    trampolineActivityIntent.buildRemoteAction(
                        appContext,
                        title,
                        description,
                        activityInfo = bestMatchResolveInfo.activityInfo,
                        iconInfo =
                            when (parameters.method) {
                                CallOrTextMethod.CALL ->
                                    IconInfo(R.drawable.gs_call_vd_theme_24, "")
                                CallOrTextMethod.TEXT -> IconInfo(R.drawable.gs_sms_vd_theme_24, "")
                            },
                    ),
                enableOneTapForCueBar = true,
                suggestionMetadata =
                    SuggestionMetadata.newBuilder()
                        .addAllCandidateSourceData(sourceDataList)
                        .build(),
                parameters = parameters,
            )
        }

        // E164 format is required for the intent.
        // TODO: This can fail for some special cases like numbers from network providers. These
        // are numbers that one can dial to view voicemail. These should not be prefixed with the
        // international country code.
        val phoneNumber =
            parameters.phoneNumber?.let { number ->
                PhoneNumberUtils.formatNumberToE164(
                    number,
                    // If the given phoneNumber is in international format, i.e. starts with a +,
                    // the locale/country code argument is ignored.
                    getPrimaryLocaleInRegionCode(),
                )
            } ?: ""

        // We don't want to show Call or Text for empty numbers (besides Context Menu case or
        // Token_Param)
        if (pipelineType == PipelineType.E2E && phoneNumber.isEmpty()) {
            Log.d(TAG, "Empty phone number")
            return null
        }

        val callData = "tel:$phoneNumber"
        val textData = "smsto:$phoneNumber"
        val intent =
            when (parameters.method) {
                CallOrTextMethod.CALL -> {
                    Intent(Intent.ACTION_DIAL).apply {
                        data = callData.toUri()
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                CallOrTextMethod.TEXT -> {
                    Intent(Intent.ACTION_SENDTO).apply {
                        data = textData.toUri()
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        if (!parameters.summary.isNullOrEmpty()) {
                            putExtra("sms_body", parameters.summary)
                        }
                    }
                }
            }
        val actionIntentBuilder = ActionIntent.newBuilder()
        when (parameters.method) {
            CallOrTextMethod.CALL -> {
                actionIntentBuilder.setAction(OsiAction.ACTION_DIAL).setDataUri(callData)
            }
            CallOrTextMethod.TEXT -> {
                actionIntentBuilder.setAction(OsiAction.ACTION_SENDTO).setDataUri(textData)
            }
        }
        val actionIntent = actionIntentBuilder.build()

        val chipLabel =
            when (parameters.method) {
                CallOrTextMethod.CALL -> {
                    appContext.getString(R.string.call_or_text_action_chip_call_label, phoneNumber)
                }
                CallOrTextMethod.TEXT -> {
                    appContext.getString(R.string.call_or_text_action_chip_text_label, phoneNumber)
                }
            }
        val remoteAction =
            intent.buildRemoteAction(
                appContext,
                title,
                description,
                activityInfo = bestMatchResolveInfo.activityInfo,
                iconInfo =
                    when (parameters.method) {
                        CallOrTextMethod.CALL -> IconInfo(R.drawable.gs_call_vd_theme_24, "")
                        CallOrTextMethod.TEXT -> IconInfo(R.drawable.gs_sms_vd_theme_24, "")
                    },
            )
        val attributionChipDataBuilder = AttributionChipData.newBuilder().setChipLabel(chipLabel)
        remoteAction?.icon?.serializeToByteString(appContext)?.let { byteString ->
            attributionChipDataBuilder.chipImage = byteString
        }
        val attributionChipData = attributionChipDataBuilder.build()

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
            enableOneTapForCueBar = true,
            suggestionMetadata =
                SuggestionMetadata.newBuilder().addAllCandidateSourceData(sourceDataList).build(),
            parameters = parameters,
        )
    }

    private fun getPrimaryLocaleInRegionCode(): String {
        val localeList = LocaleListCompat.getAdjustedDefault()
        val primaryLocale = if (localeList.isEmpty()) null else localeList[0]
        if (primaryLocale == null) {
            Log.d(TAG, "Null locale")
        }
        Log.d(TAG, "Local is ${primaryLocale?.country}")
        return primaryLocale?.country ?: ""
    }

    companion object {
        const val TAG = "CallOrTextAction"
    }
}
