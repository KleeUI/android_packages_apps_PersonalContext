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

/**
 * The interface of a task response.
 *
 * Each task / CUJ should define its own [TaskResponse].
 */
interface TaskResponse

enum class ResponseCode {
    CODE_UNKNOWN,
    // The task is successfully completed. This includes the case that the task is terminated by the
    // user. TaskResponse will be provided by the [onSuccess] method of the processor.
    CODE_SUCCESS,
    // The task is terminated due to an unhandled throwable. Processor's [onError] method will be
    // called.
    CODE_ERROR_UNHANDLED_THROWABLE,
    // The task is terminated due to [ErrorProducerInput]. Processor's [onError] method will be
    // called.
    CODE_ERROR_TERMINATED_BY_PROCESSOR,
    // The task is skipped due to an invalid request.
    CODE_SKIP_INVALID_REQUEST,
    // The task is cancelled.
    CODE_CANCELLED,
    // The task is skipped due to the feature is not enabled.
    CODE_SKIP_FEATURE_NOT_ENABLED,
    // The task is skipped due to the account is mismatched.
    CODE_SKIP_DATA_SOURCE_NOT_ENABLED,

    // The input of the task is not ready.
    CODE_SKIP_INVALID_REQUEST_INPUT_NOT_READY,
    // Exception when creating the input of the task.
    CODE_SKIP_INVALID_REQUEST_CREATE_INPUT_EXCEPTION,
    // The task is not eligible.
    CODE_SKIP_INVALID_REQUEST_NOT_ELIGIBLE,
    // The task does not pass safety input checks
    CODE_SKIP_INVALID_REQUEST_SAFETY_CHECK_FAILED,
    // The prerequisite steps are missing
    CODE_SKIP_INVALID_REQUEST_MISSING_PREREQUISITE_STEPS,
    // Unsupported language
    CODE_SKIP_INVALID_REQUEST_UNSUPPORTED_LANGUAGES,
    // No intent
    CODE_SKIP_INVALID_REQUEST_NO_INTENT,
    // The task is skipped due to the task-level eligibility failed.
    CODE_SKIP_BASIC_ELIGIBILITY_FAILED,

    // The task is skipped due to the task is not eligible to be executed.
    // ---- Response codes for system health checks within MG's task-level checkEligibility. ----
    CODE_SKIP_SYSHEALTH_BATTERY_SAVE_MODE_ON,
    CODE_SKIP_SYSHEALTH_BATTERY_LOW,
    CODE_SKIP_SYSHEALTH_BATTERY_HINTS_LOW,
    CODE_SKIP_SYSHEALTH_THERMAL_HIGH,
    CODE_SKIP_SYSHEALTH_QUOTA_EXCEEDED,
    CODE_SKIP_SYSHEALTH_BATTERY_NOT_CHARGING,
    CODE_SKIP_SYSHEALTH_RAM_LOW,
    CODE_SKIP_SYSHEALTH_SCREEN_NOT_LOCKED,
}

/** The eligibility codes returned by processor's checkEligibility. */
enum class EligibilityCode {
    // The task passed basic eligibility and system health checks.
    ELIGIBILITY_OK,
    // Basic eligibility failures, including language, country and OS checks etc.
    BASIC_ELIGIBILITY_FAILED,
    // Not eligible because the feature is not enabled.
    FEATURE_NOT_ENABLED,
    // Account mismatch
    DATA_SOURCE_NOT_ENABLED,

    // System health check failures.
    SYSHEALTH_BATTERY_SAVE_MODE_ON,
    SYSHEALTH_BATTERY_LOW,
    SYSHEALTH_BATTERY_HINTS_LOW,
    SYSHEALTH_THERMAL_HIGH,
    SYSHEALTH_QUOTA_EXCEEDED,
    SYSHEALTH_BATTERY_NOT_CHARGING,
    SYSHEALTH_RAM_LOW,
    SYSHEALTH_SCREEN_NOT_LOCKED,
}
