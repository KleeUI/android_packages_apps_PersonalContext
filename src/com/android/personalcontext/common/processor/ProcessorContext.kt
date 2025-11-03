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
package com.android.personalcontext.common.processor

import com.android.personalcontext.common.producer.ProducerEvent
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.task.TaskMetadata
import com.android.personalcontext.common.task.TaskRequest

private class EnforcingMap<K, V>(
    private val allowedNodeNames: Set<NodeName>,
    private val backingMap: Map<K, V>,
    private val keyToNodeName: (K) -> NodeName,
) : Map<K, V> by backingMap {
    override fun get(key: K): V? {
        val nodeName = keyToNodeName(key)
        if (nodeName !in allowedNodeNames) {
            throw UndeclaredDependencyException(
                "Access to undeclared dependency from node: $nodeName. " +
                    "Please add it to the 'requires' list of the node."
            )
        }
        return backingMap[key]
    }
}

/**
 * Define the interface that contains the context data for a Processor. It is maintained in
 * TaskRunner and is passed to the Processor.
 */
data class ProcessorContext(
    val taskRequest: TaskRequest,
    val taskMetadata: TaskMetadata,
    val producerMetadataMap: Map<NodeName, ProducerMetadata> =
        emptyMap<NodeName, ProducerMetadata>(),
    val producerOutputMap: Map<NodeName, ProducerOutput> = emptyMap<NodeName, ProducerOutput>(),
    val producerEventMap: Map<ProcessorSignal.NodeRuntimeEvent, ProducerEvent> =
        emptyMap<ProcessorSignal.NodeRuntimeEvent, ProducerEvent>(),
) {

    operator fun plus(other: Pair<NodeName, ProducerOutput>): ProcessorContext =
        copy(producerOutputMap = producerOutputMap.toMutableMap() + other)

    fun subContext(nodeNames: Set<NodeName>): ProcessorContext =
        copy(
            taskRequest = taskRequest,
            taskMetadata = taskMetadata,
            producerMetadataMap =
                EnforcingMap(
                    allowedNodeNames = nodeNames,
                    backingMap = producerMetadataMap.filterKeys { it in nodeNames },
                    keyToNodeName = { it },
                ),
            producerOutputMap =
                EnforcingMap(
                    allowedNodeNames = nodeNames,
                    backingMap = producerOutputMap.filterKeys { it in nodeNames },
                    keyToNodeName = { it },
                ),
            producerEventMap =
                EnforcingMap(
                    allowedNodeNames = nodeNames,
                    backingMap = producerEventMap.filterKeys { it.nodeName in nodeNames },
                    keyToNodeName = { it.nodeName },
                ),
        )
}
