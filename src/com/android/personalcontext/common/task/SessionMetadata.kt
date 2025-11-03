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

import com.android.personalcontext.common.task.proto.SessionResultsTagProto.SessionResultsTag
import com.android.personalcontext.common.task.proto.SessionTagProto.SessionTag
import java.time.Instant

/** The metadata of a session. */
data class SessionMetadata(
    // Entities are typically Kotlin data classes - note that fields must be annotated
    // with `@JvmField` if defined outside of the Room directory, which is recommended
    // (see b/134714702 for why)
    @JvmField val referencedSessionId: Long,
    @JvmField val sessionType: SessionType,
    @JvmField val sessionCreationTime: Instant = Instant.EPOCH,
    @JvmField val sessionTag: SessionTag = SessionTag.newBuilder().build(),
    @JvmField var sessionResultsTag: SessionResultsTag? = null,
)
