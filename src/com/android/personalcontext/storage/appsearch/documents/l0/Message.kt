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
import androidx.appsearch.app.AppSearchSchema
import com.android.personalcontext.common.utils.Constants

/**
 * Schema as a partial copy of
 * [com.google.android.apps.messaging.shared.datamodel.search.appsearch.schema.v2.MessageV2]
 */
// This copy is to decouple OSI from 0p/1p code dependency (see b/404081554). Please update this
// copy when you need more fields from the original schema.
@Document(name = Constants.MESSAGE_SCHEMA)
data class Message(
    @Document.Namespace val namespace: String = NAMESPACE,
    @Document.Id val id: String,
    // The creation time of the document in AppSearch.
    @Document.CreationTimestampMillis val creationTimestampMillis: Long? = null,
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.TOKENIZER_TYPE_VERBATIM
    )
    val conversationId: String = "",
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val text: String? = null,
    @Document.LongProperty(
        indexingType = AppSearchSchema.LongPropertyConfig.INDEXING_TYPE_RANGE,
        name = "receivedTimestamp",
    )
    val dateReceived: Long = 0L,

    // Extra participant(sender) document for a message.
    @Document.DocumentProperty val participant: Participant? = null,

    /** Transcript of the message if it's an audio message. */
    @Document.StringProperty(
        indexingType = AppSearchSchema.StringPropertyConfig.INDEXING_TYPE_PREFIXES
    )
    val transcriptions: List<String> = emptyList(),
) {
    companion object {
        const val NAMESPACE: String = Constants.MESSAGE_NAMESPACE
        const val SCHEMA_NAME: String = Constants.MESSAGE_SCHEMA
    }
}
