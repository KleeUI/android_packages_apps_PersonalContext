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
import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.search.EntityTypeUtils
import com.android.personalcontext.storage.common.MemoryData
import com.android.personalcontext.storage.common.MemoryEntityData
import com.android.personalcontext.storage.common.MemoryWrapperData
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.L0DataKey
import com.android.personalcontext.storage.l0data.MessageL0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.android.personalcontext.storage.proto.MemoryProto.MemoryEntityInfo
import com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo
import com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo.StateReason
import com.android.personalcontext.storage.proto.MemoryProto.MessageGroupInfo
import com.android.personalcontext.storage.proto.MemoryProto.ServingState
import com.android.personalcontext.task.processor.ProcessorErrorReason
import com.android.personalcontext.task.producer.memorygeneration.LoadL0DataProducerOutput
import java.util.UUID

/**
 * Utils to handle MG responses and update L1 memory accordingly. Put utils relying on processor
 * output here to avoid cyclic dependency.
 */
object MgResponseUtils {

    suspend fun updateL1Memory(
        responseCode: ResponseCode,
        mgProcessorErrors: List<ProcessorErrorReason>,
        mgResultData: MgResultData? = null,
        context: ProcessorContext,
        documentManager: CachedDocumentManager,
        timeSource: TimeSource,
        modelVersion: String? = null,
        l0DataKey: L0DataKey,
        mgConfigReader: MemoryGenerationConfig,
        aceDocumentConverter: AceDocumentConverter,
    ) {
        val l0DataList = getL0DataList(context)
        if (l0DataList.isEmpty()) {
            Log.w(TAG, "L0 data is null, skip updating L1 memory.")
            return
        }
        val rawText = l0DataList.map { it.rawText }
        val memoryTimeMs = MemoryGenerationTaskUtils.getL0DataTimeMs(l0DataList)

        val annotationState =
            if (responseCode == ResponseCode.CODE_SUCCESS && mgProcessorErrors.isEmpty()) {
                AnnotationState.ANNOTATION_COMPLETE
            } else if (ProcessorUtils.hasUnsafeMgProcessorError(mgProcessorErrors)) {
                AnnotationState.ANNOTATION_UNSAFE
            } else {
                AnnotationState.ANNOTATION_ERROR
            }

        val originalMemoryWrapper = documentManager.getMutatingDocument<MemoryWrapperData>()
        val originalMemoryData = originalMemoryWrapper?.memoryData
        val originalMemoryMetadata = originalMemoryData?.getMemoryMetadata()
        val originalStateReasons = originalMemoryMetadata?.stateReasons?.toSet() ?: emptySet()
        val originalServingState = originalMemoryData?.servingState ?: emptyList()
        val currentMgPass = annotationState == AnnotationState.ANNOTATION_COMPLETE
        val servingState = mutableListOf<ServingState>()
        val originalMgConverterDone =
            originalStateReasons.contains(StateReason.STATE_REASON_CONVERTER_MG_DONE)
        val stateReasons = mgProcessorErrors.map { processorStateToError(it) }.toMutableSet()
        val isLlmMg = context.taskRequest is GenericMemoryGenerationTaskRequest

        if (currentMgPass) {
            if (mgResultData?.entities?.isNotEmpty() == true) {
                servingState.add(ServingState.STATE_MR_OK)
            }
            if (isLlmMg) {
                stateReasons.add(StateReason.STATE_REASON_LLM_MG_DONE)
            } else {
                stateReasons.add(StateReason.STATE_REASON_CONVERTER_MG_DONE)
            }
        }

        val documentEntities =
            l0DataList.flatMap { MemoryGenerationTaskUtils.extractDocumentEntities(it) }
        val finalMgResultData = mgResultData ?: MgResultData()
        finalMgResultData.entities = (mgResultData?.entities ?: emptyList()) + documentEntities

        if (isLlmMg && originalMgConverterDone) {
            stateReasons.add(StateReason.STATE_REASON_CONVERTER_MG_DONE)
            if (!currentMgPass) {
                finalMgResultData.title = originalMemoryData?.title
                finalMgResultData.summary = originalMemoryData?.summary
                finalMgResultData.entities = emptyList()
                servingState.clear()
                servingState.addAll(originalServingState)
            }
        }

        val isL0DataChanged =
            MemoryGenerationTaskUtils.isL0DataChanged(l0DataList, originalMemoryMetadata)
        val originalAnnotationErrorCount = originalMemoryMetadata?.annotationErrorCount ?: 0
        val originalAnnotationFatalErrorCount =
            originalMemoryMetadata?.annotationFatalErrorCount ?: 0

        val memoryInfoBuilder = MemoryInfo.newBuilder()
        if (modelVersion != null) {
            memoryInfoBuilder.modelVersion = modelVersion
        }
        memoryInfoBuilder.annotationState = annotationState
        memoryInfoBuilder.addAllStateReasons(stateReasons)

        if (isL0DataChanged) {
            memoryInfoBuilder.annotationErrorCount = 0
            memoryInfoBuilder.annotationFatalErrorCount = 0
        } else {
            memoryInfoBuilder.annotationErrorCount = originalAnnotationErrorCount
            memoryInfoBuilder.annotationFatalErrorCount = originalAnnotationFatalErrorCount
        }

        if (annotationState == AnnotationState.ANNOTATION_ERROR) {
            memoryInfoBuilder.annotationErrorCount += 1
            if (!stateReasons.contains(StateReason.STATE_REASON_MG_MODEL_UNAVAILABLE)) {
                memoryInfoBuilder.annotationFatalErrorCount += 1
            }
        }

        val taskRequest = context.taskRequest
        if (
            l0DataList.isNotEmpty() &&
                l0DataList.first() is MessageL0Data &&
                taskRequest is GenericMemoryGenerationTaskRequest
        ) {
            val firstMessage = l0DataList.first() as MessageL0Data
            val lastMessage = l0DataList.last() as MessageL0Data

            val messageGroupBuilder =
                MessageGroupInfo.newBuilder()
                    .setConversationId(firstMessage.conversationId)
                    .setIsOpening(taskRequest.messageGroupIsOpening ?: false)
                    .setStartTimeMs(firstMessage.updateTimeMs)
                    .setEndTimeMs(lastMessage.updateTimeMs)

            memoryInfoBuilder.messageGroup = messageGroupBuilder.build()
        }
        val memoryInfo = memoryInfoBuilder.build()

        Log.i(TAG, "L1 memory info: $memoryInfo")
        Log.i(TAG, "L1 memory servingState: $servingState")

        val memoryDocId =
            documentManager.getMutatingDocument<MemoryWrapperData>()?.documentId?.id ?: return

        // 1. Map legacy entities to MemoryEntityData
        val legacyEntityDataList =
            finalMgResultData.entities?.map { it.toMemoryEntityData(UUID.randomUUID().toString()) }
                ?: emptyList()

        finalMgResultData.entities?.let { mgEntities ->
            val aceEntitiesFromMgEntities =
                aceDocumentConverter.convertMgEntitiesToAceDocuments(
                    summary = finalMgResultData.summary ?: "",
                    mgEntities = mgEntities,
                )
            finalMgResultData.aceEntities =
                (finalMgResultData.aceEntities ?: emptyList()) + aceEntitiesFromMgEntities
        }

        // 2. Map ACE schemas (Person, etc.) to GenericDocument
        val aceGenericDocs =
            finalMgResultData.aceEntities?.mapNotNull { entity ->
                try {
                    GenericDocument.fromDocumentClass(entity)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to convert ACE entity to GenericDocument", e)
                    null
                }
            } ?: emptyList()

        // 3. Extract all IDs to act as the bridge inside MemoryData
        val allEntityIds = legacyEntityDataList.map { it.id } + aceGenericDocs.map { it.id }

        val l1ToUpdate =
            MemoryWrapperData(
                memoryData =
                    MemoryData(
                        id = memoryDocId,
                        entityIds = allEntityIds.ifEmpty { null },
                        sourceDataType = l0DataList.first().dataSource(),
                        sourceNamespace = l0DataList.first().l0DataNamespace,
                        sourceDataIds = l0DataList.map { it.id },
                        sourceDataHashes = l0DataList.map { it.mgHash() },
                        memoryTimeMs = memoryTimeMs,
                        title = finalMgResultData.title,
                        summary = finalMgResultData.summary,
                        rawText = rawText,
                        memoryInfo = memoryInfo,
                        servingState = servingState,
                    ),
                memoryEntityDataList = legacyEntityDataList,
                aceEntities = aceGenericDocs,
            )
        documentManager.updateDocument(documentWithUpdates = l1ToUpdate)
    }

    /**
     * If L1 memory is identified as have PII, updates the entity as contains PII if the entity type
     * is in the specified list.
     */
    private fun maybeUpdateEntityAsContainsPii(mgResultData: MgResultData) {
        for (entity in mgResultData.entities ?: emptyList()) {
            val entityTypeEnum = EntityTypeUtils.getEntityTypeValue(entity.entityType ?: "")
            if (entityTypeEnum in EntityTypeUtils.CONTAINS_PII_ENTITY_TYPES) {
                entity.containsPii = true
            }
        }
    }

    private fun MgEntityData.toMemoryEntityData(entityId: String): MemoryEntityData {
        val entity = this@toMemoryEntityData

        val entityInfoBuilder = MemoryEntityInfo.newBuilder()
        entity.genericDatetime?.let { entityInfoBuilder.genericDatetime = it }

        return MemoryEntityData(
            id = entityId,
            entityType = EntityTypeUtils.getNonNullEntityType(entity.entityType),
            entityText = entity.entityValue,
            entityDescription = entity.entityDescription,
            entityTag = entity.entityTag,
            entityTimeMs = entity.entityTimeMs,
            containsPii = entity.containsPii,
            entityInfo = entityInfoBuilder.build(),
        )
    }

    fun getL0Data(context: ProcessorContext): L0Data? = getL0DataList(context).firstOrNull()

    fun getL0DataList(context: ProcessorContext): List<L0Data> {
        val l0Datas =
            TaskUtils.getRequiredProducerOutput<LoadL0DataProducerOutput>(
                    MemoryGenerationConstants.LOAD_L0_DATA_DOCUMENT_NODE_NAME,
                    context,
                )
                .l0Datas
        val taskRequest = context.taskRequest
        return when (taskRequest) {
            is GenericMemoryGenerationTaskRequest ->
                taskRequest.l0DataKeys.mapNotNull { l0Datas[it] }
            is ConverterMemoryGenerationTaskRequest ->
                taskRequest.l0DataKeys.mapNotNull { l0Datas[it] }
            else -> emptyList()
        }
    }

    fun processorStateToError(error: ProcessorErrorReason): StateReason {
        return when (error) {
            ProcessorErrorReason.UNKNOWN -> StateReason.STATE_REASON_UNKNOWN
            ProcessorErrorReason.L0_DATA_NOT_FOUND -> StateReason.STATE_REASON_L0_NOT_FOUND
            ProcessorErrorReason.AICORE_MG_ERROR_UNHANDLED ->
                StateReason.STATE_REASON_AICORE_MG_ERROR
            ProcessorErrorReason.AICORE_MG_UNSAFE -> StateReason.STATE_REASON_AICORE_MG_UNSAFE
            ProcessorErrorReason.SOURCE_CONTENT_UNSAFE ->
                StateReason.STATE_REASON_SOURCE_CONTENT_UNSAFE
            ProcessorErrorReason.AICORE_MG_ERROR_MODEL_UNAVAILABLE ->
                StateReason.STATE_REASON_MG_MODEL_UNAVAILABLE
        }
    }

    private const val TAG = "MgResponseUtils"
}
