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
 * An AppSearch document for account profile. Adapted from
 * http://cs/google3/java/com/google/personalization/geller/oneplatform/service/config/config_data/icing_config_data/dandelion_user_profile__master__config.ascii
 * Used to personal profile data and account data.
 */
@Document(name = AccountUserProfileDocument.Companion.SCHEMA_NAME)
data class AccountUserProfileDocument(
    // Required field for a document class. All documents MUST have a namespace.
    @Document.Namespace val namespace: String = NAMESPACE,

    // The creation time of the document in AppSearch.
    @Document.CreationTimestampMillis val creationTimestampMillis: Long? = null,

    // Required field for a document class. Each document MUST have unique Id.
    @Document.Id val id: String,

    // The display name of the user, e.g. "John Doe"
    @Document.StringProperty val displayName: String? = null,

    // The display name in last first order, e.g. "Doe, John"
    @Document.StringProperty val displayNameLastFirst: String? = null,

    // The email addresses of the user
    @Document.StringProperty val email: List<String>? = null,

    // LINT.IfChange(schema_properties)
    // Is the account selected
    @Document.BooleanProperty val isSelectedAccount: Boolean,

    // Account type, e.g. consumer, Dasher Enterprise, Dasher EDU, Dasher non-profit
    @Document.StringProperty val accountType: String? = null,

    // Is the account eligible for usage - this is used for general eligibility checking and could
    // be
    // updated by server side logic. For now isEligibleAccount = !(isMinorRestrictedAccount ||
    // isESRRestrictedAccount || isOlympusProtectedAccount)
    @Document.BooleanProperty val isEligibleAccount: Boolean? = null,
    // Is the account a minor restricted account
    @Document.BooleanProperty val isMinorRestrictedAccount: Boolean,
    // Dasher  - Is the account restricted by ESR
    @Document.BooleanProperty val isEsrRestrictedAccount: Boolean? = null,
    // Dasher - Is the account protected by Olympus
    @Document.BooleanProperty val isOlympusProtectedAccount: Boolean? = null,
    // Dasher - Is the account a dasher account
    @Document.BooleanProperty val isDasherAccount: Boolean? = null,
    // LINT.ThenChange()

    // Home address of the user
    @Document.BytesProperty val homeLocationIconsElement: ByteArray? = null,

    // Work address of the user
    @Document.BytesProperty val workLocationIconsElement: ByteArray? = null,

    // The phone numbers of the user.
    @Document.DocumentProperty val phoneNumber: List<AccountUserProfilePhoneNumber>? = null,
) {
    companion object {
        const val NAMESPACE = "DAND_USER_PROFILE"
        const val SCHEMA_NAME = "UserProfile_DAND_USER_PROFILE"
        const val EMPTY_ACCOUNT_SCHEMA_NAME = "emptyAccount"
    }
}
