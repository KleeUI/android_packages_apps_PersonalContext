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

package com.android.personalcontext.common.task

import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorGraph
import com.android.personalcontext.common.processor.ProcessorSignal.NodeRuntimeEvent
import com.android.personalcontext.common.producer.ErrorProducerOutput
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerEvent
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput

/** Utility functions for tasks and producers. */
object TaskUtils {
    inline fun <reified T : TaskRequest> cast(taskRequest: TaskRequest): T {
        require(taskRequest is T) { "TaskRequest is not of type ${T::class.java.simpleName}" }
        return taskRequest
    }

    inline fun <reified T : TaskResponse> cast(taskResponse: TaskResponse): T {
        require(taskResponse is T) { "TaskResponse is not of type ${T::class.java.simpleName}" }
        return taskResponse
    }

    inline fun <reified T : ProducerInput> cast(input: ProducerInput): T {
        require(input is T) { "ProducerInput is not of type ${T::class.java.simpleName}" }
        return input
    }

    inline fun <reified T : ProducerOutput> cast(output: ProducerOutput): T {
        require(output is T) { "ProducerOutput is not of type ${T::class.java.simpleName}" }
        return output
    }

    inline fun <reified T : ProducerOutput> getRequiredProducerOutput(
        nodeName: NodeName,
        context: ProcessorContext,
    ): T = context.producerOutputMap[nodeName] as T

    inline fun <reified T : ProducerOutput> getProducerOutputOrNull(
        nodeName: NodeName,
        context: ProcessorContext,
    ): T? = context.producerOutputMap[nodeName] as? T

    inline fun <reified T : ProducerOutput> getProducerOutputAndErrorCodeOrNull(
        nodeName: NodeName,
        context: ProcessorContext,
    ): Pair<T?, ProducerErrorCode?>? =
        context.producerOutputMap[nodeName]?.let { it as? T to it.errorCode }

    inline fun <reified T : ProducerEvent> getRuntimeEventOrNull(
        runtimeEvent: NodeRuntimeEvent,
        context: ProcessorContext,
    ): T? = context.producerEventMap[runtimeEvent] as? T

    fun generateNodeNameInGroup(baseName: NodeName, index: Int): NodeName =
        NodeName(baseName.value + "_" + index)

    fun getProducerOutputsByGroupName(
        groupName: NodeName,
        graph: ProcessorGraph,
        context: ProcessorContext,
    ): Map<NodeName, ProducerOutput> {
        val nodeGroup = graph.getNodeByName(groupName) as? NodeGroup ?: return emptyMap()
        val nodes =
            graph.getAssociatedNodes(nodeGroup).filter {
                context.producerOutputMap[it.nodeName] != null
            }
        return nodes.associate { it.nodeName to context.producerOutputMap[it.nodeName]!! }
    }

    fun getProducerMetadataOrNull(
        nodeName: NodeName,
        context: ProcessorContext,
    ): ProducerMetadata? = context.producerMetadataMap[nodeName]

    fun getAllProcessorErrors(context: ProcessorContext): List<ProcessorErrorReason> =
        context.producerMetadataMap.values.map { it.validationResult.errorReason }.filterNotNull()

    fun getAllErrorProducerOutputs(context: ProcessorContext): Map<NodeName, ErrorProducerOutput> =
        context.producerOutputMap
            .filterValues { it is ErrorProducerOutput }
            .mapValues { it.value as ErrorProducerOutput }

    fun getAllErrorProducerOutputMessages(context: ProcessorContext): String =
        getAllErrorProducerOutputs(context).entries.joinToString("\n") {
            "${it.key}: ${it.value.message}"
        }
}
