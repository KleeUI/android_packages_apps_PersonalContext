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

package com.android.personalcontext.shared

import android.util.Log
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType

/** Utility functions for proto messages. */
object ProtoUtils {
    private const val TAG = "ProtoUtils"

    fun List<String>.toActionTypes(): List<ActionType> =
        this.mapNotNull {
            try {
                ActionType.valueOf(it)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Invalid action type: $it")
                null
            } catch (e: NullPointerException) {
                Log.w(TAG, "Empty action type: $it")
                null
            }
        }
}
