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

package com.android.personalcontext.model.inference.actionclassifier

import com.android.personalcontext.aicore.contextclassification.Classification

object PostprocessUtils {

    private const val UNSAFE_CLASSIFICATION_LABEL = "Unsafe"

    // For action classifier safety aware model, return only unsafe tuple if "Unsafe" with score > 0
    // is found.
    internal fun postprocessClassficationResultWithUnsafeClassificationChecked(
        classifications: List<Classification>
    ): List<Classification> {
        val unsafeClassification =
            classifications.find { it.label == UNSAFE_CLASSIFICATION_LABEL && it.score > 0 }

        return if (unsafeClassification != null) {
            // If "Unsafe" with score > 0 is found, return only unsafe tuple
            listOf(unsafeClassification)
        } else {
            classifications
        }
    }
}
