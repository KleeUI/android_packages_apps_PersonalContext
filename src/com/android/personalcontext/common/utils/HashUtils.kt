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

import android.graphics.Bitmap
import com.android.personalcontext.common.utils.BitmapUtils.simpleHashCode

/** Helper functions related to hash */
object HashUtils {
    /**
     * Calculates the hash code of a list of objects.
     *
     * @param objects The list of objects to calculate the hash code.
     * @return the value of the hash code.
     */
    fun calculateListHash(objects: List<Any?>): Int {
        var result = 0
        for (obj in objects) {
            val objHashCode = calculateHash(obj)
            result = 31 * result + objHashCode
        }
        return result
    }

    /**
     * Calculates the hash code of an object. The object must NOT contains circle reference.
     *
     * @param obj The object to calculate the hash code.
     * @return the value of the hash code.
     */
    fun calculateHash(obj: Any?): Int {
        return when (obj) {
            null -> 0
            is List<*> -> calculateListHash(obj)
            is Enum<*> -> obj.name.hashCode()
            is Bitmap -> obj.simpleHashCode()
            is ByteArray -> obj.contentHashCode()
            else -> obj.hashCode()
        }
    }
}
