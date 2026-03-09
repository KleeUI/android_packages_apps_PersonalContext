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

package com.android.personalcontext.understander.helper

import android.app.Notification
import android.os.Bundle
import android.service.notification.StatusBarNotification
import com.android.personalcontext.notification.proto.ChatNotificationMessages
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage

fun StatusBarNotification.toChatNotificationMessages(): ChatNotificationMessages {
    // App package name the notification is from.
    val packageName = packageName
    // Extras contains the message content.
    val extras = notification.extras
    val extraText = extras.getString(Notification.EXTRA_TEXT) ?: ""
    val extraMessages =
        Notification.MessagingStyle.Message.getMessagesFromBundleArray(
            extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
        )
    val extraTitle = extras.getString(Notification.EXTRA_TITLE) ?: ""
    val extraTitleBig = extras.getString(Notification.EXTRA_TITLE_BIG) ?: ""
    val bigText = extras.getString(Notification.EXTRA_BIG_TEXT) ?: ""

    // Validate the notification is a message notification and has non-empty message content.
    val skipReason =
        if (
            notification.category != Notification.CATEGORY_MESSAGE &&
                notification.publicVersion?.category != Notification.CATEGORY_MESSAGE
        ) {
            "unsupported sbn category is ${notification.category}"
        } else if (isGroupSummarySbn(this)) {
            "group summary"
        } else if (extraMessages.isEmpty() && extraText.isEmpty()) {
            "empty message content"
        } else {
            null
        }
    if (skipReason != null) {
        throw IllegalArgumentException(skipReason)
    }

    val chatMessageList =
        extraMessages.map { message ->
            ChatMessage.newBuilder()
                .setText(message.text.toString())
                .setAuthorName(message.senderPerson?.name?.toString() ?: "")
                .setReferenceTimeMillis(message.timestamp)
                // https://developer.android.com/reference/android/app/Notification.MessagingStyle#addMessage(java.lang.CharSequence,%20long,%20android.app.Person)
                .setIsOutgoingMessage(message.senderPerson == null)
                .build()
        }

    val chatNotificationMessages =
        ChatNotificationMessages.newBuilder()
            .setExtraText(extraText)
            .setExtraTitle(extraTitle)
            .setExtraTitleBig(extraTitleBig)
            .setSbnKey(key)
            .setPackageName(packageName)
            .setBigText(bigText)
            .setPostTimeMs(postTime)
            .addAllChatMessages(chatMessageList)
            .build()

    return chatNotificationMessages
}

fun isGroupSummarySbn(sbn: StatusBarNotification): Boolean {
    // Check if the notification is a group summary notification.
    // See https://developer.android.com/develop/ui/views/notifications/group#summary
    val groupKey: String? = sbn.notification.group
    val flags: Int = sbn.notification.flags
    val flagsAllowGroupSummary: Boolean = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
    return groupKey != null && flagsAllowGroupSummary
}
