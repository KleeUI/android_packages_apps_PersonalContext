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
import com.android.personalcontext.common.utils.AceMgEntityWrapper
import com.android.personalcontext.memorygeneration.annotators.syncer.FakeTimeSource
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.storage.appsearch.documents.l0.Contact
import com.android.personalcontext.storage.appsearch.documents.l0.ContactPoint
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
        assertThat(output.mgResultData).isNotNull()
        val result = output.mgResultData?.aceEntities?.first() as? AceMgEntityWrapper.PersonEntity
        val person = result?.person

        assertThat(person).isNotNull()
        assertThat(output.errorCode).isNull()

        assertThat(person?.id).isEqualTo(CONTACT_ID)
        assertThat(person?.namespace).isEqualTo(ANDROID_CONTEXT_ENGINE)
        assertThat(person?.fullName).isEqualTo(FULL_NAME)
        assertThat(person?.tag).isEqualTo(FULL_NAME)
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
        const val ANDROID_CONTEXT_ENGINE = "ANDROID_CONTEXT_ENGINE"
        const val CONTACT_ID = "1"
        const val FULL_NAME = "John Anthony Doe"
        const val CREATION_TIMESTAMP = 1732000000000L
        const val EXTERNAL_URI_STR =
            "content://com.android.contacts/contacts/lookup/1234i4cf23f388e93c7a4/123"
        private val CONTACT_L0_DOC =
            Contact(
                id = CONTACT_ID,
                namespace = "",
                externalUri = EXTERNAL_URI_STR,
                name = FULL_NAME,
                givenName = "John",
                middleName = "Anthony",
                familyName = "Doe",
                isImportant = true,
                contactPoints =
                    listOf(
                        ContactPoint(
                            id = "",
                            namespace = "",
                            label = "Mobile",
                            telephone =
                                listOf(
                                    "01234567890",
                                    "+441234567890",
                                    "1234567890",
                                    "1234 567890",
                                    "44 1234 567890",
                                ),
                        ),
                        ContactPoint(
                            id = "",
                            namespace = "",
                            label = "Work",
                            telephone =
                                listOf(
                                    "0987654321",
                                    "+44987654321",
                                    "987654321",
                                    "9876 54321",
                                    "44 9876 54321",
                                ),
                        ),
                        ContactPoint(
                            id = "",
                            namespace = "",
                            label = "Work",
                            email = listOf("john.doe@android.com"),
                        ),
                    ),
            )
        val CONTACT_L0_DATA = ContactL0Data(CONTACT_L0_DOC)
    }
}
