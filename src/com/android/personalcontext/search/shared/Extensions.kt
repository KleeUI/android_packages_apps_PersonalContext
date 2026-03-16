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

package com.android.personalcontext.search.shared

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.search.EntityResult
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.common.EntityWrapperData
import com.android.personalcontext.storage.common.EntityConverter.toWrapperData

object Extensions {
  fun ScoredDocument<L1Data>.toEntityResult(): EntityResult {
    return EntityResult(
      l1Data = document,
      score = score,
      textMatchScore = textMatchScore ?: 0.0,
      embeddingMatchScore = getEmbeddingMatchScore(),
    )
  }

  fun ScoredDocument<L1Data>.toEntityWrapperData(): EntityWrapperData = document.toWrapperData()
}
