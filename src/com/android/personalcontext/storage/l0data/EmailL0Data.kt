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

import com.android.personalcontext.storage.appsearch.documents.l0.EmailMessage
import com.android.personalcontext.storage.config.L0DataNamespace
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** L0Data representation for Email data. */
data class EmailL0Data(val document: EmailMessage, val isPreloaded: Boolean = false) : L0Data {
    override val id: String
        get() = document.id

    override val l0DataNamespace: L0DataNamespace
        get() = /*if (isPreloaded) L0DataNamespace.PRELOAD_EMAIL else */ L0DataNamespace.EMAIL

    override val donationTimeMs: Long
        get() = document.creationTimestampMillis ?: 0L

    override val updateTimeMs: Long
        get() = document.dateReceived

    override val rawText: String
        get() = "${document.name}\n${document.text}"

    /**
     * go/psi-l0-data-deeplink
     *
     * GMAIL: content://gmail-ofls/$EMAIL_ADDRESS/item/$THREAD_ID/$MESSAGE_ID
     *
     * [emailId] is in the format:
     * "content://gmail-ofls/some_email%40gmail.com/item/thread-f%3A000000000000/msg-f%3A000000000000"
     *
     * It needs to decode from URL encoding to UTF-8. eg. `%40` -> `@`, `%3A` -> `:`.
     */
    override val deeplink: String?
        get() = URLDecoder.decode(document.id, StandardCharsets.UTF_8)

    override fun mgHash(): Long = calcMgHash(document.name, document.text, document.dateReceived)
}
