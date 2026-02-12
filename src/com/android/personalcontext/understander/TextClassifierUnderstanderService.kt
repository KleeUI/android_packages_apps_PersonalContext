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

package com.android.personalcontext.understander

import android.app.PendingIntent
import android.app.RemoteAction
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.personalcontext.hint.ContextHintWithSignature
import android.service.personalcontext.hint.HintFilter
import android.service.personalcontext.hint.HintFilter.FILTER_TYPE_REQUIRED
import android.service.personalcontext.hint.TextClassificationHint
import android.service.personalcontext.insight.ActionableInsight
import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.insight.InsightActionDetails
import android.service.personalcontext.insight.InsightDisplayDetails
import android.service.personalcontext.understander.ContextUnderstanderService
import android.util.Log
import com.android.personalcontext.PersonalContextBaseApplication

class TextClassifierUnderstanderService : ContextUnderstanderService() {

    override fun onCreate() {
        super.onCreate()
        (application as PersonalContextBaseApplication).applicationComponent.inject(this)
    }

    /**
     * Reference implementation of TextClassifier understander service.
     *
     * This example creates a context menu item that simply echoes the selected text.
     *
     * TextClassifierService uses the [android.app.RemoteAction]s in
     * [android.view.textclassifier.TextClassification] for rendering so the
     * [android.service.personalcontext.insight.InsightDisplayDetails] is a placeholder.
     */
    override fun onUnderstand(hints: List<ContextHintWithSignature>) {
        Log.i(TAG, "onUnderstand: ${hints.size}")

        val outputInsights = mutableListOf<ContextInsight>()

        for (hint in hints) {
            when (val contextHint = hint.contextHint) {
                is TextClassificationHint -> {
                    val textClassificationRequest = contextHint.textClassificationRequest
                    val echoTitle =
                        textClassificationRequest.text.substring(
                            textClassificationRequest.startIndex,
                            textClassificationRequest.endIndex,
                        )
                    val remoteAction =
                        RemoteAction(
                            Icon.createWithResource(baseContext, applicationInfo.icon),
                            echoTitle,
                            "$echoTitle description",
                            PendingIntent.getActivity(
                                baseContext,
                                0,
                                Intent(Intent.ACTION_MAIN).setPackage(baseContext.packageName),
                                PendingIntent.FLAG_IMMUTABLE,
                            ),
                        )
                    val actionDetails =
                        InsightActionDetails.Builder().setRemoteAction(remoteAction).build()
                    // TextClassifier uses the information inside RemoteAction so DisplayDetails
                    // will be ignored.
                    val displayDetails = InsightDisplayDetails.Builder("").build()
                    val insight =
                        ActionableInsight.Builder(actionDetails, displayDetails)
                            .addOriginHint(hint)
                            .build()
                    outputInsights.add(insight)
                }
            }
        }

        Log.i(TAG, "Posting ${outputInsights.size} insights to understood")
        for (outputInsight in outputInsights) {
            understood(outputInsight)
        }
    }

    override fun onInitializeFilter(): HintFilter {
        return HintFilter.Builder()
            .addHintType(TextClassificationHint::class.java, FILTER_TYPE_REQUIRED)
            .build()
    }

    private companion object {
        const val TAG = "TcUnderstanderService"
    }
}
