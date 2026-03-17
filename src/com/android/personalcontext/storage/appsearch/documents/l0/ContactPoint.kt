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

/** Represents a ContactPoint in AppSearch. */
@Document(name = ContactPoint.SCHEMA_TYPE)
data class ContactPoint(
    /** The namespace for this document. Sub-document of Contact and intentionally left blank */
    @Document.Namespace val namespace: String,

    /**
     * The unique ID for this ContactPoint document. Sub-document of Contact and intentionally left
     * blank
     */
    @Document.Id val id: String,

    /** Optional label for this ContactPoint (e.g., Home, Work). */
    @Document.StringProperty val label: String? = null,

    /** Physical addresses associated with this contact point. */
    @Document.StringProperty val address: List<String> = emptyList(),

    /** Email addresses associated with this contact point. */
    @Document.StringProperty val email: List<String> = emptyList(),

    /**
     * Telephone numbers associated with this contact point. Note that despite a user saving a
     * single phone number (and that's all that will be shown to the user), internally there will be
     * around 5 numbers stored for a given phone number, that are in different formats and including
     * country codes. So 01234567890 would be stored as
     * [01234567890, +441234567890, 1234567890, 1234 567890, 44 1234 567890].
     */
    @Document.StringProperty val telephone: List<String> = emptyList(),
) {
    companion object {
        const val SCHEMA_TYPE = "builtin:ContactPoint"
    }
}
