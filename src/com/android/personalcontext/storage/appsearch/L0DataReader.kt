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
package com.android.personalcontext.storage.appsearch

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.L0DataNamespace

/**
 * Centralized APIs to read L0 (raw) data. This is used to read L0 data for both MG and
 * post-retrieval L0 data valid check. In long-term these reader APIs will also handle following
 * filters:
 * 1. Data Source eligibility check. [DONE]
 * 2. Privacy check such as DMA enforcement. [DONE]
 * 3. Account check to only read eligible data from selected account or accountless source. [DONE]
 */
interface L0DataReader {
    /** Get L0 data from given source type and IDs. */
    suspend fun getByIds(dataSource: DataSource, ids: List<String>): List<GenericDocument>

    /** Get L0 data from given source type and IDs, return in given format. */
    suspend fun <T : Any> getByIds(
        dataSource: DataSource,
        ids: List<String>,
        clazz: Class<T>,
    ): List<T>

    /** Get L0 data from given source namespace and IDs. */
    suspend fun getByIds(l0DataNamespace: L0DataNamespace, ids: List<String>): List<GenericDocument>

    /** Get L0 data from given source namespace and IDs, return in given format. */
    suspend fun <T : Any> getByIds(
        l0DataNamespace: L0DataNamespace,
        ids: List<String>,
        clazz: Class<T>,
    ): List<T>

    /** Get all L0 data from given source type. */
    suspend fun getAll(dataSource: DataSource): List<L0GenericDocument>

    /** Get all L0 data from given source type, return in given format. */
    suspend fun <T : Any> getAll(dataSource: DataSource, clazz: Class<T>): List<T>

    /** Get all L0 data from given source namespace. */
    suspend fun getAll(l0DataNamespace: L0DataNamespace): List<L0GenericDocument>

    /** Get all L0 data from given source namespace, return in given format. */
    suspend fun <T : Any> getAll(l0DataNamespace: L0DataNamespace, clazz: Class<T>): List<T>
}
