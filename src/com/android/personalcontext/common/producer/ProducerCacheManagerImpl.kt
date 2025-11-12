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

import android.util.Log
import com.android.personalcontext.common.cache.CacheConverterProvider
import com.android.personalcontext.common.cache.Cacheable
import com.android.personalcontext.common.cache.ProducerCacheConverter
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A class that manages the producer cache.
 *
 * @param producerCacheProviderMap The map of producer cache providers.
 */
class ProducerCacheManagerImpl
@Inject
internal constructor(
    private val producerCacheProviderMap:
        Map<Class<*>, @JvmSuppressWildcards Provider<ProducerCacheProvider>>,
    private val cacheConverterProvider: CacheConverterProvider,
) : ProducerCacheManager {

    private var producerCacheTag: ProducerCacheTag? = null
    private var previousCacheLookupTable: ProducerOutputLookupTable? = null

    private val mutex = Mutex()

    /**
     * Binds the [ProducerCacheTag] to the [ProducerCacheManager].
     *
     * @param producerCacheTag The id of the producer cache to be bound.
     */
    override fun bindCacheTag(producerCacheTag: ProducerCacheTag) {
        this.producerCacheTag = producerCacheTag
        Log.i(TAG, "bindCacheTag: ${producerCacheTag.name}")
    }

    /**
     * Reads the cache for the given [CacheKey].
     *
     * @param cacheKey The key of the cache entry.
     * @return The serialized cache data.
     */
    override suspend fun readFromCache(cacheKey: CacheKey): Cacheable? {
        val key = requireNotNull(producerCacheTag) { "ProducerCacheTag is not bound." }
        val provider = getProducerCacheProvider(key::class.java)
        if (previousCacheLookupTable == null) {
            this.previousCacheLookupTable = provider.readCacheLookupTable(key)
        }
        val entry = previousCacheLookupTable?.get(cacheKey.key) ?: return null
        return (cacheConverterProvider.getCacheConverter(entry.converterType)
                as? ProducerCacheConverter)
            ?.fromProducerOutputData(entry.producerOutputData)
    }

    /**
     * Writes the [Cachable] to the cache.
     *
     * @param cachable The cachable output of the producer to be recorded.
     * @param cacheKey The key of the cache entry.
     * @param source The source of the cache entry.
     */
    override suspend fun writeToCache(cachable: Cacheable, cacheKey: CacheKey, source: String) {
        val key = requireNotNull(producerCacheTag) { "ProducerCacheTag is not bound." }
        val provider = getProducerCacheProvider(key::class.java)
        val producerOutputData =
            (cacheConverterProvider.getCacheConverter(cachable.cacheConverterType)
                    as? ProducerCacheConverter)
                ?.toProducerOutputData(cachable)
        if (producerOutputData == null) {
            Log.e(TAG, "writeToCache: can not convert cachable to producer output data")
            return
        }
        mutex.withLock {
            provider.writeToCache(
                producerOutputData,
                cacheKey,
                source,
                key,
                cachable.cacheConverterType,
            )
        }
    }

    /**
     * Deletes the cache for the given [ProducerCacheTag].
     *
     * @param producerCacheTag The tag id of the producer cache.
     */
    override suspend fun deleteCache(producerCacheTag: ProducerCacheTag) {
        val provider = getProducerCacheProvider(producerCacheTag::class.java)
        mutex.withLock {
            Log.i(TAG, "deleteCache: ${producerCacheTag.name}")
            provider.deleteCache(producerCacheTag)
        }
    }

    private fun getProducerCacheProvider(clazz: Class<*>): ProducerCacheProvider =
        requireNotNull(producerCacheProviderMap.get(clazz)?.get()) {
            "No producer cache provider found for $clazz"
        }

    private companion object {
        private val TAG = "ProducerCacheManagerImpl"
    }
}
