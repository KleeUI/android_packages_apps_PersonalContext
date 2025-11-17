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

/** The interface for task database agent. */
interface TaskDatabaseAgent {
    /** Inserts the [sessionMetadata] and [sessionEvents] to the database. */
    suspend fun insertSessionData(
        sessionId: Long,
        sessionMetadata: SessionMetadata,
        sessionEvents: List<SessionEvent>,
    )

    /** Inserts the [sessionMetadata] to the database. */
    suspend fun insertSessionMetadata(sessionId: Long, sessionMetadata: SessionMetadata)

    /** Gets all the sessions's [SessionMetadata] by [type] from the database. */
    fun getAllSessionMetadatasByTypeFlow(type: SessionType): Flow<List<SessionMetadata>>

    /** Gets all the sessions's [SessionMetadata] from the database. */
    fun getAllSessionMetadatasFlow(): Flow<List<SessionMetadata>>

    /**
     * Gets all the referenceable sessions's [SessionMetadata] by [type] from the database. If a
     * session references another session, the session is considered unreferenceable.
     */
    suspend fun getAllReferenceableSessionMetadatasByType(type: SessionType): List<SessionMetadata>

    /** Gets the [SessionResults] by [sessionId] from the database. */
    suspend fun getSessionResultsBySessionId(sessionId: Long): SessionResults?

    /** Deletes all expired sessions from the database. */
    suspend fun deleteAllExpiredSessions()

    /** Clears all cache from the database. */
    suspend fun deleteAll()

    /** Deletes all sessions from the database. */
    suspend fun deleteAllSessions()

    /** Deletes all producers from the database. */
    suspend fun deleteAllProducers()
}
