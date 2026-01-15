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

package com.android.personalcontext.model.inference.actionparamextraction

import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessages
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithLocaleYouTag
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithSelfTag
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.toFormattedString
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_BOOK_RIDE
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_BROWSE_LOCATION
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_CALL
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_CONTACT
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_CREATE_CALENDAR
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_ORDER_GROCERY
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_PLACE_RECOMMENDATION
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_SET_REMINDER
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_SHARE_PHOTO
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_TEXT
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_UNSAFE
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType.ACTION_TYPE_VIEW_CALENDAR
import com.android.personalcontext.model.proto.common.NotificationDataProto
import com.android.personalcontext.model.proto.common.TextSelectionProto
import com.android.personalcontext.shared.proto.ChatDataProto
import java.util.Locale

object PreprocessUtils {
    const val BROWSE_LOCATION_CLASSIFICATION_LABEL = "Browse Location"
    const val VIEW_CALENDAR_CLASSIFICATION_LABEL = "View Calendar"
    const val ADD_TO_CALENDAR_CLASSIFICATION_LABEL = "Create Calendar"
    const val SET_REMINDER_CLASSIFICATION_LABEL = "Set Reminder"
    const val SEND_PAYMENT_CLASSIFICATION_LABEL = "Send Payment"
    const val CALL_OR_TEXT_CLASSIFICATION_LABEL = "Contact"
    const val CALL_CLASSIFICATION_LABEL = "Call"
    const val TEXT_CLASSIFICATION_LABEL = "Text"
    const val SHARE_PHOTO_CLASSIFICATION_LABEL = "Share Photo"
    const val CALENDAR_PARAMETER_EXTRACTED_LABEL = "Calendar"
    const val PLACE_RECOMMENDATION_CLASSIFICATION_LABEL = "Place Recommendation"
    const val SEARCH_EMAIL_CLASSIFICATION_LABEL = "Search Email"
    const val UNSAFE_CLASSIFICATION_LABEL = "Unsafe"
    const val BOOK_RIDE_CLASSIFICATION_LABEL = "Book Ride"
    const val ORDER_GROCERY_CLASSIFICATION_LABEL = "Order Grocery"
    const val DATE_FORMAT_MMDDYYYY = "MMDDYYYY"
    const val DATE_FORMAT_DDMMYYYY = "DDMMYYYY"
    const val DATE_FORMAT_YYYYMMDD = "YYYYMMDD"
    const val DATE_FORMAT_SEPARATER = " format "
    const val EN_LANGUAGE_CODE = "en"
    const val JA_LANGUAGE_CODE = "ja"
    const val DE_LANGUAGE_CODE = "de"
    val EN_DATE_FORMAT_MMDDYYYY_COUNTRIES: List<String> = listOf("US", "PH", "BZ", "PW")
    val EN_DATE_FORMAT_DDMMYYYY_COUNTRIES: List<String> =
        listOf("AU", "GB", "IN", "IE", "NZ", "ZA", "SG", "MY")
    val EN_DATE_FORMAT_YYYYMMDD_COUNTRIES: List<String> = listOf("CA")

    internal fun convertActionTypeToString(type: ActionParamExtractionProto.ActionType): String {
        return when (type) {
            ACTION_TYPE_BROWSE_LOCATION -> BROWSE_LOCATION_CLASSIFICATION_LABEL
            ACTION_TYPE_VIEW_CALENDAR -> CALENDAR_PARAMETER_EXTRACTED_LABEL
            ACTION_TYPE_CREATE_CALENDAR -> CALENDAR_PARAMETER_EXTRACTED_LABEL
            ACTION_TYPE_SET_REMINDER -> SET_REMINDER_CLASSIFICATION_LABEL
            ACTION_TYPE_SEND_PAYMENT -> SEND_PAYMENT_CLASSIFICATION_LABEL
            ACTION_TYPE_CONTACT,
            ACTION_TYPE_CALL,
            ACTION_TYPE_TEXT -> CALL_OR_TEXT_CLASSIFICATION_LABEL
            ACTION_TYPE_SHARE_PHOTO -> SHARE_PHOTO_CLASSIFICATION_LABEL
            ACTION_TYPE_PLACE_RECOMMENDATION -> PLACE_RECOMMENDATION_CLASSIFICATION_LABEL
            ACTION_TYPE_SEARCH_EMAIL -> SEARCH_EMAIL_CLASSIFICATION_LABEL
            ACTION_TYPE_UNSAFE -> UNSAFE_CLASSIFICATION_LABEL
            ACTION_TYPE_BOOK_RIDE -> BOOK_RIDE_CLASSIFICATION_LABEL
            ACTION_TYPE_ORDER_GROCERY -> ORDER_GROCERY_CLASSIFICATION_LABEL
            else -> ""
        }
    }

    internal fun getDateFormatString(locale: Locale): String {
        return when (locale.language) {
            EN_LANGUAGE_CODE -> {
                when (locale.country) {
                    in EN_DATE_FORMAT_MMDDYYYY_COUNTRIES -> DATE_FORMAT_MMDDYYYY
                    in EN_DATE_FORMAT_DDMMYYYY_COUNTRIES -> DATE_FORMAT_DDMMYYYY
                    in EN_DATE_FORMAT_YYYYMMDD_COUNTRIES -> DATE_FORMAT_YYYYMMDD
                    else -> DATE_FORMAT_MMDDYYYY
                }
            }
            JA_LANGUAGE_CODE -> DATE_FORMAT_YYYYMMDD
            DE_LANGUAGE_CODE -> DATE_FORMAT_DDMMYYYY
            else -> DATE_FORMAT_MMDDYYYY
        }
    }

    internal fun String.appendDateFormatToModelInputIfRequired(
        actionType: String,
        locale: Locale,
    ): String {
        val dateFormat = getDateFormatString(locale)
        return if (
            actionType in
                listOf(CALENDAR_PARAMETER_EXTRACTED_LABEL, SET_REMINDER_CLASSIFICATION_LABEL)
        ) {
            this + DATE_FORMAT_SEPARATER + dateFormat
        } else {
            this
        }
    }

    internal fun parseModelInputFromChatMessages(chatMessages: ChatDataProto.ChatMessages): String =
        chatMessages.joinMessages()

    internal fun parseModelInputFromChatMessagesWithYouTag(
        chatMessages: ChatDataProto.ChatMessages,
        locale: Locale = Locale.ENGLISH,
    ): String = chatMessages.joinMessagesWithLocaleYouTag(locale)

    internal fun parseModelInputFromChatMessagesWithSelfTag(
        chatMessages: ChatDataProto.ChatMessages
    ): String = chatMessages.joinMessagesWithSelfTag()

    internal fun parseModelInputFromNotificationDataWithYouTag(
        notificationData: NotificationDataProto.NotificationData,
        locale: Locale = Locale.ENGLISH,
    ): String = notificationData.joinMessagesWithLocaleYouTag(locale)

    internal fun parseModelInputFromNotificationDataWithSelfTag(
        notificationData: NotificationDataProto.NotificationData
    ): String = notificationData.joinMessagesWithSelfTag()

    internal fun parseModelInputFromTextSelection(
        textSelectionData: TextSelectionProto.TextSelection
    ): String = textSelectionData.toFormattedString()
}
