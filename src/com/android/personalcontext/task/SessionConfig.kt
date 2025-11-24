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

package com.android.personalcontext.task

import com.android.personalcontext.common.task.SessionConfig as ISessionConfig
import com.android.personalcontext.common.task.SessionSchedulingConfig

/** Represents the configuration of a session. */
data class SessionConfig(
    override val sessionSchedulingConfig: SessionSchedulingConfig =
        SessionSchedulingConfig(priority = SessionPriority.LOW.value, isInteractive = false)
) : ISessionConfig

/** Represents the priority of a session. */
enum class SessionPriority(val value: Int) {
    // Default priority for all background processing.
    LOW(0),
    // Background processing but results will not be user visible. Use this priority for the session
    // that is not user visible but the result might be time sensitive.
    MEDIUM(1),
    // Background processing and the results will be user visible.
    HIGH(2),
    // Reserved for user triggered session and should be executed immediately.
    CRITICAL(3),
}
