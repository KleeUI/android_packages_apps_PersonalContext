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

import com.android.personalcontext.common.utils.HashUtils

/**
 * The data class for a cache key.
 *
 * @property key The key of the cache.
 */
data class CacheKey(val key: String) {

    companion object {

        /**
         * Creates a cache key from the producer input and a list of objects.
         *
         * This function creates a cache key from the producer input and a list of objects. The
         * objects can be any type of objects, including primitive types, data classes, and protos.
         * The hashcode of each object is used to calculate the result.
         *
         * @param producerInput The producer input to the producer execution.
         * @param objects The objects to the producer execution.
         * @return the value of the cache key.
         */
        fun calculateCacheKey(producerInput: ProducerInput, objects: List<Any?>): CacheKey {
            val result = producerInput.calculateCacheKey() * 31 + HashUtils.calculateHash(objects)
            return CacheKey(result.toString())
        }

        /**
         * Creates a cache key from the producer input.
         *
         * This function creates a cache key from the producer input. It is used when no additional
         * objects are needed to calculate the cache key.
         *
         * @param producerInput The producer input to the producer execution.
         * @return the value of the cache key.
         */
        fun calculateCacheKey(producerInput: ProducerInput): CacheKey {
            return calculateCacheKey(producerInput, emptyList())
        }
    }
}
