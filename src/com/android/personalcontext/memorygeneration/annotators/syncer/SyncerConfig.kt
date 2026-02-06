/*
 * Copyright (C) 2026 The Android Open Source Project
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
package com.android.personalcontext.memorygeneration.annotators.syncer

// Wrap configs for Syncer.
data class SyncerConfig(
    val queryTimeMs: Long,
    val enableMultiRoundCalendarMg: Boolean,
    val useLegion: Boolean,
    val maxTryCountForMgFatalError: Int,
) {
    fun toDebugString(): String =
        "SyncerConfig(enableMultiRoundCalendarMg=$enableMultiRoundCalendarMg, useLegion=$useLegion)"
}

data class L1UpdateSignal(
    // True if the L1 memory needs to be updated.
    val needToUpdate: Boolean,
    // True if the updates is 2nd round MG in a multi-round MG.
    // Only valid if needToUpdate is true.
    val multiRoundMg: Boolean,
)
