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

import android.app.Application
import com.android.personalcontext.requesthandler.MagicActionHandler
import com.android.personalcontext.requesthandler.MagicRecallHandler
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessage
import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp(Application::class)
public class PersonalContextApplication : Hilt_PersonalContextApplication() {

    @Inject lateinit var magicRecallHandler: MagicRecallHandler

    @Inject lateinit var magicActionHandler: MagicActionHandler

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()

        applicationScope.launch {
            magicRecallHandler.handleRequest(buildSampleMRChatMessages())
            magicActionHandler.handleRequest(buildSampleMAChatMessages())
        }
    }

    private fun buildSampleMRChatMessages(): ChatMessages {
        val chatMessagesList: List<ChatMessage> =
            listOf(
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "Hey!!"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "Christoph"
                        isOutgoingMessage = false
                        text = "what's up?"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "I need to ask your dad for a referral, mind sharing his email?"
                    }
                    .build(),
            )
        return ChatMessages.newBuilder().apply { addAllChatMessages(chatMessagesList) }.build()
    }

    private fun buildSampleMAChatMessages(): ChatMessages {
        val chatMessagesList: List<ChatMessage> =
            listOf(
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "Hey!!"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "Love to see ya today I'm at work but could do lunch?"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "Christoph"
                        isOutgoingMessage = false
                        text = "Sure thing! Name your time and place"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "Christoph"
                        isOutgoingMessage = false
                        text = "I think it's just gonna be you and me"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "Okay! How about noon at Asian bistro?"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "It's near Panera bread"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "User"
                        isOutgoingMessage = true
                        text = "At noon?"
                    }
                    .build(),
                ChatMessage.newBuilder()
                    .apply {
                        authorName = "Christoph"
                        isOutgoingMessage = false
                        text = "Sounds good see you there"
                    }
                    .build(),
            )
        return ChatMessages.newBuilder().apply { addAllChatMessages(chatMessagesList) }.build()
    }
}
