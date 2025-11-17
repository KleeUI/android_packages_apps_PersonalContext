/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.personalcontext.common.producer

import com.android.personalcontext.shared.ProducerType as SharedProducerType

/**
 * The interface that represents the output type of a Producer execution.
 *
 * Each specific Producer implementation should define its own ProducerOutput.
 *
 * @property errorCode The error code of the producer execution.
 */
interface ProducerOutput {
    val errorCode: ProducerErrorCode?

    fun producerType(): ProducerType
}

interface CommonProducerOutput : ProducerOutput {
    val message: String

    override fun producerType(): ProducerType = SharedProducerType.PRODUCER_TYPE_UNKNOWN
}

/**
 * Null producer output which means the producer doesn't have any output. If this node is a required
 * node for its children nodes, its children nodes will be skipped and output [NullProducerOutput].
 * If this node is an nullable node for its children nodes, the [NullProducerOutput] will be passed
 * to its children nodes as null.
 *
 * @property message The message to be logged.
 */
data class NullProducerOutput(
    override val message: String = "",
    override val errorCode: ProducerErrorCode? = null,
) : CommonProducerOutput
