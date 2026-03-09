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

package com.android.personalcontext.understander.helper

import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.insight.InsightCollection

object InsightCollectionUtils {

    /**
     * Wraps a non-empty list of insights into a successful InsightCollection result, or returns a
     * failure result.
     */
    fun List<ContextInsight>.toInsightCollection(): Result<InsightCollection> = runCatching {
        toInsightCollectionOrNull()!!
    }

    /** Wraps a non-empty list of insights into an InsightCollection, or returns null. */
    fun List<ContextInsight>.toInsightCollectionOrNull(): InsightCollection? =
        if (isEmpty()) null else InsightCollection.Builder(this).build()

    /** Wraps a non-empty list of insights into an InsightCollection, or returns [default]. */
    fun List<ContextInsight>.toInsightCollectionOrElse(
        default: () -> ContextInsight
    ): ContextInsight = if (isEmpty()) default() else InsightCollection.Builder(this).build()
}
