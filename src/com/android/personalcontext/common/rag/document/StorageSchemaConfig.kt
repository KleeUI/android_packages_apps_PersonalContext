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

import kotlin.reflect.KClass

interface StorageSchemaConfig {
  // The storage type used to locate the corresponding StorageAdapter.
  // Must be unique among all StorageSchemaConfig implementations.
  // For example: "AppSearch", "Room", and "PerishableStorage".
  val storageType: String
  // schema class that used in runtime
  val storageSchemaClass: KClass<*>
}

/** AppSearch-specific configuration. Provided by RAG. */
data class AppSearchStorageSchemaConfig(
  override val storageType: String = STORAGE_TYPE,
  override val storageSchemaClass: KClass<*>,
  /** The database name to use for AppSearch. Different database names should be isolated. */
  val databaseName: String? = null,
  val namespace: String,
  val schemaName: String? = null,
  val usePlatformStorage: Boolean = false,
  /** Only required for accessing cross-package platform storage. */
  val targetPackageName: String? = null,
  val useGlobalSearchSession: Boolean = false,
) : StorageSchemaConfig {
  companion object {
    const val STORAGE_TYPE = "AppSearch"
  }
}