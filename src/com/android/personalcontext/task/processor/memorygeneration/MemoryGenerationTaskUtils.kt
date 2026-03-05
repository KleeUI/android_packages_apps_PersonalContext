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

import android.util.Log
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.utils.TimeUtils
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.memorygeneration.annotators.syncer.L1UpdateSignal
import com.android.personalcontext.memorygeneration.annotators.syncer.SyncerConfig
import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.L0DataKey
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo.StateReason
import com.android.personalcontext.storage.proto.MemoryProto.SourceContent
import com.android.personalcontext.task.LoggableTaskRequest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Utils to build requests for MG processors. */
object MemoryGenerationTaskUtils {

    fun taskRequestToSessionType(taskRequest: LoggableTaskRequest, isManual: Boolean): SessionType =
        if (isManual) {
            when (taskRequest) {
                is GenericMemoryGenerationTaskRequest -> {
                    SessionType.MEMORY_GENERATION_TEXT_MANUAL
                }
                is ConverterMemoryGenerationTaskRequest -> {
                    SessionType.MEMORY_GENERATION_CONVERTER_MANUAL
                }
                else -> SessionType.UNKNOWN
            }
        } else {
            when (taskRequest) {
                is GenericMemoryGenerationTaskRequest -> {
                    val l0DataKeys = taskRequest.l0DataKeys
                    when (l0DataKeys.first().dataSource()) {
                        DataSource.MESSAGE -> SessionType.MEMORY_GENERATION_TEXT_MESSAGE
                        else -> SessionType.UNKNOWN
                    }
                }
                is ConverterMemoryGenerationTaskRequest -> {
                    val l0DataKeys = taskRequest.l0DataKeys
                    when (l0DataKeys.first().dataSource()) {
                        DataSource.CONTACT -> SessionType.MEMORY_GENERATION_CONVERTER_CONTACT
                        else -> SessionType.UNKNOWN
                    }
                }
                else -> SessionType.UNKNOWN
            }
        }

    /**
     * Builds MG Task Request from given information.
     *
     * @param l0DataList The [L0Data] of the L0 data. Support multiple Message L0 docs.
     * @param memoryId The memory(L1) ID of the MG task.
     */
    fun buildMgTaskRequest(
        l0DataList: List<L0Data>,
        memoryId: String? = null,
        messageGroupIsOpening: Boolean = false,
    ): LoggableTaskRequest? {
        if (l0DataList.isEmpty()) {
            return null
        }
        if (l0DataList.size == 1) {
            val l0Data = l0DataList.first()
            return buildMgTaskRequest(
                l0DataKey = l0Data,
                memoryId = memoryId,
                messageGroupIsOpening = messageGroupIsOpening,
            )
        } else {
            if (l0DataList.first().dataSource() == DataSource.MESSAGE) {
                return GenericMemoryGenerationTaskRequest(
                    l0DataList,
                    memoryId = memoryId,
                    messageGroupIsOpening = messageGroupIsOpening,
                    // Multi-round MG is not support in grouped L0 MG (message grouping).
                )
            } else {
                Log.i(
                    TAG,
                    String.format(
                        "Unsupported L0 data key: %s for N L0 docs",
                        l0DataList.first().keyString(),
                    ),
                )
                return null
            }
        }
    }

    /**
     * Builds MG Task Request from given information.
     *
     * @param l0DataKey The [L0DataKey] of the L0 data.
     * @param l0Data The [L0Data] of the L0 data.
     * @param memoryId The memory(L1) ID of the MG task.
     * @param multiRoundMg Whether to run multi-round MG of this data.
     */
    fun buildMgTaskRequest(
        l0DataKey: L0DataKey,
        l0Data: L0Data? = null,
        memoryId: String? = null,
        messageGroupIsOpening: Boolean = false,
    ): LoggableTaskRequest =
        when (l0DataKey.dataSource()) {
            DataSource.CONTACT ->
                ConverterMemoryGenerationTaskRequest(
                    l0DataList = l0Data?.let { listOf(l0Data) } ?: listOf(),
                    l0DataKeys = listOf(l0DataKey),
                    memoryId = memoryId,
                )
            else ->
                GenericMemoryGenerationTaskRequest(
                    listOf(l0DataKey),
                    memoryId = memoryId,
                    messageGroupIsOpening = messageGroupIsOpening,
                )
        }

    /** Builds MG Task Request from given L0 data ID. Used only for debugging and evaluation. */
    fun buildMgTaskRequest(id: String, namespace: L0DataNamespace): LoggableTaskRequest? {
        return buildMgTaskRequest(
            object : L0DataKey {
                override val id: String = id
                override val l0DataNamespace: L0DataNamespace = namespace
            }
        )
    }

    /** Get text for MG output safety check. */
    fun getTextForMgOutputSafety(mgResultData: MgResultData?): String {
        return mgResultData?.getTextForSafety() ?: ""
    }

    /** Gets L0 creation or update time based on [l0DocViews]. 0 or null means time is missing. */
    fun getL0DataTimeMs(l0DataList: List<L0Data>): Long {
        return l0DataList.map { it.updateTimeMs }.maxOrNull() ?: 0L
    }

    /** Get timeMs for recency rank. 0 or null means time is missing. */
    private fun getTimeMsForRecencyRank(l0Data: L0Data): Long = l0Data.updateTimeMs

    fun getTimeMsForRecencyRank(l0DataList: List<L0Data>): Long {
        return l0DataList.map { getTimeMsForRecencyRank(it) }.maxOrNull() ?: 0L
    }

    fun getL0DataContent(l0Data: L0Data): SourceContent = SourceContent.getDefaultInstance()

    fun getL0DataContentFromL0DataList(l0DataList: List<L0Data>): SourceContent {
        return getL0DataContent(l0DataList.first())
    }

    fun getMemoryGenerationPromptData(
        l0DataList: List<L0Data>,
        mgConfig: MemoryGenerationConfig,
    ): Pair<String, String> {
        if (l0DataList.isEmpty()) {
            throw IllegalArgumentException("l0DataList is empty in MG LLM")
        }
        val l0Data = l0DataList.first()

        val metadataText: String
        val dataText: String
        if (l0Data is MessageL0Data) {
            val message = l0Data.document
            val dataSourceText = "message"
            val creationDateTime = TimeUtils.formatDateTimeFromMills(message.dateReceived)
            metadataText = "data_source: $dataSourceText\ncreation_datetime: $creationDateTime"
            dataText =
                if (l0DataList.size > 1) {
                    // Build the message group data text following:
                    // http://google3/wireless/android/apps/pixel/agent/ml/personal_context/prompts/memory_generation.py;l=758;rcl=705633151
                    l0DataList
                        .map { it as MessageL0Data }
                        .map {
                            val sender = it.document.participant
                            // Currently non-contacts sender would not be indexed. We only group
                            // conversations
                            // with indexed remote sender. In this case, if the sender is null, we
                            // will think the
                            // message is from the user.
                            // TODO(b/399494259): Only use the subId to determine the sender after
                            // sender
                            // issue is fixed.
                            // Sender label in prompt:
                            // https://docs.google.com/document/d/1cBOR9j3OJyci3ENHn5DjiHEIBxxZ67bX6ItA3nJtrho/edit?resourcekey=0-7YAGJSB0GkQtK65YCyFv5A&tab=t.ctppjxyibruh
                            val senderLabel =
                                if (sender == null) {
                                    "User"
                                } else if (sender.isSelf()) {
                                    "${sender.name} (User)"
                                } else {
                                    sender.name
                                }
                            "$senderLabel: ${it.document.text ?: ""}"
                        }
                        .joinToString("\n")
                } else {
                    message.text ?: ""
                }
        } else {
            throw IllegalArgumentException("Unsupported l0Data in MG LLM: $l0Data")
        }
        return Pair(metadataText, dataText)
    }

    fun extractDocumentEntities(l0Data: L0Data): List<MgEntityData> =
        when (l0Data) {
            is MessageL0Data -> extractExtraEntityFromMessage(l0Data)
            else -> emptyList()
        }

    private fun extractExtraEntityFromMessage(l0Data: MessageL0Data): List<MgEntityData> {
        val participant = l0Data.document.participant
        if (participant == null) {
            return emptyList()
        }
        val timeText = formatDateTime(l0Data.updateTimeMs)
        return listOf(
            MgEntityData(
                entityType = EntityType.DOCUMENT_SENDER_NAME.name,
                entityValue = participant.name,
                entityTag = participant.name,
                entityDescription = "sender name",
            ),
            MgEntityData(
                entityType = EntityType.DOCUMENT_SENDER_NUMBER.name,
                entityValue = participant.rawDestination,
                entityTag = participant.name,
                entityDescription = "sender phone number",
            ),
            MgEntityData(
                entityType = EntityType.DOCUMENT_RECEIVED_DATETIME.name,
                entityValue = timeText,
                entityTag = participant.name,
                entityDescription = "received time",
                entityTimeMs = l0Data.updateTimeMs,
            ),
        )
    }

    private fun formatDateTime(timestamp: Long): String {
        val instant = Instant.ofEpochMilli(timestamp)
        return DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm")
            .format(instant.atZone(ZoneId.systemDefault()).toLocalDateTime())
    }

    // Returns true if the L0 data has changed.
    // The L0 data is considered changed if the L0 data ID or hash is different.
    // Notice that the order of the L0 document is important, and the L0 data is considered changed
    // if
    // the order is different.
    fun isL0DataChanged(l0DataList: List<L0Data>, l1Metadata: MemoryMetadata?): Boolean {
        if (l1Metadata == null) {
            return true
        }
        if (l0DataList.size != l1Metadata.sourceDataIds.size) {
            return true
        }
        if (l0DataList.size != l1Metadata.sourceDataHashes.size) {
            return true
        }
        for (i in 0 until l0DataList.size) {
            if (l0DataList[i].id != l1Metadata.sourceDataIds[i]) {
                return true
            }
            if (l0DataList[i].mgHash() != l1Metadata.sourceDataHashes[i]) {
                return true
            }
        }
        return false
    }

    // Returns true if the L1 memory needs to be updated.
    fun doesL1NeedToBeUpdated(
        l0Docs: List<L0Data>,
        l1Meta: MemoryMetadata,
        syncerConfig: SyncerConfig,
    ): L1UpdateSignal {
        val queryTimeMs = syncerConfig.queryTimeMs
        val enableMultiRoundCalendarMg = syncerConfig.enableMultiRoundCalendarMg

        var multiRoundMg = false
        if (l0Docs.isEmpty()) return L1UpdateSignal(false, multiRoundMg)
        // Skip preloaded L1 memory, which is not expected to be updated.
        if (Constants.isPreloadWithL0(l1Meta.getSourceDataId())) {
            return L1UpdateSignal(false, multiRoundMg)
        }
        // If L0 data is changed, then L1 memory needs to be updated.
        if (isL0DataChanged(l0Docs, l1Meta)) {
            Log.i(TAG, String.format("L1 data changed: %s", l1Meta))
            return L1UpdateSignal(true, multiRoundMg)
        }
        // If the above condition triggers, rerun 1st round MG.

        // Check whether the data targets for multi-round MG.
        multiRoundMg =
            isDataValidForMultiRoundMg(l0Docs, l1Meta, queryTimeMs, enableMultiRoundCalendarMg)
        // If L1 memory is in error state with limited retry count, it needs to be updated.
        if (isMgRetryNeeded(l1Meta, syncerConfig)) {
            // If 1st MG is done, means MG failed in 2nd round MG. Rerun the 2nd round MG.
            Log.i(TAG, String.format("L1 need retry MG: %s", l1Meta))
            return L1UpdateSignal(true, multiRoundMg)
        }

        // If 1st MG is done and completed, 2st MG is not done but the data targets for multi-round
        // MG.
        // Run 2nd MG.
        if (multiRoundMg && l1Meta.annotationState == AnnotationState.ANNOTATION_COMPLETE) {
            Log.i(TAG, String.format("Multi round MG for %s", l1Meta))
            return L1UpdateSignal(true, multiRoundMg)
        }
        // Else keep the L1 memory as it is.
        return L1UpdateSignal(false, false)
    }

    private fun isDataValidForMultiRoundMg(
        l0Docs: List<L0Data>,
        l1Meta: MemoryMetadata,
        queryTimeMs: Long,
        enableMultiRoundCalendarMg: Boolean,
    ): Boolean {
        // Data is valid for multiple MG if all include:
        // - Converter MG is completed.
        // - LLM MG is not completed.
        // - Flag is enabled
        // - Is Calendar and has future event. We won't do multi-round MG for old event.
        return enableMultiRoundCalendarMg &&
            l1Meta.stateReasons.contains(StateReason.STATE_REASON_CONVERTER_MG_DONE) &&
            !l1Meta.stateReasons.contains(StateReason.STATE_REASON_LLM_MG_DONE)
    }

    fun isL0DataDeletedOnly(l0DataList: List<L0Data>, l1Metadata: MemoryMetadata): Boolean {
        val idsInL0 = l0DataList.map { it.id }.toSet()
        val idsInL1 = l1Metadata.sourceDataIds.toSet()
        return idsInL0.size < idsInL1.size && idsInL1.containsAll(idsInL0)
    }

    private fun isMgRetryNeeded(
        memoryMetadata: MemoryMetadata,
        syncerConfig: SyncerConfig,
    ): Boolean =
        memoryMetadata.annotationState == AnnotationState.ANNOTATION_ERROR &&
            memoryMetadata.annotationFatalErrorCount < syncerConfig.maxTryCountForMgFatalError

    private const val TAG = "MemoryGenerationTaskUtils"
}
