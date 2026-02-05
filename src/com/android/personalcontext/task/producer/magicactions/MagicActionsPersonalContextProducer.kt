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

package com.android.personalcontext.task.producer.magicactions

import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.OsiConfig
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.QuerySearchInfo
import com.android.personalcontext.search.magicaction.MagicActionRetrievalAgent
import com.android.personalcontext.search.magicaction.MagicActionRetrievalFlags
import com.android.personalcontext.search.magicaction.MagicActionRetrievalRequest
import com.android.personalcontext.search.magicaction.MagicActionRetrievalResponse
import com.android.personalcontext.shared.KeywordDateTimeUtils.getDateTimeFromQueryAndModelOutput
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.ActionExtractionDataProto
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterName
import com.android.personalcontext.shared.proto.EntityCategoryProto
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject

// TODO(b/476271157): implement node execution once Sian schema is figured out.
class MagicActionsPersonalContextProducer
@Inject
internal constructor(
    private val configReader: OsiConfig,
    private val magicActionRetrievalAgent: MagicActionRetrievalAgent,
    private val timeSource: TimeSource,
) : Producer {

    /**
     * Executes the personal context producer to enrich action parameter extraction responses with
     * personal context.
     *
     * This involves the following steps:
     * 1. For each [ActionParamExtractionResponse], call [processActionParamExtractionResponse] to
     *    generate search requests, query the [MemorySearchAgent], and update the response with
     *    personal context.
     * 2. If personal context queries are skipped, simply copy query-based values to plain values.
     * 3. Collect all updated responses and their associated [SourceData].
     * 4. Return a [MagicActionsPersonalContextProducerOutput] with the updated responses and
     *    flattened source data list.
     */
    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val producerInput = TaskUtils.cast<MagicActionsPersonalContextProducerInput>(input)
        with(producerInput) {
            val responsesWithPersonalContextAndSourceData: List<ResponseWithSourceData> =
                actionParamExtractionResponses.map {
                    processActionParamExtractionResponse(
                        it,
                        skipPersonalContextQueries,
                        eligibleDataSource,
                        keywordExtractionResponseMap,
                        sessionId,
                    )
                }
        }
        return MagicActionsPersonalContextProducerOutput(emptyList(), emptyList())
    }

    private suspend fun processActionParamExtractionResponse(
        actionParamExtractionResponse: ActionParamExtractionProto.ActionParamExtractionResponse,
        skipPersonalContextQueries: Boolean,
        eligibleDataSource: List<DataSource>,
        keywordExtractionResponseMap:
            Map<
                ActionParamExtractionProto.ActionParamExtractionResponse,
                Map<String, IntentKeywordExtractionResponse>,
            >,
        sessionId: Long,
    ): ResponseWithSourceData {
        if (skipPersonalContextQueries) {
            return ResponseWithSourceData(
                actionParamExtractionResponse.skipPersonalContextQueries(),
                emptyList(),
            )
        }

        val actionExtractionData = actionParamExtractionResponse.actionExtractionDatasList
        val personalContextRequestsMap =
            actionExtractionData.toPersonalContextRequests(
                actionParamExtractionResponse.actionType,
                eligibleDataSource,
                keywordExtractionResponseMap[actionParamExtractionResponse] ?: emptyMap(),
                sessionId,
            )

        val personalContextResponsesMap = performPersonalContextSearches(personalContextRequestsMap)

        return ResponseWithSourceData(
            ActionParamExtractionProto.ActionParamExtractionResponse.getDefaultInstance(),
            listOf(SourceData.getDefaultInstance()),
        )
    }

    private fun ActionParamExtractionProto.ActionParamExtractionResponse
        .skipPersonalContextQueries(): ActionParamExtractionProto.ActionParamExtractionResponse {
        // Iterate over the existing data and map to new values or keep existing ones
        val newActionExtractionDatas =
            this.actionExtractionDatasList.map { actionExtractionData ->
                // Check if it has a query based value
                // Note: Assuming hasQueryBasedValue() is the generated method for the
                // ActionExtractionData
                // or a shortcut for
                // actionExtractionData.getActionParameter().getParameterValue().hasQueryBasedValue()
                if (actionExtractionData.hasQueryBasedValue()) {
                    val valueTemplate =
                        actionExtractionData.actionParameter.parameterValue.queryBasedValue
                            .valueTemplate
                    val parameterName = actionExtractionData.actionParameter.parameterName

                    // Determine the string value based on the parameter name
                    val newValueString =
                        when (parameterName) {
                            ParameterName.PARAMETER_NAME_PERSON,
                            ParameterName.PARAMETER_NAME_PAYEE,
                            ParameterName.PARAMETER_NAME_PHONE -> ""

                            else ->
                                valueTemplate.format(actionExtractionData.queryToResolve().first())
                        }

                    // 1. Build the PlainValue
                    val plainValue =
                        ActionExtractionDataProto.ActionParameter.ParameterValue.PlainValue
                            .newBuilder()
                            .setValue(newValueString)
                            .build()

                    // 2. Build a new ParameterValue (this replaces the QueryBasedValue wrapper)
                    val parameterValue =
                        ActionExtractionDataProto.ActionParameter.ParameterValue.newBuilder()
                            .setPlainValue(plainValue)
                            .build()

                    // 3. Update the ActionParameter with the new ParameterValue
                    val actionParameter =
                        actionExtractionData.actionParameter
                            .toBuilder()
                            .setParameterValue(parameterValue)
                            .build()

                    // 4. Update the ActionExtractionData with the new ActionParameter
                    actionExtractionData.toBuilder().setActionParameter(actionParameter).build()
                } else {
                    // If condition not met, return the original object
                    actionExtractionData
                }
            }

        // Return the modified response
        return this.toBuilder()
            .clearActionExtractionDatas()
            .addAllActionExtractionDatas(newActionExtractionDatas)
            .build()
    }

    private fun List<ActionExtractionDataProto.ActionExtractionData>.toPersonalContextRequests(
        actionType: ActionParamExtractionProto.ActionType,
        eligibleDataSource: List<DataSource>,
        keywordExtractionResponseMap: Map<String, IntentKeywordExtractionResponse>,
        sessionId: Long,
    ): Map<ActionExtractionDataProto.ActionExtractionData, MemorySearchRequest> {
        return this.mapNotNull { actionExtractionData ->
                val request: MemorySearchRequest? =
                    if (actionExtractionData.containsPersonalProfileRequest()) {
                        // Skip personal context queries for profile info parameters.
                        null
                    } else if (
                        actionType == ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL
                    ) {
                        actionExtractionData.createEmailSearchRequest(
                            eligibleDataSource,
                            keywordExtractionResponseMap,
                            sessionId,
                        )
                    } else if (actionExtractionData.hasQueryBasedValue()) {
                        actionExtractionData.createQueryBasedSearchRequest(
                            keywordExtractionResponseMap,
                            sessionId,
                        )
                    } else {
                        null
                    }
                request?.let { actionExtractionData to it }
            }
            .toMap()
    }

    private fun ActionExtractionDataProto.ActionExtractionData.createQueryBasedSearchRequest(
        keywordExtractionResponseMap: Map<String, IntentKeywordExtractionResponse>,
        sessionId: Long,
    ): MemorySearchRequest {
        val queryToResolve = queryToResolve().first()
        val namedEntitiesList =
            keywordExtractionResponseMap[queryToResolve]?.namedEntitiesList ?: emptyList()
        val dateTimeOutput =
            getDateTimeFromQueryAndModelOutput(
                timeSource.instant().toEpochMilli(),
                queryToResolve,
                namedEntitiesList,
            )
        val filteredDateTimes =
            dateTimeOutput?.dateTimesList?.filter { it.text.isNotBlank() } ?: emptyList()
        return MemorySearchRequest(
            QuerySearchInfo(
                queryToResolve,
                entityTypeFilters =
                    listOf(
                        this.actionParameter.intentDataTypeList.map { intentDataType ->
                            EntityTypeFilter.newBuilder().setIntentDataType(intentDataType).build()
                        }
                    ),
                namedEntitiesList,
                filteredDateTimes,
            ),
            sessionId = sessionId,
        )
    }

    private fun ActionExtractionDataProto.ActionExtractionData.queryToResolve(): List<String> {
        return this.actionParameter.parameterValue.queryBasedValue.queryToResolveList
    }

    private fun ActionExtractionDataProto.ActionExtractionData.createEmailSearchRequest(
        eligibleDataSource: List<DataSource>,
        keywordExtractionResponseMap: Map<String, IntentKeywordExtractionResponse>,
        sessionId: Long,
    ): MemorySearchRequest? {
        // Don't query the email title. Instead, we will reuse the query response for the email
        // link.
        if (this.actionParameter.parameterName == ParameterName.PARAMETER_NAME_TITLE) {
            return null
        }
        val emailQuery = this.actionParameter.parameterValue.plainValue.value
        val namedEntitiesList =
            keywordExtractionResponseMap[emailQuery]?.namedEntitiesList ?: emptyList()
        val dateTimeOutput =
            getDateTimeFromQueryAndModelOutput(
                timeSource.instant().toEpochMilli(),
                emailQuery,
                namedEntitiesList,
            )
        val filteredDateTimes =
            dateTimeOutput?.dateTimesList?.filter { it.text.isNotBlank() } ?: emptyList()
        return MemorySearchRequest(
            QuerySearchInfo(
                query = emailQuery,
                namedEntities = namedEntitiesList,
                dateTimes = filteredDateTimes,
                enableEntityTypeSpecificFiltering = false,
                skipEntityRetrieval = true,
            ),
            sourceDataSources = listOf(DataSource.EMAIL).filter { eligibleDataSource.contains(it) },
            sessionId = sessionId,
        )
    }

    private suspend fun performPersonalContextSearches(
        requestsMap: Map<ActionExtractionDataProto.ActionExtractionData, MemorySearchRequest>
    ): Map<MemorySearchRequest, MagicActionRetrievalResponse> = buildMap {
        for (request in requestsMap.values) {
            put(request, retrieveMemory(request))
        }
    }

    private fun ActionExtractionDataProto.ActionExtractionData.containsPersonalProfileRequest():
        Boolean =
        this.actionParameter.entityCategoryList.contains(
            EntityCategoryProto.MemoryEntityCategory.EntityCategory.PERSONAL_INFO
        )

    private fun ActionExtractionDataProto.ActionExtractionData.hasQueryBasedValue(): Boolean {
        return this.actionParameter.parameterValue.hasQueryBasedValue() &&
            this.actionParameter.parameterValue.queryBasedValue.queryToResolveList.isNotEmpty()
    }

    private suspend fun retrieveMemory(request: MemorySearchRequest): MagicActionRetrievalResponse {
        val querySearchInfo = request.querySearchInfo!!
        require(!querySearchInfo.isPrefixSearch)

        return magicActionRetrievalAgent.retrieve(
            MagicActionRetrievalRequest(
                query = querySearchInfo.query,
                entityTypeFilters = querySearchInfo.entityTypeFilters.flatten(),
                namedEntities = querySearchInfo.namedEntities,
                dateTimes = querySearchInfo.dateTimes,
                enablePostProcessing = querySearchInfo.enableEntityTypeSpecificFiltering,
                skipEntityRetrieval = querySearchInfo.skipEntityRetrieval,
                enabledDataSources = request.sourceDataSources,
                sessionId = request.sessionId,
            ),
            MagicActionRetrievalFlags(temp = ""),
        )
    }
}

data class MagicActionsPersonalContextProducerInput(
    val actionParamExtractionResponses:
        List<ActionParamExtractionProto.ActionParamExtractionResponse>,
    val skipPersonalContextQueries: Boolean = false,
    val eligibleDataSource: List<DataSource> = emptyList(),
    val keywordExtractionResponseMap:
        Map<
            ActionParamExtractionProto.ActionParamExtractionResponse,
            Map<String, IntentKeywordExtractionResponse>,
        > =
        emptyMap(),
    val sessionId: Long = 0,
) : LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

data class MagicActionsPersonalContextProducerOutput(
    val actionParamExtractionResponsesWithPersonalContext:
        List<ActionParamExtractionProto.ActionParamExtractionResponse>,
    val sourceDataList: List<SourceData>,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): IProducerType = ProducerType.MAGIC_ACTIONS_PERSONAL_CONTEXT
}

private data class ResponseWithSourceData(
    val response: ActionParamExtractionProto.ActionParamExtractionResponse,
    val sourceData: List<SourceData>,
)
