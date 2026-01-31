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

package com.android.personalcontext.task.processor.magicrecall

import android.util.Log
import com.android.personalcontext.common.processor.BaseNode
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal.NodeCompletion
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.magicrecall.data.RecallSuggestionResult
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionRequest
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationRequest
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalFlow
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalRequest
import com.android.personalcontext.shared.KeywordDateTimeUtils.getDateTimeFromQueryAndModelOutput
import com.android.personalcontext.shared.PreloadModelsRequestsProvider
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionInputType
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionOutputType
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionProducerInputWrapper
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionProducerOutputWrapper
import com.android.personalcontext.task.producer.model.IntentQueryGenerationProducerInput
import com.android.personalcontext.task.producer.model.IntentQueryGenerationProducerOutput
import com.android.personalcontext.task.producer.model.ModelWarmupProducerInput
import com.android.personalcontext.task.producer.model.ModelWarmupProducerOutput

/** Processor for Chat Magic Recall. */
class ChatMagicRecallProcessor(
    private val timeSource: TimeSource,
    private val preloadModelsRequestsProvider: PreloadModelsRequestsProvider,
    private val magicRecallRetrievalFlow: MagicRecallRetrievalFlow,
) : StaticTaskProcessor() {

    override val allNodes: List<BaseNode> =
        listOf(
            // Step 0, warmup the magic recall dynamic models.
            // Should NOT be added to the required_signals: This target to run concurrently with
            // other compute node to reduce the latency.
            Node(
                nodeName = MODEL_WARMUP_PROCESSOR_NODE_NAME,
                buildInput = { _ ->
                    ModelWarmupProducerInput(
                        preloadModelsRequestsProvider.getWarmupModelsRequestForMrTask()
                    )
                },
            ),
            // Step 1.1, run the query generation model to generate the DB query
            Node(
                nodeName = INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME,
                buildInput = { context ->
                    IntentQueryGenerationProducerInput(
                        IntentQueryGenerationRequest.newBuilder()
                            .setChatMessages(
                                TaskUtils.cast<ChatMagicRecallTaskRequest>(context.taskRequest)
                                    .chatMessages
                            )
                            .build()
                    )
                },
            ),
            // Step 1.2, run the keyword extraction model based on the query from the query
            // generation step to extract keyword.
            Node(
                nodeName = INTENT_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME,
                requiredSignals =
                    listOf(NodeCompletion(INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME)),
                buildInput = { context ->
                    val queryGenerationResponse =
                        TaskUtils.getRequiredProducerOutput<IntentQueryGenerationProducerOutput>(
                                INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME,
                                context,
                            )
                            .response
                    IntentKeywordExtractionProducerInputWrapper(
                        IntentKeywordExtractionInputType.SingleRequest(
                            IntentKeywordExtractionRequest.newBuilder()
                                .setQuery(queryGenerationResponse.intentQuery)
                                .build()
                        )
                    )
                },
            ),
            magicRecallRetrievalFlow.provideNodeGroup(
                bindRequest = { context ->
                    val chatMagicRecallTaskRequest =
                        TaskUtils.cast<ChatMagicRecallTaskRequest>(context.taskRequest)
                    val localeInMsg = chatMagicRecallTaskRequest.detectedLanguage
                    val queryGenerationResponse =
                        TaskUtils.getRequiredProducerOutput<IntentQueryGenerationProducerOutput>(
                                INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME,
                                context,
                            )
                            .response

                    val keywordsResponse =
                        (TaskUtils.getRequiredProducerOutput<
                                    IntentKeywordExtractionProducerOutputWrapper
                                >(
                                    INTENT_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME,
                                    context,
                                )
                                .outputType as? IntentKeywordExtractionOutputType.SingleResponse)
                            ?.response

                    // The requestTimeMs in request is not correct, related b/437013547, b/438040466
                    // In this case, we will use the current time as the queryTimeMs.
                    // But when the psi is evaluation build, the requestTimeMs is from eval request,
                    // which is set intentionally and should be respected as queryTimeMs.
                    val queryTimeMs = timeSource.instant().toEpochMilli()

                    // Memory retrieval step input will be:
                    // 1. get date time from the query
                    // 2. intent query and entity filters from query generation step
                    // 3. keywords and datetime (exist in query) from the keywords extraction step
                    // based on
                    // the generated query
                    val intentQuery = queryGenerationResponse.intentQuery
                    val dateTimeOutput =
                        getDateTimeFromQueryAndModelOutput(
                            // NIT: Ideally, this query time should be inferred from the on-screen
                            // messages,
                            // which
                            // is tracking in: b/418297373.
                            // Example:
                            //   - message received in 2025-08-10 10:00:00
                            //   - intent query: "Where to dinner tomorrow"
                            //   - request time: 2025-08-11 09:30:00
                            //   In this case the queryTimeMs would be  2025-08-10 10:00:00,
                            // dateTimeOutput will
                            // be 2025-08-11, eg. 'tomorrow of 2025-08-10'
                            queryTimeMs,
                            intentQuery,
                            keywordsResponse?.namedEntitiesList ?: listOf(),
                        )

                    MagicRecallRetrievalRequest(
                        query = intentQuery,
                        queryTimeMs = queryTimeMs,
                        entityTypeFilters = queryGenerationResponse.entityTypeFiltersList,
                        namedEntities = keywordsResponse?.namedEntitiesList ?: emptyList(),
                        dateTimes = dateTimeOutput?.dateTimesList ?: emptyList(),
                        locale = localeInMsg,
                        enabledDataSources = listOf(),
                        sessionId = context.taskMetadata.sessionId,
                    )
                },
                requiredSignals =
                    listOf(
                        NodeCompletion(INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME),
                        NodeCompletion(INTENT_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME),
                    ),
                nullableSignals = listOf(),
            ),
        )

    override suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
    ): ChatMagicRecallTaskResponse {
        // TODO(jiuyu): the warm up response is not needed for the final TaskResponse
        val temp1 =
            TaskUtils.getRequiredProducerOutput<ModelWarmupProducerOutput>(
                MODEL_WARMUP_PROCESSOR_NODE_NAME,
                context,
            )
        val temp2 =
            TaskUtils.getRequiredProducerOutput<IntentQueryGenerationProducerOutput>(
                    INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME,
                    context,
                )
                .response
        val temp3 =
            (TaskUtils.getRequiredProducerOutput<IntentKeywordExtractionProducerOutputWrapper>(
                        INTENT_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME,
                        context,
                    )
                    .outputType as? IntentKeywordExtractionOutputType.SingleResponse)
                ?.response
        Log.i(
            TAG,
            "onResponse warmup: $temp1; intent_query:${temp2.intentQuery}; keyword_extraction:${temp3?.namedEntitiesList?.get(0)?.data}",
        )

        val magicRecallRetrievalResponse =
            magicRecallRetrievalFlow.getRetrieveResult(context)
        val memoryRetrievalNodeStatus =
            magicRecallRetrievalResponse.nodeStatus.memoryDocumentRetrievalStatus


        return ChatMagicRecallTaskResponse(
            RecallSuggestionResult(magicRecallRetrievalResponse?.results?.firstOrNull()?.resultText ?: ""),
            RecallTaskDetails(
                memorySearchProducerErrorCode = memoryRetrievalNodeStatus?.errorCode ?: ProducerErrorCode.UNKNOWN,
            ),
        )
    }

    companion object {
        private val TAG = "ChatMagicRecallProcessor"

        val MODEL_WARMUP_PROCESSOR_NODE_NAME = NodeName("ModelWarmupNode")
        val INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME = NodeName("IntentQueryGenerationNode")
        val INTENT_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME = NodeName("IntentKeywordExtractionNode")
    }
}
