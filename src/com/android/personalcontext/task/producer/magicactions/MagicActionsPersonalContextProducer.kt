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

import android.util.Log
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.OsiConfig
import com.android.personalcontext.model.inference.actionparamextraction.datetimeconverter.toFormattedString
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.search.EntityTypeUtils
import com.android.personalcontext.search.MemoryRelatedInfo
import com.android.personalcontext.search.MemorySearchRequest
import com.android.personalcontext.search.MemorySearchResult
import com.android.personalcontext.search.QuerySearchInfo
import com.android.personalcontext.search.magicaction.MagicActionRetrievalAgent
import com.android.personalcontext.search.magicaction.MagicActionRetrievalFlags
import com.android.personalcontext.search.magicaction.MagicActionRetrievalRequest
import com.android.personalcontext.search.magicaction.MagicActionRetrievalResponse
import com.android.personalcontext.shared.KeywordDateTimeUtils.getDateTimeFromQueryAndModelOutput
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.shared.proto.ActionExtractionDataProto
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterName
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue.PlainValue
import com.android.personalcontext.shared.proto.EntityCategoryProto
import com.android.personalcontext.shared.proto.EntityTypeProto.EntityTypeFilter
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject
import kotlin.math.abs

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

            val responsesWithPersonalContext =
                responsesWithPersonalContextAndSourceData.map { it.response }
            val sourceDataList =
                responsesWithPersonalContextAndSourceData.map { it.sourceData }.flatten()
            Log.d(
                TAG,
                "responseWithPersonalContext= $responsesWithPersonalContext ,sourceDataList= $sourceDataList",
            )
            return MagicActionsPersonalContextProducerOutput(
                responsesWithPersonalContext,
                sourceDataList,
            )
        }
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
            Log.d(
                TAG,
                "Skipping personal context query for : ${actionParamExtractionResponse.actionType}",
            )
            return ResponseWithSourceData(
                actionParamExtractionResponse.skipPersonalContextQueries(),
                emptyList(),
            )
        }
        Log.d(
            TAG,
            "Performing personal context query for : ${actionParamExtractionResponse.actionType}",
        )

        val actionExtractionData = actionParamExtractionResponse.actionExtractionDatasList
        val personalContextRequestsMap =
            actionExtractionData.toPersonalContextRequests(
                actionParamExtractionResponse.actionType,
                eligibleDataSource,
                keywordExtractionResponseMap[actionParamExtractionResponse] ?: emptyMap(),
                sessionId,
            )
        Log.d(TAG, "personalContextRequestsMap: $personalContextRequestsMap")

        val personalContextResponsesMap = performPersonalContextSearches(personalContextRequestsMap)
        Log.d(TAG, "personalContextResponseMap: $personalContextRequestsMap")

        val updateResult =
            actionExtractionData.updateWithPersonalContext(
                personalContextRequestsMap,
                personalContextResponsesMap,
                actionParamExtractionResponse.actionType,
            )
        Log.d(TAG, "updateResult for action param: $updateResult")

        val responseWithPersonalContextAndProfile =
            actionParamExtractionResponse.updateActionExtractionData(
                updateResult.actionExtractionDatas,
                updateResult.containsPii,
            )

        val sourceDataList = collectSourceData(personalContextResponsesMap)

        return ResponseWithSourceData(responseWithPersonalContextAndProfile, sourceDataList)
    }

    private fun collectSourceData(
        responsesMap: Map<MemorySearchRequest, MagicActionRetrievalResponse>
    ): List<SourceData> =
        responsesMap.values.flatMap { memorySearchResponse ->
            // Normally the response contains results.
            val resultsSourceData: List<SourceData> =
                memorySearchResponse.results.flatMap { memorySearchResult ->
                    memorySearchResult.memoryWrapperResult?.sourceL0Data?.map { sourceL0Data ->
                        sourceL0Data.getCandidateSourceData()
                    } ?: emptyList()
                }

            // For email search, the response contains additionalResult instead of results.
            // TODO: Update with email specific fields once sian schema is figured out.
            val additionalResultsSourceData: List<SourceData> = listOf()

            resultsSourceData + additionalResultsSourceData
        }

    private fun ActionParamExtractionProto.ActionParamExtractionResponse.updateActionExtractionData(
        updatedActionExtractionDataList: List<ActionExtractionDataProto.ActionExtractionData>,
        containsPii: Boolean,
    ): ActionParamExtractionProto.ActionParamExtractionResponse {
        return this.toBuilder()
            .clearActionExtractionDatas()
            .addAllActionExtractionDatas(updatedActionExtractionDataList)
            .setContainsPii(containsPii)
            .build()
    }

    private fun ActionParamExtractionResponse.skipPersonalContextQueries():
        ActionParamExtractionResponse {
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

    private fun getPersonalContextResult(
        actionType: ActionParamExtractionProto.ActionType,
        memorySearchResponse: MagicActionRetrievalResponse,
    ): PersonalContextResult =
        when (actionType) {
            ActionParamExtractionProto.ActionType.ACTION_TYPE_SEARCH_EMAIL -> {
                memorySearchResponse.postProcessEmailQuery()
            }

            ActionParamExtractionProto.ActionType.ACTION_TYPE_BROWSE_LOCATION -> {
                val result = memorySearchResponse.postProcessWithEmbeddingMatch()
                PersonalContextResult(text = result?.getText(), containsPii = result.containsPii())
            }

            ActionParamExtractionProto.ActionType.ACTION_TYPE_CONTACT,
            ActionParamExtractionProto.ActionType.ACTION_TYPE_CALL,
            ActionParamExtractionProto.ActionType.ACTION_TYPE_TEXT -> {
                val result = memorySearchResponse.postProcessContact()
                PersonalContextResult(text = result?.getText(), containsPii = result.containsPii())
            }

            in setOf(
                ActionParamExtractionProto.ActionType.ACTION_TYPE_VIEW_CALENDAR,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_CREATE_CALENDAR,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SET_REMINDER,
                ActionParamExtractionProto.ActionType.ACTION_TYPE_SEND_PAYMENT,
            ) -> {
                val result = memorySearchResponse.postProcessWithExactMatch()
                PersonalContextResult(text = result?.getText(), containsPii = result.containsPii())
            }

            else -> {
                // Return top
                val result =
                    memorySearchResponse.results
                        .sortedByDescending { it.getMemoryAndEntityMatchingScore() ?: 0.0 }
                        .firstOrNull()
                PersonalContextResult(text = result?.getText(), containsPii = result.containsPii())
            }
        }

    private fun MagicActionRetrievalResponse.postProcessContact(): MemorySearchResult? =
        this.results
            .filter {
                // Memory & Entity matching score should be greater than the threshold
                it.isMemoryAndEntityMatchingScoreAboveThreshold()
            }
            .getTopResult()

    private fun MemorySearchResult.isMemoryAndEntityMatchingScoreAboveThreshold(
        threshold: Double = 0.0
    ): Boolean {
        val memoryAndEntityMatchingScore = this.getMemoryAndEntityMatchingScore()
        return memoryAndEntityMatchingScore != null && memoryAndEntityMatchingScore > threshold
    }

    private fun List<MemorySearchResult>.getTopResult(): MemorySearchResult? = this.firstOrNull()

    private fun MemorySearchResult.isMemoryAndEntityMatchingScoreDifferenceWithinThreshold(
        other: MemorySearchResult,
        threshold: Double = 0.0,
    ): Boolean {
        val memoryAndEntityMatchingScore1 = this.getMemoryAndEntityMatchingScore()
        val memoryAndEntityMatchingScore2 = other.getMemoryAndEntityMatchingScore()
        return memoryAndEntityMatchingScore1 != null &&
            memoryAndEntityMatchingScore2 != null &&
            abs(memoryAndEntityMatchingScore1 - memoryAndEntityMatchingScore2) <= threshold
    }

    private fun MemorySearchResult.isSequenceMatchingScoreAboveThreshold(
        other: MemorySearchResult,
        threshold: Double = 0.0,
    ): Boolean {
        // TODO: re populate this method once diff match patch is migrated.
        return false
    }

    private fun MemoryRelatedInfo.isEmailSearchMemoryMatchingScoreAboveThreshold(
        threshold: Double = 0.5,
        timeDecayFactor: Double = 1.0,
    ): Boolean = this.getMemoryMatchingScore(timeDecayFactor) > threshold

    private fun isEmailSearchMemoryMatchingScoreDifferenceWithinThreshold(
        memoryRelatedInfo1: MemoryRelatedInfo,
        memoryRelatedInfo2: MemoryRelatedInfo,
        threshold: Double,
        timeDecayFactor1: Double = 1.0,
        timeDecayFactor2: Double = 1.0,
    ): Boolean {
        val memoryMatchingScore1 = memoryRelatedInfo1.getMemoryMatchingScore(timeDecayFactor1)
        val memoryMatchingScore2 = memoryRelatedInfo2.getMemoryMatchingScore(timeDecayFactor2)
        return abs(memoryMatchingScore1 - memoryMatchingScore2) <= threshold
    }

    private fun MemorySearchResult.isEntityTypeTime(): Boolean =
        memoryWrapperResult?.memoryEntityResult?.memoryEntityDocument?.entityType?.let {
            entityTypeEnum ->
            EntityTypeUtils.allTimeEntityTypes().contains(entityTypeEnum)
        } ?: false

    private fun MemoryRelatedInfo.getMemoryMatchingScore(timeDecayFactor: Double = 1.0) =
        this.memoryResult.score * timeDecayFactor

    private fun MemorySearchResult.getEmbeddingMatchScore() =
        this.memoryWrapperResult?.memoryEntityResult?.embeddingMatchScore

    private fun MemorySearchResult.isEmbeddingMatchScoreDifferenceWithinThreshold(
        other: MemorySearchResult,
        threshold: Double = 0.0,
    ): Boolean {
        val embeddingMatchScore1 = this.getEmbeddingMatchScore()
        val embeddingMatchScore2 = other.getEmbeddingMatchScore()
        return embeddingMatchScore1 != null &&
            embeddingMatchScore2 != null &&
            abs(embeddingMatchScore1 - embeddingMatchScore2) <= threshold
    }

    private fun MagicActionRetrievalResponse.postProcessWithEmbeddingMatch(): MemorySearchResult? {
        val results =
            this.results
                .filter {
                    // Memory & Entity matching score should be greater than the threshold
                    it.isMemoryAndEntityMatchingScoreAboveThreshold()
                }
                .distinctBy { it.resultText }
                .sortedByDescending { it.getMemoryAndEntityMatchingScore() }
        val result = results.getDiscriminativeResult(useEmbeddingMatchScore = true)
        return result
    }

    private fun MemorySearchResult?.containsPii(): Boolean =
        this?.attributionInfo?.containsPii ?: false

    private fun MemorySearchResult.getText(): String? {
        val gdt = genericDatetime
        if (isEntityTypeTime() && gdt != null) {
            return gdt.toFormattedString()
        }
        return this.resultText
    }

    private fun MemorySearchResult.getMemoryAndEntityMatchingScore() =
        this.memoryWrapperResult?.score

    private fun MagicActionRetrievalResponse.postProcessWithExactMatch(): MemorySearchResult? {
        val results =
            this.results
                .filter {
                    // Memory & Entity matching score should be greater than the threshold
                    it.isMemoryAndEntityMatchingScoreAboveThreshold()
                }
                .distinctBy { it.resultText }
                .sortedByDescending { it.getMemoryAndEntityMatchingScore() }
        val result = results.getDiscriminativeResult(useEmbeddingMatchScore = false)
        return result
    }

    private fun discriminator(
        firstResult: MemorySearchResult,
        secondResult: MemorySearchResult,
        useEmbeddingMatchScore: Boolean = false,
    ): MemorySearchResult? {

        val resultsAreSimilarByScoring =
            firstResult.isMemoryAndEntityMatchingScoreDifferenceWithinThreshold(secondResult)
        if (!resultsAreSimilarByScoring) firstResult

        val resultsAreSimilarSemantically =
            if (useEmbeddingMatchScore) {
                if (firstResult.isEmbeddingMatchScoreDifferenceWithinThreshold(secondResult)) {
                    firstResult.isSequenceMatchingScoreAboveThreshold(secondResult)
                } else {
                    // Return top
                    true
                }
            } else {
                firstResult.resultText == secondResult.resultText
            }

        if (resultsAreSimilarSemantically) firstResult
        return null
    }

    private fun List<MemorySearchResult>.getDiscriminativeResult(
        useEmbeddingMatchScore: Boolean = false
    ): MemorySearchResult? =
        when (this.size) {
            0 -> null
            1 -> this.first()
            else -> {
                discriminator(this.get(0), this.get(1))
            }
        }

    private fun MagicActionRetrievalResponse.postProcessEmailQuery(): PersonalContextResult {
        val results =
            this.memoryResultRelatedInfos
                .filter {
                    // Memory matching score should be greater than the threshold
                    it.isEmailSearchMemoryMatchingScoreAboveThreshold(
                        timeDecayFactor = it.memoryDecayRate
                    ) && it.genericL0Documents.isNotEmpty()
                }
                .sortedByDescending {
                    it.getMemoryMatchingScore(timeDecayFactor = it.memoryDecayRate)
                }

        val result =
            when (results.size) {
                0 -> null
                1 -> results.first()
                else -> {
                    // Ensure it’s discriminative
                    // If the top and 2nd memory are close
                    if (
                        isEmailSearchMemoryMatchingScoreDifferenceWithinThreshold(
                            results.get(0),
                            results.get(1),
                            0.0,
                            timeDecayFactor1 = results.get(0).memoryDecayRate,
                            timeDecayFactor2 = results.get(1).memoryDecayRate,
                        )
                    ) {
                        // Return empty
                        null
                    } else {
                        // Return top
                        results.get(0)
                    }
                }
            }

        // Set the email title after querying the email link.
        // TODO(vigneshsuresh): Add email title once sian schema is figured out.
        val emailTitle = ""
        Log.d(TAG, "emailTitle: $emailTitle")

        val relatedUpdates =
            if (emailTitle.isNotEmpty()) {
                mapOf(ParameterName.PARAMETER_NAME_TITLE.name to emailTitle)
            } else {
                emptyMap()
            }

        return PersonalContextResult(
            // TODO: Add deeplink for email once sian schema is figured out.
            text = "",
            containsPii = true,
            relatedParameterUpdates = relatedUpdates,
        )
    }

    /**
     * Updates the list of [ActionExtractionData] with results from personal context searches.
     *
     * This method uses a two-pass approach:
     * 1. First, it identifies direct results and collects "related updates"—parameter updates that
     *    are discovered as side-effects of another parameter's enrichment (e.g., an email search
     *    returning both a link and a title).
     * 2. Second, it applies updates to the original list based on a priority: direct results first,
     *    then related updates (like email where we populuate a deeplink), and finally fallbacks
     *    (like using the original query for TO/FROM).
     */
    private fun List<ActionExtractionDataProto.ActionExtractionData>.updateWithPersonalContext(
        personalContextRequestMap:
            Map<ActionExtractionDataProto.ActionExtractionData, MemorySearchRequest>,
        memorySearchResponsesMap: Map<MemorySearchRequest, MagicActionRetrievalResponse>,
        actionType: ActionParamExtractionProto.ActionType,
    ): UpdateWithPersonalContextResult {
        // First pass: Calculate personal context results for items that have requests
        val personalContextResults =
            this.mapNotNull { extractionData ->
                    val memorySearchRequest =
                        personalContextRequestMap[extractionData] ?: return@mapNotNull null
                    val memorySearchResponse =
                        memorySearchResponsesMap[memorySearchRequest] ?: return@mapNotNull null

                    val result = getPersonalContextResult(actionType, memorySearchResponse)
                    extractionData to result
                }
                .toMap()

        // Collect related parameter updates (side-effects)
        val relatedUpdates = mutableMapOf<String, String>()
        var containsPii = false

        for ((_, result) in personalContextResults) {
            if (result.containsPii) containsPii = true
            if (result.relatedParameterUpdates.isNotEmpty()) {
                relatedUpdates.putAll(result.relatedParameterUpdates)
            }
        }

        // Second pass: Apply updates to the list
        val updatedActionExtractionDatas =
            this.map { extractionData ->
                    // Priority 1: Direct result for this specific extractionData
                    val directResult = personalContextResults[extractionData]
                    if (directResult != null) {
                        val text = directResult.text
                        if (!text.isNullOrBlank()) {
                            val valueTemplate =
                                extractionData.actionParameter.parameterValue.queryBasedValue
                                    .valueTemplate
                            val formatted =
                                if (valueTemplate.isNotEmpty()) {
                                    valueTemplate.format(text)
                                } else {
                                    text
                                }
                            return@map replaceParameterWithPlainValue(extractionData, formatted)
                        } else {
                            // Empty result text. Fallback logic.
                            val fallbackValue =
                                if (
                                    extractionData.actionParameter.parameterName in
                                        setOf(
                                            ParameterName.PARAMETER_NAME_FROM,
                                            ParameterName.PARAMETER_NAME_TO,
                                        )
                                ) {
                                    extractionData.actionParameter.parameterValue.queryBasedValue
                                        .queryToResolveList
                                        .firstOrNull() ?: ""
                                } else {
                                    ""
                                }
                            return@map replaceParameterWithPlainValue(extractionData, fallbackValue)
                        }
                    }

                    val paramName = extractionData.actionParameter.parameterName
                    val relatedValue = relatedUpdates[paramName.name]

                    if (relatedValue != null) {
                        // Priority 2: Related update
                        replaceParameterWithPlainValue(extractionData, relatedValue)
                    } else {
                        // Priority 3: No update needed (keep original)
                        extractionData
                    }
                }
                .toMutableList()

        return UpdateWithPersonalContextResult(updatedActionExtractionDatas, containsPii)
    }

    private fun replaceParameterWithPlainValue(
        extractionData: ActionExtractionDataProto.ActionExtractionData,
        plainValueString: String,
    ): ActionExtractionDataProto.ActionExtractionData {
        return extractionData
            .toBuilder()
            .setActionParameter(
                extractionData.actionParameter
                    .toBuilder()
                    .setParameterValue(
                        ParameterValue.newBuilder()
                            .setPlainValue(PlainValue.newBuilder().setValue(plainValueString))
                            .build()
                    )
                    .build()
            )
            .build()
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

    companion object {
        const val TAG = "MagicActionsPCProducer"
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

private data class UpdateWithPersonalContextResult(
    val actionExtractionDatas: List<ActionExtractionDataProto.ActionExtractionData>,
    val containsPii: Boolean,
)

/**
 * Represents the result of a personal context enrichment for a specific action parameter.
 *
 * @property text The enriched text value for the parameter (e.g., a deep link for an email).
 * @property containsPii Whether the result contains personally identifiable information.
 * @property relatedParameterUpdates A map of [ParameterName] name to value for other parameters
 *   that should be updated as a side-effect of this enrichment (e.g., setting the email title when
 *   resolving an email link). This avoids redundant searches for related parameters.
 */
private data class PersonalContextResult(
    val text: String?,
    val containsPii: Boolean,
    val relatedParameterUpdates: Map<String, String> = emptyMap(),
)
