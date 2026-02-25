/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.config.memorygeneration

import com.android.personalcontext.memorygeneration.annotators.MgPriorityConfig
import com.android.personalcontext.model.proto.ErrorProto.LlmErrorCode
import com.android.personalcontext.storage.config.DataSource

/** Memory generation related configs. */
data class MemoryGenerationConfig(
    val enableMemoryGenerationFaLogging: Boolean = false,
    val useLegionForMessage: Boolean = false,
    val useLegionForScreenshot: Boolean = false,
    val useLegionRestricted: Boolean = false,
    val legionApiKey: String = "",
    val enableObserverTrigger: Boolean = false,
    val enableMgGatingModel: Boolean = true,
    val enableEmailTypeInMgPrompt: Boolean = true,
    val enableMessageGroupMg: Boolean = true,
    val messageGroupMaxCount: Int = 30,
    val messageGroupIntervalMs: Long = 1000L * 60 * 60 * 12, // 12 hours
    val messageFilterRegex: String = "",
    val maxTryCountForMgFatalError: Int = 3,
    val nonfatalLlmErrorCodes: List<String> =
        listOf(
            LlmErrorCode.LLM_ERROR_NOT_AVAILABLE.name,
            LlmErrorCode.LLM_ERROR_BUSY.name,
            LlmErrorCode.LLM_ERROR_INTERNAL_ERROR.name,
            LlmErrorCode.LLM_ERROR_COMPUTE_ERROR.name,
            LlmErrorCode.LLM_ERROR_GRPC_DEADLINE_EXCEEDED.name,
            LlmErrorCode.LLM_ERROR_GRPC_RESOURCE_EXHAUSTED.name,
            LlmErrorCode.LLM_ERROR_GRPC_ABORTED.name,
            LlmErrorCode.LLM_ERROR_GRPC_UNAVAILABLE.name,
            LlmErrorCode.LLM_ERROR_GRPC_UNKNOWN.name,
        ),
    val unsafeLlmErrorCodes: List<String> =
        listOf(
            LlmErrorCode.LLM_ERROR_REQUEST_NOT_SAFE.name,
            LlmErrorCode.LLM_ERROR_RESPONSE_NOT_SAFE.name,
            LlmErrorCode.LLM_ERROR_OUTPUT_FILTERED.name,
        ),
    val legionBackoffLlmErrorCodes: List<String> =
        listOf(
            LlmErrorCode.LLM_ERROR_GRPC_DEADLINE_EXCEEDED.name,
            LlmErrorCode.LLM_ERROR_GRPC_RESOURCE_EXHAUSTED.name,
            LlmErrorCode.LLM_ERROR_GRPC_ABORTED.name,
            LlmErrorCode.LLM_ERROR_GRPC_UNAVAILABLE.name,
            LlmErrorCode.LLM_ERROR_GRPC_UNKNOWN.name,
        ),
    val enableMultiRoundCalendarMg: Boolean = true,
    val l0DataReadCap: Int = 5000, // Generic L0 data read cap per data source.
    val mgAiCoreInferenceTimeoutSeconds: Long = 240,
    val mgSessionTimeoutSeconds: Long = 300,
    val enableGenericDatetimeInMemory: Boolean = false,
    val l0DataNamespacesToDisableG3AppSearch: List<String> = emptyList(),
    val emailLabelsToDrop: List<String> = emptyList(),
    val enableGroupingForWonderCard: Boolean = false,
    val mgPriorityConfig: MgPriorityConfig = MgPriorityConfig(),
    val enableAllEntityTypesForWonderCard: Boolean = false,
    val enabledDataSources: Set<DataSource> = MemoryGenerationFlags.DEFAULT_ENABLED_DATA_SOURCES,
)

/** PSI memory generation flags. */
object MemoryGenerationFlags {
    // Enabled data sources for OSI syncer.
    val DEFAULT_ENABLED_DATA_SOURCES: Set<DataSource> =
        setOf(DataSource.UNKNOWN, DataSource.EMAIL, DataSource.MESSAGE, DataSource.CONTACT)
}
