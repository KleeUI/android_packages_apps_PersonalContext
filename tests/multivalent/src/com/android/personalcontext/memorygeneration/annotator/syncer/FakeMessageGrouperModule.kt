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

import com.android.personalcontext.common.utils.CommonUtilsModule
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.memorygeneration.annotators.DocumentSnapshotDiff
import com.android.personalcontext.memorygeneration.annotators.L0DocAndL1Metadata
import com.android.personalcontext.memorygeneration.annotators.syncer.MessageGrouper
import com.android.personalcontext.memorygeneration.annotators.syncer.MessageGrouperModule
import com.android.personalcontext.memorygeneration.annotators.syncer.SyncerConfig
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [MessageGrouperModule::class, CommonUtilsModule::class],
)
interface FakeMessageGrouperModule {
    @Binds fun bindMessageGrouper(impl: FakeMessageGrouper): MessageGrouper

    @Binds fun bindTimeSource(impl: FakeTimeSource): TimeSource
}

@Singleton
class FakeTimeSource @Inject internal constructor() : TimeSource {
    private var _now: Instant = Instant.now()

    fun setNow(now: Instant) {
        _now = now
    }

    override fun instant(): Instant {
        return _now
    }
}

class FakeMessageGrouper @Inject internal constructor() : MessageGrouper {
    // TODO(samcackett@): Make this configurable
    override fun groupMessages(
        messages: List<MessageL0Data>,
        l1MetadataList: List<MemoryMetadata>,
        syncerConfig: SyncerConfig,
    ): DocumentSnapshotDiff =
        DocumentSnapshotDiff(
            dataSource = DataSource.MESSAGE,
            toUpdateL1Metadata =
                listOf(
                    L0DocAndL1Metadata(
                        l0DataList = emptyList(),
                        l1Metadata =
                            MemoryMetadata(
                                id = "message_l1_id",
                                dataSource = DataSource.MESSAGE,
                                sourceDataIds = listOf("message_id"),
                                sourceNamespace = L0DataNamespace.MESSAGE,
                                annotationState = AnnotationState.ANNOTATION_COMPLETE,
                                annotationErrorCount = 2,
                                annotationFatalErrorCount = 0,
                                sourceDataHashes = listOf(0L),
                                stateReasons = listOf(),
                                servingState = listOf(),
                            ),
                        messageGroupIsOpening = false,
                    )
                ),
        )
}
