/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.common.rag.storage.appsearch

import com.android.personalcontext.common.rag.document.AppSearchStorageSchemaConfig
import com.android.personalcontext.common.rag.storage.StorageAdapter
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

/**
 * A Hilt module to provide bindings for
 * [com.android.personalcontext.common.rag.storage.appsearch.AppsearchStorageAdapter].
 */
@Module
object AppsearchStorageAdapterModule {
  @Provides
  @IntoMap
  @StringKey(AppSearchStorageSchemaConfig.STORAGE_TYPE)
  fun provideStorageAdapter(storageAdapter: AppsearchStorageAdapter): StorageAdapter =
    storageAdapter
}