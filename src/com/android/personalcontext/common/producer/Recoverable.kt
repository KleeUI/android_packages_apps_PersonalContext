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

/** The interface for the producer that can recover output from cache. */
interface Recoverable {

    /**
     * Generates the key of the stored cache.
     *
     * Given the input, provides the key of the cache output. The key should include all the
     * information that is used to generate the output, including the ProducerInput, the version of
     * the model used, the flags, the version of the producer, etc.
     *
     * @param input The input to the producer execution.
     * @return A [CacheKey] that contains the key.
     */
    suspend fun generateCacheKey(input: ProducerInput): CacheKey?

    /**
     * Tries to recover the [ProducerOutput] from the cache.
     *
     * This function tries to recover the [ProducerOutput] from the cache. Returns
     * [NullProducerOutput] if fails to recover. This is the default implementation. Producers have
     * the ability to override this function if they have special logic to recover the output.
     *
     * @param input The input to the producer execution.
     * @param cacheKey The cache key of the input provided by generateCacheKey().
     * @param producerCacheManager The Producer cache manager to read the cache.
     * @return The recovered [ProducerOutput] from the storage. [NullProducerOutput] if fails to
     *   recover.
     */
    suspend fun tryToRecoverOutputFromCache(
        input: ProducerInput,
        cacheKey: CacheKey,
        producerCacheManager: ProducerCacheManager,
    ): ProducerOutput {
        // Finds the serialized output with the same cache key and deserializes it. Returns
        // NullProducerOutput if no output is found.
        val cachedData = producerCacheManager.readFromCache(cacheKey) as? ProducerOutput
        if (cachedData != null) {
            return cachedData
        } else {
            return NullProducerOutput()
        }
    }
}
