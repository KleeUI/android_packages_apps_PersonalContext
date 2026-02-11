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

package com.android.personalcontext.task.processor.memorygeneration

import android.util.Log
import com.android.personalcontext.memorygeneration.annotators.syncer.L1UpdateSignal
import com.android.personalcontext.memorygeneration.annotators.syncer.SyncerConfig
import com.android.personalcontext.storage.appsearch.documents.MemoryMetadata
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.proto.MemoryProto.AnnotationState
import com.android.personalcontext.storage.proto.MemoryProto.MemoryInfo.StateReason

object MemoryGenerationUtils {
    // Returns true if the L0 data has changed.
    // The L0 data is considered changed if the L0 data ID or hash is different.
    // Notice that the order of the L0 document is important, and the L0 data is considered changed
    // if
    // the order is different.
    fun isL0DataChanged(l0DataList: List<L0Data>, l1Metadata: MemoryMetadata?): Boolean {
        if (l1Metadata == null) {
            return true
        }
        if (l0DataList.size != l1Metadata.sourceDataIds.size) {
            return true
        }
        if (l0DataList.size != l1Metadata.sourceDataHashes.size) {
            return true
        }
        for (i in 0 until l0DataList.size) {
            if (l0DataList[i].id != l1Metadata.sourceDataIds[i]) {
                return true
            }
            if (l0DataList[i].mgHash() != l1Metadata.sourceDataHashes[i]) {
                return true
            }
        }
        return false
    }

    // Returns true if the L1 memory needs to be updated.
    fun doesL1NeedToBeUpdated(
        l0Docs: List<L0Data>,
        l1Meta: MemoryMetadata,
        syncerConfig: SyncerConfig,
    ): L1UpdateSignal {
        val queryTimeMs = syncerConfig.queryTimeMs
        val enableMultiRoundCalendarMg = syncerConfig.enableMultiRoundCalendarMg

        var multiRoundMg = false
        if (l0Docs.isEmpty()) return L1UpdateSignal(false, multiRoundMg)
        // Skip preloaded L1 memory, which is not expected to be updated.
        //        if (Constants.isPreloadWithL0(l1Meta.getSourceDataId())) {
        //            return L1UpdateSignal(false, multiRoundMg)
        //        }
        // If L0 data is changed, then L1 memory needs to be updated.
        if (isL0DataChanged(l0Docs, l1Meta)) {
            Log.i(TAG, String.format("L1 data changed: %s", l1Meta))
            return L1UpdateSignal(true, multiRoundMg)
        }
        // If the above condition triggers, rerun 1st round MG.

        // Check whether the data targets for multi-round MG.
        multiRoundMg =
            isDataValidForMultiRoundMg(l0Docs, l1Meta, queryTimeMs, enableMultiRoundCalendarMg)
        // If L1 memory is in error state with limited retry count, it needs to be updated.
        if (isMgRetryNeeded(l1Meta, syncerConfig)) {
            // If 1st MG is done, means MG failed in 2nd round MG. Rerun the 2nd round MG.
            Log.i(TAG, String.format("L1 need retry MG: %s", l1Meta))
            return L1UpdateSignal(true, multiRoundMg)
        }

        // If 1st MG is done and completed, 2st MG is not done but the data targets for multi-round
        // MG.
        // Run 2nd MG.
        if (multiRoundMg && l1Meta.annotationState == AnnotationState.ANNOTATION_COMPLETE) {
            Log.i(TAG, String.format("Multi round MG for %s", l1Meta))
            return L1UpdateSignal(true, multiRoundMg)
        }
        // Else keep the L1 memory as it is.
        return L1UpdateSignal(false, false)
    }

    private fun isDataValidForMultiRoundMg(
        l0Docs: List<L0Data>,
        l1Meta: MemoryMetadata,
        queryTimeMs: Long,
        enableMultiRoundCalendarMg: Boolean,
    ): Boolean {
        // Data is valid for multiple MG if all include:
        // - Converter MG is completed.
        // - LLM MG is not completed.
        // - Flag is enabled
        return enableMultiRoundCalendarMg &&
            l1Meta.stateReasons.contains(StateReason.STATE_REASON_CONVERTER_MG_DONE) &&
            !l1Meta.stateReasons.contains(StateReason.STATE_REASON_LLM_MG_DONE)
    }

    fun isL0DataDeletedOnly(l0DataList: List<L0Data>, l1Metadata: MemoryMetadata): Boolean {
        val idsInL0 = l0DataList.map { it.id }.toSet()
        val idsInL1 = l1Metadata.sourceDataIds.toSet()
        return idsInL0.size < idsInL1.size && idsInL1.containsAll(idsInL0)
    }

    private fun isMgRetryNeeded(
        memoryMetadata: MemoryMetadata,
        syncerConfig: SyncerConfig,
    ): Boolean =
        memoryMetadata.annotationState == AnnotationState.ANNOTATION_ERROR &&
            memoryMetadata.annotationFatalErrorCount < syncerConfig.maxTryCountForMgFatalError

    private const val TAG = "MemoryGenerationUtils"
}
