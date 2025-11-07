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
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as ProducerTypeInterface
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationRequest
import com.android.personalcontext.model.proto.IntentClassificationProto.IntentClassificationResponse
import com.android.personalcontext.model.proto.common.ClassificationProto.Classification
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject
import javax.inject.Singleton

/** A model producer that runs the intent classification model. */
@Singleton
class IntentClassificationProducer @Inject internal constructor() : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {

        val intentClassificationProducerInput =
            TaskUtils.cast<IntentClassificationProducerInput>(input)

        // TODO: implement inference
        try {
            Thread.sleep(3000)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        Log.i(TAG, "execute $intentClassificationProducerInput")

        return IntentClassificationProducerOutput(ALWAYS_POSITIVE_INTENTION_OUTPUT)
    }

    companion object {
        private val TAG = "IntentClassificationProducer"

        val ALWAYS_POSITIVE_INTENTION_OUTPUT: IntentClassificationResponse =
            IntentClassificationResponse.newBuilder()
                .addAllIntentClasses(
                    listOf(
                        Classification.newBuilder()
                            .setClassLabel(IntentClassificationLabel.HAS_INTENTION_ACTION.label)
                            .setLogitScore(1.0f)
                            .build(),
                        Classification.newBuilder()
                            .setClassLabel(IntentClassificationLabel.HAS_INTENTION_RECALL.label)
                            .setLogitScore(1.0f)
                            .build(),
                    )
                )
                .build()
    }
}

enum class IntentClassificationLabel(val label: String) {
    // The strings are from the label map of the model.
    HAS_INTENTION_ACTION("has_intention_action"),
    HAS_INTENTION_RECALL("has_intention_query"),
    IS_UNSAFE("is_unsafe"),
}

data class IntentClassificationProducerInput(val request: IntentClassificationRequest) :
    LoggableProducerInput

data class IntentClassificationProducerOutput(
    val response: IntentClassificationResponse,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun producerType(): ProducerTypeInterface = ProducerType.INTENT_CLASSIFICATION
}
