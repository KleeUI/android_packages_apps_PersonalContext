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
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.magicrecall.data.RecallSuggestionResult
import com.android.personalcontext.model.proto.IntentQueryGenerationProto.IntentQueryGenerationRequest
import com.android.personalcontext.task.producer.model.IntentQueryGenerationProducerInput
import com.android.personalcontext.task.producer.model.IntentQueryGenerationProducerOutput
import com.android.personalcontext.task.producer.model.ModelWarmupProducerInput
import com.android.personalcontext.task.producer.model.ModelWarmupProducerOutput

/** Processor for Chat Magic Recall. */
class ChatMagicRecallProcessor(private val timeSource: TimeSource) : StaticTaskProcessor() {

    override val allNodes: List<Node> =
        listOf(
            // Step 0, warmup the magic recall dynamic models.
            // Should NOT be added to the required_signals: This target to run concurrently with
            // other
            // compute node to reduce the latency.
            Node(
                nodeName = MODEL_WARMUP_PROCESSOR_NODE_NAME,
                buildInput = { _ -> ModelWarmupProducerInput("test warmup input") },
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
        Log.i(TAG, "onResponse warmup: $temp1; intent_query:$temp2")

        return ChatMagicRecallTaskResponse(
            RecallSuggestionResult("test recall suggestion result"),
            RecallTaskDetails("test recall task details"),
        )
    }

    companion object {
        private val TAG = "ChatMagicRecallProcessor"

        val MODEL_WARMUP_PROCESSOR_NODE_NAME = NodeName("ModelWarmupNode")
        val INTENT_QUERY_GENERATION_PROCESSOR_NODE_NAME = NodeName("IntentQueryGenerationNode")
    }
}
