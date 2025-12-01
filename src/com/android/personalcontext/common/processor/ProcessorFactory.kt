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
package com.android.personalcontext.common.processor

import com.android.personalcontext.common.task.TaskRequest

/** The interface of [ProcessorFactory]. */
fun interface ProcessorFactory {

    /**
     * Provides the [Processor] instance according to the given [TaskRequest].
     *
     * @param taskRequest the input request of the task.
     * @return the [Processor] instance with its type. It can be null if no processor is found.
     */
    fun getProcessor(taskRequest: TaskRequest): Pair<ProcessorType, Processor>?
}
