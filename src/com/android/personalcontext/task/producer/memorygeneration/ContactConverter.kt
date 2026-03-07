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

package com.android.personalcontext.task.producer.memorygeneration

import android.util.Log
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.common.utils.L1Document
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.utils.TimeUtils
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.storage.appsearch.documents.l1.EmailAddress
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.storage.appsearch.documents.l1.PhoneNumber
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.android.personalcontext.storage.l0data.L0Data
import javax.inject.Inject
import javax.inject.Singleton

/** A util that converts L0 Contact to L1 Memory. */
@Singleton
class ContactConverter @Inject constructor(private val timeSource: TimeSource) {
    fun convert(l0Data: L0Data): MgConverterOutput =
        when (l0Data.l0DataNamespace) {
            L0DataNamespace.CONTACT,
            L0DataNamespace.PRELOAD_CONTACT -> convertContactToPerson(l0Data as ContactL0Data)
            else -> MgConverterOutput(null, errorCode = ProducerErrorCode.UNHANDLED_CONVERTER)
        }

    private fun convertContactToPerson(l0Data: ContactL0Data): MgConverterOutput {
        val doc = l0Data.document
        // Requirements
        if (doc.phones.size != doc.phoneLabels.size || doc.emails.size != doc.emailLabels.size) {
            Log.e(TAG, "Phone or email labels size mismatch.")
            return MgConverterOutput(null, errorCode = ProducerErrorCode.LABELS_SIZE_MISMATCH)
        }

        val summarySentences = mutableListOf<String>()
        val givenName = doc.givenName ?: ""
        val familyName = doc.familyName ?: ""
        val fullName =
            listOf(givenName.trim(), familyName.trim()).filter { it.isNotBlank() }.joinToString(" ")
        if (fullName.isNotBlank()) {
            summarySentences.add("The contact's full name is $fullName.")
        }
        val tag = fullName.ifBlank { "The contact" }

        val phoneNumbers = mutableListOf<PhoneNumber>()
        if (doc.phones.isNotEmpty()) {
            val phoneDescParts = mutableListOf<String>()
            for ((phone, phoneLabel) in
                doc.phones.map { it.trim() } zip doc.phoneLabels.map { it.trim() }) {
                if (phoneLabel.isBlank()) {
                    phoneDescParts.add(phone)
                } else {
                    phoneDescParts.add("$phone ($phoneLabel phone)")
                }

                val (phoneType, customPhoneType) = mapToPhoneNumberType(phoneLabel)
                phoneNumbers.add(
                    PhoneNumber(
                        id = phone, // TODO(samcackett@): what to use for id?
                        namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                        phoneNumber = phone,
                        type = phoneType,
                        customType = customPhoneType,
                    )
                )
            }
            val beWord = if (doc.phones.size == 1) "is" else "are"
            summarySentences.add(
                "There $beWord ${doc.phones.size} phone number(s) listed: ${
                    phoneDescParts.joinToString(
                        "; "
                    )
                }."
            )
        }

        val emailAddresses = mutableListOf<EmailAddress>()
        if (doc.emails.isNotEmpty()) {
            val emailDescParts = mutableListOf<String>()
            for ((email, emailLabel) in
                doc.emails.map { it.trim() } zip doc.emailLabels.map { it.trim() }) {
                if (emailLabel.isBlank()) {
                    emailDescParts.add(email)
                } else {
                    emailDescParts.add("$email ($emailLabel email)")
                }

                val (emailType, customEmailType) = mapToEmailAddressType(emailLabel)
                emailAddresses.add(
                    EmailAddress(
                        id = email,
                        namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                        emailAddress = email,
                        type = emailType,
                        customType = customEmailType,
                    )
                )
            }
            val beWord = if (doc.emails.size == 1) "is" else "are"
            summarySentences.add(
                "There $beWord ${doc.emails.size} email address(es) listed: ${
                    emailDescParts.joinToString(
                        "; "
                    )
                }."
            )
        }

        val birthday = doc.birthday?.trim() ?: ""
        if (birthday.isNotBlank()) {
            summarySentences.add("The contact's birthday is recorded as $birthday.")
        }

        val relation = doc.relation ?: ""
        if (relation.isNotBlank()) {
            summarySentences.add("This contact is noted as their '$relation.'")
        }

        // TODO: This field isn't in Sian schema and so is only added to the summary
        if (doc.isStarred == true) {
            summarySentences.add("This contact is marked as a favorite/starred.")
        }

        val person =
            L1Document.PersonDoc(
                Person(
                    id = doc.id,
                    namespace = Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    fullName = fullName.ifBlank { null },
                    givenName = doc.givenName,
                    familyName = doc.familyName,
                    email = emailAddresses.first(), // TODO: Map to list when Sian schema updated
                    birthday = TimeUtils.parseBirthdayToDateTime(doc.birthday),
                    phoneNumber =
                        phoneNumbers.first(), // TODO: Map to list when Sian schema updated
                    relationshipType = relation,
                    summary = summarySentences.joinToString(" "),
                    tag = tag,
                    lastUpdateTimeMs = timeSource.instant().toEpochMilli(),
                )
            )

        val mgResultData = MgResultData(l1Document = person)
        return MgConverterOutput(mgResultData)
    }

    private fun mapToPhoneNumberType(label: String): Pair<String, String?> {
        val normalizedLabel = label.trim().uppercase()
        return when (normalizedLabel) {
            "MOBILE",
            "CELL" -> PhoneNumber.PHONE_NUMBER_TYPE_MOBILE to null
            "HOME" -> PhoneNumber.PHONE_NUMBER_TYPE_HOME to null
            "WORK" -> PhoneNumber.PHONE_NUMBER_TYPE_WORK to null
            "MAIN" -> PhoneNumber.PHONE_NUMBER_TYPE_MAIN to null
            "WORK_FAX" -> PhoneNumber.PHONE_NUMBER_TYPE_WORK_FAX to null
            "HOME_FAX" -> PhoneNumber.PHONE_NUMBER_TYPE_HOME_FAX to null
            "PAGER" -> PhoneNumber.PHONE_NUMBER_TYPE_PAGER to null
            "OTHER" -> PhoneNumber.PHONE_NUMBER_TYPE_OTHER to null
            "" -> PhoneNumber.PHONE_NUMBER_TYPE_OTHER to null
            else -> {
                // If it doesn't match a standard type, treat it as a CUSTOM type
                // and preserve the original string in the customType field.
                PhoneNumber.PHONE_NUMBER_TYPE_CUSTOM to label
            }
        }
    }

    private fun mapToEmailAddressType(label: String): Pair<String, String?> {
        val normalizedLabel = label.trim().uppercase()
        return when (normalizedLabel) {
            "HOME" -> EmailAddress.EMAIL_ADDRESS_TYPE_HOME to null
            "WORK" -> EmailAddress.EMAIL_ADDRESS_TYPE_WORK to null
            "OTHER" -> EmailAddress.EMAIL_ADDRESS_TYPE_OTHER to null
            "" -> EmailAddress.EMAIL_ADDRESS_TYPE_OTHER to null
            else -> {
                // If it doesn't match a standard type (Home/Work),
                // set type to CUSTOM and store the original label in customType.
                EmailAddress.EMAIL_ADDRESS_TYPE_CUSTOM to label
            }
        }
    }

    companion object {
        private const val TAG = "ContactConverter"
    }
}
