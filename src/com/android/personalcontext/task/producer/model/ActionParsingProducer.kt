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

package com.android.personalcontext.task.producer.model

import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerType as ProducerTypeInterface
import com.android.personalcontext.magicactions.actions.ActionData
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import com.android.personalcontext.task.processor.magicactions.PipelineType

data class ActionParsingProducerInput(
    val actionParamExtractionResponse: List<ActionParamExtractionResponse>,
    val pipelineType: PipelineType = PipelineType.E2E,
    val trampolineActivitySessionId: Long? = null,
    val showShortTitle: Boolean = false,
    val rejectPastTime: Boolean = false,
    val sourceDataList: List<SourceData> = emptyList(),
) : LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

/**
 * Represents a parsed action with its associated data and UI information.
 *
 * @property actionData Contains intents, display strings, and other action-related information.
 * @property containsQuery True if the action uses a query instead of an intent; the query is stored
 *   in [actionData]'s extras.
 */
data class ParsedAction(
    val actionData: ActionData,
    val containsQuery: Boolean = false,
    val containsPii: Boolean = false,
)

data class ActionParsingProducerOutput(
    val parsedActions: List<ParsedAction>,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): ProducerTypeInterface = ProducerType.ACTION_PARSING
}
