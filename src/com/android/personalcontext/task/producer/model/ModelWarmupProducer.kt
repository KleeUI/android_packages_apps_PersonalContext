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

import android.util.Log
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.model.service.proto.ModelRequestProto.LoadModelsRequest
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject
import javax.inject.Singleton

/** A model producer that warms up the model. */
@Singleton
class ModelWarmupProducer @Inject internal constructor(private val modelService: OsiModelService) :
    Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val modelWarmupProducerInput = TaskUtils.cast<ModelWarmupProducerInput>(input)
        try {
            modelService.warmupModels(modelWarmupProducerInput.request)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to warmup models", e)
            return NullProducerOutput(errorCode = ProducerErrorCode.FAILED)
        }
        return ModelWarmupProducerOutput()
    }

    private companion object {
        private val TAG = "ModelWarmupProducer"
    }
}

/**
 * Input for [ModelWarmupProducer].
 *
 * Elements in the list of requests will be warmed up in parallel. Models in the same request will
 * be warmed up in series.
 */
data class ModelWarmupProducerInput(val request: LoadModelsRequest) : LoggableProducerInput

data class ModelWarmupProducerOutput(override val errorCode: IProducerErrorCode? = null) :
    LoggableProducerOutput {
    override fun producerType(): IProducerType = ProducerType.MODEL_WARMUP
}
