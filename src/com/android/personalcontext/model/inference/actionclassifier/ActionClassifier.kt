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

package com.android.personalcontext.model.inference.actionclassifier

import android.content.Context
import android.util.Log
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.actionclassifier.PreprocessUtils.parseModelInputFromChatMessagesWithSelfAndOtherTag
import com.android.personalcontext.model.inference.actionclassifier.PreprocessUtils.parseModelInputFromNotificationDataWithSelfAndOtherTagWithChatTag
import com.android.personalcontext.model.inference.actionclassifier.PreprocessUtils.parseModelInputFromTextSelection
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationResponse
import com.google.android.apps.aicore.context.api.contextclassification.ClassificationType
import com.google.android.apps.aicore.context.api.contextclassification.ContextClassificationRequest
import com.google.android.apps.aicore.context.api.contextclassification.ContextClassifier
import com.google.android.apps.aicore.context.api.contextclassification.ContextClassifierOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Singleton
class ActionClassifier
@Inject
internal constructor(
    @ApplicationContext private val applicationContext: Context,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
) : GenericModelInferenceRunner {

    private val actionClassifier: ContextClassifier by lazy {
        ContextClassifier.getClient(
            context = applicationContext,
            options = ContextClassifierOptions(ClassificationType.ACTION_CLASSIFICATION),
        )
    }

    override suspend fun warmup() {
        // TODO(jiuyu): implement
    }

    override suspend fun getBaseModelName(): String {
        return actionClassifier.getBaseModelName()
    }

    suspend fun runInference(request: ActionClassificationRequest): ActionClassificationResponse {
        val featureStatus = actionClassifier.checkStatus()
        Log.d(TAG, "actionClassifier featureStatus=$featureStatus")

        val modelInput = preprocess(request)
        Log.d(TAG, "modelInput=$modelInput")

        val modelResponse = actionClassifier.runInference(ContextClassificationRequest(modelInput))
        Log.d(TAG, "modelResponse=$modelResponse")

        // TODO(jiuyu): handle modelResponse

        return ActionClassificationResponse.newBuilder().build()
    }

    // actionclassifier/ModelAdapterImplV16
    private fun preprocess(input: ActionClassificationRequest): String {
        val inputText =
            when (input.usecaseCase) {
                ActionClassificationRequest.UsecaseCase.CHAT_MESSAGES ->
                    parseModelInputFromChatMessagesWithSelfAndOtherTag(
                        input.chatMessages,
                        CHAT_MESSAGES_MAX_SIZE,
                    )
                ActionClassificationRequest.UsecaseCase.NOTIFICATION_DATA ->
                    parseModelInputFromNotificationDataWithSelfAndOtherTagWithChatTag(
                        input.notificationData
                    )
                ActionClassificationRequest.UsecaseCase.TEXT_SELECTION_DATA ->
                    parseModelInputFromTextSelection(input.textSelectionData)
                else -> {
                    Log.e(TAG, "Unsupported usecase or unspecified usecase in request: $input")
                    throw IllegalArgumentException(
                        "Unsupported usecase or unspecified usecase in request: $input"
                    )
                }
            }
        return inputText.cleanText()
    }

    // TODO(jiuyu): postprocess

    private companion object {
        const val TAG = "ActionClassifier"
        const val CHAT_MESSAGES_MAX_SIZE = 5

        const val BROWSE_LOCATION_LABEL = "Browse Location"
        const val BROWSE_LOCATION_THRESHOLD = 0F
        const val CREATE_CALENDAR_LABEL = "Create Calendar"
        const val CREATE_CALENDAR_THRESHOLD = 0F
        const val VIEW_CALENDAR_LABEL = "View Calendar"
        const val VIEW_CALENDAR_THRESHOLD = 0F
        const val SET_REMINDER_LABEL = "Set Reminder"
        const val SET_REMINDER_THRESHOLD = 0F
        const val SEND_PAYMENT_LABEL = "Send Payment"
        const val SEND_PAYMENT_THRESHOLD = 0F
        const val SHARE_PHOTO_LABEL = "Share Photo"
        const val SHARE_PHOTO_THRESHOLD = 0F
        const val CALL_LABEL = "Call"
        const val CALL_THRESHOLD = 0F
        const val TEXT_LABEL = "Text"
        const val TEXT_THRESHOLD = 0F
        const val PLACE_RECOMMENDATION_LABEL = "Place Recommendation"
        const val PLACE_RECOMMENDATION_THRESHOLD = 0F
        const val SEARCH_EMAIL_LABEL = "Search Email"
        const val SEARCH_EMAIL_THRESHOLD = 0F
        const val UNSAFE_LABEL = "Unsafe"
        const val UNSAFE_THRESHOLD = 0F
        const val BOOK_A_RIDE_EXPLICIT_LABEL = "Book A Ride Explicit"
        const val BOOK_A_RIDE_EXPLICIT_THRESHOLD = 0F
        const val BOOK_A_RIDE_IMMINENT_LABEL = "Book A Ride Imminent"
        const val BOOK_A_RIDE_IMMINENT_THRESHOLD = 0F
        const val ORDER_GROCERY_LABEL = "Order Grocery"
        const val ORDER_GROCERY_THRESHOLD = 0F
        // External labels mapped from the internal labels.
        const val BOOK_RIDE_LABEL = "Book Ride"

        val SUB_LABEL_TO_LABEL =
            mapOf(
                BROWSE_LOCATION_LABEL to BROWSE_LOCATION_LABEL,
                CREATE_CALENDAR_LABEL to CREATE_CALENDAR_LABEL,
                VIEW_CALENDAR_LABEL to VIEW_CALENDAR_LABEL,
                SET_REMINDER_LABEL to SET_REMINDER_LABEL,
                SEND_PAYMENT_LABEL to SEND_PAYMENT_LABEL,
                SHARE_PHOTO_LABEL to SHARE_PHOTO_LABEL,
                CALL_LABEL to CALL_LABEL,
                TEXT_LABEL to TEXT_LABEL,
                PLACE_RECOMMENDATION_LABEL to PLACE_RECOMMENDATION_LABEL,
                SEARCH_EMAIL_LABEL to SEARCH_EMAIL_LABEL,
                UNSAFE_LABEL to UNSAFE_LABEL,
                BOOK_A_RIDE_EXPLICIT_LABEL to BOOK_RIDE_LABEL,
                BOOK_A_RIDE_IMMINENT_LABEL to BOOK_RIDE_LABEL,
                ORDER_GROCERY_LABEL to ORDER_GROCERY_LABEL,
            )

        val LABEL_TO_DEFAULT_THRESHOLD =
            mapOf(
                BROWSE_LOCATION_LABEL to BROWSE_LOCATION_THRESHOLD,
                CREATE_CALENDAR_LABEL to CREATE_CALENDAR_THRESHOLD,
                VIEW_CALENDAR_LABEL to VIEW_CALENDAR_THRESHOLD,
                SET_REMINDER_LABEL to SET_REMINDER_THRESHOLD,
                SEND_PAYMENT_LABEL to SEND_PAYMENT_THRESHOLD,
                SHARE_PHOTO_LABEL to SHARE_PHOTO_THRESHOLD,
                CALL_LABEL to CALL_THRESHOLD,
                TEXT_LABEL to TEXT_THRESHOLD,
                PLACE_RECOMMENDATION_LABEL to PLACE_RECOMMENDATION_THRESHOLD,
                SEARCH_EMAIL_LABEL to SEARCH_EMAIL_THRESHOLD,
                UNSAFE_LABEL to UNSAFE_THRESHOLD,
                BOOK_A_RIDE_EXPLICIT_LABEL to BOOK_A_RIDE_EXPLICIT_THRESHOLD,
                BOOK_A_RIDE_IMMINENT_LABEL to BOOK_A_RIDE_IMMINENT_THRESHOLD,
                ORDER_GROCERY_LABEL to ORDER_GROCERY_THRESHOLD,
            )
    }
}
