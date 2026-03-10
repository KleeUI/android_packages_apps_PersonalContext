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

package com.android.personalcontext.common.rag.document

data class DocumentConfig<T : Document<T>>(
  // The storage schema config for the document.
  val storageSchemaConfig: StorageSchemaConfig,

  // The read strategy for the document. If the document is same as the storage schema, then we can
  // skip the read strategy.
  val readConverter: ReadConverter<T>?,

  // The write strategy for the document. If the document is same as the storage schema, then we can
  // skip the write strategy.
  val writeConverter: WriteConverter<T>?,
)

interface ReadConverter<T : Document<T>> {
  val sourceStorageSchemaConfig: StorageSchemaConfig
  val convertToDocument: (input: Any) -> T
  val fieldProjections: List<String>
}

interface WriteConverter<T : Document<T>> {
  val convertToWriteData: (input: T) -> List<Pair<StorageSchemaConfig, Any>>
  // More configs for index needs to be added
}