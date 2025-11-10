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

package com.android.personalcontext.magicrecall.util

import com.android.personalcontext.common.task.SkippingReason
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponse

/** MagicRecall Utility class for PSI. */
object MagicRecallUtils {
    /**
     * Returns the skip reason for magic recall based on the intent classification result.
     *
     * @param intentClassificationResult the intent classification result.
     * @return The skip reason for magic recall.
     */
    fun getRecallSkipReason(
        detectedLanguage: String?,
        intentClassificationResult: ChatIntentClassificationResponse?,
    ): SkippingReason? =
        when {
            intentClassificationResult == null -> SkippingReason.MISSING_PREREQUISITE_STEPS
            intentClassificationResult.isNotSafe -> SkippingReason.SAFETY_CHECK_FAILED
            detectedLanguage.isNullOrBlank() == true -> SkippingReason.UNSUPPORTED_LANGUAGES
            !intentClassificationResult.shouldTriggerMagicRecall -> SkippingReason.NO_INTENT
            else -> null
        }
}
