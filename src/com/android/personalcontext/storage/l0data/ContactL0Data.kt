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

import android.content.ContentUris
import android.provider.ContactsContract
import com.android.personalcontext.storage.appsearch.documents.l0.Contact
import com.android.personalcontext.storage.config.L0DataNamespace

/** L0Data representation for Contact. */
data class ContactL0Data(val document: Contact, val isPreloaded: Boolean = false) : L0Data {
    override val id: String
        get() = document.id

    override val l0DataNamespace: L0DataNamespace
        get() = if (isPreloaded) L0DataNamespace.PRELOAD_CONTACT else L0DataNamespace.CONTACT

    override val donationTimeMs: Long
        get() = document.creationTimestampMillis ?: 0L

    // Contact doesn't populate the creation time.
    override val updateTimeMs: Long
        get() = 0L

    override val rawText: String
        get() = "${document.givenName}\n${document.familyName}"

    /**
     * go/psi-l0-data-deeplink
     *
     * CONTACT: content://com.android.contacts/contacts/$CONTACT_ID
     */
    override val deeplink: String?
        get() =
            id.toLongOrNull()?.let {
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, it).toString()
            }

    override fun mgHash(): Long =
        calcMgHash(
            document.givenName ?: "",
            document.familyName ?: "",
            document.phones,
            document.emails,
            document.birthday ?: "",
            document.phoneLabels,
            document.emailLabels,
        )
}
