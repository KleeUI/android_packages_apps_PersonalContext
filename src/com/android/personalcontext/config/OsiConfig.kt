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

package com.android.personalcontext.config

import com.android.personalcontext.common.config.CommonConfig
import com.android.personalcontext.common.proto.SessionSchedulingConfigProto.SessionSchedulingConfig
import com.android.personalcontext.common.task.SessionFlag
import com.android.personalcontext.search.proto.SearchConfigsProto.RetrievalFlowConfig

data class OsiConfig(
    // Logging configs.
    val sessionIdSamplingRate: Float = 1.0f,

    // Session scheduling configs.
    val sessionSchedulingConfig: SessionSchedulingConfig =
        SessionSchedulingConfig.newBuilder().build(),

    // Notification CUJ configs.
    val notificationSupportedPackageNames: List<String> = emptyList(),
    val notificationResponseMaxCount: Int = 3,
    val notificationMagicActionMaxCount: Int = 3,
    val notificationRequestTimeoutMillis: Long = 4000,

    // Search Configs.
    val retrievalFlowConfig: RetrievalFlowConfig = RetrievalFlowConfig.newBuilder().apply {
        useMagicRecallV2RetrievalFlow = true
    }.build(),

    // Task infra configs.
    override val sessionFlag: SessionFlag = SessionFlag(),
) : CommonConfig
