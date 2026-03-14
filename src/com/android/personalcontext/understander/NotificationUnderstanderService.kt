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

package com.android.personalcontext.understander

import android.service.personalcontext.hint.HintFilter
import android.service.personalcontext.hint.HintFilter.FILTER_TYPE_REQUIRED
import android.service.personalcontext.hint.NotificationEvent.NotificationEnqueuedEvent
import android.service.personalcontext.hint.NotificationHint
import android.service.personalcontext.hint.PublishedContextHint
import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.understander.ContextUnderstanderService
import android.util.Log
import com.android.personalcontext.PersonalContextApplication
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.notification.proto.NotificationSuggestionRequest
import com.android.personalcontext.requesthandler.NotificationRequestHandler
import com.android.personalcontext.requesthandler.NotificationRequestHandler.NotificationSuggestionResponse
import com.android.personalcontext.understander.helper.InsightCollectionUtils.toInsightCollectionOrNull
import com.android.personalcontext.understander.helper.toChatNotificationMessages
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking

class NotificationUnderstanderService : ContextUnderstanderService() {

    @Inject lateinit var notificationHandler: NotificationRequestHandler
    @Inject @BackgroundExecutor lateinit var bgExecutor: Executor

    override fun onCreate() {
        super.onCreate()
        (application as PersonalContextApplication).applicationComponent.inject(this)
        setExecutor(bgExecutor)
    }

    override fun onInitializeFilter(): HintFilter {
        return HintFilter.Builder()
            .addHintType(NotificationHint::class.java, FILTER_TYPE_REQUIRED)
            .build()
    }

    override fun onUnderstand(hints: List<PublishedContextHint>): List<ContextInsight> {
        Log.i(TAG, "Notification onUnderstand: ${hints.size}")

        return runBlocking {
            val deferredOutputInsights: MutableList<Deferred<List<ContextInsight>>> =
                mutableListOf<Deferred<List<ContextInsight>>>()
            val hint = hints.firstOrNull()
            if (hint == null) {
                Log.e(TAG, "Empty hints")
                return@runBlocking emptyList()
            }
            val notificationHint = hint.contextHint as NotificationHint
            val event = notificationHint.notificationEvent
            if (event !is NotificationEnqueuedEvent) {
                Log.i(TAG, "Unsupported event type")
                return@runBlocking emptyList()
            }

            val sbn = event.statusBarNotification
            val chatNotificationMessages =
                runCatching { sbn.toChatNotificationMessages() }
                    .getOrElse {
                        Log.w(
                            TAG,
                            "Failed to convert SBN to ChatNotificationMessages due to: ${it.message}",
                        )
                        return@runBlocking emptyList()
                    }
            Log.i(TAG, "chatNotificationMessages=$chatNotificationMessages")

            val notificationSuggestionRequest =
                NotificationSuggestionRequest.newBuilder()
                    .setChatNotificationMessages(chatNotificationMessages)
                    .build()
            val deferredNotificationSuggestionResponse: Deferred<List<ContextInsight>> = async {
                notificationHandler
                    .handleRequest(notificationSuggestionRequest)
                    .toContextInsights(hint)
            }
            deferredOutputInsights.add(deferredNotificationSuggestionResponse)

            val outputInsights: List<ContextInsight> = deferredOutputInsights.awaitAll().flatten()
            Log.i(TAG, "Posting ${outputInsights.size} insights: $outputInsights")
            val insightCollection = outputInsights.toInsightCollectionOrNull()
            return@runBlocking listOfNotNull(insightCollection)
        }
    }

    fun NotificationSuggestionResponse.toContextInsights(
        hint: PublishedContextHint
    ): List<ContextInsight> {
        val magicRecallInsights: List<ContextInsight> =
            magicRecallSuggestion?.map { it.toDisplayInsights(hint) }?.flatten() ?: emptyList()
        val magicActionInsights: List<ContextInsight> =
            magicActionSuggestion
                ?.map { it.toActionableInsights(this@NotificationUnderstanderService, hint) }
                ?.flatten() ?: emptyList()
        return magicRecallInsights + magicActionInsights
    }

    private companion object {
        const val TAG = "NotificationUnderstanderService"
    }
}
