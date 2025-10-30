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

package com.android.personalcontext.common.task

import com.android.personalcontext.common.support.EnumConverter
import com.android.personalcontext.common.support.Mapping

/**
 * The interface of a task request.
 *
 * Each task / CUJ should define its own [TaskRequest].
 */
interface TaskRequest

/** Skipping task request. */
data class SkippingTaskRequest(val skippingReason: SkippingReason) : TaskRequest

enum class SkippingReason {
    // The input of the task is not ready.
    INPUT_NOT_READY,
    // Exception when creating the input of the task.
    CREATE_INPUT_EXCEPTION,
    // The task is not eligible.
    NOT_ELIGIBLE,
    // The task does not pass safety input checks
    SAFETY_CHECK_FAILED,
    // The prerequisite steps are missing
    MISSING_PREREQUISITE_STEPS,
    // Unsupported language
    UNSUPPORTED_LANGUAGES,
    // No intent
    NO_INTENT;

    fun toResponseCode(): ResponseCode = SkippingReasonConverter.apply(this)
}

private object SkippingReasonConverter :
    EnumConverter<SkippingReason, ResponseCode>(
        ResponseCode.CODE_UNKNOWN,
        Mapping(
            from = SkippingReason::class,
            to = ResponseCode::class,
            prefixMapping =
                arrayOf(Mapping.PrefixMapping(from = "", to = "CODE_SKIP_INVALID_REQUEST_")),
        ),
    )
