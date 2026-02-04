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

package com.android.personalcontext.config

import com.android.personalcontext.common.config.ConfigProvider
import com.android.personalcontext.config.magicactions.MagicActionsConfig
import com.android.personalcontext.config.magicrecall.MagicRecallConfig
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface OsiConfigModule {
    @Binds fun bindConfigProvider(impl: OsiConfigProvider): ConfigProvider

    companion object {
        @Provides @Singleton @JvmStatic fun provideOsiConfig(): OsiConfig = OsiConfig()

        @Provides
        @Singleton
        @JvmStatic
        fun provideMagicRecallConfig(): MagicRecallConfig = MagicRecallConfig()

        @Provides
        @Singleton
        @JvmStatic
        fun provideMagicActionsConfig(): MagicActionsConfig = MagicActionsConfig()

        @Provides
        @Singleton
        @JvmStatic
        fun provideMemoryGenerationConfig(): MemoryGenerationConfig = MemoryGenerationConfig()
    }
}
