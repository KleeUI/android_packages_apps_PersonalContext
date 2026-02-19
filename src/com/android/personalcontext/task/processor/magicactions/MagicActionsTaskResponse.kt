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

import android.content.Context
import android.service.personalcontext.hint.ContextHintWithSignature
import android.service.personalcontext.insight.ActionableInsight
import com.android.personalcontext.magicactions.actions.toActionableInsights
import com.android.personalcontext.task.LoggableTaskResponse
import com.android.personalcontext.task.producer.model.ActionParsingProducerOutput

/**
 * [com.android.personalcontext.common.task.TaskResponse] that contains response data to return
 * notification data for clients
 */
data class MagicActionsTaskResponse(
    val actionParsingProducerOutput: ActionParsingProducerOutput,
    val actionTaskDetails: ActionTaskDetails? = null,
) : LoggableTaskResponse {
    fun toActionableInsights(
        context: Context,
        hint: ContextHintWithSignature,
    ): List<ActionableInsight> =
        actionParsingProducerOutput.parsedActions
            .map { it.actionData }
            .toActionableInsights(context, hint)
}
