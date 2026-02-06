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
package com.android.personalcontext.storage.l0data

import androidx.core.net.toUri
import com.android.personalcontext.common.utils.Constants.MESSAGES_CONVERSATION_ID_EXTRA_KEY
import com.android.personalcontext.common.utils.Constants.MESSAGES_DEEPLINK_URL
import com.android.personalcontext.common.utils.Constants.MESSAGES_MESSAGE_ID_EXTRA_KEY
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.config.L0DataNamespace

/** L0Data representation for Message. */
data class MessageL0Data(val document: Message, val isPreloaded: Boolean = false) : L0Data {
    override val id: String
        get() = document.id

    override val l0DataNamespace: L0DataNamespace
        get() = if (isPreloaded) L0DataNamespace.PRELOAD_MESSAGE else L0DataNamespace.MESSAGE

    override val donationTimeMs: Long
        get() = document.creationTimestampMillis ?: 0L

    override val updateTimeMs: Long
        get() = document.dateReceived

    val text: String
        get() =
            if (document.text.isNullOrEmpty()) {
                document.transcriptions.joinToString(" ")
            } else {
                document.text ?: ""
            }

    val conversationId: String
        get() = document.conversationId

    override val rawText: String
        get() = text

    /**
     * go/psi-l0-data-deeplink
     *
     * MESSAGE:
     * https://messages.google.com/conversation/?conversation_id=$CONVERSATION_ID&message_id=$MESSAGE_ID
     */
    override val deeplink: String
        get() {
            val uri =
                MESSAGES_DEEPLINK_URL.toUri()
                    .buildUpon()
                    .appendQueryParameter(
                        MESSAGES_CONVERSATION_ID_EXTRA_KEY,
                        document.conversationId,
                    )
                    .appendQueryParameter(MESSAGES_MESSAGE_ID_EXTRA_KEY, document.id)
                    .build()
            return uri.toString()
        }

    override fun mgHash(): Long = calcMgHash(text, document.dateReceived)
}
