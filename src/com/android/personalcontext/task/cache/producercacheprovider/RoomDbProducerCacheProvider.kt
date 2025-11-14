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
package com.android.personalcontext.task.cache.producercacheprovider

import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.common.producer.CacheKey
import com.android.personalcontext.common.producer.ProducerCacheProvider
import com.android.personalcontext.common.producer.ProducerCacheTag
import com.android.personalcontext.common.producer.ProducerOutputLookupTable
import com.android.personalcontext.common.proto.ProducerOutputCacheProto.ProducerOutputData
import com.android.personalcontext.common.proto.ProducerOutputCacheProto.ProducerOutputEntry
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.task.cache.CacheExpirationTime.PRODUCER_CACHE_ROOM_DB_EXPIRATION_TIME
import com.android.personalcontext.task.database.ProducerCacheDao
import com.android.personalcontext.task.database.ProducerCacheEntity
import javax.inject.Inject

/**
 * It is an implementation of [ProducerCacheProvider]. RoomDbProducerCacheProvider saves the
 * producer cache into Room DB. There is a TTL for the Producer Cache stored. It can be found at
 * [PRODUCER_CACHE_ROOM_DB_EXPIRATION_TIME].
 */
class RoomDbProducerCacheProvider
@Inject
internal constructor(
    private val producerCacheDao: ProducerCacheDao,
    private val timeSource: TimeSource,
) : ProducerCacheProvider {
    // Creates the cache lookup table from Room DB. Filters out the expired cache entries.
    override suspend fun readCacheLookupTable(
        producerCacheTag: ProducerCacheTag
    ): ProducerOutputLookupTable? {
        val cacheExpirationTime = timeSource.instant().minus(PRODUCER_CACHE_ROOM_DB_EXPIRATION_TIME)
        val entriesList =
            producerCacheDao.getProducerCacheByCacheTag(producerCacheTag.name).filter {
                // Only fetch the cache entries that are not expired.
                it.cacheCreationTime.isAfter(cacheExpirationTime)
            }
        return ProducerOutputLookupTable(
            entriesList
                .map {
                    it.cacheKey to
                        ProducerOutputEntry.newBuilder()
                            .setCacheKey(it.cacheKey)
                            .setSource(it.source)
                            .setProducerOutputData(it.producerOutputData)
                            .setConverterType(it.converterType)
                            .build()
                }
                .toMap()
        )
    }

    // Writes the producer output data to Room DB.
    override suspend fun writeToCache(
        producerOutputData: ProducerOutputData,
        cacheKey: CacheKey,
        source: String,
        producerCacheTag: ProducerCacheTag,
        cacheConverterType: CacheConverterType,
    ) {
        producerCacheDao.insertProducerCache(
            ProducerCacheEntity(
                cacheKey = cacheKey.key,
                cacheTag = producerCacheTag.name,
                source = source,
                producerOutputData = producerOutputData,
                converterType = cacheConverterType,
                cacheCreationTime = timeSource.instant(),
            )
        )
    }

    // Deletes the cache for the given [ProducerCacheTag].
    override suspend fun deleteCache(producerCacheTag: ProducerCacheTag) {
        producerCacheDao.deleteProducerCacheByCacheTag(producerCacheTag.name)
    }

    // Purges the expired cache entries.
    override suspend fun purgeExpiredCache() {
        val cacheExpirationTime = timeSource.instant().minus(PRODUCER_CACHE_ROOM_DB_EXPIRATION_TIME)
        producerCacheDao.deleteExpiredProducerCache(cacheExpirationTime)
    }

    // Deletes all the cache entries.
    override suspend fun clearAll() {
        producerCacheDao.deleteAll()
    }
}
