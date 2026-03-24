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

package com.android.personalcontext.task.producer.model

import com.android.personalcontext.common.producer.Producer
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoMap
import dagger.multibindings.LazyClassKey

@Module
interface ProducerModule {

    @Binds
    @IntoMap
    @LazyClassKey(IntentClassificationProducerInput::class)
    fun bindIntentClassificationProducer(
        intentClassificationProducer: IntentClassificationProducer
    ): Producer

    @Binds
    @IntoMap
    @LazyClassKey(IntentQueryGenerationProducerInput::class)
    fun bindIntentQueryGenerationProducer(
        intentQueryGenerationProducer: IntentQueryGenerationProducer
    ): Producer

    @Binds
    @IntoMap
    @LazyClassKey(IntentKeywordExtractionProducerInputWrapper::class)
    fun bindIntentKeywordExtractionProducer(
        intentKeywordExtractionProducer: IntentKeywordExtractionProducer
    ): Producer

    @Binds
    @IntoMap
    @LazyClassKey(ActionClassificationProducerInput::class)
    fun bindActionClassificationProducer(
        actionClassificationProducer: ActionClassificationProducer
    ): Producer

    @Binds
    @IntoMap
    @LazyClassKey(ModelWarmupProducerInput::class)
    fun bindModelWarmupProducer(modelWarmupProducer: ModelWarmupProducer): Producer

    @Binds
    @IntoMap
    @LazyClassKey(ActionParamExtractionProducerInput::class)
    fun bindActionParamExtractorProducer(
        actionParamExtractorProducer: ActionParamExtractionProducer
    ): Producer

    @Binds
    @IntoMap
    @LazyClassKey(TextClassifierProducerInput::class)
    fun bindsTextClassifierProducer(textClassifierProducer: TextClassifierProducer): Producer

    @Binds
    @IntoMap
    @LazyClassKey(ActionParsingProducerInput::class)
    fun bindActionParsingProducer(actionParamExtractorProducer: ActionParsingProducer): Producer

    @Binds
    @IntoMap
    @LazyClassKey(GenericMemoryGenerationProducerInput::class)
    fun bindMemoryGenerationProducer(
        memoryGenerationProducer: GenericMemoryGenerationProducer
    ): Producer
}
