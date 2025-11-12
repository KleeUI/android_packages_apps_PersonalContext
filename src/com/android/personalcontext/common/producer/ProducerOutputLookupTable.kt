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

import com.android.personalcontext.common.proto.ProducerOutputCacheProto.ProducerOutputEntry

/**
 * The lookup table that contains cached producer output entries.
 *
 * @property keys The set of keys that are stored in the lookup table.
 */
class ProducerOutputLookupTable(private val byKey: Map<String, ProducerOutputEntry>) {

    suspend fun containsKey(cacheKey: String): Boolean {
        return byKey.containsKey(cacheKey)
    }

    suspend fun get(cacheKey: String): ProducerOutputEntry? {
        return byKey[cacheKey]
    }
}
