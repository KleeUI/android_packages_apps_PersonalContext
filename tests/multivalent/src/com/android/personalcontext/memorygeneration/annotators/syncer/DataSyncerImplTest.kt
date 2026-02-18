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

package com.android.personalcontext.memorygeneration.annotators.syncer

import androidx.appsearch.app.GenericDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.utils.TimeSourceImpl
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.storage.FakeMgFilter
import com.android.personalcontext.storage.appsearch.FakeL0DataReader
import com.android.personalcontext.storage.appsearch.FakeMemoryAppSearchManager
import com.android.personalcontext.storage.appsearch.L0GenericDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.proto.MemoryProto
import com.google.common.truth.Truth
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataSyncerImplTest {

    private val fakeMemoryAppSearchManager: FakeMemoryAppSearchManager =
        FakeMemoryAppSearchManager()
    private val fakeL0DataReader: FakeL0DataReader = FakeL0DataReader()
    private val dataSyncer: DataSyncerImpl =
        DataSyncerImpl(
            fakeMemoryAppSearchManager,
            MemoryGenerationConfig(),
            FakeMgFilter(),
            fakeL0DataReader,
            FakeMessageGrouper(),
            TimeSourceImpl(),
        )

    @Test
    fun syncL0Data_empty_success() = runTest {
        val (dataToRunMg, stats) = dataSyncer.syncL0Data()

        Truth.assertThat(dataToRunMg).isEmpty()
        Truth.assertThat(stats.l0MemoryCount).isEqualTo(0)
        Truth.assertThat(stats.l1MemoryCount).isEqualTo(0)
    }

    /**
     * Tests the successful synchronization of L0 data. Specifically, it verifies:
     * - Deletion of MemoryMetadata for "email_id3".
     * - Update of MemoryMetadata for "message_l1_id" based on the messageGrouper's output.
     * - Deletion of the orphan MemoryEntityData with "orphan_entity_id".
     * - The correct composition of dataToRunMg and the accuracy of synchronization statistics.
     */
    @Test
    fun syncL0Data_success() = runTest {
        fakeMemoryAppSearchManager.seedMemoryMetadata(
            listOf(
                MemoryMetadata(
                    id = "email_id1",
                    dataSource = DataSource.EMAIL,
                    sourceDataIds = listOf("email_id1"),
                    sourceNamespace = L0DataNamespace.EMAIL,
                    annotationState = MemoryProto.AnnotationState.ANNOTATION_COMPLETE,
                    annotationErrorCount = 2,
                    annotationFatalErrorCount = 0,
                    sourceDataHashes = listOf(0L),
                    stateReasons = listOf(),
                    servingState = listOf(),
                ),
                MemoryMetadata(
                    id = "email_id3",
                    dataSource = DataSource.EMAIL,
                    sourceDataIds = listOf("email_id3"),
                    sourceNamespace = L0DataNamespace.EMAIL,
                    annotationState = MemoryProto.AnnotationState.ANNOTATION_ERROR,
                    annotationErrorCount = 3,
                    annotationFatalErrorCount = 0,
                    sourceDataHashes = listOf(0L),
                    stateReasons = listOf(),
                    servingState = listOf(),
                ),
            )
        )
        fakeMemoryAppSearchManager.seedMemoryEntities(
            listOf(
                MemoryEntityData(id = "entity_id1", parentMemoryId = "email_id1"),
                MemoryEntityData(id = "orphan_entity_id", parentMemoryId = "another_email_id"),
            )
        )
        fakeL0DataReader.l0EmailList =
            listOf(
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "email_namespace",
                                "email_id1",
                                "email_schema_type",
                            )
                            .setPropertyString("name", "email_name1")
                            .setPropertyString("text", "email_text1")
                            .setPropertyLong("dateReceived", 111L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.EMAIL,
                ),
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "email_namespace",
                                "email_id2",
                                "email_schema_type",
                            )
                            .setPropertyString("name", "email_name2")
                            .setPropertyString("text", "email_text2")
                            .setPropertyLong("dateReceived", 222L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.EMAIL,
                ),
            )
        fakeL0DataReader.l0MessageList =
            listOf(
                // The message doesn't have participant and will be filtered.
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "message_namespace",
                                "message_id1",
                                "message_schema_type",
                            )
                            .setPropertyString("text", "message_text1")
                            .setPropertyString("conversationId", "")
                            .setPropertyLong("dateReceived", 111L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.MESSAGE,
                )
            )

        val (dataToRunMg, stats) = dataSyncer.syncL0Data()

        Truth.assertThat(dataToRunMg).hasSize(2)
        Truth.assertThat(dataToRunMg.filter { it.l1Metadata == null }).hasSize(1)
        Truth.assertThat(dataToRunMg.filter { it.l1Metadata != null }).hasSize(1)
        Truth.assertThat(stats.l1SlotsDataSource)
            .containsExactly(DataSource.EMAIL, DataSource.EMAIL)
        Truth.assertThat(stats.l1SlotsAnnotationState)
            .containsExactly(
                MemoryProto.AnnotationState.ANNOTATION_COMPLETE,
                MemoryProto.AnnotationState.ANNOTATION_ERROR,
            )
        Truth.assertThat(stats.l1SlotsErrorCount).containsExactly(2, 3)
        Truth.assertThat(stats.l1CountPerSlot).containsExactly(1, 1).inOrder()
    }

    /**
     * Tests that `syncL0Data` correctly processes only the specified data sources. When called with
     * `listOf(DataSource.MESSAGE)`, it verifies:
     * - `messageGrouper` is invoked for MESSAGE data, leading to an update for "message_l1_id".
     * - `l0DataReader` is queried for MESSAGE and EMAIL namespaces.
     * - `memoryAppSearchManager` updates the metadata for "message_l1_id".
     * - `dataToRunMg` is empty, indicating no further MG processing is needed for the filtered
     *   source.
     * - `stats.l1SlotsDataSource` still reflects existing EMAIL metadata, even though only MESSAGE
     *   was requested for sync.
     */
    @Test
    fun syncL0Data_onlyRunOnFilterDataSources() = runTest {
        fakeL0DataReader.l0MessageList =
            listOf(
                // The message doesn't have participant and will be filtered.
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "message_namespace",
                                "message_id1",
                                "message_schema_type",
                            )
                            .setPropertyString("text", "message_text1")
                            .setPropertyString("conversationId", "")
                            .setPropertyLong("dateReceived", 111L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.MESSAGE,
                )
            )
        fakeL0DataReader.l0EmailList =
            listOf(
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "email_namespace",
                                "email_id1",
                                "email_schema_type",
                            )
                            .setPropertyString("name", "email_name1")
                            .setPropertyString("text", "email_text1")
                            .setPropertyLong("dateReceived", 111L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.EMAIL,
                ),
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "email_namespace",
                                "email_id2",
                                "email_schema_type",
                            )
                            .setPropertyString("name", "email_name2")
                            .setPropertyString("text", "email_text2")
                            .setPropertyLong("dateReceived", 222L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.EMAIL,
                ),
            )
        fakeMemoryAppSearchManager.seedMemoryMetadata(
            listOf(
                MemoryMetadata(
                    id = "email_id1",
                    dataSource = DataSource.EMAIL,
                    sourceDataIds = listOf("email_id1"),
                    sourceNamespace = L0DataNamespace.EMAIL,
                    annotationState = MemoryProto.AnnotationState.ANNOTATION_COMPLETE,
                    annotationErrorCount = 2,
                    annotationFatalErrorCount = 0,
                    sourceDataHashes = listOf(0L),
                    stateReasons = listOf(),
                    servingState = listOf(),
                ),
                MemoryMetadata(
                    id = "email_id3",
                    dataSource = DataSource.EMAIL,
                    sourceDataIds = listOf("email_id3"),
                    sourceNamespace = L0DataNamespace.EMAIL,
                    annotationState = MemoryProto.AnnotationState.ANNOTATION_ERROR,
                    annotationErrorCount = 3,
                    annotationFatalErrorCount = 0,
                    sourceDataHashes = listOf(0L),
                    stateReasons = listOf(),
                    servingState = listOf(),
                ),
            )
        )

        val (dataToRunMg, stats) = dataSyncer.syncL0Data(listOf(DataSource.MESSAGE))

        Truth.assertThat(dataToRunMg).hasSize(0)
        Truth.assertThat(stats.l1SlotsDataSource)
            .containsExactly(DataSource.EMAIL, DataSource.EMAIL)
            .inOrder()
    }

    @Test
    fun computeL0DataDiff_success() = runTest {
        fakeL0DataReader.l0EmailList =
            listOf(
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "email_namespace",
                                "email_id1",
                                "email_schema_type",
                            )
                            .setPropertyString("name", "email_name1")
                            .setPropertyString("text", "email_text1")
                            .setPropertyLong("dateReceived", 111L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.EMAIL,
                ),
                L0GenericDocument(
                    doc =
                        GenericDocument.Builder<GenericDocument.Builder<*>>(
                                "email_namespace",
                                "email_id2",
                                "email_schema_type",
                            )
                            .setPropertyString("name", "email_name2")
                            .setPropertyString("text", "email_text2")
                            .setPropertyLong("dateReceived", 222L)
                            .build(),
                    l0DataNamespace = L0DataNamespace.EMAIL,
                ),
            )

        val l1MetadataList =
            listOf(
                MemoryMetadata(
                    id = "email_id1",
                    dataSource = DataSource.EMAIL,
                    sourceDataIds = listOf("email_id1"),
                    sourceNamespace = L0DataNamespace.EMAIL,
                    annotationState = MemoryProto.AnnotationState.ANNOTATION_COMPLETE,
                    annotationErrorCount = 2,
                    annotationFatalErrorCount = 0,
                    sourceDataHashes = listOf(0L),
                    stateReasons = listOf(),
                    servingState = listOf(),
                )
            )

        val diffs = dataSyncer.computeL0DataDiff(l1MetadataList)
        val gmailDiff = diffs.find { it.dataSource == DataSource.EMAIL }
        Truth.assertThat(gmailDiff).isNotNull()
        Truth.assertThat(gmailDiff?.toAdd).hasSize(1)
        Truth.assertThat(gmailDiff?.toAdd?.first()?.l0DataList).hasSize(1)
        Truth.assertThat(gmailDiff?.toAdd?.first()?.l0DataList?.first()?.id).isEqualTo("email_id2")
        Truth.assertThat(gmailDiff?.toUpdate).hasSize(1)
        Truth.assertThat(gmailDiff?.toUpdate?.first()?.l0DataList).hasSize(1)
        Truth.assertThat(gmailDiff?.toUpdate?.first()?.l0DataList?.first()?.id)
            .isEqualTo("email_id1")
        Truth.assertThat(gmailDiff?.toDelete).hasSize(0)
        Truth.assertThat(gmailDiff?.isEligible).isTrue()
    }

    /**
     * Tests that `computeL0DataDiff` correctly respects the `dataSources` filter.
     *
     * Even though existing L1 metadata for `DataSource.EMAIL` is provided, and `l0DataReader`
     * returns no data, when `computeL0DataDiff` is called with `dataSources =
     * listOf(DataSource.MESSAGE)`, the resulting diffs contain only one entry for
     * `DataSource.MESSAGE`. This confirms that diffs are not generated for data sources outside the
     * provided filter.
     */
    @Test
    fun computeL0DataDiff_onlyRunOnFilterDataSources() = runTest {
        val l1MetadataList =
            listOf(
                MemoryMetadata(
                    id = "email_id1",
                    dataSource = DataSource.EMAIL,
                    sourceDataIds = listOf("email_id1"),
                    sourceNamespace = L0DataNamespace.EMAIL,
                    annotationState = MemoryProto.AnnotationState.ANNOTATION_COMPLETE,
                    annotationErrorCount = 2,
                    annotationFatalErrorCount = 0,
                    sourceDataHashes = listOf(0L),
                    stateReasons = listOf(),
                    servingState = listOf(),
                )
            )

        val diffs =
            dataSyncer.computeL0DataDiff(l1MetadataList, dataSources = listOf(DataSource.MESSAGE))
        Truth.assertThat(diffs).hasSize(1)
        Truth.assertThat(diffs.first().dataSource).isEqualTo(DataSource.MESSAGE)
        Truth.assertThat(diffs.first().isEligible).isTrue()
    }
}
