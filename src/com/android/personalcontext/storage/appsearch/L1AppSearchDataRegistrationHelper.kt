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

package com.android.personalcontext.storage.appsearch

import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.rag.document.AppSearchStorageSchemaConfig
import com.android.personalcontext.common.rag.document.DocumentConfig
import com.android.personalcontext.common.rag.document.DocumentRegistration
import com.android.personalcontext.common.rag.document.ReadConverter
import com.android.personalcontext.common.rag.document.StorageSchemaConfig
import com.android.personalcontext.common.rag.document.WriteConverter
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument
import com.android.personalcontext.storage.common.MemoryConverter.toDocument


/** Helper class to build document registrations for L1Data and MemoryEntityData. */
object L1AppSearchDataRegistrationHelper {

  fun buildL1AppSearchDataRegistration(
    storageSchemaConfig: AppSearchStorageSchemaConfig
  ): DocumentRegistration<L1Data> {
    return DocumentRegistration(
      namespace = "",
      documentType = L1Data.TYPE,
      documentConfig =
        DocumentConfig(
          storageSchemaConfig = storageSchemaConfig,
          readConverter =
            object : ReadConverter<L1Data> {
              override val sourceStorageSchemaConfig: StorageSchemaConfig = storageSchemaConfig

              override val convertToDocument: (input: Any) -> L1Data = {
                require(it is GenericDocument)
                L1AppSearchData(it)
              }

              // TODO: Implement field projections
              override val fieldProjections: List<String> = emptyList()
            },
          writeConverter = null,
        ),
    )
  }
}