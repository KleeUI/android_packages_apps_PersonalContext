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

package com.android.personalcontext.task.cache

import android.content.Context
import com.android.personalcontext.common.cache.CacheConverter
import com.android.personalcontext.common.cache.CacheConverterProvider
import com.android.personalcontext.common.cache.proto.CacheConverterTypeProto.CacheConverterType
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationResponseCacheConverter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The PSI implementation of [CacheConverterProvider]. */
class CacheConverterProviderImpl
@Inject
internal constructor(@ApplicationContext private val appContext: Context) : CacheConverterProvider {

    override fun getCacheConverter(cacheConverterType: CacheConverterType): CacheConverter? =
        converterMap[cacheConverterType]

    private companion object {
        val converterMap: Map<CacheConverterType, CacheConverter> =
            mapOf(
                // PSI Cache Converters
                CacheConverterType.TYPE_CHAT_INTENT_CLASSIFICATION_RESPONSE to
                    ChatIntentClassificationResponseCacheConverter()
            )
    }
}
