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

package com.android.personalcontext.common.producer

import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.common.proto.ProducerOutputCacheProto.ProducerOutputData

/**
 * The provider of the producer cache.
 *
 * It provides the APIs to read, write, and delete the producer cache given the [ProducerCacheTag].
 */
interface ProducerCacheProvider {

    /**
     * Gets the lookup table of the previous cache according to the input [ProducerCacheTag].
     *
     * @param producerCacheTag The tag identifier of the producer cache to be looked up.
     * @return The previous cache lookup table.
     */
    suspend fun readCacheLookupTable(producerCacheTag: ProducerCacheTag): ProducerOutputLookupTable?

    /**
     * Writes the [ProducerOutputData] to the cache.
     *
     * @param producerOutputData The serialized output of the producer to be recorded.
     * @param cacheKey The key of the cache entry.
     * @param source The source of the cache entry.
     * @param producerCacheTag The tag identifier of the producer cache to be recorded.
     * @param cacheConverterType The type of the cache converter to be used.
     */
    suspend fun writeToCache(
        producerOutputData: ProducerOutputData,
        cacheKey: CacheKey,
        source: String,
        producerCacheTag: ProducerCacheTag,
        cacheConverterType: CacheConverterType,
    )

    /**
     * Deletes the cache for the given [ProducerCacheTag].
     *
     * @param producerCacheTag The tag identifier of the producer cache to be deleted.
     */
    suspend fun deleteCache(producerCacheTag: ProducerCacheTag)

    /** Deletes all the cache entries. */
    suspend fun clearAll()

    /** Purges the expired cache entries. */
    suspend fun purgeExpiredCache()
}
