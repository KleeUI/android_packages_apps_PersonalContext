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

import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MagicRecallRetrievalFlowImpl @Inject internal constructor() : MagicRecallRetrievalFlow {
    override val nodeGroupName: NodeName =
        MagicRecallRetrievalFlow.MAGIC_RECALL_RETRIEVAL_FLOW_NODE_GROUP_NAME

    override fun provideNodeGroup(
        bindRequest: (context: ProcessorContext) -> MagicRecallRetrievalRequest,
        requiredSignals: List<ProcessorSignal>,
        nullableSignals: List<ProcessorSignal>,
    ): NodeGroup {
        throw UnsupportedOperationException("Not implemented")
    }

    override fun getRetrievedDocuments(
        context: ProcessorContext
    ): List<ScoredDocument<MemoryEntityData>> {
        throw UnsupportedOperationException("Not implemented")
    }

    override fun getRetrieveResult(context: ProcessorContext): MagicRecallRetrievalResponse {
        throw UnsupportedOperationException("Not implemented")
    }

    override fun getRetrieveResultAndErrorCodeOrNull(
        context: ProcessorContext
    ): Pair<MagicRecallRetrievalResponse?, ProducerErrorCode?>? {
        throw UnsupportedOperationException("Not implemented")
    }
}
