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

package com.android.personalcontext.common.cache

import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType

/**
 * The interface for cacheable session data. All the data(includes [TaskResponse] and [TaskEvent])
 * that implement this interface will be stored to the session database. One [Cacheable] can be
 * converted to/from [SessionData] by its [cacheConverterType].
 */
interface Cacheable {
    /** The type of the cache converter. */
    val cacheConverterType: CacheConverterType
}
