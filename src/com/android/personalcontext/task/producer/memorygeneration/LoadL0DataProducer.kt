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

import com.android.personalcontext.common.producer.Producer
import com.android.personalcontext.common.producer.ProducerErrorCode
import com.android.personalcontext.common.producer.ProducerInput
import com.android.personalcontext.common.producer.ProducerOutput
import com.android.personalcontext.common.producer.ProducerType
import com.android.personalcontext.common.task.TaskEvent
import com.android.personalcontext.common.task.TaskUtils
import com.android.personalcontext.shared.ProducerType as SharedProducerType
import com.android.personalcontext.storage.appsearch.L0DataReader
import com.android.personalcontext.storage.l0data.L0Data
import com.android.personalcontext.storage.l0data.L0DataAdapter
import com.android.personalcontext.storage.l0data.L0DataKey
import javax.inject.Inject

/**
 * Input for LoadL0DataProducer.
 *
 * @property l0Datas Map of L0DataKey to L0Data. Will read the l0 data source if the L0Data is null.
 */
data class LoadL0DataProducerInput(val l0Datas: Map<L0DataKey, L0Data?>) : ProducerInput

data class LoadL0DataProducerOutput(
    val l0Datas: Map<L0DataKey, L0Data>,
    override val errorCode: ProducerErrorCode? = null,
) : ProducerOutput {
    override fun producerType(): ProducerType = SharedProducerType.LOAD_DOCUMENT
}

/** Producer to load L0 data from the storage. */
class LoadL0DataProducer @Inject internal constructor(private val l0DataReader: L0DataReader) :
    Producer {

    override suspend fun execute(
        input: ProducerInput,
        previousExecutionOutput: ProducerOutput?,
        taskId: String,
        emitEventFn: ((TaskEvent) -> Unit),
    ): ProducerOutput {
        val producerInput = TaskUtils.cast<LoadL0DataProducerInput>(input)
        val l0Datas = mutableMapOf<L0DataKey, L0Data>()

        // Add already provided L0 data to the result.
        for ((key, data) in producerInput.l0Datas) {
            if (data != null) {
                l0Datas[key] = data
            }
        }

        // Find keys for which L0Data needs to be fetched.
        val keysToFetch = producerInput.l0Datas.filterValues { it == null }.keys

        if (keysToFetch.isNotEmpty()) {
            // Group keys by namespace to make batch calls to L0DataReader.
            for ((namespace, keys) in keysToFetch.groupBy { it.l0DataNamespace }) {
                val idToKeyMap = keys.associateBy { it.id }
                val fetchedData =
                    l0DataReader.getByIds(namespace, idToKeyMap.keys.toList()).mapNotNull {
                        L0DataAdapter.toL0Data(it)
                    }
                for (l0Data in fetchedData) {
                    idToKeyMap[l0Data.id]?.let { key -> l0Datas[key] = l0Data }
                }
            }
        }

        return LoadL0DataProducerOutput(l0Datas)
    }
}
