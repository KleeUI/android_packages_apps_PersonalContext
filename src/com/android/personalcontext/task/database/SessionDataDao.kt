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
package com.android.personalcontext.task.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.android.personalcontext.common.task.SessionMetadata
import com.android.personalcontext.common.task.SessionType
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** Dao class for SessionData table. */
@Dao
interface SessionDataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionMetadata(sessionMetadataEntity: SessionMetadataEntity): Long

    @Transaction
    @Query(
        "SELECT * FROM session_metadata WHERE sessionId = referencedSessionId AND sessionType = :sessionType AND sessionReferenceableExpirationTime > :now order by sessionCreationTime desc"
    )
    suspend fun getAllReferenceableSessionMetadatasByType(
        sessionType: SessionType,
        now: Instant,
    ): List<SessionMetadata>

    @Transaction
    @Query(
        "SELECT * FROM session_metadata WHERE sessionType = :sessionType AND sessionSearchableExpirationTime > :now order by sessionCreationTime desc"
    )
    fun getAllSessionMetadatasByTypeFlow(
        sessionType: SessionType,
        now: Instant,
    ): Flow<List<SessionMetadata>>

    @Transaction
    @Query(
        "SELECT * FROM session_metadata WHERE sessionSearchableExpirationTime > :now order by sessionCreationTime desc"
    )
    fun getAllSessionMetadatasFlow(now: Instant): Flow<List<SessionMetadata>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionResults(sessionResultsEntity: SessionResultsEntity): Long

    @Transaction
    @Query("SELECT * FROM session_results WHERE sessionId = :sessionId")
    suspend fun getSessionResultsById(sessionId: Long): SessionResultsEntity?

    @Transaction
    @Query(
        "DELETE FROM session_results WHERE sessionId NOT IN (SELECT referencedSessionId as sessionId FROM session_metadata)"
    )
    suspend fun deleteAllExpiredSessionResults()

    @Query("DELETE FROM session_metadata WHERE sessionSearchableExpirationTime < :now")
    suspend fun deleteAllExpiredSessionMetadata(now: Instant)

    @Transaction @Query("DELETE FROM session_metadata") suspend fun deleteAllSessionMetadata()

    @Transaction @Query("DELETE FROM session_results") suspend fun deleteAllSessionResults()
}
