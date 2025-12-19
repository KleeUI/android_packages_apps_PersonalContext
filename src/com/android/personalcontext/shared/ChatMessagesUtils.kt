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

package com.android.personalcontext.shared

import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages

/** Utility class for [ChatMessage]s. */
object ChatMessagesUtils {
    const val SELF_NAME = "You"

    /**
     * Reformats the [ChatMessage] to make it friendly for model.
     *
     * It will replace the author name with "You" for outgoing messages and remove characters from
     * friend's author name that are not letters, digits, or standard spaces.
     *
     * @param this The [ChatMessage] to be reformatted.
     * @return A new [ChatMessage] with the author name formatted for display.
     */
    fun ChatMessage.reformat(): ChatMessage {
        return this.toBuilder()
            .setAuthorName(
                if (this.isOutgoingMessage) {
                    SELF_NAME
                } else {
                    cleanupAuthorName(this.authorName)
                }
            )
            .build()
    }

    /**
     * Converts a [ChatMessages] list to a formatted string representation.
     *
     * Each message in the [ChatMessages] list is formatted as "authorName: text" and joined by
     * newlines.
     *
     * @return A string where each message is on a new line, formatted as "authorName: text".
     */
    fun ChatMessages.toMessagesString(): String {
        return chatMessagesList.joinToString("\n") { msg ->
            String.format("%s: %s", msg.authorName, msg.text)
        }
    }

    /**
     * Converts a [ChatMessages] list to a formatted string representation without author name.
     *
     * Each message in the [ChatMessages] list is formatted as "text" and joined by newlines.
     *
     * @return A string where each message is on a new line, formatted as "text".
     */
    fun ChatMessages.toMessagesStringWithoutAuthorName(): String {
        return chatMessagesList.joinToString("\n") { msg -> msg.text }
    }

    /**
     * Converts a [ChatMessages] list to a list of message texts without author name.
     *
     * @return A list of message texts without author name.
     */
    fun ChatMessages.toMessagesListWithoutAuthorName(): List<String> =
        chatMessagesList.map { msg -> msg.text }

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
    private fun cleanupAuthorName(authorName: String): String =
        authorName.filter { it.isLetterOrDigit() || it == ' ' }
}
