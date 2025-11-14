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

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.common.proto.ProducerOutputCacheProto.ProducerOutputData
import java.time.Instant

/** Entity for Producer Cache. */
@Entity(tableName = "producer_cache")
data class ProducerCacheEntity(
    @PrimaryKey var cacheKey: String,
    var cacheTag: String,
    var source: String,
    var producerOutputData: ProducerOutputData,
    var converterType: CacheConverterType,
    var cacheCreationTime: Instant,
)
