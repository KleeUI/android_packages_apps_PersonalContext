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

package com.android.personalcontext.task.producer.memorygeneration

import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType as IProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.common.utils.MgResultData
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.shared.ProducerType
import com.android.personalcontext.storage.l0data.ContactL0Data
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.task.LoggableProducerInput
import com.android.personalcontext.task.LoggableProducerOutput
import javax.inject.Inject

/** A producer that converts L0 data to L1 Memory for L0 data fits into simple converter. */
class GenericConverterProducer
@Inject
internal constructor(private val contactConverter: ContactConverter) : Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val producerInput = TaskUtils.cast<GenericConverterProducerInput>(input)
        val l0DataList = producerInput.l0DataList
        if (l0DataList.isEmpty()) {
            return NullProducerOutput(
                message = "l0DataList is empty.",
                errorCode = ProducerErrorCode.FAILED,
            )
        }
        val firstL0Data = l0DataList.first()
        val result: MgConverterOutput? =
            if (firstL0Data is ContactL0Data) contactConverter.convert(firstL0Data) else null
        return if (result == null) {
            NullProducerOutput(
                message = "Unsupported L0 type for converter MG: $firstL0Data",
                errorCode = ProducerErrorCode.FAILED,
            )
        } else if (result.errorCode != null) {
            NullProducerOutput(errorCode = result.errorCode)
        } else {
            GenericConverterProducerOutput(mgResultData = result.mgResultData)
        }
    }

    private companion object {
        private const val TAG = "GenericConverterProducer"
    }
}

data class GenericConverterProducerInput(val l0DataList: List<L0Data>) : LoggableProducerInput {
    override fun isLoggedInEvaluation(): Boolean = true
}

data class GenericConverterProducerOutput(
    val message: String = "",
    val mgResultData: MgResultData? = null,
    override val errorCode: IProducerErrorCode? = null,
) : LoggableProducerOutput {
    override fun isLoggedInEvaluation(): Boolean = true

    override fun producerType(): IProducerType = ProducerType.CALENDAR_CONVERTER
}
