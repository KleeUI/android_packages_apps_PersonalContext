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
package com.android.personalcontext.storage.config

/**
 * Type of Data Sources.
 *
 * @property id: The unique ID of the data source.
 * @property packageName: The package name of the data source.
 * @property isAppDataSource: Whether the data source is from an app.
 * @property isSupported: Whether the data source is supported.
 * @property delegatedDataSource: The data source that the data source is delegated to.
 */
enum class DataSource(
    val id: Int,
    val packageName: String,
    val isAppDataSource: Boolean,
    val isSupported: Boolean,
    val delegatedDataSource: DataSource? = null,
) {
    // L1 memory of unknown type will be cleared during sync.
    UNKNOWN(0, "", false, false),
    EMAIL(id = 2, "", isAppDataSource = true, isSupported = true),
    FOUNDATIONAL(id = 1001, packageName = "", isAppDataSource = false, isSupported = true),
}

// L0 Data Namespaces, this is an expansion list of L0 data sources.
// Now it is a combination of data source, and whether the data is from real app or preload.
// Each namespace is mapping to a separate table in storage.
// NOTE: The enum names are used in storage. BE CAREFUL when renaming.
enum class L0DataNamespace {
    // L1 memory of unknown type will be cleared during sync.
    UNKNOWN;

    companion object {
    fun safeValueOf(valueText: String): L0DataNamespace {
        return try {
            L0DataNamespace.valueOf(valueText)
        } catch (e: IllegalArgumentException) {
            UNKNOWN
        }
    }
}
}