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

package com.android.personalcontext.task.document

import com.android.personalcontext.common.document.DocumentAccessor
import com.android.personalcontext.storage.common.MemoryWrapperData
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoMap
import dagger.multibindings.LazyClassKey

/**
 * Module for binding [DocumentAccessor]s for each entity type. All the [Document]s used should be
 * regiested here.
 */
@Module
interface DocumentManagerModule {

    /** Binds the [MemoryWrapperDataAccessor] to the [MemoryWrapperData] class key. */
    @Binds
    @IntoMap
    @LazyClassKey(MemoryWrapperData::class)
    fun bindMemoryWrapperDataAccessor(accessor: MemoryWrapperDataAccessor): DocumentAccessor<*>
}
