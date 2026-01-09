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

package com.android.personalcontext.config.magicactions

import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import java.time.Duration

data class MagicActionsConfig(
    val setReminderMagicActionEnabled: Boolean = true,
    val browseLocationMagicActionEnabled: Boolean = true,
    val placeRecommendationMagicActionEnabled: Boolean = true,
    val addToCalendarMagicActionEnabled: Boolean = true,
    val viewCalendarMagicActionEnabled: Boolean = true,
    val contactMagicActionEnabled: Boolean = true,
    val callMagicActionEnabled: Boolean = true,
    val textMagicActionEnabled: Boolean = true,
    val sendPaymentMagicActionEnabled: Boolean = true,
    val sharePhotoMagicActionEnabled: Boolean = true,
    val searchEmailMagicActionEnabled: Boolean = true,
    val bookRideMagicActionEnabled: Boolean = true,
    val prepareGroceryMagicActionEnabled: Boolean = true,
    /**
     * If true, the magic action will be enabled for one-tap mode.
     *
     * An action is a one-tap action when the action is clearly presented, its outcome is obvious.
     * (e.g., long-press not necessary to get the explanation of the action)
     */
    val enableOneTapMagicAction: Boolean = false,
    /**
     * If true, when there are no intent handlers for a magic action, fallback to a deeplink into a
     * website.
     */
    val enableMagicActionFallbackToWeb: Boolean = false,
    /**
     * If true, the view calendar magic action will open a bottom sheet instead of the calendar app
     * on Cue Bar and Android Messages for dates within 70 days (-10 days, +60 days)
     */
    val enableViewCalendarBottomSheet: Boolean = false,
    /** List of packages that are supported for send payment magic action. */
    val sendPaymentSupportedPackages: List<String> = emptyList(),
    /**
     * If true, the Gemini Actions text query will be auto submitted when the user clicks on the
     * action chip.
     */
    val geminiActionsTextQueryAutoSubmitEnabled: Boolean = false,
    val notificationGeminiActionsTextQueryAutoSubmitEnabled: Boolean = false,
    val contextMenuGeminiActionsTextQueryAutoSubmitEnabled: Boolean = false,
    val bugleGeminiActionsTextQueryAutoSubmitEnabled: Boolean = false,
    val ambientCueGeminiActionsTextQueryAutoSubmitEnabled: Boolean = false,
    val ambientCueExcludedMagicActionTypesFor1P: List<String> =
        listOf(ActionType.ACTION_TYPE_SHARE_PHOTO.name),
    val ambientCueExcludedMagicActionTypesFor3P: List<String> =
        listOf(
            ActionType.ACTION_TYPE_CALL.name,
            ActionType.ACTION_TYPE_TEXT.name,
            ActionType.ACTION_TYPE_SHARE_PHOTO.name,
        ),
    val bugleExcludedMagicActionTypes: List<String> = emptyList(),
    val contextMenuExcludedMagicActionTypes: List<String> =
        listOf(
            ActionType.ACTION_TYPE_PLACE_RECOMMENDATION.name,
            ActionType.ACTION_TYPE_SHARE_PHOTO.name,
            ActionType.ACTION_TYPE_SEARCH_EMAIL.name,
        ),
    val notificationExcludedMagicActionTypesFor1P: List<String> =
        listOf(ActionType.ACTION_TYPE_SHARE_PHOTO.name),
    val notificationExcludedMagicActionTypesFor3P: List<String> =
        listOf(
            ActionType.ACTION_TYPE_SHARE_PHOTO.name,
            ActionType.ACTION_TYPE_CALL.name,
            ActionType.ACTION_TYPE_TEXT.name,
        ),
    val actionsSupportedLanguagesThreshold: List<String> = emptyList(),
    val enableMagicActionsChatFa: Boolean = false,
    /** If true, check app usage before showing magic actions. */
    val checkAppUsage: Boolean = false,
    val enableMagicActionsChatRawMsgFa: Boolean = false,
    val enableMagicActionsChatFaMsgWithInteraction: Boolean = false,
    val bookRideSupportedApps: List<String> = emptyList(),
    val bookRideAppUsageDuration: Duration = Duration.ofDays(14),
    /** If true, hide the calendar action if the event is happening today. */
    val hideCurrentDayCalendarEvent: Boolean = false,
)
