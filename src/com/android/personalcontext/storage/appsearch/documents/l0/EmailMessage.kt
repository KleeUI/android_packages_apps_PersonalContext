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
import androidx.appsearch.app.AppSearchSchema.LongPropertyConfig
import androidx.appsearch.app.AppSearchSchema.StringPropertyConfig
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.storage.appsearch.documents.l1.Person

/** Schema as a partial copy of [com.google.android.gms.icing.shim.schemas.EmailMessage] */
// This copy is to decouple PSI from 0p/1p code dependency (see b/404081554). Please update this
// copy when you need more fields from the original schema.
@Document(name = Constants.EMAIL_MESSAGE_SCHEMA)
data class EmailMessage(
    @Document.Namespace val namespace: String = NAMESPACE,
    @Document.Id val id: String,
    // The creation time of the document in AppSearch.
    @Document.CreationTimestampMillis val creationTimestampMillis: Long? = null,
    @Document.StringProperty(
        indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES,
        name = KEY_NAME,
    )
    val name: String = "",
    @Document.StringProperty(
        indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES,
        name = KEY_KEYWORDS,
    )
    val keywords: List<String> = emptyList(),
    @Document.StringProperty(
        indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES,
        name = KEY_ALTERNATE_NAME,
    )
    val alternateNames: List<String> = emptyList(),
    @Document.StringProperty(
        indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES,
        name = KEY_TEXT,
    )
    val text: String = "",
    @Document.DocumentProperty(
        indexableNestedPropertiesList = [KEY_NAME, KEY_EMAIL],
        name = KEY_SENDER,
    )
    val sender: Person? = null,
    @Document.DocumentProperty(
        indexableNestedPropertiesList = [KEY_NAME, KEY_EMAIL],
        name = KEY_RECIPIENT,
    )
    val recipients: List<Person> = emptyList(),
    @Document.DocumentProperty(indexableNestedPropertiesList = [KEY_NAME, KEY_EMAIL], name = KEY_CC)
    val cc: List<Person> = emptyList(),
    @Document.DocumentProperty(
        indexableNestedPropertiesList = [KEY_NAME, KEY_EMAIL],
        name = KEY_BCC,
    )
    val bcc: List<Person> = emptyList(),
    @Document.StringProperty(name = "messageLabels") val messageLabels: List<String> = emptyList(),
    @Document.LongProperty(
        indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE,
        name = KEY_DATE_RECEIVED,
    )
    val dateReceived: Long = 0L,
) {
    companion object {
        const val NAMESPACE: String = "legacy_icing" // TODO gmail specific
        const val SCHEMA_NAME: String = Constants.EMAIL_MESSAGE_SCHEMA

        private const val KEY_NAME = "name"
        private const val KEY_KEYWORDS = "keywords"
        private const val KEY_ALTERNATE_NAME = "alternateName"
        private const val KEY_TEXT = "text"
        private const val KEY_SENDER = "sender"
        private const val KEY_RECIPIENT = "recipient"
        private const val KEY_CC = "cc"
        private const val KEY_BCC = "bcc"
        private const val KEY_DATE_RECEIVED = "dateReceived"
        private const val KEY_EMAIL = "email"
    }
}
