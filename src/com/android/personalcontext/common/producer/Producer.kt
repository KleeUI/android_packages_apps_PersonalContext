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

import com.android.personalcontext.common.task.TaskEvent

/**
 * The interface for a [Producer]. It represents a producer that has storage read and write ability.
 * To enable recoverability, the producer should implement [Recoverable] interface.
 */
interface Producer {

    /**
     * Executes the producer with the given input.
     *
     * This function needs to be implemented by the producer.
     *
     * @param input The input to the producer execution.
     * @param previousExecutionOutput The output of the last producer execution. It's null if it's
     *   the first execution and it's only non-null when producer retry happens.
     * @param taskId The id of the task that the producer belongs to.
     * @param emitEventFn The function to emit event from producer to client. Producer can define
     *   different event data on top of [TaskEvent] interface.
     * @return The output of the producer execution.
     */
    suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput
}
