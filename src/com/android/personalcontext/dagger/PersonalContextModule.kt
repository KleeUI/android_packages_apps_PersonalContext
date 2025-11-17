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

package com.android.personalcontext.dagger

import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.common.utils.TimeSourceImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.Reusable
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher

@Module
@InstallIn(SingletonComponent::class)
abstract class PersonalContextModule {

    @Binds abstract fun bindTimeSource(impl: TimeSourceImpl): TimeSource

    companion object {
        @BackgroundExecutor
        @Provides
        fun provideBackgroundExecutor(): Executor {
            val nThreads = Runtime.getRuntime().availableProcessors()
            return ThreadPoolExecutor(
                    nThreads,
                    nThreads,
                    1L,
                    TimeUnit.SECONDS,
                    LinkedBlockingQueue<Runnable>(),
                )
        }

        @BackgroundContext
        @Provides
        fun provideBackgroundContext(@BackgroundExecutor backgroundExecutor: Executor): CoroutineContext {
            return backgroundExecutor.asCoroutineDispatcher()
        }

        @Provides
        @Reusable
        @BackgroundExecutor
        fun providePersonalContextBackgroundScope(
            @BackgroundContext backgroundContext: CoroutineContext
        ): CoroutineScope = PersonalContextCoroutineScope(backgroundContext)
    }
}
