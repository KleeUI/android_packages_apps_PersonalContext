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

import kotlinx.coroutines.flow.Flow

/**
 * A read-only view of a session.
 *
 * @param sessionId the id of the session.
 * @param sessionMetadata the metadata of the session, including the session type, referenced
 *   session id, session filter tag, etc.
 * @param sessionEventFlow the flow of session events. [SessionView.waitUntilCompleted()] can be
 *   used to wait for the session to complete.
 */
data class SessionView(
    val sessionId: Long,
    val sessionMetadata: SessionMetadata,
    val sessionEventFlow: Flow<SessionEvent>,
)
