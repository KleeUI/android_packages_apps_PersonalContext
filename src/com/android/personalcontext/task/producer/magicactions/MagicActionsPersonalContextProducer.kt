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
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.config.OsiConfig
import com.android.personalcontext.model.proto.ActionParamExtractionProto
import com.android.personalcontext.model.proto.IntentKeywordExtractionProto.IntentKeywordExtractionResponse
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalAgent
import com.android.personalcontext.shared.ProducerType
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
    private val magicRecallRetrievalAgent: MagicRecallRetrievalAgent,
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
    ): ProducerOutput = MagicActionsPersonalContextProducerOutput(emptyList(), emptyList())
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
