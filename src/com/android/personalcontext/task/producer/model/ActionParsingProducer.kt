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

package com.android.personalcontext.task.producer.model

import android.content.Context
import android.content.pm.PackageManager
import android.os.Trace
import android.util.Log
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as ProducerTypeInterface
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.config.magicactions.MagicActionsConfig
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.magicactions.actions.Action
import com.android.personalcontext.magicactions.actions.ActionData
import com.android.personalcontext.magicactions.actions.CallOrTextAction
import com.android.personalcontext.magicactions.actions.CallOrTextMethod
import com.android.personalcontext.magicactions.actions.CreateCalendarEventAction
import com.android.personalcontext.magicactions.actions.OpenEmailAction
import com.android.personalcontext.magicactions.actions.OpenMapsAction
import com.android.personalcontext.magicactions.actions.Parameters
import com.android.personalcontext.magicactions.actions.SetReminderAction
import com.android.personalcontext.magicactions.actions.SharePhotoAction
import com.android.personalcontext.magicactions.actions.ViewCalendarAction
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.ActionExtractionDataProto
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterName
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.systrace.SysTraceConstants
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.processor.magicactions.PipelineType
import com.android.personalcontext.task.processor.magicactions.Surface
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Producer that runs after [ActionClassificationProducer] and [ActionParamExtractionProducer] in
 * order to parse the classification result and parameters extracted into a gRPC response
 */
// TODO(b/454377988): add PlaceRecommendationAction and SendPaymentAction support
@Singleton
class ActionParsingProducer
@Inject
internal constructor(
    @param:ApplicationContext private val appContext: Context,
    private val maConfig: MagicActionsConfig,
) : Producer {
    private val packageManager = appContext.packageManager

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        logTraceStart()
        val actionParsingProducerInput = TaskUtils.cast<ActionParsingProducerInput>(input)
        val pipelineType = actionParsingProducerInput.pipelineType
        val parsedActions =
            if (
                actionParsingProducerInput.actionParamExtractionResponse.any {
                    it.actionExtractionDatasList.isNotEmpty()
                }
            ) {
                parseActionsWithActionExtractionData(actionParsingProducerInput, pipelineType)
            } else if (pipelineType == PipelineType.TOKEN_INTENT) {
                // Used for context menu to surface the initial action before parameters are
                // available
                parseActionForTokenIntent(actionParsingProducerInput)
            } else {
                emptyList()
            }
        logTraceEnd()
        Log.i(TAG, "parsedActions=$parsedActions")
        return ActionParsingProducerOutput(parsedActions)
    }

    private suspend fun parseActionsWithActionExtractionData(
        actionParsingProducerInput: ActionParsingProducerInput,
        pipelineType: PipelineType,
    ): List<ParsedAction> {
        logTraceToActionStart()
        return actionParsingProducerInput.actionParamExtractionResponse.mapNotNull { response ->
            val action =
                response.actionType.toAction(appContext, actionParsingProducerInput.showShortTitle)
            logTraceToActionEnd()
            if (action == null) return@mapNotNull null
            logTraceToParamsStart()
            val actionData: ActionData? =
                response.actionExtractionDatasList.toActionParameters(response.actionType)?.let {
                    action
                        .buildActionData(
                            response.actionType,
                            it,
                            pipelineType,
                            actionParsingProducerInput.trampolineActivitySessionId,
                            actionParsingProducerInput.rejectPastTime,
                            actionParsingProducerInput.sourceDataList,
                            maConfig.checkAppUsage,
                        )
                        ?.apply {
                            enableOneTapForCueBar =
                                enableOneTapForCueBar && maConfig.enableOneTapMagicAction
                        }
                }

            if (actionData == null) return@mapNotNull null

            if (action is SharePhotoAction) {
                return@mapNotNull ParsedAction(
                    actionData = actionData,
                    containsQuery = true,
                    containsPii = response.containsPii,
                )
            }
            //            if (action is PlaceRecommendationAction) {
            //                return@mapNotNull ParsedAction(
            //                    actionData = actionData,
            //                    containsQuery = false,
            //                    containsPii = response.containsPii,
            //                )
            //            }

            if (action is OpenEmailAction) {
                return@mapNotNull ParsedAction(
                    actionData = actionData,
                    containsPii = response.containsPii,
                )
            }

            // TODO: b/394157762 Deprecate after passing parcelable from gRPC.
            val bestMatchResolveInfo =
                packageManager
                    .queryIntentActivities(actionData.intent, PackageManager.MATCH_ALL)
                    .firstOrNull()
            bestMatchResolveInfo?.activityInfo ?: return@mapNotNull null

            val packageName = bestMatchResolveInfo.activityInfo.packageName
            val className = bestMatchResolveInfo.activityInfo.name
            if (packageName.isNullOrBlank() || className.isNullOrBlank()) return@mapNotNull null
            logTraceToParamsEnd()
            ParsedAction(actionData = actionData, containsPii = response.containsPii)
        }
    }

    private suspend fun parseActionForTokenIntent(
        actionParsingProducerInput: ActionParsingProducerInput
    ): List<ParsedAction> {
        logTraceToActionStart()
        val parsedActions =
            actionParsingProducerInput.actionParamExtractionResponse.mapNotNull { response ->
                val action =
                    response.actionType.toAction(
                        appContext,
                        actionParsingProducerInput.showShortTitle,
                    )
                logTraceToActionEnd()
                action ?: return@mapNotNull null
                logTraceToParamsStart()
                val actionData =
                    listOf<ActionExtractionDataProto.ActionExtractionData>()
                        .toActionParameters(response.actionType)
                        ?.let {
                            action
                                .buildActionData(
                                    response.actionType,
                                    it,
                                    PipelineType.TOKEN_INTENT,
                                    actionParsingProducerInput.trampolineActivitySessionId,
                                    actionParsingProducerInput.rejectPastTime,
                                    actionParsingProducerInput.sourceDataList,
                                    maConfig.checkAppUsage,
                                )
                                ?.apply {
                                    enableOneTapForCueBar =
                                        enableOneTapForCueBar && maConfig.enableOneTapMagicAction
                                }
                        }
                actionData ?: return@mapNotNull null

                val bestMatchResolveInfo =
                    packageManager
                        .queryIntentActivities(actionData.intent, PackageManager.MATCH_ALL)
                        .firstOrNull()
                bestMatchResolveInfo?.activityInfo ?: return@mapNotNull null

                val packageName = bestMatchResolveInfo.activityInfo.packageName
                val className = bestMatchResolveInfo.activityInfo.name
                if (packageName.isNullOrBlank() || className.isNullOrBlank()) return@mapNotNull null

                ParsedAction(actionData = actionData)
            }
        logTraceToParamsEnd()
        return parsedActions
    }

    private fun ActionType.toAction(appContext: Context, showShortTitle: Boolean): Action? =
        when (this) {
            ActionType.ACTION_TYPE_BROWSE_LOCATION -> OpenMapsAction(appContext, showShortTitle)
            ActionType.ACTION_TYPE_VIEW_CALENDAR -> ViewCalendarAction(appContext, showShortTitle)
            ActionType.ACTION_TYPE_CREATE_CALENDAR ->
                CreateCalendarEventAction(appContext, showShortTitle)
            ActionType.ACTION_TYPE_SEARCH_EMAIL -> OpenEmailAction(appContext)
            ActionType.ACTION_TYPE_SET_REMINDER -> SetReminderAction(appContext, showShortTitle)

            ActionType.ACTION_TYPE_CONTACT,
            ActionType.ACTION_TYPE_CALL,
            ActionType.ACTION_TYPE_TEXT -> CallOrTextAction(appContext, showShortTitle)
            ActionType.ACTION_TYPE_SHARE_PHOTO -> SharePhotoAction(appContext)
            //            ActionType.ACTION_TYPE_PLACE_RECOMMENDATION ->
            //                PlaceRecommendationAction(
            //                    appContext,
            //                    maConfigReader.config.geminiActionsTextQueryAutoSubmitEnabled,
            //                )
            //            ActionType.ACTION_TYPE_SEND_PAYMENT ->
            //                SendPaymentAction(
            //                    appContext,
            //                    clock,
            //                    maConfigReader.config.sendPaymentSupportedPackages,
            //                    showShortTitle,
            //                )
            else -> null
        }

    private fun logTraceStart() {
        Trace.beginAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_COOKIE,
        )
    }

    private fun logTraceEnd() {
        Trace.endAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_COOKIE,
        )
    }

    private fun logTraceToActionStart() {
        Trace.beginAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_COOKIE,
        )
    }

    private fun logTraceToActionEnd() {
        Trace.endAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_COOKIE,
        )
    }

    private fun logTraceToParamsStart() {
        Trace.beginAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_PARAMS_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_PARAMS_COOKIE,
        )
    }

    private fun logTraceToParamsEnd() {
        Trace.endAsyncSection(
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_PARAMS_LABEL,
            SysTraceConstants.MAGIC_ACTIONS_ACTION_PARSING_TO_ACTION_PARAMS_COOKIE,
        )
    }

    private companion object {
        const val TAG = "ActionParsingProducer"
    }
}

private fun List<ActionExtractionDataProto.ActionExtractionData>.toActionParameters(
    actionType: ActionType
): Parameters? {
    val paramMap =
        this.groupBy { it.actionParameter.parameterName }
            .mapValues { entry ->
                entry.value.map { it.actionParameter.parameterValue.plainValue.value }
            }
    return when (actionType) {
        ActionType.ACTION_TYPE_SET_REMINDER -> paramMap.createSetReminderParameters()
        ActionType.ACTION_TYPE_VIEW_CALENDAR -> paramMap.createCalendarEventParameters()
        ActionType.ACTION_TYPE_CREATE_CALENDAR -> paramMap.createCalendarEventParameters()
        ActionType.ACTION_TYPE_BROWSE_LOCATION -> paramMap.createOpenMapsParameters()
        ActionType.ACTION_TYPE_CONTACT -> paramMap.createCallOrTextParameters(actionType)
        ActionType.ACTION_TYPE_CALL -> paramMap.createCallOrTextParameters(actionType)
        ActionType.ACTION_TYPE_TEXT -> paramMap.createCallOrTextParameters(actionType)
        ActionType.ACTION_TYPE_SEARCH_EMAIL -> paramMap.createSearchEmailParameters()
        ActionType.ACTION_TYPE_SHARE_PHOTO -> paramMap.createSharePhotoParameters()
        //        ActionType.ACTION_TYPE_SEND_PAYMENT -> paramMap.createSendPaymentParameters()
        //        ActionType.ACTION_TYPE_PLACE_RECOMMENDATION ->
        // paramMap.createPlaceRecommendationParameters()
        else -> null
    }
}

private fun Map<ParameterName, List<String>>.createSetReminderParameters(): Parameters? {
    val title = this[ParameterName.PARAMETER_NAME_TITLE]?.firstOrNull()
    val startTimeEpochMillis =
        this[ParameterName.PARAMETER_NAME_START]
            ?.firstOrNull()
            ?.toLongOrNull()
            ?.toNonNegativeOrNull()
    val location = this[ParameterName.PARAMETER_NAME_LOCATION]?.firstOrNull()
    return Parameters.SetReminderParameters(title, startTimeEpochMillis, location ?: "")
}

private fun Map<ParameterName, List<String>>.createCalendarEventParameters(): Parameters? {
    val title = this[ParameterName.PARAMETER_NAME_TITLE]?.firstOrNull()
    val startTimeEpochMillis =
        this[ParameterName.PARAMETER_NAME_START]
            ?.firstOrNull()
            ?.toLongOrNull()
            ?.toNonNegativeOrNull()
    val endTimeEpochMillis =
        this[ParameterName.PARAMETER_NAME_END]?.firstOrNull()?.toLongOrNull()?.toNonNegativeOrNull()
    val location = this[ParameterName.PARAMETER_NAME_LOCATION]?.firstOrNull()

    return Parameters.CalendarEventParameters(
        startTimeEpochMillis,
        endTimeEpochMillis,
        title,
        location,
    )
}

private fun Map<ParameterName, List<String>>.createOpenMapsParameters(): Parameters? {
    val query = this[ParameterName.PARAMETER_NAME_LOCATION]?.firstOrNull()
    return Parameters.OpenMapsParameters(query)
}

private fun Map<ParameterName, List<String>>.createCallOrTextParameters(
    actionType: ActionType
): Parameters? {
    if (this.isEmpty()) {
        // Parameters is empty in context menu (token intent), so use the action type to determine
        // if it
        // is call or text
        return Parameters.CallOrTextParameters("", "", actionType.toCallOrTextMethod(), "")
    }

    val phoneNumber = this[ParameterName.PARAMETER_NAME_PHONE]?.firstOrNull()
    val personName = this[ParameterName.PARAMETER_NAME_PERSON]?.firstOrNull()
    val summary = this[ParameterName.PARAMETER_NAME_TITLE]?.firstOrNull()
    val method = this[ParameterName.PARAMETER_NAME_METHOD]?.firstOrNull()
    val callOrTextMethod =
        if (actionType == ActionType.ACTION_TYPE_CONTACT) {
            // For V10 below
            method.toCallOrTextMethod()
        } else {
            // For V10 and up
            actionType.toCallOrTextMethod()
        }
    return Parameters.CallOrTextParameters(phoneNumber, personName, callOrTextMethod, summary)
}

private fun Map<ParameterName, List<String>>.createSearchEmailParameters(): Parameters? {
    val deeplink = this[ParameterName.PARAMETER_NAME_SEARCH]?.firstOrNull()
    val emailTitle = this[ParameterName.PARAMETER_NAME_TITLE]?.firstOrNull()
    val emailApp = this[ParameterName.PARAMETER_NAME_APPLICATION]?.firstOrNull()
    return Parameters.OpenEmailParameters(deeplink, emailTitle, emailApp)
}

private fun Map<ParameterName, List<String>>.createSharePhotoParameters(): Parameters? {
    val query = this[ParameterName.PARAMETER_NAME_PHOTO]?.firstOrNull()
    return Parameters.SharePhotoParameters(query)
}

private fun String?.toCallOrTextMethod(): CallOrTextMethod =
    when (this) {
        "CALL" -> CallOrTextMethod.CALL
        "TEXT" -> CallOrTextMethod.TEXT
        else -> CallOrTextMethod.TEXT
    }

private fun ActionType?.toCallOrTextMethod(): CallOrTextMethod =
    when (this) {
        ActionType.ACTION_TYPE_CALL -> CallOrTextMethod.CALL
        ActionType.ACTION_TYPE_TEXT -> CallOrTextMethod.TEXT
        else -> CallOrTextMethod.TEXT
    }

private fun Long.toNonNegativeOrNull(): Long? = this.takeIf({ it > 0 })

data class ActionParsingProducerInput(
    val actionParamExtractionResponse: List<ActionParamExtractionResponse>,
    val pipelineType: PipelineType = PipelineType.E2E,
    val trampolineActivitySessionId: Long? = null,
    val showShortTitle: Boolean = false,
    val rejectPastTime: Boolean = false,
    val sourceDataList: List<SourceData> = emptyList(),
    val surface: Surface = Surface.UNKNOWN,
    val clientSessionId: String = "",
) : LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

/**
 * Represents a parsed action with its associated data and UI information.
 *
 * @property actionData Contains intents, display strings, and other action-related information.
 * @property containsQuery True if the action uses a query instead of an intent; the query is stored
 *   in [actionData]'s extras.
 */
data class ParsedAction(
    val actionData: ActionData,
    val containsQuery: Boolean = false,
    val containsPii: Boolean = false,
)

data class ActionParsingProducerOutput(
    val parsedActions: List<ParsedAction>,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): ProducerTypeInterface = ProducerType.ACTION_PARSING
}
