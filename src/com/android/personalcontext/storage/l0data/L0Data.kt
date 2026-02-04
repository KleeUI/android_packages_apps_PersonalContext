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

package com.android.personalcontext.storage.l0data

import com.android.personalcontext.common.utils.HashUtils
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.config.L0DataTypeUtils

interface MgHashable {
    fun mgHash(): Long
}

fun MgHashable.calcMgHash(vararg args: Any?): Long =
    args.map { HashUtils.calculateHash(it) }.joinToString("_").hashCode().toLong()

interface L0DataKey {
    // Unique id of the L0 data under the namespace.
    val id: String
    // The namespace of the L0 data.
    val l0DataNamespace: L0DataNamespace

    // The data source of the L0 data key.
    fun dataSource(): DataSource = L0DataTypeUtils.getDataSourceFromNamespace(l0DataNamespace)
}

data class L0DataKeyImpl(override val id: String, override val l0DataNamespace: L0DataNamespace) :
    L0DataKey

sealed interface L0Data : MgHashable, L0DataKey {
    // The time when the data is donated to PSI. This is typically the time when the data is written
    // to AppSearch, and it would be slightly later than the data's update time.
    val donationTimeMs: Long
    // The last time when the data is updated.
    val updateTimeMs: Long
    // The raw text of the data. It should contains most important information from the structured
    // L0
    // data. The raw text will be used as text input for safety check, MG gating and stores in L1
    // memory for Memory Retrieval or Response Generation.
    val rawText: String
    // The deeplink of the data.
    val deeplink: String?

    fun key(): L0DataKey = L0DataKeyImpl(id, l0DataNamespace)

    fun keyString(): String = "${l0DataNamespace.name}/$id"
}
