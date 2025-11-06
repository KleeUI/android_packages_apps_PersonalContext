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

package com.android.personalcontext.task.processor.chatintentclassification

import com.android.personalcontext.model.proto.TextClassifierProto.DetectLanguageResponse.ScoredLanguageResult
import com.android.personalcontext.task.LoggableTaskResponse

/**
 * Response for ChatIntentClassificationTask.
 *
 * @property isNotSafe whether the safety check is passed or not.
 * @property shouldTriggerMagicAction whether to trigger magic action flow.
 * @property shouldTriggerMagicRecall whether to trigger magic recall flow.
 */
data class ChatIntentClassificationResponse(
    val isNotSafe: Boolean,
    val shouldTriggerMagicAction: Boolean,
    val shouldTriggerMagicRecall: Boolean,
    val languagesDetected: List<ScoredLanguageResult> = emptyList(),
) : LoggableTaskResponse {
    override fun isLoggedInEvaluation(): Boolean = true
}
