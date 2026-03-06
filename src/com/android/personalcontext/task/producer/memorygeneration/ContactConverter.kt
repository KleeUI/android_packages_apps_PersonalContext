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
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.storage.l0data.ContactL0Data

/** A util that converts L0 Contact to L1 Memory. */
object ContactConverter {
    private const val TAG = "ContactConverter"

    fun convert(l0Data: ContactL0Data): MgConverterOutput {
        val document = l0Data.document
        // Requirements
        if (
            document.phones.size != document.phoneLabels.size ||
                document.emails.size != document.emailLabels.size
        ) {
            Log.e(TAG, "Phone or email labels size mismatch.")
            return MgConverterOutput(null, errorCode = ProducerErrorCode.LABELS_SIZE_MISMATCH)
        }

        val entities = mutableListOf<MgEntityData>()
        val summarySentences = mutableListOf<String>()
        val givenName = document.givenName ?: ""
        val familyName = document.familyName ?: ""
        val fullName =
            listOf(givenName.trim(), familyName.trim()).filter { it.isNotBlank() }.joinToString(" ")
        // Use full name as the entity tag value and for descriptions.
        val entityTag = if (fullName.isNotBlank()) fullName else "The contact"

        if (fullName.isNotBlank()) {
            summarySentences.add("The contact's full name is $fullName.")
            addEntity(
                entities,
                entityType = EntityType.PERSON_NAME,
                entityValue = fullName,
                entityDescription = "$entityTag's full name.",
                tag = entityTag,
            )
        }

        if (document.phones.isNotEmpty()) {
            val phoneDescParts = mutableListOf<String>()
            for ((phone, phoneLabel) in
                document.phones.map { it.trim() } zip document.phoneLabels.map { it.trim() }) {
                val entityDesc: String
                if (phoneLabel.isBlank()) {
                    entityDesc = "$entityTag's phone number."
                    phoneDescParts.add(phone)
                } else {
                    entityDesc = "$entityTag's $phoneLabel phone number."
                    phoneDescParts.add("$phone ($phoneLabel phone)")
                }
                addEntity(
                    entities,
                    entityType = EntityType.PERSON_PHONE,
                    entityValue = phone,
                    entityDescription = entityDesc,
                    tag = entityTag,
                )
            }
            val beWord = if (document.phones.size == 1) "is" else "are"
            summarySentences.add(
                "There $beWord ${document.phones.size} phone number(s) listed: ${phoneDescParts.joinToString("; ")}."
            )
        }

        if (document.emails.isNotEmpty()) {
            val emailDescParts = mutableListOf<String>()
            for ((email, emailLabel) in
                document.emails.map { it.trim() } zip document.emailLabels.map { it.trim() }) {
                val entityDesc: String
                if (emailLabel.isBlank()) {
                    entityDesc = "$entityTag's email address."
                    emailDescParts.add(email)
                } else {
                    entityDesc = "$entityTag's $emailLabel email address."
                    emailDescParts.add("$email ($emailLabel email)")
                }
                addEntity(
                    entities,
                    entityType = EntityType.PERSON_EMAIL,
                    entityValue = email,
                    entityDescription = entityDesc,
                    tag = entityTag,
                )
            }
            val beWord = if (document.emails.size == 1) "is" else "are"
            summarySentences.add(
                "There $beWord ${document.emails.size} email address(es) listed: ${emailDescParts.joinToString("; ")}."
            )
        }

        val birthday = document.birthday?.trim() ?: ""
        if (birthday.isNotBlank()) {
            summarySentences.add("The contact's birthday is recorded as $birthday.")
            addEntity(
                entities,
                entityType = EntityType.PERSON_BIRTHDAY,
                entityValue = birthday,
                entityDescription = "$entityTag's date of birth.",
                tag = entityTag,
            )
        }

        val relation = document.relation ?: ""
        if (relation.isNotBlank()) {
            summarySentences.add("This contact is noted as their '$relation.'")
        }

        if (document.isStarred == true) {
            summarySentences.add("This contact is marked as a favorite/starred.")
        }
        val title =
            if (fullName.isNotBlank()) {
                "Contact Information for $fullName"
            } else if (document.phones.isNotEmpty()) {
                "Contact Information for ${document.phones.joinToString("; ")}"
            } else if (document.emails.isNotEmpty()) {
                "Contact Information for ${document.emails.joinToString("; ")}"
            } else {
                "Contact Information"
            }
        val mgResultData =
            MgResultData(
                title = title,
                summary = summarySentences.joinToString(" "),
                entities = entities,
            )
        return MgConverterOutput(mgResultData)
    }

    private fun addEntity(
        entities: MutableList<MgEntityData>,
        entityType: EntityType,
        entityValue: String,
        entityDescription: String,
        tag: String,
        entityTimeMs: Long? = null,
    ) {
        entities.add(
            MgEntityData(
                entityType = entityType.name,
                entityValue = entityValue,
                entityDescription = entityDescription,
                entityTag = tag,
                entityTimeMs = entityTimeMs,
            )
        )
    }
}
