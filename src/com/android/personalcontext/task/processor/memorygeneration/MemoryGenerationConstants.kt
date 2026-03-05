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

import com.android.personalcontext.common.processor.NodeName
import com.android.personalcontext.common.processor.ProcessorSignal.NodeCompletion

object MemoryGenerationConstants {

    // Nodes shared by MG processors.
    // All memory generation processors should have this node at the beginning.
    val LOAD_L0_DATA_DOCUMENT_NODE_NAME: NodeName = NodeName("LoadL0DataDocument")
    val LOAD_L0_DATA_DOCUMENT_COMPLETION: NodeCompletion =
        NodeCompletion(LOAD_L0_DATA_DOCUMENT_NODE_NAME)

    // Nodes used by text-focused generic LLM MG processor.
    val MG_LLM_NODE_NAME: NodeName = NodeName("MemoryGenerationLlmNode")
    val MG_LLM_NODE_COMPLETION: NodeCompletion = NodeCompletion(MG_LLM_NODE_NAME)

    // Nodes used by converter MG processor.
    val CONVERTER_PROCESSOR_NODE_NAME: NodeName = NodeName("ConverterMgNode")
    val CONVERTER_PROCESSOR_NODE_COMPLETION: NodeCompletion =
        NodeCompletion(CONVERTER_PROCESSOR_NODE_NAME)
}
