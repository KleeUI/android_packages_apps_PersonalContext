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

package com.android.personalcontext.task.processor.memorygeneration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.syncer.L1UpdateSignal
import com.android.personalcontext.memorygeneration.annotators.syncer.SyncerConfig
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.l0.Participant
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.android.personalcontext.storage.utils.TestUtils
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MemoryGenerationTaskUtilsTest {

    @Test
    fun taskRequestToSessionType_expectedResult() {
        val messageL0Data = MessageL0Data(TestUtils.createMessage(id = "message_id"))
        val contactL0Data = TestUtils.CONTACT_L0_DATA

        val converterContactTaskRequest =
            ConverterMemoryGenerationTaskRequest(
                l0DataList = listOf(contactL0Data),
                l0DataKeys = listOf(contactL0Data.key()),
            )
        // Text manual session type.
        val textManualTaskRequest =
            GenericMemoryGenerationTaskRequest(l0DataKeys = listOf(messageL0Data.key()))
        val textManualSessionType =
            MemoryGenerationTaskUtils.taskRequestToSessionType(
                taskRequest = textManualTaskRequest,
                isManual = true,
            )
        // Converter manual session type.
        val converterManualSessionType =
            MemoryGenerationTaskUtils.taskRequestToSessionType(
                taskRequest = converterContactTaskRequest,
                isManual = true,
            )
        // Converter contact session type.
        val converterContactSessionType =
            MemoryGenerationTaskUtils.taskRequestToSessionType(
                taskRequest = converterContactTaskRequest,
                isManual = false,
            )

        assertThat(converterManualSessionType)
            .isEqualTo(SessionType.MEMORY_GENERATION_CONVERTER_MANUAL)
        assertThat(converterContactSessionType)
            .isEqualTo(SessionType.MEMORY_GENERATION_CONVERTER_CONTACT)
        assertThat(textManualSessionType).isEqualTo(SessionType.MEMORY_GENERATION_TEXT_MANUAL)
    }

    @Test
    fun buildMgTaskRequest_withL0Data_expectedResult() {
        val messageL0Data1 = MessageL0Data(TestUtils.createMessage(id = "message_id_1"))
        val messageL0Data2 = MessageL0Data(TestUtils.createMessage(id = "message_id_2"))
        val contactL0Data1 = ContactL0Data(TestUtils.createContact(id = "contact_id_1"))
        val contactL0Data2 = ContactL0Data(TestUtils.createContact(id = "contact_id_2"))
        val emptyTaskRequest = MemoryGenerationTaskUtils.buildMgTaskRequest(l0DataList = listOf())
        val singleMessageMgTaskRequest =
            MemoryGenerationTaskUtils.buildMgTaskRequest(l0DataList = listOf(messageL0Data1))
        val multiMessageMgTaskRequest =
            MemoryGenerationTaskUtils.buildMgTaskRequest(
                l0DataList = listOf(messageL0Data1, messageL0Data2)
            )
        val unsupportedMultiDocMgTaskRequest =
            MemoryGenerationTaskUtils.buildMgTaskRequest(
                l0DataList = listOf(contactL0Data1, contactL0Data2)
            )

        assertThat(emptyTaskRequest).isNull()
        assertThat(singleMessageMgTaskRequest)
            .isEqualTo(
                GenericMemoryGenerationTaskRequest(
                    listOf(messageL0Data1),
                    messageGroupIsOpening = false,
                )
            )
        assertThat(multiMessageMgTaskRequest)
            .isEqualTo(
                GenericMemoryGenerationTaskRequest(
                    listOf(messageL0Data1, messageL0Data2),
                    messageGroupIsOpening = false,
                )
            )
        assertThat(unsupportedMultiDocMgTaskRequest).isNull()
    }

    @Test
    fun buildMgTaskRequest_withL0DataKey_expectedResult() {
        val contactL0Data = TestUtils.CONTACT_L0_DATA
        val contactMgTaskRequest =
            MemoryGenerationTaskUtils.buildMgTaskRequest(
                l0DataKey = contactL0Data.key(),
                l0Data = contactL0Data,
            )
        assertThat(contactMgTaskRequest)
            .isEqualTo(
                ConverterMemoryGenerationTaskRequest(
                    l0DataList = listOf(contactL0Data),
                    l0DataKeys = listOf(contactL0Data.key()),
                )
            )
    }

    @Test
    fun buildMgTaskRequest_withId_expectedResult() {
        val contactL0Data = ContactL0Data(TestUtils.createContact(id = "email_id"))

        val contactMgTaskRequest =
            MemoryGenerationTaskUtils.buildMgTaskRequest(
                l0DataKey = contactL0Data.key(),
                l0Data = contactL0Data,
            ) as ConverterMemoryGenerationTaskRequest

        assertThat(contactMgTaskRequest.l0DataKeys.first().id).isEqualTo(contactL0Data.key().id)
        assertThat(contactMgTaskRequest.l0DataKeys.first().l0DataNamespace)
            .isEqualTo(contactL0Data.key().l0DataNamespace)
    }

    @Test
    fun getTimeMsForRecencyRank_expectedResult() {
        val messageL0Data1 =
            MessageL0Data(
                TestUtils.createMessage(id = "message_id_1", dateReceived = DEFAULT_TIMEMS)
            )
        val messageL0Data2 =
            MessageL0Data(
                TestUtils.createMessage(id = "message_id_2", dateReceived = DEFAULT_TIMEMS + 1000L)
            )
        val contactL0Data = ContactL0Data(TestUtils.createContact(id = "contact_id"))

        val messageRecencyRankTimeMs =
            MemoryGenerationTaskUtils.getTimeMsForRecencyRank(
                l0DataList = listOf(messageL0Data1, messageL0Data2)
            )
        val contactRecencyRankTimeMs =
            MemoryGenerationTaskUtils.getTimeMsForRecencyRank(l0DataList = listOf(contactL0Data))

        assertThat(messageRecencyRankTimeMs).isEqualTo(DEFAULT_TIMEMS + 1000L)
        assertThat(contactRecencyRankTimeMs).isEqualTo(0L)
    }

    @Test
    fun getMemoryGenerationPromptData_messageDocView() {
        val l0Data1 =
            MessageL0Data(
                TestUtils.createMessage(
                    id = "message_id_1",
                    text = "message text 1",
                    dateReceived = DEFAULT_TIMEMS,
                    participant = Participant(id = "participant_id_1", name = "participant_name_1"),
                )
            )
        val l0Data2 =
            MessageL0Data(
                TestUtils.createMessage(
                    id = "message_id_2",
                    text = "message text 2",
                    dateReceived = DEFAULT_TIMEMS,
                )
            )
        val messagePromptDataPair =
            MemoryGenerationTaskUtils.getMemoryGenerationPromptData(
                l0DataList = listOf(l0Data1),
                mgConfig = MemoryGenerationConfig(),
            )
        val messageListPromptDataPair =
            MemoryGenerationTaskUtils.getMemoryGenerationPromptData(
                l0DataList = listOf(l0Data1, l0Data2),
                mgConfig = MemoryGenerationConfig(),
            )

        assertThat(messagePromptDataPair.first)
            .isEqualTo("data_source: message\ncreation_datetime: Tuesday, $DEFAULT_TIMEMS_STRING")
        assertThat(messagePromptDataPair.second).isEqualTo("message text 1")
        assertThat(messageListPromptDataPair.second)
            .isEqualTo("participant_name_1: message text 1\nUser: message text 2")
    }

    @Test
    fun getMemoryGenerationPromptData_unsupportedLlmDocView() {
        val l0Data = ContactL0Data(TestUtils.createContact(id = "contact_id"))

        assertThrows(IllegalArgumentException::class.java) {
            MemoryGenerationTaskUtils.getMemoryGenerationPromptData(
                l0DataList = listOf(),
                mgConfig = MemoryGenerationConfig(),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            MemoryGenerationTaskUtils.getMemoryGenerationPromptData(
                l0DataList = listOf(l0Data),
                mgConfig = MemoryGenerationConfig(),
            )
        }
    }

    @Test
    fun extractDocumentEntities_expectedResult() {
        val messageL0Data =
            MessageL0Data(
                TestUtils.createMessage(
                    id = "message_id",
                    text = "message text",
                    dateReceived = DEFAULT_TIMEMS,
                    participant =
                        Participant(
                            id = "participant_id",
                            name = "participant_name",
                            rawDestination = "1234567890",
                        ),
                )
            )
        val messageEntities =
            MemoryGenerationTaskUtils.extractDocumentEntities(l0Data = messageL0Data)

        assertThat(messageEntities)
            .containsExactly(
                MgEntityData(
                    entityType = "DOCUMENT_SENDER_NAME",
                    entityValue = "participant_name",
                    entityTag = "participant_name",
                    entityDescription = "sender name",
                ),
                MgEntityData(
                    entityType = "DOCUMENT_SENDER_NUMBER",
                    entityValue = "1234567890",
                    entityTag = "participant_name",
                    entityDescription = "sender phone number",
                ),
                MgEntityData(
                    entityType = "DOCUMENT_RECEIVED_DATETIME",
                    entityValue = DEFAULT_TIMEMS_STRING,
                    entityTag = "participant_name",
                    entityDescription = "received time",
                    entityTimeMs = DEFAULT_TIMEMS,
                ),
            )
    }

    @Test
    fun isL0DataChanged_expectedResult() {
        val contactL0Data =
            ContactL0Data(
                TestUtils.createContact(
                    id = "contact_id",
                    givenName = "given_name",
                    familyName = "family_name",
                    creationTimestampMillis = DEFAULT_TIMEMS,
                )
            )
        val l1Metadata =
            MemoryMetadata(
                id = "contact_l1_id",
                dataSource = DataSource.CONTACT,
                sourceDataIds = listOf("contact_id"),
                sourceNamespace = L0DataNamespace.CONTACT,
                annotationState = AnnotationState.ANNOTATION_COMPLETE,
                annotationErrorCount = 0,
                annotationFatalErrorCount = 0,
                sourceDataHashes = listOf(contactL0Data.mgHash()),
                stateReasons = listOf(),
                servingState = listOf(),
            )
        val isL0DataChangedSame =
            MemoryGenerationTaskUtils.isL0DataChanged(
                l0DataList = listOf(contactL0Data),
                l1Metadata = l1Metadata,
            )
        val isL0DataChangedDifferentId =
            MemoryGenerationTaskUtils.isL0DataChanged(
                l0DataList = listOf(contactL0Data),
                l1Metadata = l1Metadata.copy(sourceDataIds = listOf("contact_id_different")),
            )
        val isL0DataChangedDifferentHash =
            MemoryGenerationTaskUtils.isL0DataChanged(
                l0DataList = listOf(contactL0Data),
                l1Metadata = l1Metadata.copy(sourceDataHashes = listOf(0L)),
            )
        val isL0DataChangedL1MetadataNull =
            MemoryGenerationTaskUtils.isL0DataChanged(
                l0DataList = listOf(contactL0Data),
                l1Metadata = null,
            )

        assertThat(isL0DataChangedSame).isEqualTo(false)
        assertThat(isL0DataChangedDifferentId).isEqualTo(true)
        assertThat(isL0DataChangedDifferentHash).isEqualTo(true)
        assertThat(isL0DataChangedL1MetadataNull).isEqualTo(true)
    }

    @Test
    fun doesL1NeedToBeUpdated_expectedResult() {
        val messageL0Data =
            MessageL0Data(
                TestUtils.createMessage(
                    id = "message_id",
                    text = "message text",
                    dateReceived = DEFAULT_TIMEMS,
                    participant =
                        Participant(
                            id = "participant_id",
                            name = "participant_name",
                            rawDestination = "1234567890",
                        ),
                )
            )
        val messageL1Metadata =
            MemoryMetadata(
                id = "message_l1_id",
                dataSource = DataSource.MESSAGE,
                sourceDataIds = listOf("message_id"),
                sourceNamespace = L0DataNamespace.MESSAGE,
                annotationState = AnnotationState.ANNOTATION_COMPLETE,
                annotationErrorCount = 0,
                annotationFatalErrorCount = 0,
                sourceDataHashes = listOf(messageL0Data.mgHash()),
                stateReasons = listOf(),
                servingState = listOf(),
            )
        val syncerConfig =
            SyncerConfig(
                queryTimeMs = DEFAULT_TIMEMS,
                useLegion = false,
                enableMultiRoundCalendarMg = false,
                maxTryCountForMgFatalError = 3,
            )
        val l1NeedToBeUpdatedEmptyL0DocViews =
            MemoryGenerationTaskUtils.doesL1NeedToBeUpdated(
                l0Docs = listOf(),
                l1Meta = messageL1Metadata,
                syncerConfig = syncerConfig,
            )
        val l1NeedToBeUpdatedPreload =
            MemoryGenerationTaskUtils.doesL1NeedToBeUpdated(
                l0Docs = listOf(messageL0Data),
                l1Meta = messageL1Metadata.copy(sourceDataIds = listOf("PRELOAD_L0_ID_1")),
                syncerConfig = syncerConfig,
            )
        val l1NeedToBeUpdatedL0DataChanged =
            MemoryGenerationTaskUtils.doesL1NeedToBeUpdated(
                l0Docs = listOf(messageL0Data),
                l1Meta = messageL1Metadata.copy(sourceDataHashes = listOf(0L)),
                syncerConfig = syncerConfig,
            )
        val l1NeedToBeUpdatedPrivateInference =
            MemoryGenerationTaskUtils.doesL1NeedToBeUpdated(
                l0Docs = listOf(messageL0Data),
                l1Meta = messageL1Metadata,
                syncerConfig = syncerConfig.copy(useLegion = true),
            )
        val l1NeedToBeUpdatedNoNeedToUpdate =
            MemoryGenerationTaskUtils.doesL1NeedToBeUpdated(
                l0Docs = listOf(messageL0Data),
                l1Meta = messageL1Metadata,
                syncerConfig = syncerConfig,
            )

        assertThat(l1NeedToBeUpdatedEmptyL0DocViews)
            .isEqualTo(L1UpdateSignal(needToUpdate = false, multiRoundMg = false))
        assertThat(l1NeedToBeUpdatedPreload)
            .isEqualTo(L1UpdateSignal(needToUpdate = false, multiRoundMg = false))
        assertThat(l1NeedToBeUpdatedL0DataChanged)
            .isEqualTo(L1UpdateSignal(needToUpdate = true, multiRoundMg = false))
        assertThat(l1NeedToBeUpdatedPrivateInference)
            .isEqualTo(L1UpdateSignal(needToUpdate = false, multiRoundMg = false))
        assertThat(l1NeedToBeUpdatedNoNeedToUpdate)
            .isEqualTo(L1UpdateSignal(needToUpdate = false, multiRoundMg = false))
    }

    @Test
    fun isL0DataDeletedOnly_expectedResult() {
        val messageL0Data =
            MessageL0Data(
                TestUtils.createMessage(
                    id = "message_id_1",
                    text = "message text",
                    dateReceived = DEFAULT_TIMEMS,
                    participant =
                        Participant(
                            id = "participant_id",
                            name = "participant_name",
                            rawDestination = "1234567890",
                        ),
                )
            )
        val messageL1Metadata =
            MemoryMetadata(
                id = "message_l1_id",
                dataSource = DataSource.MESSAGE,
                sourceDataIds = listOf("message_id_1", "message_id_2"),
                sourceNamespace = L0DataNamespace.MESSAGE,
                annotationState = AnnotationState.ANNOTATION_COMPLETE,
                annotationErrorCount = 0,
                annotationFatalErrorCount = 0,
                sourceDataHashes = listOf(messageL0Data.mgHash()),
                stateReasons = listOf(),
                servingState = listOf(),
            )
        val isL0DataDeletedOnly =
            MemoryGenerationTaskUtils.isL0DataDeletedOnly(
                l0DataList = listOf(messageL0Data),
                l1Metadata = messageL1Metadata,
            )

        assertThat(isL0DataDeletedOnly).isEqualTo(true)
    }

    private companion object {
        const val DEFAULT_TIMEMS = 1709019499517L
        const val DEFAULT_TIMEMS_STRING = "02/27/2024 07:38"
    }
}
