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

import androidx.appsearch.app.AppSearchSession
import androidx.appsearch.app.GlobalSearchSession

/** Provides an instance of [AppSearchSession]. */
interface AppSearchSessionProvider {
  /** Gets GlobalSearchSession to read entity data. Init it if it doesn't exist. */
  suspend fun getGlobalSearchSession(): GlobalSearchSession

  /**
   * Gets AppSearchSession which provides access to write/read operations on L1+ Memory Data. Init
   * it if it doesn't exist.
   */
  suspend fun getAppSearchSession(): AppSearchSession
}