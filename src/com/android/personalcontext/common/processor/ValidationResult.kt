/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.personalcontext.common.processor

/** The data class that represents the validation result of a node's output. */
data class ValidationResult(val nextStep: NextStep, val errorReason: ProcessorErrorReason? = null) {
    fun allowRetry(): Boolean {
        return this.nextStep == NextStep.ATTEMPT_RETRY_OTHERWISE_CONTINUE ||
            this.nextStep == NextStep.ATTEMPT_RETRY_OTHERWISE_TERMINATE
    }

    fun shouldContinue(): Boolean {
        return this.nextStep == NextStep.CONTINUE ||
            this.nextStep == NextStep.ATTEMPT_RETRY_OTHERWISE_CONTINUE
    }
}

enum class NextStep {
    // Continue to run the next node.
    CONTINUE,
    // Terminate the task.
    TERMINATE,
    // Retry the node and if retry time is exceeded, continue to run the next node.
    ATTEMPT_RETRY_OTHERWISE_CONTINUE,
    // Retry the node and if retry time is exceeded, terminate the task.
    ATTEMPT_RETRY_OTHERWISE_TERMINATE,
}

interface ProcessorErrorReason
