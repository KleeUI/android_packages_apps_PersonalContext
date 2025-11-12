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

import com.android.personalcontext.common.cache.Cacheable

/** A class that manages the producer cache. */
interface ProducerCacheManager {

    /**
     * Binds the [ProducerCacheTag] to the [ProducerCacheManager].
     *
     * @param producerCacheTag The id of the producer cache to be bound.
     */
    fun bindCacheTag(producerCacheTag: ProducerCacheTag) {}

    /**
     * Reads the cache for the given [CacheKey].
     *
     * @param cacheKey The key of the cache entry.
     * @return The serialized cache data.
     */
    suspend fun readFromCache(cacheKey: CacheKey): Cacheable? = null

    /**
     * Writes the [Cachable] to the cache.
     *
     * @param cachable The cachable output of the producer to be recorded.
     * @param cacheKey The key of the cache entry.
     * @param source The source of the cache entry.
     */
    suspend fun writeToCache(cachable: Cacheable, cacheKey: CacheKey, source: String) {}

    /**
     * Deletes the cache for the given [ProducerCacheTag].
     *
     * @param producerCacheTag The tag id of the producer cache.
     */
    suspend fun deleteCache(producerCacheTag: ProducerCacheTag) {}
}
