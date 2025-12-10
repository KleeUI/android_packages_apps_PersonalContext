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

package com.android.personalcontext.common.rag.agent.retrieve

import kotlin.reflect.KClass

/**
 * A type-safe, heterogeneous key for storing and retrieving values from the AttributeStore. The
 * type of the value is encoded in the key itself.
 */
data class AttributeKey<T : Any>(val name: String, val type: KClass<T>) {
    companion object {
        inline fun <reified V : Any> create(name: String) = AttributeKey(name, V::class)
    }
}

/**
 * A type-safe entry in the [AttributeStore], consisting of an [AttributeKey] and its associated
 * value.
 */
data class AttributeEntry<T : Any>(val key: AttributeKey<T>, val value: T)

/**
 * A type-safe container for storing attributes. It's like a Map<String, Any> but provides
 * compile-time safety for getting and setting values.
 */
class AttributeStore(initialEntries: List<AttributeEntry<*>> = emptyList()) {
    private val attributes: MutableMap<AttributeKey<*>, Any> =
        initialEntries.associate { it.key to it.value }.toMutableMap()

    /** Sets a value in the store using a type-safe key. */
    operator fun <T : Any> set(key: AttributeKey<T>, value: T) {
        attributes[key] = value
    }

    /**
     * Gets a value from the store using a type-safe key. Returns null if the key is not present.
     */
    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> get(key: AttributeKey<T>): T? {
        return attributes[key] as? T
    }

    /**
     * Puts all the given entries into the store, overwriting existing values if the keys are
     * already present.
     */
    fun putAll(entries: List<AttributeEntry<*>>) {
        for (entry in entries) {
            attributes[entry.key] = entry.value
        }
    }

    /** Creates a copy of the store. */
    fun copy(): AttributeStore {
        val source = this
        return AttributeStore().apply { attributes.putAll(source.attributes) }
    }

    /**
     * Merges the attributes from the other store into this one. If there are same keys, the value
     * will be overwritten by the other.
     */
    fun merge(other: AttributeStore): AttributeStore =
        copy().apply { attributes.putAll(other.attributes) }

    /** Creates a copy of the store with the given attribute set. */
    fun <T : Any> with(key: AttributeKey<T>, value: T) = copy().apply { set(key, value) }

    /** Returns an unmodifiable map of the attributes currently in the store. */
    fun getAttributes(): Map<AttributeKey<*>, Any> = attributes
}
