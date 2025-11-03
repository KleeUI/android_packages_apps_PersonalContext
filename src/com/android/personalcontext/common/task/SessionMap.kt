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

package com.android.personalcontext.common.task

import com.android.personalcontext.common.TimeSource
import com.android.personalcontext.dagger.BackgroundContext
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext

class SessionMap
@Inject
internal constructor(
    private val lifecycleObserver: LifecycleObserver,
    private val timeSource: TimeSource,
    @BackgroundContext private val backgroundContext: CoroutineContext,
) {
    private companion object {
        val TAG = "SessionMap"
    }
}
