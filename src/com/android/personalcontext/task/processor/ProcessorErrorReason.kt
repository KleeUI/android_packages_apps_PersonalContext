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

package com.android.personalcontext.task.processor

import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorErrorReason as IProcessorErrorReason

/** The error reason of a processor. */
enum class ProcessorErrorReason(errorMessage: String = "") : IProcessorErrorReason {
    UNKNOWN(errorMessage = "unknown MG error"),
    // MG errors.
    L0_DATA_NOT_FOUND(errorMessage = "L0 data not found"),
    AICORE_MG_ERROR_MODEL_UNAVAILABLE(errorMessage = "MG model unavailable/busy now"),
    AICORE_MG_ERROR_UNHANDLED(errorMessage = "Unhandled errors in AICore MG response"),
    AICORE_MG_UNSAFE(errorMessage = "Unsafe content in AICore MG response"),
    SOURCE_CONTENT_UNSAFE(errorMessage = "Unsafe source L0 content"),
}

object ProcessorErrorReasonUtils {
    fun getAllProcessorErrors(context: ProcessorContext): List<ProcessorErrorReason> =
        context.producerMetadataMap.values
            .map { it.validationResult.errorReason as? ProcessorErrorReason }
            .filterNotNull()
}
