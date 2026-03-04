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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.utils.L1Document
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.memorygeneration.annotators.syncer.FakeTimeSource
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.storage.appsearch.documents.l0.Contact
import com.android.personalcontext.storage.appsearch.documents.l1.EmailAddress
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.storage.appsearch.documents.l1.PhoneNumber
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GenericConverterProducerTest {

    private lateinit var timeSource: FakeTimeSource
    private lateinit var contactConverter: ContactConverter
    private lateinit var genericConverterProducer: GenericConverterProducer

    @Before
    fun setUp() = runTest {
        timeSource = FakeTimeSource()
        timeSource.setNow(Instant.ofEpochMilli(CREATION_TIMESTAMP))
        contactConverter = ContactConverter(timeSource)
        genericConverterProducer = GenericConverterProducer(contactConverter)
    }

    @Test
    fun execute_contactsConverter_returnsMgResultData() = runTest {
        val response =
            genericConverterProducer.execute(
                input = GenericConverterProducerInput(listOf(CONTACT_L0_DATA)),
                previousExecutionOutput = null,
                taskId = TASK_ID,
                emitEventFn = {},
            )

        assertThat(response).isInstanceOf(GenericConverterProducerOutput::class.java)
        val output = response as GenericConverterProducerOutput
        assertThat(output.mgResultData)
            .isEqualTo(
                MgResultData(
                    l1Document =
                        L1Document.PersonDoc(
                            person =
                                Person(
                                    id = CONTACT_ID,
                                    namespace = ANDROID_CONTEXT_ENGINE,
                                    fullName = "John Doe",
                                    givenName = "John",
                                    familyName = "Doe",
                                    email =
                                        EmailAddress(
                                            id = "john.doe@android.com",
                                            namespace = "ANDROID_CONTEXT_ENGINE",
                                            emailAddress = "john.doe@android.com",
                                            type = EmailAddress.EMAIL_ADDRESS_TYPE_WORK,
                                            customType = null,
                                        ),
                                    birthday = null,
                                    driversLicense = null,
                                    idDocuments = emptyList(),
                                    passport = null,
                                    phoneNumber =
                                        PhoneNumber(
                                            id = "123-456-7890",
                                            namespace = "ANDROID_CONTEXT_ENGINE",
                                            phoneNumber = "123-456-7890",
                                            type = PhoneNumber.PHONE_NUMBER_TYPE_MOBILE,
                                            customType = null,
                                        ),
                                    address = emptyList(),
                                    relationshipType = "Friend",
                                    emergencyContact = null,
                                    isEmergencyContact = null,
                                    isDependent = null,
                                    externalUri = null,
                                    summary =
                                        "The contact's full name is John Doe. There is 1 phone number(s) listed: 123-456-7890 (Mobile phone). There is 1 email address(es) listed: john.doe@android.com (Work email). The contact's birthday is recorded as 01/01/1990. This contact is noted as their 'Friend.' This contact is marked as a favorite/starred.",
                                    summaryEmbedding = null,
                                    contextSnippets = emptyList(),
                                    contextEmbeddings = emptyList(),
                                    tag = "John Doe",
                                    deeplinks = emptyList(),
                                    lastUpdateTimeMs = CREATION_TIMESTAMP,
                                )
                        )
                )
            )
    }

    @Test
    fun execute_noInput_returnsMgResultData() = runTest {
        val response =
            genericConverterProducer.execute(
                input = GenericConverterProducerInput(listOf()),
                previousExecutionOutput = null,
                taskId = TASK_ID,
                emitEventFn = {},
            )

        assertThat(response).isInstanceOf(NullProducerOutput::class.java)
        val output = response as NullProducerOutput
        assertThat(output.errorCode).isEqualTo(ProducerErrorCode.FAILED)
    }

    private companion object {
        const val TASK_ID = "test_task_id"
        const val CONTACT_ID = "contact_id_1"
        const val ANDROID_CONTEXT_ENGINE = "ANDROID_CONTEXT_ENGINE"
        const val CREATION_TIMESTAMP = 1732000000000
        val CONTACT_L0_DOC =
            Contact(
                id = CONTACT_ID,
                contactUri = "contact_uri_1",
                givenName = "John",
                familyName = "Doe",
                birthday = "01/01/1990",
                anniversaries = listOf("01/01/1990", "01/01/1991"),
                relation = "Friend",
                isStarred = true,
                hasCustomRingtone = true,
                sentToVoicemail = true,
                hasAvatar = true,
                emails = listOf("john.doe@android.com"),
                emailLabels = listOf("Work"),
                phones = listOf("123-456-7890"),
                phoneLabels = listOf("Mobile"),
                sourceAccountNames = listOf("android"),
                sourceAccountTypes = listOf("com.google"),
                creationTimestampMillis = CREATION_TIMESTAMP,
            )
        val CONTACT_L0_DATA = ContactL0Data(CONTACT_L0_DOC)
    }
}
