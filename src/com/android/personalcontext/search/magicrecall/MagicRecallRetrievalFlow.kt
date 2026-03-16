/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.personalcontext.search.magicrecall

import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentId
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.common.rag.shared.EmbeddingData
import com.android.personalcontext.model.proto.common.NamedEntityProto.NamedEntity
import com.android.personalcontext.search.EntityPropertyResultRelatedInfo
import com.android.personalcontext.search.EntitySearchResult
import com.android.personalcontext.search.shared.RetrievalFlowBuilder
import com.android.personalcontext.shared.proto.DateTimeProto.DateTime
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.common.EntityWrapperData
import com.android.personalcontext.storage.config.DataSource

/** The flow builder for magic recall search. */
interface MagicRecallRetrievalFlow :
    RetrievalFlowBuilder<
        MemoryEntityData,
        MagicRecallRetrievalRequest,
        MagicRecallRetrievalResponse,
    > {

    companion object {
        // The node group name for the magic recall retrieval flow.
        val MAGIC_RECALL_RETRIEVAL_FLOW_NODE_GROUP_NAME = NodeName("MagicRecallRetrievalFlow")
        // The node name for the memory document retrieval node in the magic recall retrieval flow.
        val MAGIC_RECALL_RETRIEVAL_FLOW_NODE_NAME = NodeName("MemoryDocumentRetrievalNode")
    }
}

data class MagicRecallRetrievalRequest(
    // The query used to search memory.
    val query: String = "",

    // The request query time in ms used for retrieval. If it is set, use it as the query
    // time (usually for evaluation). If unset, will apply as the current time.
    val queryTimeMs: Long? = null,

    // The intent type filters applied on entity. If empty, no filtering.
    // If there are multiple lists, will prioritize the results with more entities from one memory.
    val entityTypeFilters: List<EntityTypeFilter> = emptyList(),

    // Named entities (e.g. keywords, datetime) extracted from query to improve search.
    val namedEntities: List<NamedEntity> = emptyList(),

    // The query dateTime extracted from context. It will be used in recency based ranking.
    // The datetimes are defined as range. If it is a datetime point, please set both start and
    // end time to the same value.
    val dateTimes: List<DateTime> = emptyList(),

    // The locale of the query. If not set, will use the system default locale as the fallback. If
    // the
    // locale is not supported, will use "en" as the fallback.
    val locale: String? = null,

    // Data sources enabled. It is used to filter out specific Ephemeral data captured from
    // unenabled
    // data sources.
    val enabledDataSources: List<DataSource>? = null,

    // If true, will skip the retrieval producer node.
    val skipRetrieval: Boolean = false,

    // The id of the session that the search request belongs to. If the search request is not
    // initiated from a session, set it to 0.
    val sessionId: Long = 0,

    // Whether to skip entity retrieval and only return the memory wrapper data. If true, the search
    // results will live in EntityRelatedInfo inside AdditionalResult.
    // Currently the only use case is for Magic Action to get the memory info from Gmail data
    // source.
    val skipEntityRetrieval: Boolean = false,

    // Whether to enable post-process (eg. enable entity type specific filtering).
    // Set to false by magic action when searching emails.
    val enablePostProcessing: Boolean = true,
)

data class MagicRecallRetrievalResponse(
    // The results of the search.
    val results: List<EntitySearchResult> = emptyList(),
    val additionalResult: AdditionalResult = AdditionalResult(),
    val nodeStatus: MagicRecallRetrievalNodesStatus = MagicRecallRetrievalNodesStatus(),
)

data class MemoryEntityData(val id: String) : Document<MemoryEntityData> {
    companion object {
        val TYPE: DocumentType<MemoryEntityData> =
            object : DocumentType<MemoryEntityData>("MemoryEntityData", MemoryEntityData::class) {}
    }

    override val documentId: DocumentId<MemoryEntityData>
        get() = TYPE.createId(id)
}

data class AdditionalResult(
    val entityWrapperData: List<EntityWrapperData> = emptyList(),
    val entityPropertyResultRelatedInfos: List<EntityPropertyResultRelatedInfo> = emptyList(),
)

data class MagicRecallRetrievalNodesStatus(
  val memoryDocumentRetrievalStatus: ProducerStatus? = null,
  val miniRgStatus: ProducerStatus? = null,
  val postFilterStatus: ProducerStatus? = null,
)

data class ProducerStatus(
  val errorCode: ProducerErrorCode? = null,
  val producerOutputCount: Int = 0,
)
