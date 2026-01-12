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

import android.util.Log
import com.android.personalcontext.aicore.ActionClassification
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.contextclassification.Classification as AICoreClassification
import com.android.personalcontext.aicore.contextclassification.ContextClassificationRequest
import com.android.personalcontext.aicore.contextclassification.ContextClassificationResponse
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.actionclassifier.PostprocessUtils.postprocessClassficationResultWithUnsafeClassificationChecked
import com.android.personalcontext.model.inference.actionclassifier.PreprocessUtils.parseModelInputFromChatMessagesWithSelfAndOtherTag
import com.android.personalcontext.model.inference.actionclassifier.PreprocessUtils.parseModelInputFromNotificationDataWithSelfAndOtherTagWithChatTag
import com.android.personalcontext.model.inference.actionclassifier.PreprocessUtils.parseModelInputFromTextSelection
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationResponse
import com.android.personalcontext.model.proto.common.ClassificationProto.Classification
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActionClassifier
@Inject
internal constructor(
    @ActionClassification
    private val actionClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>
) : GenericModelInferenceRunner {

    override suspend fun warmup() {
        try {
            actionClassifier.warmup()
            Log.i(TAG, "actionClassifier warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "actionClassifier warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? {
        return actionClassifier.getBaseModelName()
    }

    suspend fun runInference(request: ActionClassificationRequest): ActionClassificationResponse {
        val featureStatus = actionClassifier.checkStatus()
        Log.d(TAG, "actionClassifier featureStatus=$featureStatus")

        val modelInput = preprocess(request)
        Log.d(TAG, "modelInput=$modelInput")

        val modelResponse = actionClassifier.runInference(ContextClassificationRequest(modelInput))
        Log.d(TAG, "modelResponse=$modelResponse")

        val rawClassifications = modelResponse?.classifications
        return postprocess(rawClassifications)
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

    private fun postprocess(
        rawClassifications: List<AICoreClassification>?
    ): ActionClassificationResponse {
        if (rawClassifications.isNullOrEmpty()) {
            Log.e(TAG, "rawClassifications is empty")
            return ActionClassificationResponse.newBuilder().build()
        }

        val classifications =
            postprocessClassficationResultWithUnsafeClassificationChecked(rawClassifications)
                .filter {
                    val defaultThreshold =
                        LABEL_TO_DEFAULT_THRESHOLD.getOrDefault(it.label, Float.MAX_VALUE)
                    it.score >= defaultThreshold
                }
        Log.d(TAG, "filteredClassifications=$classifications")
        return ActionClassificationResponse.newBuilder()
            .addAllActionClasses(
                classifications
                    .map { classification ->
                        Classification.newBuilder()
                            .setClassLabel(
                                SUB_LABEL_TO_LABEL[classification.label] ?: classification.label
                            )
                            .setLogitScore(classification.score)
                            .build()
                    }
                    .sortedByDescending { it.logitScore }
                    .distinctBy { it.classLabel }
            )
            .build()
    }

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
