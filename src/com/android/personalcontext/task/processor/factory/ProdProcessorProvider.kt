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

package com.android.personalcontext.task.processor.factory

import android.util.Log
import com.android.personalcontext.common.config.ConfigProvider
import com.android.personalcontext.common.processor.Processor
import com.android.personalcontext.common.processor.ProcessorType as IProcessorType
import com.android.personalcontext.common.task.TaskRequest
import com.android.personalcontext.common.utils.MemoryGenerationSanitizer
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.search.magicrecall.MagicRecallRetrievalFlow
import com.android.personalcontext.shared.PreloadModelsRequestsProvider
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationProcessor
import com.android.personalcontext.task.processor.chatintentclassification.ChatIntentClassificationRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsProcessor
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest.MagicActionsE2ETaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest.MagicActionsTokenIntentTaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTaskRequest.MagicActionsTokenParamsTaskRequest
import com.android.personalcontext.task.processor.magicactions.MagicActionsTokenIntentProcessor
import com.android.personalcontext.task.processor.magicactions.MagicActionsTokenParamsProcessor
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallProcessor
import com.android.personalcontext.task.processor.magicrecall.ChatMagicRecallTaskRequest
import com.android.personalcontext.task.processor.memorygeneration.AceDocumentConverterImpl
import com.android.personalcontext.task.processor.memorygeneration.ConverterMemoryGenerationProcessor
import com.android.personalcontext.task.processor.memorygeneration.ConverterMemoryGenerationTaskRequest
import com.android.personalcontext.task.processor.memorygeneration.GenericMemoryGenerationProcessor
import com.android.personalcontext.task.processor.memorygeneration.GenericMemoryGenerationTaskRequest
import javax.inject.Inject
import javax.inject.Singleton

/** The production provider of [Processor]s. */
@Singleton
class ProdProcessorProvider
@Inject
internal constructor(
    private val documentIdGenerator: UuidGenerator<String>,
    private val timeSource: TimeSource,
    private val configProvider: ConfigProvider,
    private val preloadModelsRequestsProvider: PreloadModelsRequestsProvider,
    private val magicRecallRetrievalFlow: MagicRecallRetrievalFlow,
    private val memoryGenerationSanitizer: MemoryGenerationSanitizer,
    private val aceDocumentConverterImpl: AceDocumentConverterImpl,
) {

    private val chatMagicRecallProcessor: ChatMagicRecallProcessor by lazy {
        ChatMagicRecallProcessor(
            timeSource,
            preloadModelsRequestsProvider,
            magicRecallRetrievalFlow,
        )
    }

    private val chatIntentClassificationProcessor: ChatIntentClassificationProcessor by lazy {
        ChatIntentClassificationProcessor()
    }

    private val magicActionsProcessor: MagicActionsProcessor by lazy {
        MagicActionsProcessor(preloadModelsRequestsProvider)
    }

    private val magicActionsTokenIntentProcessor: MagicActionsTokenIntentProcessor by lazy {
        MagicActionsTokenIntentProcessor()
    }
    private val magicActionsTokenParamsProcessor: MagicActionsTokenParamsProcessor by lazy {
        MagicActionsTokenParamsProcessor(preloadModelsRequestsProvider)
    }

    private val converterMemoryGenerationProcessor: ConverterMemoryGenerationProcessor by lazy {
        ConverterMemoryGenerationProcessor(
            documentIdGenerator,
            timeSource,
            memoryGenerationSanitizer,
            MemoryGenerationConfig(),
            aceDocumentConverterImpl,
        )
    }

    private val genericMemoryGenerationProcessor: GenericMemoryGenerationProcessor by lazy {
        GenericMemoryGenerationProcessor(
            documentIdGenerator,
            timeSource,
            MemoryGenerationConfig(),
            aceDocumentConverterImpl,
        )
    }

    fun getProcessor(taskRequest: TaskRequest): Pair<IProcessorType, Processor>? {
        return when (taskRequest) {
            is ChatMagicRecallTaskRequest ->
                ProcessorType.CHAT_MAGIC_RECALL to chatMagicRecallProcessor
            is ChatIntentClassificationRequest ->
                ProcessorType.CHAT_INTENT_CLASSIFICATION to chatIntentClassificationProcessor
            is MagicActionsE2ETaskRequest -> ProcessorType.MAGIC_ACTIONS to magicActionsProcessor
            is MagicActionsTokenIntentTaskRequest ->
                ProcessorType.MAGIC_ACTIONS_TOKEN_INTENT to magicActionsTokenIntentProcessor
            is MagicActionsTokenParamsTaskRequest ->
                ProcessorType.MAGIC_ACTIONS_TOKEN_PARAMS to magicActionsTokenParamsProcessor
            is ConverterMemoryGenerationTaskRequest ->
                ProcessorType.CONVERTER_MEMORY_GENERATION to converterMemoryGenerationProcessor
            is GenericMemoryGenerationTaskRequest ->
                ProcessorType.GENERIC_MEMORY_GENERATION to genericMemoryGenerationProcessor
            else -> {
                Log.e(TAG, "No suitable processor found for: $taskRequest")
                null
            }
        }
    }

    companion object {
        private const val TAG = "ProdProcessorProvider"
    }
}
