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

import com.android.personalcontext.model.proto.ActionClassificationProto.ActionClassificationRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.task.LoggableTaskRequest

/** Object that encompasses the initial classification request */
sealed interface MagicActionsTaskRequest : LoggableTaskRequest {
    data class MagicActionsE2ETaskRequest(val magicActionsRequestInput: MagicActionsRequestInput) :
        MagicActionsTaskRequest

    data class MagicActionsTokenIntentTaskRequest(
        val magicActionsRequestInput: MagicActionsRequestInput
    ) : MagicActionsTaskRequest

    data class MagicActionsTokenParamsTaskRequest(
        val magicActionsTokenParamsRequestInput: MagicActionsTokenParamsRequestInput
    ) : MagicActionsTaskRequest
}

/**
 * @param actionClassificationRequest the request to classify the ingress data
 * @param actionGenerationCap the maximum number of actions to generate
 * @param excludedActionTypes the list of action types to exclude from the generated actions
 *   (Optional)
 * @param skipPersonalContextQueries whether to skip personal context queries. (Optional)
 * @param trampolineActivitySessionId the session id to be placed in the trampoline activity intent.
 *   (Optional)
 */
data class MagicActionsRequestInput(
    val actionClassificationRequest: ActionClassificationRequest,
    val actionGenerationCap: Int,
    val excludedActionTypes: List<ActionType> = emptyList(),
    val skipPersonalContextQueries: Boolean = false,
    val trampolineActivitySessionId: Long? = null,
    val showShortTitle: Boolean = false,
    val rejectPastTime: Boolean = false,
    val surface: Surface = Surface.UNKNOWN,
)

data class MagicActionsTokenParamsRequestInput(
    val actionClassificationRequest: ActionClassificationRequest,
    val actionParamExtractionRequest: List<ActionParamExtractionRequest>,
    val skipPersonalContextQueries: Boolean = false,
    val surface: Surface = Surface.UNKNOWN,
)
