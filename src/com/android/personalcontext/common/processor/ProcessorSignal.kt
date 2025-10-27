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

import com.android.personalcontext.common.producer.ProducerEvent

/** A sealed interface for all signals that can be sent to the processor. */
sealed interface ProcessorSignal {
    val nodeName: NodeName

    /** A signal that indicates a node has finished execution. */
    data class NodeCompletion(override val nodeName: NodeName) : ProcessorSignal

    /** A signal that indicates a node has emitted a runtime event. */
    data class NodeRuntimeEvent(
        override val nodeName: NodeName,
        val eventClass: Class<out ProducerEvent>,
    ) : ProcessorSignal
}
