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

package com.android.personalcontext.task.processor.chatintentclassification

import android.util.Log
import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.StaticTaskProcessor
import com.android.personalcontext.common.task.ResponseCode
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationRequest
import com.android.personalcontext.model.proto.common.ClassificationProto.Classification
import com.android.personalcontext.task.producer.model.IntentClassificationLabel
import com.android.personalcontext.task.producer.model.IntentClassificationProducerInput
import com.android.personalcontext.task.producer.model.IntentClassificationProducerOutput

/** Processor for chat based intent classification. */
class ChatIntentClassificationProcessor() : StaticTaskProcessor() {
    override val allNodes: List<Node> =
        listOf(
            Node(
                nodeName = INTENT_CLASSIFICATION_PROCESSOR_NODE_NAME,
                buildInput = { context ->
                    IntentClassificationProducerInput(
                        IntentClassificationRequest.newBuilder()
                            .apply {
                                chatMessages =
                                    TaskUtils.cast<ChatIntentClassificationRequest>(
                                            context.taskRequest
                                        )
                                        .chatMessages
                            }
                            .build()
                    )
                },
            )
            // TODO(jiuyu): language detection
        )

    override suspend fun onResponse(
        context: ProcessorContext,
        responseCode: ResponseCode,
        documentManager: CachedDocumentManager,
    ): ChatIntentClassificationResponse {
        val classificationResult: List<Classification> =
            TaskUtils.getRequiredProducerOutput<IntentClassificationProducerOutput>(
                    INTENT_CLASSIFICATION_PROCESSOR_NODE_NAME,
                    context,
                )
                .response
                .intentClassesList
        Log.i(TAG, "classificationResult=$classificationResult")

        return ChatIntentClassificationResponse(
            isNotSafe = false,
            shouldTriggerMagicAction = classificationResult.shouldTriggerMA(),
            shouldTriggerMagicRecall = classificationResult.shouldTriggerMR(),
            languagesDetected = emptyList(),
        )
    }

    private fun Classification.shouldTrigger(label: String) = classLabel == label

    private fun List<Classification>.isSafe(): Boolean {
        return none { it.classLabel == IntentClassificationLabel.IS_UNSAFE.label }
    }

    private fun List<Classification>.hasIntentionAction(): Boolean {
        return any { it.classLabel == IntentClassificationLabel.HAS_INTENTION_ACTION.label }
    }

    private fun List<Classification>.hasIntentionRecall(): Boolean {
        return any { it.classLabel == IntentClassificationLabel.HAS_INTENTION_RECALL.label }
    }

    private fun List<Classification>.shouldTriggerMA(): Boolean {
        return isSafe() && hasIntentionAction()
    }

    private fun List<Classification>.shouldTriggerMR(): Boolean {
        return isSafe() && hasIntentionRecall()
    }

    private companion object {
        val TAG = "ChatIntentClassificationProcessor"
        val INTENT_CLASSIFICATION_PROCESSOR_NODE_NAME: NodeName =
            NodeName("IntentClassificationNode")
    }
}
