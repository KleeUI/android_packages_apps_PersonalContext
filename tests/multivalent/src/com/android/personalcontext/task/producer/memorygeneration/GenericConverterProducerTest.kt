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
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.storage.appsearch.documents.l0.Contact
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GenericConverterProducerTest {
    private val genericConverterProducer = GenericConverterProducer()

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
                    title = "Contact Information for John Doe",
                    summary =
                        "The contact's full name is John Doe. There is 1 phone number(s) listed: 123-456-7890 (Mobile phone). There is 1 email address(es) listed: john.doe@android.com (Work email). The contact's birthday is recorded as 01/01/1990. This contact is noted as their 'Friend.' This contact is marked as a favorite/starred.",
                    entities =
                        listOf(
                            MgEntityData(
                                entityType = "PERSON_NAME",
                                entityValue = "John Doe",
                                entityDescription = "John Doe's full name.",
                                entityTag = "John Doe",
                                entityTimeMs = null,
                            ),
                            MgEntityData(
                                entityType = "PERSON_PHONE",
                                entityValue = "123-456-7890",
                                entityDescription = "John Doe's Mobile phone number.",
                                entityTag = "John Doe",
                                entityTimeMs = null,
                            ),
                            MgEntityData(
                                entityType = "PERSON_EMAIL",
                                entityValue = "john.doe@android.com",
                                entityDescription = "John Doe's Work email address.",
                                entityTag = "John Doe",
                                entityTimeMs = null,
                            ),
                            MgEntityData(
                                entityType = "PERSON_BIRTHDAY",
                                entityValue = "01/01/1990",
                                entityDescription = "John Doe's date of birth.",
                                entityTag = "John Doe",
                                entityTimeMs = null,
                            ),
                        ),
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
        val CONTACT_L0_DOC =
            Contact(
                id = "contact_id_1",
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
                creationTimestampMillis = 123L,
            )
        val CONTACT_L0_DATA = ContactL0Data(CONTACT_L0_DOC)
    }
}
