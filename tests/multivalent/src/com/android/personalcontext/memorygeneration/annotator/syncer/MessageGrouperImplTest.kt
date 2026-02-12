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

package com.android.personalcontext.memorygeneration.annotator.syncer

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.memorygeneration.annotators.syncer.MessageGrouperImpl
import com.android.personalcontext.memorygeneration.annotators.syncer.SyncerConfig
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.appsearch.documents.MessageGroupMetadata
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.appsearch.documents.l0.Participant
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class MessageGrouperImplTest {
    @get:Rule val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var timeSource: TimeSource
    @Inject lateinit var messageGrouper: MessageGrouperImpl

    @Before
    fun setUp() = runBlocking {
        hiltRule.inject()
        (timeSource as FakeTimeSource).setNow(Instant.ofEpochMilli(NOW_MS))
    }

    @Test
    fun groupMessagesCreatingNewGroups_success() = runBlocking {
        val snapshotDiff =
            messageGrouper.groupMessages(
                messages = listOf(MESSAGE_1_3, MESSAGE_1_2, MESSAGE_1_1).map { toL0Data(it) },
                l1MetadataList = listOf(),
                syncerConfig = SYNCER_CONFIG,
            )
        // Message groups would be [1_1, 1_2], [1_3].
        assertThat(snapshotDiff.toAdd).hasSize(2)
        assertDocViews(snapshotDiff.toAdd[0].l0DataList, listOf("message_1_1", "message_1_2"))
        assertDocViews(snapshotDiff.toAdd[1].l0DataList, listOf("message_1_3"))
    }

    @Test
    fun groupMessagesCreatingNewGroupsWithoutParticipant_success() = runBlocking {
        val snapshotDiff =
            messageGrouper.groupMessages(
                messages =
                    listOf(
                            MESSAGE_1_3.copy(participant = null),
                            MESSAGE_1_2.copy(participant = null),
                            MESSAGE_1_1.copy(participant = null),
                        )
                        .map { toL0Data(it) },
                l1MetadataList = listOf(),
                syncerConfig = SYNCER_CONFIG,
            )
        // Messages would be grouped to three groups with one message in each group.
        assertThat(snapshotDiff.toAdd).hasSize(3)
        assertDocViews(snapshotDiff.toAdd[0].l0DataList, listOf("message_1_1"))
        assertDocViews(snapshotDiff.toAdd[1].l0DataList, listOf("message_1_2"))
        assertDocViews(snapshotDiff.toAdd[2].l0DataList, listOf("message_1_3"))
    }

    @Test
    fun groupMessagesWithLegacyL1Metadata_success() = runBlocking {
        val snapshotDiff =
            messageGrouper.groupMessages(
                messages = listOf(MESSAGE_1_3, MESSAGE_1_2, MESSAGE_1_1).map { toL0Data(it) },
                l1MetadataList =
                    listOf(
                        MemoryMetadata(
                            id = "l1_metadata_1_1",
                            sourceDataIds = listOf("message_1_1"),
                            sourceNamespace = L0DataNamespace.MESSAGE,
                            dataSource = DataSource.MESSAGE,
                            sourceDataHashes = listOf(1L), // source hash it not aligned
                            annotationState = AnnotationState.ANNOTATION_COMPLETE,
                            annotationErrorCount = 0,
                            annotationFatalErrorCount = 0,
                            stateReasons = listOf(),
                            servingState = listOf(),
                            useLegion = false,
                        )
                    ),
                syncerConfig = SYNCER_CONFIG,
            )

        // Message 1_1 is to be updated, and message 1_2 and 1_3 are grouped into two groups.
        assertThat(snapshotDiff.toAdd).hasSize(2)
        assertDocViews(snapshotDiff.toAdd[0].l0DataList, listOf("message_1_2"))
        assertDocViews(snapshotDiff.toAdd[1].l0DataList, listOf("message_1_3"))
        assertThat(snapshotDiff.toUpdate).hasSize(1)
        assertDocViews(snapshotDiff.toUpdate[0].l0DataList, listOf("message_1_1"))
    }

    @Test
    fun groupMessagesWithLegacyL1MetadataEmptyConversationId_success() = runBlocking {
        val snapshotDiff =
            messageGrouper.groupMessages(
                messages = listOf(MESSAGE_1_3, MESSAGE_1_2, MESSAGE_1_1).map { toL0Data(it) },
                l1MetadataList =
                    listOf(
                        MemoryMetadata(
                            id = "l1_metadata_1_1",
                            sourceDataIds = listOf("message_non_exists_now"),
                            sourceNamespace = L0DataNamespace.MESSAGE,
                            dataSource = DataSource.MESSAGE,
                            sourceDataHashes = listOf(1L), // source hash it not aligned
                            annotationState = AnnotationState.ANNOTATION_COMPLETE,
                            annotationErrorCount = 0,
                            annotationFatalErrorCount = 0,
                            stateReasons = listOf(),
                            servingState = listOf(),
                            useLegion = false,
                        )
                    ),
                syncerConfig = SYNCER_CONFIG,
            )

        // Message groups would be [1_1, 1_2], [1_3].
        // Metadata with non-exists L0 data will be deleted.
        assertThat(snapshotDiff.toAdd).hasSize(2)
        assertDocViews(snapshotDiff.toAdd[0].l0DataList, listOf("message_1_1", "message_1_2"))
        assertDocViews(snapshotDiff.toAdd[1].l0DataList, listOf("message_1_3"))
        assertThat(snapshotDiff.toDelete).hasSize(1)
    }

    @Test
    fun groupMessagesForComplexCase_success() = runBlocking {
        // Current status:
        // L0: 1_1, 1_2, _ 1_3
        //     2_1(deleted), 2_2, 2_3, _, 2_4, 2_5, 2_6, _, 2_7
        // L1: [2_1, 2_2), [2_4, 2_5)
        // Expected:
        // Group: [1_1, 1_2], [1_3], [2_2, 2_3], [2_4, 2_5, 2_6], [2_7)
        val snapshotDiff =
            messageGrouper.groupMessages(
                messages =
                    listOf(
                            MESSAGE_2_7,
                            MESSAGE_2_6,
                            MESSAGE_2_5,
                            MESSAGE_2_4,
                            MESSAGE_2_3,
                            MESSAGE_2_2,
                            MESSAGE_1_3,
                            MESSAGE_1_2,
                            MESSAGE_1_1,
                        )
                        .map { toL0Data(it) },
                l1MetadataList =
                    listOf(
                        MemoryMetadata(
                            id = "l1_metadata_2_1",
                            sourceDataIds = listOf("message_2_1", "message_2_2"),
                            sourceNamespace = L0DataNamespace.MESSAGE,
                            dataSource = DataSource.MESSAGE,
                            sourceDataHashes =
                                listOf(
                                    toL0Data(MESSAGE_2_1).mgHash(),
                                    toL0Data(MESSAGE_2_2).mgHash(),
                                ), // source hash it not aligned
                            annotationState = AnnotationState.ANNOTATION_COMPLETE,
                            annotationErrorCount = 0,
                            annotationFatalErrorCount = 0,
                            stateReasons = listOf(),
                            servingState = listOf(),
                            useLegion = false,
                            messageGroup =
                                MessageGroupMetadata(
                                    conversationId = "conversation_2",
                                    isOpening = true,
                                    startTimeMs = MESSAGE_2_1.dateReceived,
                                    endTimeMs = MESSAGE_2_2.dateReceived,
                                ),
                        ),
                        MemoryMetadata(
                            id = "l1_metadata_2_4",
                            sourceDataIds = listOf("message_2_4", "message_2_5"),
                            sourceNamespace = L0DataNamespace.MESSAGE,
                            dataSource = DataSource.MESSAGE,
                            sourceDataHashes =
                                listOf(
                                    toL0Data(MESSAGE_2_4).mgHash(),
                                    toL0Data(MESSAGE_2_5).mgHash(),
                                ), // source hash it not aligned
                            annotationState = AnnotationState.ANNOTATION_COMPLETE,
                            annotationErrorCount = 0,
                            annotationFatalErrorCount = 0,
                            stateReasons = listOf(),
                            servingState = listOf(),
                            useLegion = false,
                            messageGroup =
                                MessageGroupMetadata(
                                    conversationId = "conversation_2",
                                    isOpening = true,
                                    startTimeMs = MESSAGE_2_4.dateReceived,
                                    endTimeMs = MESSAGE_2_5.dateReceived,
                                ),
                        ),
                    ),
                syncerConfig = SYNCER_CONFIG,
            )
        // Expected:
        // Group: [1_1, 1_2]-add, [1_3]-add, [2_2, 2_3]-update, [2_4, 2_5, 2_6]-update, [2_7)-add
        assertThat(snapshotDiff.toAdd).hasSize(3)
        val sortedToAdd = snapshotDiff.toAdd.sortedBy { it.l0DataList[0].id }
        assertDocViews(sortedToAdd[0].l0DataList, listOf("message_1_1", "message_1_2"))
        assertThat(sortedToAdd[0].messageGroupIsOpening).isFalse()
        assertDocViews(sortedToAdd[1].l0DataList, listOf("message_1_3"))
        assertThat(sortedToAdd[1].messageGroupIsOpening).isFalse()
        assertDocViews(sortedToAdd[2].l0DataList, listOf("message_2_7"))
        assertThat(sortedToAdd[2].messageGroupIsOpening).isTrue()
        assertThat(snapshotDiff.toUpdate).hasSize(2)
        val sortedToUpdate = snapshotDiff.toUpdate.sortedBy { it.l0DataList[0].id }
        assertDocViews(sortedToUpdate[0].l0DataList, listOf("message_2_2", "message_2_3"))
        assertThat(sortedToUpdate[0].messageGroupIsOpening).isFalse()
        assertDocViews(
            sortedToUpdate[1].l0DataList,
            listOf("message_2_4", "message_2_5", "message_2_6"),
        )
        assertThat(sortedToUpdate[1].messageGroupIsOpening).isFalse()
    }

    companion object {
        fun assertDocViews(l0DataList: List<L0Data>, expectedIds: List<String>) {
            assertThat(l0DataList).hasSize(expectedIds.size)
            for (i in 0 until l0DataList.size) {
                assertThat(l0DataList[i].id).isEqualTo(expectedIds[i])
            }
        }

        fun toL0Data(message: Message) = MessageL0Data(message)

        val PARTICIPANT_1 = Participant(id = "participant_1", name = "name_1")

        const val NOW_MS = 1732000000000L

        val MESSAGE_1_1 =
            Message(
                id = "message_1_1",
                conversationId = "conversation_1",
                text = "text_1_1",
                dateReceived = 1000L,
                participant = PARTICIPANT_1,
            )
        val MESSAGE_1_2 =
            Message(
                id = "message_1_2",
                conversationId = "conversation_1",
                text = "text_1_2",
                dateReceived = 2000L,
            )
        val MESSAGE_1_3 =
            Message(
                id = "message_1_3",
                conversationId = "conversation_1",
                text = "text_1_3",
                dateReceived =
                    MESSAGE_1_2.dateReceived +
                        1000L * 3600L * 24, // 24 hours later than MESSAGE_1_2
                participant = PARTICIPANT_1,
            )
        val MESSAGE_2_1 =
            Message(
                id = "message_2_1",
                conversationId = "conversation_2",
                text = "text_2_1",
                dateReceived = 1000L,
                participant = PARTICIPANT_1,
            )
        val MESSAGE_2_2 =
            Message(
                id = "message_2_2",
                conversationId = "conversation_2",
                text = "text_2_2",
                dateReceived = 2000L,
            )
        val MESSAGE_2_3 =
            Message(
                id = "message_2_3",
                conversationId = "conversation_2",
                text = "text_2_3",
                dateReceived = 3000L,
                participant = PARTICIPANT_1,
            )
        val MESSAGE_2_4 =
            Message(
                id = "message_2_4",
                conversationId = "conversation_2",
                text = "text_2_4",
                dateReceived =
                    MESSAGE_2_3.dateReceived + 1000L * 3600L * 24, // 24 hours later than MESSAGE_2_3
            )
        val MESSAGE_2_5 =
            Message(
                id = "message_2_5",
                conversationId = "conversation_2",
                text = "text_2_5",
                dateReceived = MESSAGE_2_4.dateReceived + 1000L,
                participant = PARTICIPANT_1,
            )
        val MESSAGE_2_6 =
            Message(
                id = "message_2_6",
                conversationId = "conversation_2",
                text = "text_2_6",
                dateReceived = MESSAGE_2_5.dateReceived + 1000L,
            )
        val MESSAGE_2_7 =
            Message(
                id = "message_2_7",
                conversationId = "conversation_2",
                text = "text_2_7",
                dateReceived = NOW_MS,
                participant = PARTICIPANT_1,
            )

        val SYNCER_CONFIG =
            SyncerConfig(
                queryTimeMs = NOW_MS,
                enableMultiRoundCalendarMg = false,
                useLegion = false,
                maxTryCountForMgFatalError = 3,
            )
    }
}
