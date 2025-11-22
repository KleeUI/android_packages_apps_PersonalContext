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

package com.android.personalcontext.common.utils

import com.android.personalcontext.common.proto.DataSourceProto.DataSource as DataSourceProto
import com.android.personalcontext.storage.config.DataSource
import kotlin.reflect.KClass

fun dataSourceEnumToProto(dataSource: DataSource): DataSourceProto {
    return when (dataSource) {
        DataSource.FOUNDATIONAL -> DataSourceProto.DATA_SOURCE_FOUNDATIONAL
        else -> DataSourceProto.DATA_SOURCE_UNKNOWN
    }
}

fun dataSourceProtoToEnum(dataSourceProto: DataSourceProto): DataSource {
    return when (dataSourceProto) {
        DataSourceProto.DATA_SOURCE_FOUNDATIONAL -> DataSource.FOUNDATIONAL
        else -> DataSource.UNKNOWN
    }
}

/**
 * Defines a mapping from [KClass] of [Enum] to another [KClass] of [Enum].
 *
 * @property from the [KClass] of the source [Enum]
 * @property to the [KClass] of the target [Enum]
 * @property prefixMapping defines a list of [Mapping.PrefixMapping]
 * @constructor
 */
class Mapping<F : Enum<F>, T : Enum<T>>(
    val from: KClass<F>,
    val to: KClass<T>,
    vararg val prefixMapping: PrefixMapping,
) {
    /**
     * Defines a prefix mapping from a source [Enum] to a target [Enum].
     *
     * @property from the prefix of the source [Enum]
     * @property to the prefix of the target [Enum]
     */
    data class PrefixMapping(val from: String, val to: String)
}

/**
 * An abstract class that converts an [Enum] to another [Enum].
 *
 * @param T the type of the target [Enum]
 * @param F the type of the source [Enum]
 * @property defaultValue the default value of the target [Enum]
 * @property mapping the mapping from the source [Enum] to the target [Enum]
 * @constructor
 */
abstract class EnumConverter<F : Enum<F>, T : Enum<T>>(
    private val defaultValue: T,
    private val mapping: Mapping<F, T>,
) {
    private val toEnumMap: Map<String, T> by lazy {
        mapping.to.java.enumConstants.associateBy { it.name }
    }

    /**
     * Converts a source [Enum] to a target [Enum].
     *
     * @param from the source [Enum]
     * @return the target [Enum]
     */
    fun apply(from: F): T {
        for (prefixMapping in mapping.prefixMapping) {
            if (from.name.startsWith(prefixMapping.from)) {
                val toName = from.name.replaceFirst(prefixMapping.from, prefixMapping.to)
                if (toEnumMap.containsKey(toName)) {
                    return toEnumMap[toName]!!
                }
            }
        }
        return defaultValue
    }
}
