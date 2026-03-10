/*
 * Copyright (C) 2026 The Android Open Source Project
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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Icon
import android.provider.Settings
import android.util.Log
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.magicactions.actions.Parameters.PlaceRecommendationParameters
import com.android.personalcontext.magicactions.appfunctions.AppFunctionUtils
import com.android.personalcontext.magicactions.appfunctions.schemas.APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST
import com.android.personalcontext.magicactions.appfunctions.schemas.APP_FUNCTION_SCHEMA_NAME_INVOKE_TEXT_QUERY_INTELLIGENT_ASSIST
import com.android.personalcontext.magicactions.appfunctions.schemas.APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST
import com.android.personalcontext.magicactions.appfunctions.schemas.TextQueryIntelligentAssistParams
import com.android.personalcontext.magicactions.util.IconInfo
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.shared.attribution.AttributionUtils.createAttributionPendingIntent
import com.android.personalcontext.shared.attribution.AttributionUtils.toAttributionDialogDataProto
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType

/** Action starting the default Assistant UI to recommend a place. */
class PlacesRecommendationAction(
    override val appContext: Context,
    private val shouldAutoSubmit: Boolean,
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
        if (
            parameters !is PlaceRecommendationParameters ||
                (pipelineType != PipelineType.TOKEN_INTENT && parameters.query.isEmpty())
        ) {
            Log.e(TAG, "Incorrect parameters for PlaceRecommendationAction")
            return null
        }

        // For TOKEN_INTENT pipeline, the Place Recommendation action is currently unsupported.
        if (pipelineType == PipelineType.TOKEN_INTENT) {
            Log.e(TAG, "Incorrect PipelineType for PlaceRecommendationAction")
            return null
        }

        val title = appContext.getString(R.string.place_recommendation_title)
        val applicationInfo = getApplicationInfoForCurrentAssistant(appContext)

        if (applicationInfo == null) {
            Log.e(TAG, "Unable to retrieve ApplicationInfo for default assistant app")
            return null
        }
        val appFunctionManager = AppFunctionManager.getInstance(appContext)
        if (appFunctionManager == null) {
            Log.e(TAG, "Unable to retrieve AppFunctionManager")
            return null
        }

        val appFunctionExecutionInfo =
            constructAppFunctionInfo(
                appContext,
                appFunctionManager,
                parameters,
                applicationInfo.packageName,
            )

        if (appFunctionExecutionInfo == null) {
            Log.e(TAG, "Unable to construct appropriate AppFunction for MagicAction")
            return null
        }

        val assistantAppName =
            applicationInfo.loadLabel(appContext.packageManager).toString()
                ?: appContext.getString(R.string.assistant)
        val description =
            appContext.getString(R.string.place_recommendation_description, assistantAppName)
        val assistantIconInfo = getIconInfoForCurrentAssistant(applicationInfo)

        val launchIntent =
            Intent().apply {
                putExtra(
                    AppFunctionUtils.EXTRA_EXECUTE_APP_FUNCTION_REQUEST,
                    appFunctionExecutionInfo.toPlatformExecuteAppFunctionRequest(),
                )

                putExtra(AppFunctionUtils.EXTRA_LAUNCH_PENDING_INTENT_FROM_RESPONSE, false)

                setComponent(AppFunctionUtils.PROXY_ACTIVITY_COMPONENT)
            }

        val attributionChipDataBuilder = AttributionChipData.newBuilder()
        attributionChipDataBuilder.chipLabel =
            appContext.getString(R.string.ask_assistant, assistantAppName, parameters.query)
        val attributionChipData = attributionChipDataBuilder.build()

        return ActionData(
            actionType = actionType,
            text = title,
            icon = Icon.createWithResource(assistantIconInfo.packageName, assistantIconInfo.id),
            description = description,
            intent = launchIntent,
            actionIntent = ActionIntent.getDefaultInstance(),
            remoteAction = null,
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

    private fun getApplicationInfoForCurrentAssistant(appContext: Context): ApplicationInfo? {
        val setting =
            Settings.Secure.getString(appContext.contentResolver, SECURE_SETTING_KEY_ASSISTANT)
        val defaultComponentName = ComponentName.unflattenFromString(setting) ?: return null
        return appContext.packageManager.getApplicationInfo(defaultComponentName.packageName, 0)
    }

    private fun getIconInfoForCurrentAssistant(applicationInfo: ApplicationInfo): IconInfo {
        if (applicationInfo.icon != 0) {
            return IconInfo(applicationInfo.icon, applicationInfo.packageName)
        }
        return IconInfo(android.R.drawable.ic_menu_more, applicationInfo.packageName)
    }

    private suspend fun constructAppFunctionInfo(
        appContext: Context,
        appFunctionManager: AppFunctionManager,
        params: PlaceRecommendationParameters,
        assistantPackageName: String,
    ): ExecuteAppFunctionRequest? {

        val fulfillmentAppFunctionSearchSpec =
            AppFunctionSearchSpec(
                packageNames = setOf(assistantPackageName),
                schemaCategory = APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST,
                schemaName = APP_FUNCTION_SCHEMA_NAME_INVOKE_TEXT_QUERY_INTELLIGENT_ASSIST,
                minSchemaVersion = APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST,
            )

        val fulfillmentFunctionMetadata =
            AppFunctionUtils.getAppFunctionMetadataOrNull(
                appFunctionManager,
                fulfillmentAppFunctionSearchSpec,
            )

        if (fulfillmentFunctionMetadata == null) {
            Log.e(TAG, "Unable to obtain appropriate AppFunction to fulfill the given MagicAction")
            return null
        }

        val intelligentAssistParams =
            TextQueryIntelligentAssistParams(
                callingPackageName = appContext.packageName,
                textQuery = params.query,
                autoSubmit = shouldAutoSubmit,
                account = null,
            )

        val appFunctionData =
            AppFunctionData.serialize(
                intelligentAssistParams,
                TextQueryIntelligentAssistParams::class.java,
            )

        return AppFunctionUtils.packAppFunctionExecutionRequest(
            fulfillmentFunctionMetadata,
            appFunctionData,
            "textQueryIntelligentAssistParams",
        )
    }

    private companion object {
        const val SECURE_SETTING_KEY_ASSISTANT = "assistant"
        const val TAG = "PlaceRecommendationAction"
    }
}
