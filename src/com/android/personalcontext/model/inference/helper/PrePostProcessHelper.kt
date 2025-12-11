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

package com.android.personalcontext.model.inference.helper

import android.util.Log
import com.android.personalcontext.model.proto.common.NotificationDataProto
import com.android.personalcontext.model.proto.common.TextSelectionProto
import com.android.personalcontext.shared.proto.ChatDataProto
import java.util.Locale

object PrePostProcessHelper {
    private const val TAG = "AdapterHelper"
    private const val OUTGOING_MESSAGE_AUTHOR_NAME_ENGLISH = "You"
    private const val OUTGOING_MESSAGE_AUTHOR_NAME_JAPANESE = "あなた"
    private const val OUTGOING_MESSAGE_AUTHOR_NAME_GERMAN = "Du"
    private const val WHITESPACE = ' '
    private val ESCAPE_CHARACTERS = listOf('\t', '\n', '\r')
    private const val SELF_TAG = "<self>"
    private const val OTHER_TAG = "<other>"
    private const val TEXT_SELECTION_BEGIN_TAG = "<B>"
    private const val TEXT_SELECTION_END_TAG = "<E>"
    private const val ENGISH_LANGUAGE_CODE = "en"
    private const val JAPANESE_LANGUAGE_CODE = "ja"
    private const val GERMAN_LANGUAGE_CODE = "de"

    /**
     * Converts the "You" to the locale language.
     *
     * @param locale The locale to convert to.
     * @return The converted "You" string.
     */
    private fun convertYouToLocaleLanguage(locale: Locale): String =
        when (locale.language) {
            ENGISH_LANGUAGE_CODE -> OUTGOING_MESSAGE_AUTHOR_NAME_ENGLISH
            JAPANESE_LANGUAGE_CODE -> OUTGOING_MESSAGE_AUTHOR_NAME_JAPANESE
            GERMAN_LANGUAGE_CODE -> OUTGOING_MESSAGE_AUTHOR_NAME_GERMAN
            else -> OUTGOING_MESSAGE_AUTHOR_NAME_ENGLISH
        }

    /**
     * Removes characters from the input string that are not letters, digits, or standard spaces.
     * This effectively removes:
     * - Emojis (which are typically symbols)
     * - Control characters
     * - Punctuation (e.g., '~', '!', '.')
     * - Special space characters or other whitespace (e.g., U+202F Narrow No-Break Space, tabs,
     *   newlines)
     * - Other symbols
     *
     * It retains:
     * - Letters and numbers from various scripts (English, Japanese, German, etc.)
     * - Standard space characters (' ')
     *
     * @param input The string to be cleaned.
     * @return A new string containing only letters, digits, and standard spaces from the input
     *   string.
     */
    fun cleanupAuthorName(authorName: String): String =
        authorName.filter { it.isLetterOrDigit() || it == ' ' }

    /**
     * Clean up the text by removing control characters and replacing whitespace/non-visible
     * characters with spaces.
     *
     * Python reference:
     * https://source.corp.google.com/piper///depot/google3/third_party/py/language/bert/tokenization.py;l=301-312;rcl=336337445
     *
     * @param skipEscapeSequences If true, skip escape sequences.
     * @return A new string containing only letters, digits, and standard spaces from the input
     *   string.
     */
    fun String.cleanText(skipEscapeSequences: Boolean = false): String {
        val output = StringBuilder()
        for (char in this) {
            val cp = char.code
            if (cp == 0 || cp == 0xFFFD || isControl(char)) continue
            if (isWhitespace(char, skipEscapeSequences)) {
                output.append(WHITESPACE)
            } else {
                output.append(char)
            }
        }
        return output.toString()
    }

    private fun isWhitespace(char: Char, skipEscapeSequences: Boolean): Boolean {
        val isSpace =
            char == WHITESPACE || Character.getType(char) == Character.SPACE_SEPARATOR.toInt()
        return if (skipEscapeSequences) isSpace else isSpace || char in ESCAPE_CHARACTERS
    }

    private fun isControl(char: Char): Boolean {
        if (char in ESCAPE_CHARACTERS) return false
        val type = Character.getType(char)
        return type == Character.CONTROL.toInt() || type == Character.FORMAT.toInt()
    }

    /**
     * Converts the [ChatDataProto.ChatMessages] to a formatted string.
     *
     * @return The formatted string.
     */
    fun ChatDataProto.ChatMessages.joinMessages(): String {
        // Assume the modelInput is in the format of:
        // <User>: <Message>\n
        // <User>: <Message>\n
        // <User>: <Message>
        return this.chatMessagesList.joinToString("\n") { chatMessage ->
            "${chatMessage.authorName}: ${chatMessage.text}"
        }
    }

    /**
     * Converts the [ChatDataProto.ChatMessages] to a formatted string with `You` tag in device
     * locale.
     *
     * @param locale The locale to convert to.
     * @return The formatted string.
     */
    fun ChatDataProto.ChatMessages.joinMessagesWithLocaleYouTag(
        locale: Locale = Locale.ENGLISH
    ): String {
        val youTag = convertYouToLocaleLanguage(locale)
        return this.chatMessagesList.joinToString("\n") { chatMessage ->
            if (chatMessage.isOutgoingMessage) {
                "$youTag: ${chatMessage.text}"
            } else {
                "${chatMessage.authorName}: ${chatMessage.text}"
            }
        }
    }

    /**
     * Converts the [ChatDataProto.ChatMessages] to a formatted string with `<self>` tag.
     *
     * @return The formatted string.
     */
    fun ChatDataProto.ChatMessages.joinMessagesWithSelfTag(): String {
        return this.chatMessagesList.joinToString("\n") { chatMessage ->
            if (chatMessage.isOutgoingMessage) {
                "$SELF_TAG: ${chatMessage.text}"
            } else {
                "${chatMessage.authorName}: ${chatMessage.text}"
            }
        }
    }

    /**
     * Converts the [ChatDataProto.ChatMessages] to a formatted string with owner as `<self>` and
     * other users as `<other>` tag.
     *
     * @return The formatted string.
     */
    fun ChatDataProto.ChatMessages.joinMessagesWithSelfAndOtherTag(
        chatMessagesMaxSize: Int = Int.MAX_VALUE
    ): String {
        return this.chatMessagesList.takeLast(chatMessagesMaxSize).joinToString("\n") { chatMessage
            ->
            if (chatMessage.isOutgoingMessage) {
                "$SELF_TAG: ${chatMessage.text}"
            } else {
                "$OTHER_TAG: ${chatMessage.text}"
            }
        }
    }

    /**
     * Converts the [NotificationDataProto.NotificationData] to a formatted string with `You` tag in
     * device locale.
     *
     * @param locale The locale to convert to.
     * @return The formatted string.
     */
    fun NotificationDataProto.NotificationData.joinMessagesWithLocaleYouTag(
        locale: Locale = Locale.ENGLISH
    ): String {
        if (this.chatMessagesList.isEmpty()) {
            Log.e(TAG, "No chat messages found in notification data: $this")
            return this.notificationContent
        }
        val lastChatMessage = this.chatMessagesList.last()
        val youTag = convertYouToLocaleLanguage(locale)
        val notificationMessage =
            if (lastChatMessage.isOutgoingMessage) {
                "$youTag: ${lastChatMessage.text}"
            } else {
                "${cleanupAuthorName(lastChatMessage.authorName)}: ${lastChatMessage.text}"
            }
        return notificationMessage
    }

    /**
     * Converts the [NotificationDataProto.NotificationData] to a formatted string with `<self>`
     * tag.
     *
     * @return The formatted string.
     */
    fun NotificationDataProto.NotificationData.joinMessagesWithSelfTag(): String {
        if (this.chatMessagesList.isEmpty()) {
            Log.e(TAG, "No chat messages found in notification data: $this")
            return this.notificationContent
        }
        val lastChatMessage = this.chatMessagesList.last()
        val notificationMessage =
            if (lastChatMessage.isOutgoingMessage) {
                "$SELF_TAG: ${lastChatMessage.text}"
            } else {
                "${cleanupAuthorName(lastChatMessage.authorName)}: ${lastChatMessage.text}"
            }
        return notificationMessage
    }

    /**
     * Converts the [NotificationDataProto.NotificationData] to a formatted string with owner as
     * `<self>` and other users as `<other>` tag.
     *
     * @return The formatted string.
     */
    fun NotificationDataProto.NotificationData.joinMessagesWithSelfAndOtherTag(): String {
        if (this.chatMessagesList.isEmpty()) {
            Log.e(TAG, "No chat messages found in notification data: $this")
            return this.notificationContent
        }
        val lastChatMessage = this.chatMessagesList.last()
        val notificationMessage =
            if (lastChatMessage.isOutgoingMessage) {
                "$SELF_TAG: ${lastChatMessage.text}"
            } else {
                "$OTHER_TAG: ${lastChatMessage.text}"
            }
        return notificationMessage
    }

    /**
     * Converts the [TextSelectionProto.TextSelection] to a formatted string: {text before
     * selection}<B>{selected text}<E>{text after selection}.
     *
     * @return The formatted string.
     */
    fun TextSelectionProto.TextSelection.toFormattedString(): String {
        return this.textBeforeSelection +
            TEXT_SELECTION_BEGIN_TAG +
            this.textSelection +
            TEXT_SELECTION_END_TAG +
            this.textAfterSelection
    }
}
