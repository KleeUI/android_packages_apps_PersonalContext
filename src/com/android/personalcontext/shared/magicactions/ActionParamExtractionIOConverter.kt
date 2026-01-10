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

package com.android.personalcontext.shared.magicactions

import com.android.personalcontext.model.proto.ActionParamExtractionProto

object ActionParamExtractionIOConverter {
    const val BROWSE_LOCATION_CLASSIFICATION_LABEL = "Browse Location"
    const val VIEW_CALENDAR_CLASSIFICATION_LABEL = "View Calendar"
    const val ADD_TO_CALENDAR_CLASSIFICATION_LABEL = "Create Calendar"
    const val SET_REMINDER_CLASSIFICATION_LABEL = "Set Reminder"
    const val SEND_PAYMENT_CLASSIFICATION_LABEL = "Send Payment"
    const val CALL_OR_TEXT_CLASSIFICATION_LABEL = "Contact"
    const val CALL_CLASSIFICATION_LABEL = "Call"
    const val TEXT_CLASSIFICATION_LABEL = "Text"
    const val SHARE_PHOTO_CLASSIFICATION_LABEL = "Share Photo"
    const val PLACE_RECOMMENDATION_CLASSIFICATION_LABEL = "Place Recommendation"
    const val SEARCH_EMAIL_CLASSIFICATION_LABEL = "Search Email"
    const val UNSAFE_CLASSIFICATION_LABEL = "Unsafe"
    const val BOOK_RIDE_CLASSIFICATION_LABEL = "Book Ride"
    const val ORDER_GROCERY_CLASSIFICATION_LABEL = "Order Grocery"

    /**
     * Converts a string from the classification inference to a type that can be accepted by the
     * [ActionParamExtractionProto.ActionParamExtractionRequest]
     */
    fun convertClassificationLabelToActionType(
        classificationLabel: String?
    ): ActionParamExtractionProto.ActionType =
        when (classificationLabel) {
            BROWSE_LOCATION_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_BROWSE_LOCATION
            VIEW_CALENDAR_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_VIEW_CALENDAR
            ADD_TO_CALENDAR_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CREATE_CALENDAR
            SET_REMINDER_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SET_REMINDER
            SEND_PAYMENT_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT
            CALL_OR_TEXT_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CONTACT
            CALL_CLASSIFICATION_LABEL -> ActionParamExtractionProto.ActionType.ACTION_TYPE_CALL
            TEXT_CLASSIFICATION_LABEL -> ActionParamExtractionProto.ActionType.ACTION_TYPE_TEXT
            SHARE_PHOTO_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SHARE_PHOTO
            PLACE_RECOMMENDATION_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_PLACE_RECOMMENDATION
            SEARCH_EMAIL_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL
            UNSAFE_CLASSIFICATION_LABEL -> ActionParamExtractionProto.ActionType.ACTION_TYPE_UNSAFE
            BOOK_RIDE_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_BOOK_RIDE
            ORDER_GROCERY_CLASSIFICATION_LABEL ->
                ActionParamExtractionProto.ActionType.ACTION_TYPE_ORDER_GROCERY
            else -> {
                ActionParamExtractionProto.ActionType.ACTION_TYPE_UNKNOWN
            }
        }
}
