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

import android.app.appsearch.AppSearchSchema.StringPropertyConfig
import androidx.appsearch.annotation.Document

// import com.google.android.libraries.mdi.search.g3appsearch.app.G3AttributionInfo

/**
 * Schema as a partial copy of
 * [com.google.android.apps.messaging.shared.datamodel.search.appsearch.schema.v2.ParticipantV2]
 */
// This copy is to decouple PSI from 0p/1p code dependency (see b/404081554). Please update this
// copy when you need more fields from the original schema.
@Document(name = "Participant")
data class Participant(
    @Document.Namespace val namespace: String = "Participant",
    @Document.Id val id: String,

    /**
     * G3AttributionInfo hold the product metadata that describes the document it is contained in.
     *
     * Currently, the fields consist of an original ptoken that holds the document's provenance
     * metadata such as associated product id which is used for evaluating DMA policy and consent.
     * This is required field to have this document visible to external packages.
     *
     * More context: go/g3appsearch-doc
     */
    //    @Document.DocumentProperty(name = G3AttributionInfo.PROPERTY_NAME, indexNestedProperties =
    // true)
    //    val g3AttributionInfo: G3AttributionInfo = G3AttributionInfo.Builder().build(),

    /** Name of the Participant. */
    @Document.StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
    val name: String = "",

    /**
     * The subscription id for the SIM associated with this self participant. Non self-participants
     * always have this set to -2. Here is the summary:
     *
     * ME: -1 or > 0, NOT ME (REMOTE PARTICIPANT): -2
     */
    @Document.LongProperty val subId: Long = -2,

    /**
     * The user-friendly formatting of the phone number based on region setting Ex: (123)456-7890.
     */
    @Document.StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
    val displayDestination: String? = null,

    /** Phone number stored in a standard E164 format. Ex: +11234567890. */
    @Document.StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
    val normalizedDestination: String? = null,

    /** Phone number that only contains numbers. Ex: 1234567890. */
    @Document.StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
    val rawDestination: String = "",

    /**
     * Key to find contact information in a contact lookup from CP2.
     *
     * This field is empty if the participant is not a contact.
     */
    @Document.StringProperty val lookupKey: String? = null,

    /** Boolean to tell whether a participant is a spam or not */
    @Document.BooleanProperty val isSpam: Boolean? = null,

    /** Boolean to tell whether a participant is blocked or not */
    @Document.BooleanProperty val isBlocked: Boolean? = null,
) {

    fun isSelf(): Boolean = subId == -1L || subId > 0L

    companion object {
        const val NAMESPACE = "Participant"
    }
}
