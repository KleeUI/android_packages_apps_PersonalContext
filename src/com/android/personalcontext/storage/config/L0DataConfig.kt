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

package com.android.personalcontext.storage.config

/** Get Configuration to read raw (L0) data. */
interface L0DataConfig {
    /** Returns the [L0DataReadConfig] for the given [l0DataNamespace]. */
    fun getL0DataConfig(l0DataNamespace: L0DataNamespace): L0DataReadConfig?

    /** Returns the [L0DataReadConfig] to read account data. */
    fun getAccountReadConfig(): L0DataReadConfig
}

/**
 * Configuration to read L0 data, use AppSearch by default. Read from customized source if
 * [useAppSearch] = false.
 */
data class L0DataReadConfig(
    // Namespace of the AppSearch data.
    val namespace: String,
    // Package Name that writes the AppSearch data.
    val packageName: String,
    // The DB name of the AppSearch data.
    // Required for getByIds.
    val databaseName: String,
    // The schema name of the AppSearch data, only set if necessary since in most cases it is enough
    // to identify the source with |namespace| + |packageName| + |databaseName|.
    // Legacy Icing schema will share the same namespace, but different schema name.
    val schemaNames: List<String> = emptyList(),
    // The data class, not in used, just indicate the L0 data readout format.
    val dataClass: Class<*>,
    // Read from customized source if useAppSearch = false.
    val useAppSearch: Boolean = true,
)
