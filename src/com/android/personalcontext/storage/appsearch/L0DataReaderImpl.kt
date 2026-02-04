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
import javax.inject.Inject

class L0DataReaderImpl @Inject internal constructor() : L0DataReader {
    override suspend fun getByIds(
        dataSource: DataSource,
        ids: List<String>,
    ): List<GenericDocument> {
        TODO("Not yet implemented")
    }

    override suspend fun <T : Any> getByIds(
        dataSource: DataSource,
        ids: List<String>,
        clazz: Class<T>,
    ): List<T> {
        TODO("Not yet implemented")
    }

    override suspend fun getByIds(
        l0DataNamespace: L0DataNamespace,
        ids: List<String>,
    ): List<GenericDocument> {
        TODO("Not yet implemented")
    }

    override suspend fun <T : Any> getByIds(
        l0DataNamespace: L0DataNamespace,
        ids: List<String>,
        clazz: Class<T>,
    ): List<T> {
        TODO("Not yet implemented")
    }

    override suspend fun getAll(dataSource: DataSource): List<L0GenericDocument> {
        TODO("Not yet implemented")
    }

    override suspend fun <T : Any> getAll(dataSource: DataSource, clazz: Class<T>): List<T> {
        TODO("Not yet implemented")
    }

    override suspend fun getAll(l0DataNamespace: L0DataNamespace): List<L0GenericDocument> {
        TODO("Not yet implemented")
    }

    override suspend fun <T : Any> getAll(
        l0DataNamespace: L0DataNamespace,
        clazz: Class<T>,
    ): List<T> {
        TODO("Not yet implemented")
    }
}
