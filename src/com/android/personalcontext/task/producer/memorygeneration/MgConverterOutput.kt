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

package com.android.personalcontext.task.producer.memorygeneration

import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.shared.ProducerErrorCode

/** Wrapper of the simple converter output and errors. */
data class MgConverterOutput(
    /** Result data that converts from L0 data. */
    val mgResultData: MgResultData?,
    /** Set if the converter failed, otherwise keep it as null. */
    val errorCode: ProducerErrorCode? = null,
)
