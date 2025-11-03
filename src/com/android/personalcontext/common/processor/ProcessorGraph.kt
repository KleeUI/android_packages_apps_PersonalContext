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

import android.util.Log
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.SkipProducerOutput
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/** The processor graph that contains all nodes and node groups. */
class ProcessorGraph() {
    private val nodeMap: ConcurrentHashMap<BaseNode, NodeState> = ConcurrentHashMap()
    private val nodeGroupMap: ConcurrentHashMap<NodeGroup, MutableList<Node>> = ConcurrentHashMap()
    private val completedSignals: ConcurrentLinkedQueue<ProcessorSignal> = ConcurrentLinkedQueue()

    /**
     * The state of a node in the processor graph. Valid state transitions:
     * - PENDING -> EXECUTABLE
     * - EXECUTABLE -> RUNNING
     * - RUNNING -> COMPLETED
     * - PENDING -> COMPLETED (when node is added to the graph and then it's directly skipped)
     *
     * @property PENDING The node is not executable yet. This is the initial state of a node.
     * @property EXECUTABLE The node is executable. Once a node is added to the graph and all its
     *   required signals are completed, the node is executable.
     * @property RUNNING The node is running. This means the node is executable and it's currently
     *   being executed.
     * @property COMPLETED The node is completed. This means the node is executable and it's
     *   finished execution.
     */
    internal enum class NodeState {
        PENDING,
        EXECUTABLE,
        RUNNING,
        COMPLETED,
    }

    /**
     * Add a node to the graph. This will also update the node state to EXECUTABLE if all the
     * required signals are completed.
     */
    fun addNode(node: BaseNode) {
        nodeMap.put(node, NodeState.PENDING)
        updateExecutableNodes()
    }

    /**
     * Submit a list of nodes to a node group. This is called when the submitFn of a node group is
     * called.
     */
    fun submitNodesToNodeGroup(nodes: List<Node>, nodeGroup: NodeGroup) {
        if (nodes.isEmpty()) {
            changeNodeState(nodeGroup, NodeState.COMPLETED)
            return
        }
        for (node in nodes) {
            addNode(node)
        }
        changeNodeState(nodeGroup, NodeState.RUNNING)
        nodeGroupMap.getOrPut(nodeGroup) { mutableListOf() }.addAll(nodes)
    }

    /**
     * Mark a node as running. This is called when the node is scheduled to run by
     * [ProcessorExecutor]. This is different from the node state EXECUTABLE, which means the node
     * is executable but it's not running yet.
     */
    fun markNodeAsRunning(nodeName: NodeName) {
        val node = getNodeByName(nodeName) ?: return
        if (nodeMap[node] == null) {
            Log.wtf(
                TAG,
                String.format("node %s not found in nodeMap, this should not happen", node.nodeName),
            )
            return
        }
        changeNodeState(node, NodeState.RUNNING)
    }

    /**
     * Add a completed signal to the graph. This will update the node state to COMPLETED if the
     * signal is a node completion signal. This will also update the pending nodeMap to executable
     * if all the required signals are completed.
     */
    fun addCompletedSignal(signal: ProcessorSignal) {
        completedSignals.add(signal)
        // Update node state after receiving the signal.
        val node = getNodeByName(signal.nodeName)
        if (node == null) {
            return
        }
        if (signal is ProcessorSignal.NodeCompletion) {
            changeNodeState(node, NodeState.COMPLETED)
        }
        // Also update the pending nodeMap to executable if all the required signals are completed.
        updateExecutableNodes()
    }

    /**
     * Check if the processor graph should keep running. This is called by the [ProcessorExecutor]
     * to decide if the execution should continue waiting for new signals.
     */
    fun shouldKeepRunning(): Boolean {
        return nodeMap.values.any { it == NodeState.RUNNING || it == NodeState.EXECUTABLE }
    }

    /**
     * Get the executable nodes. This is called by the [ProcessorExecutor] to get the executable
     * nodes.
     */
    fun getExecutableNodes(): List<BaseNode> {
        return nodeMap.filter { it.value == NodeState.EXECUTABLE }.keys.toList()
    }

    /**
     * Get the completed nodes. This is called by the [ProcessorExecutor] to get the completed
     * nodes.
     */
    fun getCompletedNodes(): List<BaseNode> {
        return nodeMap.filter { it.value == NodeState.COMPLETED }.keys.toList()
    }

    /** Get the node by name. */
    fun getNodeByName(nodeName: NodeName): BaseNode? =
        nodeMap.keys.firstOrNull { it.nodeName == nodeName }

    /** Get the node group that the node belongs to. */
    fun getAssociatedNodeGroup(node: Node): NodeGroup? =
        nodeGroupMap.entries.firstOrNull { it.value.contains(node) }?.key

    /** Get the nodes that are associated with the node group. */
    fun getAssociatedNodes(node: NodeGroup): List<Node> =
        nodeGroupMap.entries.firstOrNull { it.key == node }?.value ?: emptyList<Node>()

    /**
     * Check if the node should be skipped. This is called by the [ProcessorExecutor] to decide if
     * the node should be skipped.
     */
    fun shouldSkipNode(node: BaseNode, context: ProcessorContext): Boolean {
        // If any of the node's required signals are skipped, then the node should be skipped.
        return node.requiredSignals.any {
            val requiredNode =
                requireNotNull(getNodeByName(it.nodeName)) {
                    "requiredNode is null, this should not happen"
                }
            isNodeSkipped(requiredNode, nodeMap, nodeGroupMap, context)
        }
    }

    /**
     * This is for testing only. Set the completed signals. This will clear the existing completed
     * signals and add the new completed signals.
     */
    fun resetCompletedSignals(completedSignals: Set<ProcessorSignal>) {
        this.completedSignals.clear()
        this.completedSignals.addAll(completedSignals)
        // reset all nodes to pending.
        for (node in nodeMap.keys) {
            nodeMap[node] = NodeState.PENDING
        }
        // update pending to executable.
        updateExecutableNodes()
        // update executable to completed.
        for (signal in completedSignals) {
            if (
                signal is ProcessorSignal.NodeCompletion && getNodeByName(signal.nodeName) != null
            ) {
                nodeMap[getNodeByName(signal.nodeName)!!] = NodeState.COMPLETED
            }
        }
    }

    private fun updateExecutableNodes() {
        val result =
            nodeMap.filter { node -> node.value == NodeState.PENDING && isNodeExecutable(node.key) }
        for (node in result) {
            changeNodeState(node.key, NodeState.EXECUTABLE)
        }
    }

    private fun changeNodeState(node: BaseNode, state: NodeState) {
        val previousState = nodeMap[node] ?: return
        if (previousState == state) {
            return
        }
        if (!ALLOWED_NODE_STATES_TRANSIITION.contains(Pair(previousState, state))) {
            Log.wtf(
                TAG,
                String.format(
                    "node %s state transition from %s to %s is not allowed, this should not happen",
                    node.nodeName,
                    previousState,
                    state,
                ),
            )
            return
        }

        nodeMap.put(node, state)
        Log.i(
            TAG,
            String.format(
                "node %s state changed from %s to %s",
                node.nodeName,
                previousState,
                state,
            ),
        )
    }

    private fun isNodeSkipped(
        node: BaseNode,
        nodeMap: ConcurrentHashMap<BaseNode, NodeState>,
        nodeGroupMap: ConcurrentHashMap<NodeGroup, MutableList<Node>>,
        context: ProcessorContext,
    ): Boolean {
        val state =
            requireNotNull(nodeMap[node]) {
                "Node ${node.nodeName} not found in nodeMap. This should not happen."
            }
        if (state != NodeState.COMPLETED) {
            return false
        }
        when (node) {
            is NodeGroup -> {
                val nodes =
                    requireNotNull(nodeGroupMap[node]) {
                        "Node group ${node.nodeName} not found in nodeGroupMap. This should not happen."
                    }
                if (nodes.isEmpty()) {
                    return true
                } else {
                    return nodes.all { isNodeSkipped(it, nodeMap, nodeGroupMap, context) }
                }
            }
            // For node, check if the producer output is null or skip.
            is Node -> {
                val producerOutput =
                    requireNotNull(context.producerOutputMap[node.nodeName]) {
                        "Producer output not found: ${node.nodeName}"
                    }
                if (producerOutput is NullProducerOutput || producerOutput is SkipProducerOutput) {
                    return true
                }
            }
        }
        return false
    }

    private fun isNodeExecutable(node: BaseNode): Boolean {
        return node.requiredSignals.all { completedSignals.contains(it) } &&
            node.nullableSignals.all { completedSignals.contains(it) }
    }

    private companion object {
        val TAG = "ProcessorGraph"
        val ALLOWED_NODE_STATES_TRANSIITION =
            setOf(
                NodeState.PENDING to NodeState.EXECUTABLE,
                NodeState.EXECUTABLE to NodeState.RUNNING,
                NodeState.RUNNING to NodeState.COMPLETED,
                // This is when node is added to the graph and then it's directly skipped.
                NodeState.PENDING to NodeState.COMPLETED,
            )
    }
}
