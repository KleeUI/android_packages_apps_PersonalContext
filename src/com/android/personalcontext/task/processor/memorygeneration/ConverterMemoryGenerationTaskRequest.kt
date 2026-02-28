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

package com.android.personalcontext.task.processor.memorygeneration

import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.L0DataKey
import com.android.personalcontext.task.LoggableTaskRequest

/**
 * Request for Converter Memory Generation Task.
 *
 * @property l0DataList l0DataList to be used for memory generation.
 * @property l0DataKeys L0DataKeys to be used for memory generation.
 */
data class ConverterMemoryGenerationTaskRequest(
    val l0DataList: List<L0Data>,
    val l0DataKeys: List<L0DataKey>,
    val memoryId: String? = null,
) : LoggableTaskRequest {
    override fun isLoggedInEvaluation(): Boolean = true
}
