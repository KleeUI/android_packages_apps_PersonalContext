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

package com.android.personalcontext.storage.appsearch.documents.l0

import androidx.appsearch.annotation.Document

@Document
data class Contact(
    // Schema name.
    @Document.Namespace val namespace: String = NAMESPACE,

    // The unique ID for the Contact.
    @Document.Id val id: String,
    @Document.StringProperty val contactUri: String? = null,
    @Document.StringProperty val givenName: String? = null,
    @Document.StringProperty val familyName: String? = null,
    @Document.StringProperty val birthday: String? = null,
    @Document.StringProperty val anniversaries: List<String> = emptyList(),
    @Document.StringProperty val relation: String? = null,
    @Document.BooleanProperty val isStarred: Boolean? = null,
    @Document.BooleanProperty val hasCustomRingtone: Boolean? = null,
    @Document.BooleanProperty val sentToVoicemail: Boolean? = null,
    @Document.BooleanProperty val hasAvatar: Boolean? = null,
    @Document.StringProperty val emails: List<String> = emptyList(),
    @Document.StringProperty val emailLabels: List<String> = emptyList(),
    @Document.StringProperty val phones: List<String> = emptyList(),
    @Document.StringProperty val phoneLabels: List<String> = emptyList(),
    @Document.StringProperty val sourceAccountNames: List<String> = emptyList(),
    @Document.StringProperty val sourceAccountTypes: List<String> = emptyList(),
    @Document.LongProperty val creationTimestampMillis: Long? = null,
) {
    companion object {
        const val NAMESPACE = "Contact"
    }
}
