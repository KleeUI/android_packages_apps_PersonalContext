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

import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithLocaleYouTag
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.joinMessagesWithSelfAndOtherTag
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.toFormattedString
import com.android.personalcontext.model.proto.common.NotificationDataProto
import com.android.personalcontext.model.proto.common.TextSelectionProto
import com.android.personalcontext.shared.proto.ChatDataProto
import java.util.Locale

object PreprocessUtils {
    private const val CHAT_TAG = " <CHAT>"
    private const val NOTIFICATION_TAG = " <NOTIFICATION>"
    private const val TEXT_SELECTION_TAG = " <TEXT_SELECTION>"

    internal fun parseModelInputFromChatMessages(
        chatMessages: ChatDataProto.ChatMessages,
        locale: Locale = Locale.ENGLISH,
    ): String = chatMessages.joinMessagesWithLocaleYouTag(locale) + CHAT_TAG

    internal fun parseModelInputFromChatMessagesWithSelfAndOtherTag(
        chatMessages: ChatDataProto.ChatMessages,
        chatMessagesMaxSize: Int = Int.MAX_VALUE,
    ): String = chatMessages.joinMessagesWithSelfAndOtherTag(chatMessagesMaxSize) + CHAT_TAG

    internal fun parseModelInputFromNotificationData(
        notificationData: NotificationDataProto.NotificationData,
        locale: Locale = Locale.ENGLISH,
    ): String = notificationData.joinMessagesWithLocaleYouTag(locale) + NOTIFICATION_TAG

    internal fun parseModelInputFromNotificationDataWithSelfAndOtherTag(
        notificationData: NotificationDataProto.NotificationData
    ): String = notificationData.joinMessagesWithSelfAndOtherTag() + NOTIFICATION_TAG

    internal fun parseModelInputFromNotificationDataWithSelfAndOtherTagWithChatTag(
        notificationData: NotificationDataProto.NotificationData
    ): String = notificationData.joinMessagesWithSelfAndOtherTag() + CHAT_TAG

    internal fun parseModelInputFromTextSelection(
        textSelectionData: TextSelectionProto.TextSelection
    ): String = textSelectionData.toFormattedString() + TEXT_SELECTION_TAG
}
