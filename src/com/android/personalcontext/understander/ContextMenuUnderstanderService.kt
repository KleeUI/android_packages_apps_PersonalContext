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

import android.service.personalcontext.hint.HintFilter
import android.service.personalcontext.hint.HintFilter.FILTER_TYPE_REQUIRED
import android.service.personalcontext.hint.PublishedContextHint
import android.service.personalcontext.hint.TextClassificationHint
import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.understander.ContextUnderstanderService
import android.util.Log
import com.android.personalcontext.PersonalContextApplication
import com.android.personalcontext.contextmenu.proto.ContextMenuSuggestionRequest
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.requesthandler.ContextMenuRequestHandler
import com.android.personalcontext.understander.helper.InsightCollectionUtils.toInsightCollectionOrNull
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking

class ContextMenuUnderstanderService : ContextUnderstanderService() {

    @Inject lateinit var contextMenuHandler: ContextMenuRequestHandler
    @Inject @BackgroundExecutor lateinit var bgExecutor: Executor

    override fun onCreate() {
        super.onCreate()
        (application as PersonalContextApplication).applicationComponent.inject(this)
        setExecutor(bgExecutor)
    }

    override fun onUnderstand(hints: List<PublishedContextHint>): List<ContextInsight> {
        Log.i(TAG, "ContextMenu onUnderstand: ${hints.size}")

        return runBlocking {
            val deferredOutputInsights: MutableList<Deferred<List<ContextInsight>>> =
                mutableListOf()
            for (hint in hints) {
                val textClassificationHint = hint.contextHint as TextClassificationHint
                val request = textClassificationHint.textClassificationRequest
                Log.i(TAG, "onUnderstand: context menu request: $request")

                val contextMenuRequestBuilder = ContextMenuSuggestionRequest.newBuilder()
                contextMenuRequestBuilder.text = request.text.toString()
                contextMenuRequestBuilder.packageName = request.callingPackageName ?: ""
                contextMenuRequestBuilder.startIndex = request.startIndex
                contextMenuRequestBuilder.endIndex = request.endIndex

                val deferredContextMenuSuggestionResponse: Deferred<List<ContextInsight>> = async {
                    contextMenuHandler
                        .handleRequest(request = contextMenuRequestBuilder.build())
                        .magicActionSuggestion
                        ?.flatMap {
                            it.toActionableInsights(this@ContextMenuUnderstanderService, hint)
                        } ?: emptyList()
                }
                deferredOutputInsights.add(deferredContextMenuSuggestionResponse)
            }

            val outputInsights: List<ContextInsight> = deferredOutputInsights.awaitAll().flatten()
            Log.i(TAG, "Posting insights to understood: $outputInsights")
            val insightCollection = outputInsights.toInsightCollectionOrNull()
            return@runBlocking listOfNotNull(insightCollection)
        }
    }

    override fun onInitializeFilter(): HintFilter {
        return HintFilter.Builder()
            .addHintType(TextClassificationHint::class.java, FILTER_TYPE_REQUIRED)
            .build()
    }

    private companion object {
        const val TAG = "ContextMenuUnderstanderService"
    }
}
