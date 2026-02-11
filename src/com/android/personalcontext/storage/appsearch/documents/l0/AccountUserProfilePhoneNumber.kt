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

/**
 * Nested document for account profile phone number. Adapted from UserProfilePhoneNumber schema in
 * http://cs/google3/java/com/google/personalization/geller/oneplatform/service/config/config_data/icing_config_data/dandelion_user_profile__master__config.ascii
 */
@Document(name = AccountUserProfilePhoneNumber.Companion.SCHEMA_NAME)
data class AccountUserProfilePhoneNumber(
    // Required field for a document class. All documents MUST have a namespace.
    @Document.Namespace val namespace: String = NAMESPACE,

    // Required field for a document class.
    @Document.Id val id: String = "",

    // The phone number of the user.
    @Document.StringProperty val phoneNumber: String? = null,
) {
    companion object {
        const val NAMESPACE = "DAND_USER_PROFILE"
        const val SCHEMA_NAME = "UserProfilePhoneNumber_DAND_USER_PROFILE"
    }
}
