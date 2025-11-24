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

package com.android.personalcontext.task.processor.factory

import com.android.personalcontext.common.processor.ProcessorType as IProcessorType

/**
 * The processor type.
 *
 * The processor type is used to identify the processor for logging.
 */
enum class ProcessorType : IProcessorType {
    UNKNOWN,
    PIXEL_SCREENSHOTS_MEMORY_GENERATION,
    CONVERTER_MEMORY_GENERATION,
    GENERIC_MEMORY_GENERATION,
    DEBUG_MEMORY_GENERATION,
    CHAT_MAGIC_RECALL,
    SEARCH_SUGGEST_MAGIC_RECALL,
    CHAT_INTENT_CLASSIFICATION,
    SUB_ZERO,
    EPHEMERAL_MEMORY_CAPTURED_TEXT,
    EPHEMERAL_MEMORY_USER_INPUT_TEXT,
    EPHEMERAL_MEMORY_CAPTURED_SCREENSHOTS,
    MAGIC_ACTIONS,
    MAGIC_ACTIONS_TOKEN_INTENT,
    MAGIC_ACTIONS_TOKEN_PARAMS,
    BEACON,
    DELEGATED_UI_EXAMPLE,
    DELEGATED_UI_SUBZERO_REMINDERS_TILE,
    DELEGATED_UI_BUGLE_USE_CASE,
    DELEGATED_UI_SUNDOG_EVENT_SUGGESTION,
    DELEGATED_UI_SUNDOG_LOCATION_SUGGESTION,
    SUNDOG_NOTIFICATION,
    DELEGATED_UI_UNDERLAY,
    FREESIA,
    RESPONSE_GENERATION,
    TEXT_INPUT_SAFETY_CLASSIFIER,
    MAGIC_SAVE,
}
