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
import java.time.Instant

/** Dao class for ProducerCache table. */
@Dao
interface ProducerCacheDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducerCache(producerCacheEntity: ProducerCacheEntity)

    @Transaction
    @Query(
        "SELECT * FROM producer_cache WHERE cacheTag = :cacheTag order by cacheCreationTime desc"
    )
    suspend fun getProducerCacheByCacheTag(cacheTag: String): List<ProducerCacheEntity>

    @Transaction
    @Query("DELETE FROM producer_cache WHERE cacheTag = :cacheTag")
    suspend fun deleteProducerCacheByCacheTag(cacheTag: String)

    @Transaction
    @Query("DELETE FROM producer_cache WHERE cacheCreationTime < :expirationTime")
    suspend fun deleteExpiredProducerCache(expirationTime: Instant)

    @Transaction @Query("DELETE FROM producer_cache") suspend fun deleteAll()
}
