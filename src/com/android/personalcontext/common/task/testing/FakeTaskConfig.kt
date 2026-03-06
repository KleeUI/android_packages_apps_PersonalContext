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

package com.android.personalcontext.common.task.testing

import com.android.personalcontext.common.task.TaskConfig as ITaskConfig
import com.android.personalcontext.common.task.TaskLabel as ITaskLabel

/** Fake [TaskConfig]s for testing only. */
enum class FakeTaskConfig(
    override val priority: Int = 100,
    override val taskLabel: FakeTaskLabel = FakeTaskLabel.DEFAULT,
) : ITaskConfig {
    HIGH_PRIORITY(priority = 200),
    DEFAULT(),
    INTERACTIVE(taskLabel = FakeTaskLabel.INTERACTIVE),

    // Naming convention: CONFIG_${rateLimit}_${priority}.
    CONFIG_1_1(priority = 1, taskLabel = FakeTaskLabel.RATE_LIMIT_1),
    CONFIG_3_0(priority = 0, taskLabel = FakeTaskLabel.RATE_LIMIT_3),
    CONFIG_1_200(priority = 200, taskLabel = FakeTaskLabel.RATE_LIMIT_1),
}

enum class FakeTaskLabel(
    override val interactive: Boolean = false,
    override val rateLimit: Int = Int.MAX_VALUE,
) : ITaskLabel {
    DEFAULT,
    INTERACTIVE(interactive = true),
    RATE_LIMIT_1(rateLimit = 1),
    RATE_LIMIT_3(rateLimit = 3),
}
