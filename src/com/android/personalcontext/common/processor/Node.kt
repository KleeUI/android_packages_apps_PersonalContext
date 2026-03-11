/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.personalcontext.common.processor

import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.task.EmitTaskEventFn

/**
 * The data class that represents a node in the Processor graph.
 *
 * A [Node] defines how a [Producer] is executed. It manages the dependencies between each other and
 * provides the input and output processing for the [Producer]. A specific [Node] is defined in a
 * specific [TaskProcessor] implementation and is associated with a specific [Producer].
 *
 * @property nodeName The name of the [Node].
 * @property requiredSignals The list of [ProcessorSignal]s that this node depends on. If any of the
 *   dependent node signal is a Node completion and provides a [NullProducerOutput], the node will
 *   be skipped.
 * @property nullableSignals The list of [ProcessorSignal]s that this node depends on. The node will
 *   be executed even if the dependent node provides a [NullProducerOutput]. Note that the dependent
 *   node will still need to be visited before the node to be executed. The same node cannot be in
 *   both [requiredSignals] and [nullableSignals].
 */
interface BaseNode {
    val nodeName: NodeName
    val requiredSignals: List<ProcessorSignal>
    val nullableSignals: List<ProcessorSignal>
}

/**
 * The data class that represents a node in the Processor graph.
 *
 * A [Node] defines how a [Producer] is executed. It manages the dependencies between each other and
 * provides the input and output processing for the [Producer]. A specific [Node] is defined in a
 * specific [TaskProcessor] implementation and is associated with a specific [Producer].
 *
 * @property onComplete The function that is called when the node execution is completed. It writes
 *   necessary data to the storage and constructs a [ValidationResult] which contains the next step
 *   for the Task.
 * @property buildInput The function that constructs the [ProducerInput] from the runtime data.
 *   Builds an [SkipProducerInput] if the node should be skipped. Builds an [ErrorProducerInput] if
 *   the node execution should be terminated.
 */
data class Node(
    override val nodeName: NodeName,
    override val requiredSignals: List<ProcessorSignal> = emptyList(),
    override val nullableSignals: List<ProcessorSignal> = emptyList(),
    val buildInput: suspend (ProcessorContext) -> ProducerInput,
    val onComplete:
        suspend (ProcessorContext, CachedDocumentManager, EmitTaskEventFn) -> ValidationResult =
        { _, _, _ ->
            ValidationResult(NextStep.CONTINUE)
        },
) : BaseNode {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Node) return false
        return nodeName == other.nodeName
    }
}

/**
 * The data class that represents a node group in the Processor graph.
 *
 * A [NodeGroup] defines a group of [Node]s that are executed together. The [submitNodesFn] is
 * called when the node group is executed. It should return a list of [Node]s that will be executed
 * in the next round.
 *
 * @property submitNodesFn The function that is called when the node group is executed. It should
 *   return a list of [Node]s that will be executed in the next round.
 */
data class NodeGroup(
    override val nodeName: NodeName,
    override val requiredSignals: List<ProcessorSignal> = emptyList(),
    override val nullableSignals: List<ProcessorSignal> = emptyList(),
    val submitNodesFn: suspend (ProcessorContext) -> List<Node>,
) : BaseNode {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NodeGroup) return false
        return nodeName == other.nodeName
    }
}
