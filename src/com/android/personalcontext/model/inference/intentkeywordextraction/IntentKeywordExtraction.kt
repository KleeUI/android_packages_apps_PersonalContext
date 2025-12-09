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

package com.android.personalcontext.model.inference.intentkeywordextraction

import android.content.Context
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

@Singleton
class IntentKeywordExtraction
@Inject
internal constructor(
    @ApplicationContext private val applicationContext: Context,
    @BackgroundExecutor private val backgroundScope: CoroutineScope,
) : GenericModelInferenceRunner {

    init {
        // TODO: implement
    }

    override suspend fun warmup() {
        // TODO:  implement
    }

    override suspend fun getBaseModelName(): String {
        // TODO: implement
        return ""
    }

    suspend fun runInference(request: String): String {
        // TODO: implement
        return ""
    }
}
