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

package com.android.personalcontext.task.producer.magicactions

import android.util.Log
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.config.magicactions.MagicActionsConfig
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationResponse
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.shared.ChatMessagesUtils.toMessagesString
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.magicactions.ActionParamExtractionIOConverter
import com.android.personalcontext.shared.magicactions.ActionParamExtractionIOConverter.convertClassificationLabelToActionType
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject

/**
 * A [Producer] that validates and filters the classification results from
 * [com.android.personalcontext.task.producer.model.ActionClassificationProducer].
 *
 * This producer encapsulates the logic for filtering and validating action classifications,
 * allowing for the injection of verification classes. This is useful for handling more convoluted
 * filtering scenarios that are not supported by a simple filter in validateOutput of a processor.
 *
 * This producer performs the following steps:
 * 1. Sorts the remaining classifications by [ACTION_TYPE_PRIORITY_LIST] in descending order.
 * 2. Filters out the Gemini action if it is not available
 * 3. Converts the top classifications to [ActionParamExtractionProto.ActionType].
 * 4. Filters out excluded action types.
 * 5. Limits the number of returned action types.
 * 6. Filters out actions that are disabled by flags.
 */
class ValidateClassificationProducer
@Inject
internal constructor(private val maConfig: MagicActionsConfig) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val actionTypes =
            with(TaskUtils.cast<ValidateClassificationProducerInput>(input)) {
                val actionClassifications = actionClassificationResponse.actionClassesList
                Log.d(TAG, "actionClassifications=$actionClassifications")

                val sortedActionClassifications =
                    actionClassifications.sortedBy { classification ->
                        val actionType =
                            convertClassificationLabelToActionType(classification.classLabel)
                        val priority = ACTION_TYPE_PRIORITY_LIST.indexOf(actionType)
                        // If the action type is not in the priority list, give it the lowest
                        // priority.
                        if (priority == -1) Int.MAX_VALUE else priority
                    }
                // TODO(jiuyu): filterOutGeminiIfNotAvailable

                val actionTypes =
                    sortedActionClassifications.map {
                        convertClassificationLabelToActionType(it.classLabel)
                    }

                val potentialActionTypes =
                    actionTypes
                        .filter { it != ActionParamExtractionProto.ActionType.ACTION_TYPE_UNKNOWN }
                        .filter { it !in excludedActionTypes }
                        .take(maxActionCount)

                if (
                    potentialActionTypes.contains(
                        ActionParamExtractionProto.ActionType.ACTION_TYPE_UNSAFE
                    )
                ) {
                    emptyList<ActionParamExtractionProto.ActionType>()
                } else {
                    potentialActionTypes
                        .filterFlagDisabledActions()
                        .filterSendPaymentActionIfIncludesLink(
                            actionClassificationRequest.toInputString()
                        )
                }
            }

        Log.d(TAG, "actionTypes=actionTypes")
        return ValidateClassificationProducerOutput(actionTypes)
    }

    private fun List<ActionParamExtractionProto.ActionType>.filterFlagDisabledActions():
        List<ActionParamExtractionProto.ActionType> {
        return this.filter { actionType ->
            when (actionType) {
                ActionParamExtractionProto.ActionType.ACTION_TYPE_BOOK_RIDE ->
                    maConfig.bookRideMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_ORDER_GROCERY ->
                    maConfig.prepareGroceryMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SET_REMINDER ->
                    maConfig.setReminderMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_BROWSE_LOCATION ->
                    maConfig.browseLocationMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_PLACE_RECOMMENDATION ->
                    maConfig.placeRecommendationMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CREATE_CALENDAR ->
                    maConfig.addToCalendarMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_VIEW_CALENDAR ->
                    maConfig.viewCalendarMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CONTACT ->
                    maConfig.contactMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CALL ->
                    maConfig.callMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_TEXT ->
                    maConfig.textMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT ->
                    maConfig.sendPaymentMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SHARE_PHOTO ->
                    maConfig.sharePhotoMagicActionEnabled
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL ->
                    maConfig.searchEmailMagicActionEnabled
                else -> false // Filter out actions that are not in the config.
            }
        }
    }

    private companion object {
        const val TAG = "ValidateClassificationProducer"
        val ACTION_TYPE_PRIORITY_LIST =
            listOf(
                ActionParamExtractionProto.ActionType.ACTION_TYPE_BOOK_RIDE,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_ORDER_GROCERY,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SET_REMINDER,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CREATE_CALENDAR,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_VIEW_CALENDAR,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_PLACE_RECOMMENDATION,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_TEXT,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CALL,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CONTACT,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SHARE_PHOTO,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_BROWSE_LOCATION,
            )
        val GEMINI_ACTION_TYPE_CLASSIFICATION_LABELS =
            listOf(
                ActionParamExtractionIOConverter.PLACE_RECOMMENDATION_CLASSIFICATION_LABEL,
                ActionParamExtractionIOConverter.BOOK_RIDE_CLASSIFICATION_LABEL,
                ActionParamExtractionIOConverter.ORDER_GROCERY_CLASSIFICATION_LABEL,
            )
    }
}

private fun List<ActionParamExtractionProto.ActionType>.filterSendPaymentActionIfIncludesLink(
    inputText: String
): List<ActionParamExtractionProto.ActionType> {
    val containsVenmoLink = inputText.contains("venmo.com", ignoreCase = true)
    if (
        containsVenmoLink &&
            this.contains(ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT)
    ) {
        return this.filterNot {
            it == ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT
        }
    }
    return this
}

private fun ActionClassificationRequest.toInputString(): String {
    val hasNotificationData = hasNotificationData()
    val hasTextSelectionData = hasTextSelectionData()
    val hasChatMessages = hasChatMessages()
    return when {
        hasNotificationData ->
            notificationData.chatMessagesList.joinToString("\n") { msg ->
                String.format("%s: %s", msg.authorName, msg.text)
            }
        hasTextSelectionData ->
            textSelectionData.let { selection ->
                String.format(
                    "%s%s%s",
                    selection.textBeforeSelection,
                    selection.textSelection,
                    selection.textAfterSelection,
                )
            }
        hasChatMessages -> chatMessages.toMessagesString()
        else -> ""
    }
}

/**
 * Input for [ValidateClassificationProducer].
 *
 * @property actionClassificationResponse The response from the action classification producer.
 * @property maxActionCount The maximum number of action types to return.
 * @property excludedActionTypes A list of action types to exclude from the result.
 */
data class ValidateClassificationProducerInput(
    val actionClassificationRequest: ActionClassificationRequest,
    val actionClassificationResponse: ActionClassificationResponse,
    val maxActionCount: Int = 9,
    val excludedActionTypes: List<ActionParamExtractionProto.ActionType> = emptyList(),
) : LoggableProducerInput {
    /**
     * Indicates whether the input is logged for evaluation purposes.
     *
     * @return true if the input is logged, false otherwise.
     */
    override fun isLoggedInEvaluation(): Boolean = false
}

/**
 * Output for [ValidateClassificationProducer].
 *
 * @property actonTypes The list of validated action types.
 */
data class ValidateClassificationProducerOutput(
    val actonTypes: List<ActionParamExtractionProto.ActionType>,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = false

    override fun producerType(): IProducerType = ProducerType.MAGIC_ACTIONS_VALIDATE_CLASSIFICATION
}
