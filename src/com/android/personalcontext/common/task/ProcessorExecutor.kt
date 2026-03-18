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

import android.util.Log
import com.android.personalcontext.common.cache.Cacheable
import com.android.personalcontext.common.document.CachedDocumentManager
import com.android.personalcontext.common.processor.NextStep
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeGroup
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.Processor
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorErrorReason
import com.android.personalcontext.common.processor.ProcessorGraph
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.processor.ProcessorSignal.NodeCompletion
import com.android.personalcontext.common.processor.ProcessorSignal.NodeRuntimeEvent
import com.android.personalcontext.common.processor.ProcessorType
import com.android.personalcontext.common.processor.ValidationResult
import com.android.personalcontext.common.producer.CacheKey
import com.android.personalcontext.common.producer.CommonProducerOutput
import com.android.personalcontext.common.producer.ErrorProducerInput
import com.android.personalcontext.common.producer.ErrorProducerOutput
import com.android.personalcontext.common.producer.NullProducerInput
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerCacheManager
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerEvent
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerMetadata
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType
import com.android.personalcontext.common.producer.Recoverable
import com.android.personalcontext.common.producer.SkipProducerInput
import com.android.personalcontext.common.producer.SkipProducerOutput
import com.android.personalcontext.common.task.TaskRunner.TaskResponseWrapper
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.shared.ProducerType as SharedProducerType
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class ProcessorExecutor
@Inject
internal constructor(
    private val documentManager: CachedDocumentManager,
    private val producerCacheManager: ProducerCacheManager,
    private val lifecycleObserver: LifecycleObserver,
    private val producers: Map<Class<*>, @JvmSuppressWildcards Provider<Producer>>,
    private val timeSource: TimeSource,
) {

    suspend fun execute(
        taskRequest: TaskRequest,
        processor: Processor?,
        processorType: ProcessorType?,
        taskMetadata: TaskMetadata,
        onTaskEvent: ((TaskEvent) -> Unit),
    ): TaskResponseWrapper {
        if (taskRequest is SkippingTaskRequest) {
            return TaskResponseWrapper(
                response = null,
                responseCode = taskRequest.skippingReason.toResponseCode(),
            )
        }

        require(processor != null) { "Processor not found" }
        require(processorType != null) { "Processor type not found" }

        // The concurrent map that contains all producer related data, including metadata and
        // output,
        // within the task.
        val producerData = ConcurrentHashMap<NodeName, ProducerDataWrapper>()
        // The concurrent map that contains all events within the task.
        val runtimeEventData = ConcurrentHashMap<NodeRuntimeEvent, ProducerEvent>()
        // The map that contains all running nodes.
        val runningNodes = ConcurrentHashMap<NodeName, Job>()
        // Build the processor graph.
        val processorGraph = ProcessorGraph().also { processor.buildGraph(it) }
        // The channel that receives signals from the processor. It is used to trigger the node
        // execution. A node signal can be either a node execution complete signal or an arbitrary
        // signal emitted from a producer.
        val newlyReceivedSignal = Channel<ProcessorSignal>(Channel.UNLIMITED)
        // The flag that indicates if the task should be terminated
        val shouldTerminateTask = AtomicBoolean(false)
        // The flag that indicates if the task is terminated by the processor.
        val terminatedByProcessor = AtomicBoolean(false)
        // The flag that indicates if there is any unhandled throwable in the task.
        val unhandledThrowable = AtomicBoolean(false)
        // The initial processor context with empty producerData map.
        val initialProcessorContext =
            buildProcessorContext(taskRequest, taskMetadata, producerData, runtimeEventData)
        // The processor error reason from the producer.
        var processorErrorReason: ProcessorErrorReason? = null

        // Open the document for the task if the task requires a document.
        processor.openDocument(initialProcessorContext, documentManager)

        // Bind the producer cache tag for the processor.
        processor.bindProducerCache(initialProcessorContext, producerCacheManager)

        // Send a start node name to trigger the processor execution. The ProcessorSignal's node
        // name
        // should be different from any node name in the Processor.
        sendProcessorSignal(
            NodeCompletion(NodeName(taskRequest.hashCode().toString())),
            newlyReceivedSignal,
        )
        val response = coroutineScope {
            do {
                val unused =
                    receiveProcessorSignal(newlyReceivedSignal, runningNodes, processorGraph)
                if (shouldTerminateTask.get()) {
                    break
                }

                val processorContext =
                    buildProcessorContext(taskRequest, taskMetadata, producerData, runtimeEventData)
                while (processorGraph.getExecutableNodes().isNotEmpty()) {
                    val executableNodes = processorGraph.getExecutableNodes()
                    val node = executableNodes.first()
                    val nodeName = node.nodeName
                    if (runningNodes.keys.contains(nodeName)) {
                        // The node is already running.
                        continue
                    }
                    processorGraph.markNodeAsRunning(nodeName)
                    if (node is NodeGroup) {
                        var isCompleted = false
                        if (processorGraph.shouldSkipNode(node, processorContext)) {
                            Log.i(
                                TAG,
                                "Skipping node group [${node.nodeName.value}] because of null output from required predecessor node",
                            )
                            isCompleted = true
                        } else {
                            val nodeList = node.submitNodesFn(processorContext)
                            processorGraph.submitNodesToNodeGroup(nodeList, node)
                            // This means the node group has no associated nodes, we should trigger
                            // the downstream
                            // node that requires this node group.
                            if (nodeList.isEmpty()) {
                                isCompleted = true
                            }
                        }
                        if (isCompleted) {
                            sendProcessorSignal(NodeCompletion(node.nodeName), newlyReceivedSignal)
                        }
                    } else if (node is Node) {
                        val nodeJob = launch nodeJob@{
                            // TODO - wangzongheng: have different exception handling for dev / prod
                            // Catch all unhandled exceptions in the node execution.

                            val startTime = timeSource.instant()

                            val producerInput =
                                runCatching {
                                        if (processorGraph.shouldSkipNode(node, processorContext)) {
                                            Log.i(
                                                TAG,
                                                "Skipping node [${node.nodeName.value}] because of null output from required predecessor node",
                                            )
                                            NullProducerInput()
                                        } else {
                                            // Build the input of the node and get the producer
                                            // according to the input
                                            // type.
                                            val nodeSignals =
                                                (node.requiredSignals + node.nullableSignals).map {
                                                    it.nodeName
                                                }

                                            // A Node should inherit the dependencies of the group
                                            // it belongs to.
                                            // A Node in a NodeGroup should have access to all Nodes
                                            // that its group
                                            // requires.
                                            val parentGroup =
                                                processorGraph.getAssociatedNodeGroup(node)
                                            val parentGroupSignals =
                                                if (parentGroup != null) {
                                                    (parentGroup.requiredSignals +
                                                            parentGroup.nullableSignals)
                                                        .map { it.nodeName }
                                                } else {
                                                    emptyList()
                                                }

                                            // Combine the node's own signals with its parent's
                                            // signals.
                                            val combinedSignals =
                                                (nodeSignals + parentGroupSignals).toSet()

                                            // Expand the signals to include all associated nodes
                                            // from the node groups.
                                            // A Node that depends on a NodeGroup should implicitly
                                            // have access to all the
                                            // individual Nodes within that group.
                                            val expandedSignals =
                                                combinedSignals
                                                    .flatMap {
                                                        val requiredNode =
                                                            processorGraph.getNodeByName(it)
                                                        if (requiredNode is NodeGroup) {
                                                            // If it's a group, expand it to its
                                                            // members AND include the group
                                                            // itself.
                                                            processorGraph
                                                                .getAssociatedNodes(requiredNode)
                                                                .map { node -> node.nodeName } + it
                                                        } else {
                                                            // If it's a regular node, just include
                                                            // it.
                                                            listOf(it)
                                                        }
                                                    }
                                                    .toSet()

                                            val subContext =
                                                processorContext.subContext(expandedSignals)
                                            node.buildInput(subContext)
                                        }
                                    }
                                    .getOrElse {
                                        Log.w(
                                            TAG,
                                            "Unhandled Throwable in building input for node [${node.nodeName.value}]",
                                            it,
                                        )

                                        unhandledThrowable.set(true)
                                        ErrorProducerInput(message = "Unhandled Throwable")
                                    }

                            lifecycleObserver.onNodeStart(
                                node.nodeName,
                                producerInput,
                                taskMetadata,
                                processorType,
                            )

                            producerData[nodeName] =
                                runCatching {
                                        val outputData =
                                            executeNode(
                                                node,
                                                startTime,
                                                producerInput,
                                                processorContext,
                                                taskMetadata,
                                                processorType,
                                                newlyReceivedSignal,
                                                runtimeEventData,
                                                onTaskEvent,
                                            )
                                        if (processorErrorReason == null) {
                                            processorErrorReason =
                                                outputData.metadata.validationResult.errorReason
                                        }
                                        Log.i(TAG, "Node [${nodeName.value}]'s output: $outputData")
                                        if (outputData.output.errorCode != null) {
                                            Log.w(
                                                TAG,
                                                "Node [${nodeName.value}]'s error code: ${outputData.output.errorCode}, error message: ${outputData.output.errorCode?.message}",
                                            )
                                        }
                                        outputData
                                    }
                                    .getOrElse {
                                        Log.w(
                                            TAG,
                                            "Unhandled Throwable in running node [${nodeName.value}]",
                                            it,
                                        )
                                        unhandledThrowable.set(true)
                                        ProducerDataWrapper(
                                            metadata =
                                                ProducerMetadata(
                                                    startTime = startTime,
                                                    endTime = timeSource.instant(),
                                                    validationResult =
                                                        ValidationResult(NextStep.TERMINATE),
                                                ),
                                            output =
                                                ErrorProducerOutput(message = "Unhandled Throwable"),
                                        )
                                    }
                        }
                        nodeJob.invokeOnCompletion {
                            val data = producerData[nodeName]
                            if (data == null) {
                                Log.w(
                                    TAG,
                                    "Producer data not found for node [${nodeName.value}]. Terminating task.",
                                )
                                shouldTerminateTask.set(true)
                                return@invokeOnCompletion
                            }

                            if (!data.metadata.validationResult.shouldContinue()) {
                                terminatedByProcessor.set(true)
                                shouldTerminateTask.set(true)
                            }

                            runCatching {
                                    lifecycleObserver.onNodeComplete(
                                        node.nodeName,
                                        data.output,
                                        data.metadata,
                                        taskMetadata,
                                        processorType,
                                    )
                                }
                                .onFailure { throwable ->
                                    Log.w(
                                        TAG,
                                        "Unhandled Throwable in logNodeComplete for node [${nodeName.value}].",
                                        it,
                                    )
                                    unhandledThrowable.set(true)
                                    shouldTerminateTask.set(true)
                                }

                            // Send the node name to the newlyReceivedSignal channel when a node
                            // finishes.
                            sendProcessorSignal(NodeCompletion(nodeName), newlyReceivedSignal)
                        }
                    }
                }
            } while (processorGraph.shouldKeepRunning() && !shouldTerminateTask.get())

            // Close the newlyReceivedSignal channel as all nodes are finished or the task is
            // terminated.
            newlyReceivedSignal.close()

            // Cancel all ongoing jobs. For normal task run, it is expected that no job is running
            // at
            // this stage.
            for (entry in runningNodes.entries) {
                entry.value.cancelAndJoin()
                Log.i(TAG, "Cancelled node: ${entry.key.value}")
            }

            val responseCode =
                if (shouldTerminateTask.get()) {
                    if (!terminatedByProcessor.get() && unhandledThrowable.get()) {
                        ResponseCode.CODE_ERROR_UNHANDLED_THROWABLE
                    } else {
                        ResponseCode.CODE_ERROR_TERMINATED_BY_PROCESSOR
                    }
                } else {
                    ResponseCode.CODE_SUCCESS
                }
            lifecycleObserver.onNodeStart(
                responseProcessingNode.nodeName,
                ResponseProcessingProducerInput(responseCode),
                taskMetadata,
                processorType,
            )
            val startTime = timeSource.instant()
            val response =
                runCatching {
                        processor.onResponse(
                            buildProcessorContext(
                                taskRequest,
                                taskMetadata,
                                producerData,
                                runtimeEventData,
                            ),
                            responseCode,
                            documentManager,
                        )
                    }
                    .getOrElse {
                        Log.w(TAG, "Unhandled Throwable in onResponse", it)
                        unhandledThrowable.set(true)
                        null
                    }

            runCatching { documentManager.commit() }
                .onFailure {
                    Log.w(TAG, "Failed to commit document")
                    unhandledThrowable.set(true)
                }

            lifecycleObserver.onNodeComplete(
                responseProcessingNode.nodeName,
                ResponseProcessingProducerOutput(responseCode),
                ProducerMetadata(startTime = startTime, endTime = timeSource.instant()),
                taskMetadata,
                processorType,
            )

            TaskResponseWrapper(
                response,
                if (unhandledThrowable.get()) {
                    ResponseCode.CODE_ERROR_UNHANDLED_THROWABLE
                } else {
                    responseCode
                },
                processorErrorReason,
            )
        }
        return response
    }

    private fun sendProcessorSignal(
        signal: ProcessorSignal,
        newlyReceivedSignal: Channel<ProcessorSignal>,
    ) {
        Log.d(TAG, "sendProcessorSignal: $signal")
        val unused = newlyReceivedSignal.trySend(signal)
    }

    private suspend fun receiveProcessorSignal(
        newlyReceivedSignal: Channel<ProcessorSignal>,
        runningNodes: ConcurrentHashMap<NodeName, Job>,
        processorGraph: ProcessorGraph,
    ): ProcessorSignal {
        val signal = newlyReceivedSignal.receive()
        Log.d(TAG, "receiveProcessorSignal: $signal")
        processorGraph.addCompletedSignal(signal)
        runningNodes.remove(signal.nodeName)
        val nodeCompletionSignal = signal as? NodeCompletion ?: return signal
        // Check if there is any node group completion signal that also needs to be triggered.
        val node =
            processorGraph.getNodeByName(nodeCompletionSignal.nodeName) as? Node ?: return signal
        val nodeGroup = processorGraph.getAssociatedNodeGroup(node)
        if (nodeGroup != null) {
            // If all the nodes in the node group are completed, then trigger the node group
            // completion
            // signal.
            if (
                processorGraph.getAssociatedNodes(nodeGroup).all {
                    processorGraph.getCompletedNodes().contains(it)
                }
            ) {
                sendProcessorSignal(NodeCompletion(nodeGroup.nodeName), newlyReceivedSignal)
            }
        }
        return signal
    }

    /**
     * Executes a processor node, and generate the producer output with metadata. It could be
     * 1) skipped or terminated due to input, 2) recovered from cache, 3) executed by the producer.
     *    Retry (up to 3 times) is applied according to the output validation result.
     *
     * @param node The node to be executed.
     * @param startTime The start time of the node execution.
     * @param processorContext The context of the processor.
     * @return The producer data with metadata.
     */
    private suspend fun executeNode(
        node: Node,
        startTime: Instant,
        producerInput: ProducerInput,
        processorContext: ProcessorContext,
        taskMetadata: TaskMetadata,
        processorType: ProcessorType,
        newlyReceivedSignal: Channel<ProcessorSignal>,
        runtimeEventData: ConcurrentHashMap<NodeRuntimeEvent, ProducerEvent>,
        onTaskEvent: ((TaskEvent) -> Unit),
    ): ProducerDataWrapper {
        val nodeName = node.nodeName
        when (producerInput) {
            is NullProducerInput -> {
                // Skip the node if the input is a NullProducerInput.
                Log.i(TAG, "Skipping node [${nodeName.value}]")
                return ProducerDataWrapper(
                    metadata = ProducerMetadata(startTime = startTime, endTime = startTime),
                    output = NullProducerOutput(),
                )
            }
            is SkipProducerInput -> {
                // Skip the node if the input is a SkipProducerInput.
                Log.i(TAG, "Skipping node [${nodeName.value}]")
                return ProducerDataWrapper(
                    metadata = ProducerMetadata(startTime = startTime, endTime = startTime),
                    output = SkipProducerOutput(errorCode = producerInput.errorCode),
                )
            }
            is ErrorProducerInput -> {
                // Terminate the task if the input is a ErrorProducerInput.
                Log.w(TAG, "Terminating node [${nodeName.value}]")
                return ProducerDataWrapper(
                    metadata =
                        ProducerMetadata(
                            startTime = startTime,
                            endTime = startTime,
                            validationResult = ValidationResult(NextStep.TERMINATE),
                        ),
                    output =
                        ErrorProducerOutput(
                            message = producerInput.message,
                            errorCode = producerInput.errorCode,
                        ),
                )
            }
            else -> {}
        }

        val producer =
            requireNotNull(producers[producerInput::class.java]?.get()) {
                "Producer not found: ${producerInput::class.java}"
            }

        Log.i(TAG, "Prepare to run node [${nodeName.value}]. Producer input: $producerInput")

        var retryCount = 0
        var producerDataWrapper: ProducerDataWrapper? = null
        var inputCacheKey: CacheKey? = null

        val emitEventFn = { event: TaskEvent ->
            Log.i(TAG, "Received event: $event")
            if (event is ProducerEvent) {
                val runtimeEvent = NodeRuntimeEvent(nodeName, event::class.java)
                runtimeEventData[runtimeEvent] = event
                sendProcessorSignal(runtimeEvent, newlyReceivedSignal)
            } else {
                onTaskEvent(event)
            }
        }

        if (producer is Recoverable) {
            inputCacheKey = producer.generateCacheKey(producerInput)
            val producerOutput =
                producer.tryToRecoverOutputFromCache(
                    producerInput,
                    requireNotNull(inputCacheKey),
                    producerCacheManager,
                )
            if (producerOutput != NullProducerOutput()) {
                producerDataWrapper =
                    ProducerDataWrapper(
                        output = producerOutput,
                        metadata =
                            ProducerMetadata(
                                startTime = startTime,
                                endTime = timeSource.instant(),
                                validationResult =
                                    node.onComplete(
                                        processorContext + (node.nodeName to producerOutput),
                                        documentManager,
                                        emitEventFn,
                                    ),
                                recoveredFromCache = true,
                            ),
                    )
                // Currently don't support recoverable producer signals.
            }
        }

        if (producerDataWrapper == null) {

            if (producerInput.recoverableOnly) {
                Log.i(
                    TAG,
                    "Skipping node [${nodeName.value}] because it is recoverable only but failed to recover from cache.",
                )

                return ProducerDataWrapper(
                    metadata = ProducerMetadata(startTime = startTime, endTime = startTime),
                    output = SkipProducerOutput(),
                )
            }

            // Not recovered from cache and the Producer is not recoverable only. Execute the node.
            while (
                retryCount < MAX_RETRY_COUNT &&
                    (producerDataWrapper == null ||
                        producerDataWrapper.metadata.validationResult.allowRetry())
            ) {
                retryCount++
                val producerOutput =
                    producer.execute(
                        producerInput,
                        producerDataWrapper?.output,
                        taskMetadata.taskId,
                        emitEventFn = emitEventFn,
                    )
                producerDataWrapper =
                    ProducerDataWrapper(
                        output = producerOutput,
                        metadata =
                            ProducerMetadata(
                                startTime = startTime,
                                endTime = timeSource.instant(),
                                validationResult =
                                    node.onComplete(
                                        processorContext + (node.nodeName to producerOutput),
                                        documentManager,
                                        emitEventFn,
                                    ),
                                recoveredFromCache = false,
                            ),
                    )
            }
        }

        checkNotNull(producerDataWrapper) { "Producer data wrapper is null" }

        if (!producerDataWrapper.metadata.validationResult.shouldContinue()) {
            Log.i(
                TAG,
                "Not continuing node [${nodeName.value}]. Validation result: ${producerDataWrapper.metadata.validationResult}",
            )

            return producerDataWrapper
        }

        if (producerDataWrapper.metadata.recoveredFromCache) {
            Log.i(TAG, "Node [${nodeName.value}] recovered from cache.")
        } else {
            if (
                producer is Recoverable &&
                    inputCacheKey != null &&
                    producerDataWrapper.output is Cacheable
            ) {
                Log.i(TAG, "Writing Node [${nodeName.value}]'s output to cache.")
                producerCacheManager.writeToCache(
                    producerDataWrapper.output,
                    inputCacheKey,
                    processorType.toString() + " - " + node.nodeName.value,
                )
            }
        }

        return producerDataWrapper
    }

    internal data class ProducerDataWrapper(
        val metadata: ProducerMetadata,
        val output: ProducerOutput,
    )

    // TODO(mattyang): Remove this dummy node once we have a better place to log response processing
    // latency.
    internal data class ResponseProcessingProducerInput(val responseCode: ResponseCode) :
        ProducerInput

    internal data class ResponseProcessingProducerOutput(
        val responseCode: ResponseCode,
        override val errorCode: ProducerErrorCode? = null,
    ) : CommonProducerOutput {
        override fun producerType(): ProducerType = SharedProducerType.RESPONSE_PROCESSING

        override val message: String
            get() = "ResponseProcessingProducerOutput-$responseCode-$errorCode"
    }

    private companion object {
        const val TAG = "ProcessorExecutor"
        const val MAX_RETRY_COUNT = 3

        // Dummy node to log response processing latency.
        val responseProcessingNode =
            Node(
                nodeName = NodeName("response_processing"),
                buildInput = { _ -> NullProducerInput() },
            )

        fun buildProcessorContext(
            taskRequest: TaskRequest,
            taskMetadata: TaskMetadata,
            producerData: Map<NodeName, ProducerDataWrapper>,
            runtimeEventData: Map<NodeRuntimeEvent, ProducerEvent>,
        ): ProcessorContext =
            ProcessorContext(
                taskRequest = taskRequest,
                taskMetadata = taskMetadata,
                producerMetadataMap = producerData.mapValues { it.value.metadata },
                producerOutputMap = producerData.mapValues { it.value.output },
                producerEventMap = runtimeEventData,
            )
    }
}
