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

package com.android.personalcontext.task.processor.magicactions

import android.util.Log
import com.android.personalcontext.common.processor.NextStep
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal.NodeCompletion
import com.android.personalcontext.common.processor.ValidationResult
import com.android.personalcontext.common.producer.ErrorProducerInput
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.SkipProducerInput
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionRequest
import com.android.personalcontext.shared.PreloadModelsRequestsProvider
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest.MagicActionsE2ETaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest.MagicActionsTokenIntentTaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest.MagicActionsTokenParamsTaskRequest
import com.android.personalcontext.task.producer.magicactions.MagicActionsPersonalContextProducerInput
import com.android.personalcontext.task.producer.magicactions.MagicActionsPersonalContextProducerOutput
import com.android.personalcontext.task.producer.magicactions.ValidateClassificationProducerInput
import com.android.personalcontext.task.producer.magicactions.ValidateClassificationProducerOutput
import com.android.personalcontext.task.producer.model.ActionClassificationProducerInput
import com.android.personalcontext.task.producer.model.ActionClassificationProducerOutput
import com.android.personalcontext.task.producer.model.ActionParamExtractionProducerInput
import com.android.personalcontext.task.producer.model.ActionParamExtractionProducerOutput
import com.android.personalcontext.task.producer.model.ActionParsingProducerInput
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionInputType
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionOutputType
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionProducerInputWrapper
import com.android.personalcontext.task.producer.model.IntentKeywordExtractionProducerOutputWrapper
import com.android.personalcontext.task.producer.model.ModelWarmupProducerInput
import com.android.personalcontext.task.producer.model.ResolutionRequest
import com.android.personalcontext.task.producer.model.TextClassifierOutput
import com.android.personalcontext.task.producer.model.TextClassifierProducerInput
import com.android.personalcontext.task.producer.model.TextClassifierProducerOutput

/** Object containing utility functions for processing magic action classification results. */
internal object MagicActionsProcessorNodes {

    private const val TAG = "MagicActionsProcessorNodes"

    val MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_classification_processor_node_name")
    val MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_validate_classification_processor_node_name")
    val MAGIC_ACTIONS_PARSER_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_parser_processor_node_name")
    val MAGIC_ACTIONS_MODEL_WARMUP_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_model_warmup_processor_node_name")
    val MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_param_extract_processor_node_name")
    val MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_keyword_extraction_processor_node_name")
    val MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_personal_context_processor_node_name")
    val MAGIC_ACTIONS_TEXT_CLASSIFIER_PROCESSOR_NODE_NAME: NodeName =
        NodeName("magic_actions_text_classifier_processor_node_name")

    fun getMagicActionsClassificationProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME,
            buildInput = { processorContext ->
                when (pipelineType) {
                    PipelineType.E2E -> {
                        val magicActionsRequestInput =
                            TaskUtils.cast<MagicActionsE2ETaskRequest>(processorContext.taskRequest)
                                .magicActionsRequestInput
                        ActionClassificationProducerInput(
                            magicActionsRequestInput.actionClassificationRequest
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        val magicActionsRequestInput =
                            TaskUtils.cast<MagicActionsTokenIntentTaskRequest>(
                                    processorContext.taskRequest
                                )
                                .magicActionsRequestInput
                        ActionClassificationProducerInput(
                            magicActionsRequestInput.actionClassificationRequest
                        )
                    }
                    PipelineType.TOKEN_PARAM -> {
                        ErrorProducerInput("Unsupported pipeline type: $pipelineType")
                    }
                }
            },
        )

    fun getMagicActionsValidateClassificationProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME,
            requiredSignals =
                listOf(NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME)),
            buildInput = buildInput@{ processorContext ->
                    val producerOutput =
                        TaskUtils.getRequiredProducerOutput<ActionClassificationProducerOutput>(
                            MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME,
                            processorContext,
                        )
                    val actionClassifications = producerOutput.response

                    with(
                        when (pipelineType) {
                            PipelineType.E2E -> {
                                TaskUtils.cast<MagicActionsE2ETaskRequest>(
                                        processorContext.taskRequest
                                    )
                                    .magicActionsRequestInput
                            }
                            PipelineType.TOKEN_INTENT -> {
                                TaskUtils.cast<MagicActionsTokenIntentTaskRequest>(
                                        processorContext.taskRequest
                                    )
                                    .magicActionsRequestInput
                            }
                            PipelineType.TOKEN_PARAM -> {
                                return@buildInput ErrorProducerInput(
                                    "Unsupported pipeline type: $pipelineType"
                                )
                            }
                        }
                    ) {
                        ValidateClassificationProducerInput(
                            actionClassificationRequest,
                            actionClassifications,
                            actionGenerationCap,
                            excludedActionTypes,
                        )
                    }
                },
            onComplete = { processorContext, _, _ ->
                val producerOutput =
                    TaskUtils.getRequiredProducerOutput<ValidateClassificationProducerOutput>(
                        MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME,
                        processorContext,
                    )
                val classificationResultActionTypes = producerOutput.actonTypes

                val isValid =
                    classificationResultActionTypes.isNotEmpty() &&
                        classificationResultActionTypes.none {
                            it == ActionParamExtractionProto.ActionType.ACTION_TYPE_UNKNOWN
                        }
                Log.d(TAG, "isValid=$isValid")

                if (isValid) {
                    ValidationResult(NextStep.CONTINUE)
                } else {
                    ValidationResult(NextStep.TERMINATE)
                }
            },
        )

    fun getMagicActionsModelWarmupProcessorNode(
        pipelineType: PipelineType,
        preloadModelsRequestsProvider: PreloadModelsRequestsProvider,
    ): Node =
        // Warmup the magic actions dynamic models after action classification is validated to run.
        // Should NOT be added to the required_signals: This target to run concurrently with other
        // compute node to reduce the latency.
        Node(
            nodeName = MAGIC_ACTIONS_MODEL_WARMUP_PROCESSOR_NODE_NAME,
            requiredSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        emptyList()
                    }
                },
            buildInput = { _ ->
                ModelWarmupProducerInput(
                    preloadModelsRequestsProvider.getWarmupModelsRequestForMaTask()
                )
            },
        )

    fun getMagicActionsParamExtractProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME,
            requiredSignals =
                when (pipelineType) {
                    PipelineType.E2E ->
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                        )
                    PipelineType.TOKEN_INTENT -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                        )
                    }
                    PipelineType.TOKEN_PARAM -> {
                        emptyList()
                    }
                },
            buildInput = { processorContext ->
                when (pipelineType) {
                    PipelineType.E2E -> {
                        val producerOutput =
                            TaskUtils.getRequiredProducerOutput<
                                ValidateClassificationProducerOutput
                            >(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME,
                                processorContext,
                            )
                        val actionTypesFromClassification = producerOutput.actonTypes
                        with(
                            TaskUtils.cast<MagicActionsE2ETaskRequest>(processorContext.taskRequest)
                                .magicActionsRequestInput
                        ) {
                            val hasNotificationData =
                                actionClassificationRequest.hasNotificationData()
                            val hasTextSelectionData =
                                actionClassificationRequest.hasTextSelectionData()
                            val hasChatMessages = actionClassificationRequest.hasChatMessages()

                            ActionParamExtractionProducerInput(
                                actionTypesFromClassification.map { actionTypeFromClassification ->
                                    ActionParamExtractionRequest.newBuilder()
                                        .setActionType(actionTypeFromClassification)
                                        .apply {
                                            when {
                                                hasNotificationData -> {
                                                    setNotificationData(
                                                        actionClassificationRequest.notificationData
                                                    )
                                                }
                                                hasTextSelectionData -> {
                                                    setTextSelectionData(
                                                        actionClassificationRequest
                                                            .textSelectionData
                                                    )
                                                }
                                                hasChatMessages -> {
                                                    setChatMessages(
                                                        actionClassificationRequest.chatMessages
                                                    )
                                                }
                                            }
                                        }
                                        .build()
                                }
                            )
                        }
                    }
                    PipelineType.TOKEN_INTENT -> {
                        val producerOutput =
                            TaskUtils.getRequiredProducerOutput<
                                ValidateClassificationProducerOutput
                            >(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME,
                                processorContext,
                            )
                        val actionTypesFromClassification = producerOutput.actonTypes
                        ActionParamExtractionProducerInput(
                            actionTypesFromClassification.map { actionTypeFromClassification ->
                                ActionParamExtractionRequest.newBuilder()
                                    .setActionType(actionTypeFromClassification)
                                    .setSkipParamExtraction(true)
                                    .build()
                            }
                        )
                    }
                    PipelineType.TOKEN_PARAM -> {
                        val actionParamExtractionRequest =
                            TaskUtils.cast<MagicActionsTokenParamsTaskRequest>(
                                    processorContext.taskRequest
                                )
                                .magicActionsTokenParamsRequestInput
                                .actionParamExtractionRequest
                        ActionParamExtractionProducerInput(actionParamExtractionRequest)
                    }
                }
            },
        )

    fun getMagicActionsKeywordExtractionProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME,
            requiredSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME))
                    }
                },
            buildInput = { processorContext ->
                getIntentKeywordExtractionProducerInput(pipelineType, processorContext)
            },
        )

    private fun getIntentKeywordExtractionProducerInput(
        pipelineType: PipelineType,
        processorContext: ProcessorContext,
    ): ProducerInput {
        return when (pipelineType) {
            PipelineType.E2E -> {
                val e2eRequestInput =
                    TaskUtils.cast<MagicActionsE2ETaskRequest>(processorContext.taskRequest)
                        .magicActionsRequestInput
                if (e2eRequestInput.skipPersonalContextQueries) {
                    SkipProducerInput()
                } else {
                    val paramExtractionOutputList =
                        TaskUtils.getRequiredProducerOutput<ActionParamExtractionProducerOutput>(
                                MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME,
                                processorContext,
                            )
                            .response
                    IntentKeywordExtractionProducerInputWrapper(
                        IntentKeywordExtractionInputType.ActionParamExtractionRequest(
                            paramExtractionOutputList
                        )
                    )
                }
            }
            PipelineType.TOKEN_INTENT -> {
                SkipProducerInput()
            }
            PipelineType.TOKEN_PARAM -> {
                val tokenParamsRequestInput =
                    TaskUtils.cast<MagicActionsTokenParamsTaskRequest>(processorContext.taskRequest)
                        .magicActionsTokenParamsRequestInput
                if (tokenParamsRequestInput.skipPersonalContextQueries) {
                    SkipProducerInput()
                } else {
                    val paramExtractionOutputList =
                        TaskUtils.getRequiredProducerOutput<ActionParamExtractionProducerOutput>(
                                MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME,
                                processorContext,
                            )
                            .response
                    IntentKeywordExtractionProducerInputWrapper(
                        IntentKeywordExtractionInputType.ActionParamExtractionRequest(
                            paramExtractionOutputList
                        )
                    )
                }
            }
        }
    }

    // TODO(b/476271157): implement node execution once OS Agent Cache schema is figured out.
    // The node is added but skipped for now as it's required for text
    // classification & parsing
    fun getMagicActionsPersonalContextProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME,
            requiredSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME))
                    }
                },
            nullableSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME))
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME))
                    }
                },
            buildInput = buildInput@{ processorContext ->
                    val parameterExtractionResponse =
                        TaskUtils.getRequiredProducerOutput<ActionParamExtractionProducerOutput>(
                                MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME,
                                processorContext,
                            )
                            .response
                    val keywordExtractionResponseMap =
                        (TaskUtils.getProducerOutputOrNull<
                                    IntentKeywordExtractionProducerOutputWrapper
                                >(
                                    MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME,
                                    processorContext,
                                )
                                ?.outputType
                                as? IntentKeywordExtractionOutputType.ActionParamExtractionResponse)
                            ?.results
                    val skipPersonalContextQueries =
                        when (pipelineType) {
                            PipelineType.E2E ->
                                TaskUtils.cast<MagicActionsE2ETaskRequest>(
                                        processorContext.taskRequest
                                    )
                                    .magicActionsRequestInput
                                    .skipPersonalContextQueries
                            PipelineType.TOKEN_INTENT ->
                                TaskUtils.cast<MagicActionsTokenIntentTaskRequest>(
                                        processorContext.taskRequest
                                    )
                                    .magicActionsRequestInput
                                    .skipPersonalContextQueries
                            PipelineType.TOKEN_PARAM ->
                                TaskUtils.cast<MagicActionsTokenParamsTaskRequest>(
                                        processorContext.taskRequest
                                    )
                                    .magicActionsTokenParamsRequestInput
                                    .skipPersonalContextQueries
                        }

                    // TODO(b/476271157): implement node execution once OS Agent Cache schema is
                    // figured out.
                    // The node is added but skipped for now as it's required for text
                    // classification & parsing
                    if (
                        parameterExtractionResponse.any {
                            it.actionExtractionDatasList.isNotEmpty()
                        }
                    ) {

                        MagicActionsPersonalContextProducerInput(
                            parameterExtractionResponse,
                            skipPersonalContextQueries,
                            eligibleDataSource = emptyList(),
                            keywordExtractionResponseMap ?: emptyMap(),
                            // Pass in session id for logging purpose.
                            processorContext.taskMetadata.sessionId,
                        )
                    } else {
                        SkipProducerInput()
                    }
                },
        )

    fun getMagicActionsTextClassifierProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_TEXT_CLASSIFIER_PROCESSOR_NODE_NAME,
            requiredSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                            NodeCompletion(MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME),
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                            NodeCompletion(MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME),
                        )
                    }
                },
            nullableSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME))
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME))
                    }
                },
            buildInput = { processorContext ->
                // Use personal context response if available, else use param extract response
                val response =
                    processorContext.toPersonalContextResponse()
                        ?: processorContext.toParamExtractResponse()
                if (response.any { it.actionExtractionDatasList.isNotEmpty() }) {
                    TextClassifierProducerInput(
                        ResolutionRequest.ActionParamExtractionResolutionRequest(response)
                    )
                } else {
                    SkipProducerInput()
                }
            },
        )

    fun getMagicActionsParserProcessorNode(pipelineType: PipelineType): Node =
        Node(
            MAGIC_ACTIONS_PARSER_PROCESSOR_NODE_NAME,
            requiredSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                            NodeCompletion(MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME),
                            NodeCompletion(MAGIC_ACTIONS_TEXT_CLASSIFIER_PROCESSOR_NODE_NAME),
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_CLASSIFICATION_PROCESSOR_NODE_NAME),
                            NodeCompletion(
                                MAGIC_ACTIONS_VALIDATE_CLASSIFICATION_PROCESSOR_NODE_NAME
                            ),
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                        )
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(
                            NodeCompletion(MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME),
                            NodeCompletion(MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME),
                            NodeCompletion(MAGIC_ACTIONS_TEXT_CLASSIFIER_PROCESSOR_NODE_NAME),
                        )
                    }
                },
            nullableSignals =
                when (pipelineType) {
                    PipelineType.E2E -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME))
                    }
                    PipelineType.TOKEN_INTENT -> {
                        emptyList()
                    }
                    PipelineType.TOKEN_PARAM -> {
                        listOf(NodeCompletion(MAGIC_ACTIONS_KEYWORD_EXTRACTION_PROCESSOR_NODE_NAME))
                    }
                },
            buildInput = { processorContext ->
                when (pipelineType) {
                    PipelineType.E2E -> {
                        val textClassifierResponse = processorContext.toTextClassifierResponse()
                        val personalContextResponse = processorContext.toPersonalContextResponse()
                        val sourceDataList =
                            processorContext.getSourceDataListFromPersonalContextResponseIfPresent()
                        val paramExtractResponse = processorContext.toParamExtractResponse()
                        val rejectPastTime =
                            TaskUtils.cast<MagicActionsE2ETaskRequest>(processorContext.taskRequest)
                                .magicActionsRequestInput
                                .rejectPastTime
                        val surface =
                            TaskUtils.cast<MagicActionsE2ETaskRequest>(processorContext.taskRequest)
                                .magicActionsRequestInput
                                .surface

                        // Use Text Classifier Response if available then personal context if not,
                        // and finally
                        // parameter extraction if both are not available
                        val response =
                            textClassifierResponse
                                ?: (personalContextResponse ?: paramExtractResponse)

                        ActionParsingProducerInput(
                            response,
                            pipelineType,
                            rejectPastTime = rejectPastTime,
                            sourceDataList = sourceDataList,
                            surface = surface,
                            clientSessionId = processorContext.taskMetadata.sessionId.toString(),
                        )
                    }
                    PipelineType.TOKEN_INTENT -> {
                        val paramExtractResponse = processorContext.toParamExtractResponse()
                        val trampolineActivitySessionId =
                            TaskUtils.cast<MagicActionsTokenIntentTaskRequest>(
                                    processorContext.taskRequest
                                )
                                .magicActionsRequestInput
                                .trampolineActivitySessionId
                        val showShortTitle =
                            TaskUtils.cast<MagicActionsTokenIntentTaskRequest>(
                                    processorContext.taskRequest
                                )
                                .magicActionsRequestInput
                                .showShortTitle
                        val surface =
                            TaskUtils.cast<MagicActionsTokenIntentTaskRequest>(
                                    processorContext.taskRequest
                                )
                                .magicActionsRequestInput
                                .surface

                        ActionParsingProducerInput(
                            paramExtractResponse,
                            pipelineType,
                            trampolineActivitySessionId,
                            showShortTitle,
                            surface = surface,
                            clientSessionId = processorContext.taskMetadata.sessionId.toString(),
                        )
                    }
                    PipelineType.TOKEN_PARAM -> {
                        val textClassifierResponse = processorContext.toTextClassifierResponse()
                        val personalContextResponse = processorContext.toPersonalContextResponse()
                        val sourceDataList =
                            processorContext.getSourceDataListFromPersonalContextResponseIfPresent()
                        val paramExtractResponse = processorContext.toParamExtractResponse()
                        val surface =
                            TaskUtils.cast<MagicActionsTokenParamsTaskRequest>(
                                    processorContext.taskRequest
                                )
                                .magicActionsTokenParamsRequestInput
                                .surface

                        // Use Text Classifier Response if available then personal context if not,
                        // and finally
                        // parameter extraction if both are not available
                        val response =
                            textClassifierResponse
                                ?: (personalContextResponse ?: paramExtractResponse)

                        ActionParsingProducerInput(
                            response,
                            pipelineType,
                            sourceDataList = sourceDataList,
                            surface = surface,
                            clientSessionId = processorContext.taskMetadata.sessionId.toString(),
                        )
                    }
                }
            },
        )

    private fun ProcessorContext.toPersonalContextResponse():
        List<ActionParamExtractionProto.ActionParamExtractionResponse>? =
        TaskUtils.getProducerOutputOrNull<MagicActionsPersonalContextProducerOutput>(
                MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME,
                this,
            )
            ?.actionParamExtractionResponsesWithPersonalContext

    private fun ProcessorContext.toTextClassifierResponse():
        List<ActionParamExtractionProto.ActionParamExtractionResponse>? =
        (TaskUtils.getProducerOutputOrNull<TextClassifierProducerOutput>(
                    MAGIC_ACTIONS_TEXT_CLASSIFIER_PROCESSOR_NODE_NAME,
                    this,
                )
                ?.output as? TextClassifierOutput.ActionParamExtractionResponse)
            ?.responses

    private fun ProcessorContext.toParamExtractResponse() =
        TaskUtils.getRequiredProducerOutput<ActionParamExtractionProducerOutput>(
                MAGIC_ACTIONS_PARAM_EXTRACT_PROCESSOR_NODE_NAME,
                this,
            )
            .response

    private fun ProcessorContext.getSourceDataListFromPersonalContextResponseIfPresent() =
        TaskUtils.getProducerOutputOrNull<MagicActionsPersonalContextProducerOutput>(
                MAGIC_ACTIONS_PERSONAL_CONTEXT_PROCESSOR_NODE_NAME,
                this,
            )
            ?.sourceDataList ?: emptyList()
}
