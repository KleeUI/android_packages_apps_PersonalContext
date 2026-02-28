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

package com.android.personalcontext.task.processor.memorygeneration

import android.util.Log
import com.android.personalcontext.common.processor.NextStep
import com.android.personalcontext.common.processor.Node
import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorContext
import com.android.personalcontext.common.processor.ProcessorSignal
import com.android.personalcontext.common.processor.ValidationResult
import com.android.personalcontext.common.producer.NullProducerOutput
import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.shared.ProducerErrorCode
import com.android.personalcontext.task.processor.ProcessorErrorReason
import com.android.personalcontext.task.producer.memorygeneration.LoadL0DataProducerOutput
import com.android.personalcontext.task.producer.model.GenericMemoryGenerationProducerOutput

/** MG Processor Utils (e.g., error handling, logging). */
object ProcessorUtils {
    private const val TAG = "ProcessorUtils"

    private val UNSAFE_MG_PROCESSOR_ERRORS =
        listOf(ProcessorErrorReason.SOURCE_CONTENT_UNSAFE, ProcessorErrorReason.AICORE_MG_UNSAFE)

    fun hasUnsafeMgProcessorError(errorReasons: List<ProcessorErrorReason>): Boolean =
        errorReasons.any { it in UNSAFE_MG_PROCESSOR_ERRORS }

    fun createNode(
        nodeName: NodeName,
        requiredSignals: List<ProcessorSignal>,
        nullableSignals: List<ProcessorSignal> = listOf(),
        buildInput: suspend (ProcessorContext) -> ProducerInput,
    ): Node {
        return Node(
            nodeName = nodeName,
            requiredSignals = requiredSignals,
            nullableSignals = nullableSignals,
            buildInput = buildInput,
            onComplete = { context, _, _ -> checkProducerOutputInternal(context, nodeName) },
        )
    }

    /**
     * Gets the processor node error of the given node name.
     *
     * @param context The processor context.
     * @param nodeName The processor node name.
     * @return The processor error or null if there is no error.
     */
    private fun getProcessorError(
        context: ProcessorContext,
        nodeName: NodeName,
    ): ProcessorErrorReason? {
        val actionResponse = TaskUtils.getProducerOutputOrNull<ProducerOutput>(nodeName, context)
        when (actionResponse) {
            is LoadL0DataProducerOutput -> {
                if (actionResponse.l0Datas.isEmpty()) {
                    return ProcessorErrorReason.L0_DATA_NOT_FOUND
                }
            }
            is GenericMemoryGenerationProducerOutput -> {
                if (actionResponse.errorCodes.isNotEmpty()) {
                    if (hasUnsafeErrorCode(actionResponse.errorCodes)) {
                        return ProcessorErrorReason.AICORE_MG_UNSAFE
                    } else if (hasModelUnavailableErrorCode(actionResponse.errorCodes)) {
                        return ProcessorErrorReason.AICORE_MG_ERROR_MODEL_UNAVAILABLE
                    }
                    return ProcessorErrorReason.AICORE_MG_ERROR_UNHANDLED
                }
            }
            is NullProducerOutput -> {
                return ProcessorErrorReason.UNKNOWN
            }
            else -> {}
        }
        return null
    }

    private val UNSAFE_MG_PRODUCER_ERROR_CODES: List<IProducerErrorCode> =
        listOf(ProducerErrorCode.ERROR_UNSAFE, ProducerErrorCode.UNSAFE_CONTENT_LORA)

    private val MODEL_UNAVAILABLE_MG_PRODUCER_ERROR_CODES: List<IProducerErrorCode> =
        listOf(ProducerErrorCode.ERROR_MODEL_UNAVAILABLE)

    private fun hasUnsafeErrorCode(errorList: List<IProducerErrorCode>) =
        errorList.any { it in UNSAFE_MG_PRODUCER_ERROR_CODES }

    private fun hasModelUnavailableErrorCode(errorList: List<IProducerErrorCode>) =
        errorList.any { it in MODEL_UNAVAILABLE_MG_PRODUCER_ERROR_CODES }

    // Checks producer output, if it has error, terminate the processor.
    // Otherwise, processor will store the dummy L1 at the end if it is not terminated.
    private fun checkProducerOutputInternal(
        context: ProcessorContext,
        nodeName: NodeName,
    ): ValidationResult {
        val error = getProcessorError(context, nodeName)
        Log.i(TAG, String.format("For node %s, get ProcessorError %s", nodeName, error))
        return if (error != null) {
            ValidationResult(NextStep.TERMINATE, error)
        } else {
            ValidationResult(NextStep.CONTINUE)
        }
    }
}
