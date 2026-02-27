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
    EMAIL(id = 1, "", isAppDataSource = true, isSupported = true),
    // Android message.
    MESSAGE(
        id = 2,
        packageName = "com.google.android.apps.messaging",
        isAppDataSource = true,
        isSupported = true,
    ),
    // Contacts.
    CONTACT(
        id = 3,
        packageName = "com.google.android.contacts",
        isAppDataSource = true,
        isSupported = true,
    ),
    FOUNDATIONAL(id = 1001, packageName = "", isAppDataSource = false, isSupported = true),
}

// L0 Data Namespaces, this is an expansion list of L0 data sources.
// Now it is a combination of data source, and whether the data is from real app or preload.
// Each namespace is mapping to a separate table in storage.
// NOTE: The enum names are used in storage. BE CAREFUL when renaming.
enum class L0DataNamespace {
    // L1 memory of unknown type will be cleared during sync.
    UNKNOWN,
    // Contacts.
    CONTACT,
    PRELOAD_CONTACT,
    // Email message.
    EMAIL,
    // Android message.
    MESSAGE,
    PRELOAD_MESSAGE;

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

/** Mode of using real or preload data sources (L0 data and EM). */
enum class DataSourceMode {
    // Only use real data from 0p/1p apps.
    REAL_ONLY,
    // Only use preload data.
    PRELOAD_ONLY,
    // Use both real data and preload data.
    MIXTURE,
}

object L0DataTypeUtils {
    private val L0_DATA_TYPE_TO_PROD_NAMESPACES: Map<DataSource, L0DataNamespace> =
        mapOf(
            DataSource.MESSAGE to L0DataNamespace.MESSAGE,
            DataSource.EMAIL to L0DataNamespace.EMAIL,
            DataSource.CONTACT to L0DataNamespace.CONTACT,
        )

    private val L0_DATA_TYPE_TO_PRELOAD_NAMESPACES: Map<DataSource, L0DataNamespace> =
        mapOf(
            DataSource.MESSAGE to L0DataNamespace.MESSAGE,
            DataSource.EMAIL to L0DataNamespace.EMAIL,
            DataSource.CONTACT to L0DataNamespace.CONTACT,
        )

    fun isPreload(namespace: L0DataNamespace): Boolean =
        L0_DATA_TYPE_TO_PRELOAD_NAMESPACES.values.contains(namespace)

    fun getProdL0Namespace(dataSource: DataSource): L0DataNamespace =
        L0_DATA_TYPE_TO_PROD_NAMESPACES[dataSource] ?: L0DataNamespace.UNKNOWN

    fun getPreloadL0Namespace(dataSource: DataSource): L0DataNamespace =
        L0_DATA_TYPE_TO_PRELOAD_NAMESPACES[dataSource] ?: L0DataNamespace.UNKNOWN

    fun getValidNamespaceForL0DataType(
        dataSource: DataSource,
        dataSourceMode: DataSourceMode,
    ): Set<L0DataNamespace> {
        return when (dataSourceMode) {
            DataSourceMode.REAL_ONLY -> setOf(getProdL0Namespace(dataSource))
            DataSourceMode.PRELOAD_ONLY -> setOf(getPreloadL0Namespace(dataSource))
            DataSourceMode.MIXTURE ->
                setOf(getProdL0Namespace(dataSource), getPreloadL0Namespace(dataSource))
        }
    }

    private val L0_DATA_TYPE_TO_NAMESPACES: Map<DataSource, List<L0DataNamespace>> =
        DataSource.entries
            .map {
                it to
                    listOfNotNull(
                        L0_DATA_TYPE_TO_PROD_NAMESPACES[it],
                        L0_DATA_TYPE_TO_PRELOAD_NAMESPACES[it],
                    )
            }
            .toMap()

    private val L0_NAMESPACE_TO_DATA_TYPE: Map<L0DataNamespace, DataSource> =
        L0_DATA_TYPE_TO_NAMESPACES.entries
            .flatMap { entry -> entry.value.map { it to entry.key } }
            .toMap()

    fun getDataSourceTextFromNamespaceText(namespaceText: String): String {
        return getDataSourceFromNamespaceText(namespaceText).name
    }

    fun getDataSourceFromNamespace(namespace: L0DataNamespace): DataSource {
        return L0_NAMESPACE_TO_DATA_TYPE[namespace] ?: DataSource.UNKNOWN
    }

    fun getDataSourceFromNamespaceText(namespaceText: String): DataSource {
        return getDataSourceFromNamespace(L0DataNamespace.safeValueOf(namespaceText))
    }
}
