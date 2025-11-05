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
package com.android.personalcontext

import android.service.personalcontext.hint.ContextHint
import android.service.personalcontext.hint.TextClassificationHint
import android.service.personalcontext.insight.ActionableInsight
import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.insight.InsightDisplayDetails
import android.service.personalcontext.understander.ContextUnderstanderService
import android.util.Log
import android.view.textclassifier.TextClassifier

class TextClassifierUnderstanderService : ContextUnderstanderService() {

    override fun onUnderstand(hints: List<ContextHint>) {
        Log.i(TAG, "onUnderstand: ${hints.size}")

        val outputInsights = mutableListOf<ContextInsight>()

        for (hint in hints) {
            when (hint) {
                is TextClassificationHint -> {
                    val textClassifier = getSystemService(TextClassifier::class.java)
                    val classification = textClassifier.classifyText(hint.textClassificationRequest)
                    val remoteAction = classification.actions[0]
                    val insight =
                        ActionableInsight.Builder(
                                // TODO(b/452495502): Replace with RemoteAction once
                                // ActionableInsight is ready
                                remoteAction.actionIntent.intent,
                                InsightDisplayDetails.Builder(remoteAction.title)
                                    .setContentDescription(remoteAction.contentDescription)
                                    .build(),
                            )
                            .build()
                    outputInsights.add(insight)
                }
            }
        }

        Log.i(TAG, "Posting insights to understood")
        understood(outputInsights)
    }

    private companion object {
        const val TAG = "TextClassifierUnderstanderService"
    }
}
