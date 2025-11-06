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

package com.android.personalcontext.task.processor.magicrecall

import com.android.personalcontext.shared.proto.ChatDataProto.ChatMessages
import com.android.personalcontext.task.LoggableTaskRequest

/**
 * Request for Chat Magic Recall Task.
 *
 * @property chatMessages the list of chat messages from the conversation.
 * @property requestTimeMs the time when the request is sent.
 * @property acceptableLatencyInMs the acceptable latency in milliseconds for the surface triggering
 *   magic recall, which varies case by case. Default value is Long.MAX_VALUE, which means the
 *   triggering surface doesn't have any hard latency requirement.
 * @property detectedLanguage the language detected from the chat messages.
 */
data class ChatMagicRecallTaskRequest(
    val chatMessages: ChatMessages,
    val requestTimeMs: Long,
    val acceptableLatencyInMs: Long = Long.MAX_VALUE,
    val detectedLanguage: String,
) : LoggableTaskRequest {
    override fun isLoggedInEvaluation(): Boolean = true
}
