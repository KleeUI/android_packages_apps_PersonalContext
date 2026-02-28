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

package com.android.personalcontext.storage.utils

import com.android.personalcontext.search.SourceL0Data
import com.android.personalcontext.storage.appsearch.documents.l0.Contact
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.appsearch.documents.l0.Participant
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.android.personalcontext.storage.l0data.MessageL0Data

/** Utils for test files. */
object TestUtils {
    fun createMessage(
        namespace: String = MESSAGE_NAMESPACE,
        id: String,
        creationTimestampMillis: Long? = null,
        conversationId: String = "",
        text: String? = null,
        dateReceived: Long = 0L,
        participant: Participant? = null,
    ) =
        Message(
            namespace = namespace,
            id = id,
            creationTimestampMillis = creationTimestampMillis,
            conversationId = conversationId,
            text = text,
            dateReceived = dateReceived,
            participant = participant,
        )

    fun createContact(
        namespace: String = PWM_CONTACT_NAMESPACE,
        id: String,
        givenName: String? = null,
        familyName: String? = null,
        creationTimestampMillis: Long? = null,
    ) =
        Contact(
            namespace = namespace,
            id = id,
            givenName = givenName,
            familyName = familyName,
            creationTimestampMillis = creationTimestampMillis,
        )

    val CONTACT_L0_DATA = ContactL0Data(Contact(id = "1234567"))

    // ===============================================================================================
    // ================================== Create SourceL0Data
    // ========================================
    // ===============================================================================================

    fun createMessageL0DataWrapper(
        id: String,
        conversationId: String = "",
        text: String = "",
        dateReceived: Long = 0L,
    ): SourceL0Data =
        SourceL0Data(
            MessageL0Data(
                createMessage(
                    id = id,
                    conversationId = conversationId,
                    text = text,
                    dateReceived = dateReceived,
                )
            )
        )

    const val MESSAGE_NAMESPACE = "message_namespace"
    const val PWM_CONTACT_NAMESPACE = "contact_namespace"

    const val TEST_UPDATE_TIME_MS = 123456789L
    const val TEST_OCR_CONTENT = "Important text from screenshot"
    const val TEST_IMAGE_PATH = "/path/to/image.png"
    const val TEST_CREATION_TIMESTAMP = 123456789L
}
