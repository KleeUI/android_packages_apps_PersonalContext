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
import java.util.Objects

/** Common utility functions related to Bitmap. */
object BitmapUtils {

    /**
     * Returns a simple hash code of the bitmap.
     *
     * This function returns a simple hash code of the bitmap. It is used to calculate the hash code
     * of the bitmap in the cache key.
     *
     * @return the value of the hash code.
     */
    fun Bitmap?.simpleHashCode(): Int {
        if (this == null) {
            return -1
        }
        // Get the pixels of the top-left, top-right, bottom-left, bottom-right, and center.
        val samplePixels =
            intArrayOf(
                getPixel(0, 0),
                getPixel(width - 1, 0),
                getPixel(0, height - 1),
                getPixel(width - 1, height - 1),
                getPixel(width / 2, height / 2),
            )
        return Objects.hash(
            width,
            height,
            samplePixels[0],
            samplePixels[1],
            samplePixels[2],
            samplePixels[3],
            samplePixels[4],
        )
    }
}
