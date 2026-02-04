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
import com.android.personalcontext.storage.config.L0DataTypeUtils

/**
 * A L0 GenericDocument in PSI. It contains the raw appsearch document and the l0 data namespace.
 * And the data source could be infered from the namespace also.
 */
data class L0GenericDocument(val doc: GenericDocument, val l0DataNamespace: L0DataNamespace) {
    val id: String
        get() = doc.id

    val dataSource: DataSource
        get() = L0DataTypeUtils.getDataSourceFromNamespace(l0DataNamespace)
}
