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

package com.android.personalcontext.task.config

import com.android.personalcontext.common.task.SessionConfig as ISessionConfig
import com.android.personalcontext.common.task.SessionSchedulingConfig
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.task.SessionConfig
import com.android.personalcontext.task.SessionPriority
import dagger.MapKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@MapKey annotation class SessionTypeKey(val value: SessionType)

/** The module to provide the session config for each session type. */
@Module
@InstallIn(SingletonComponent::class)
internal object SessionConfigModule {

    val SESSION_CONFIGS: Map<SessionType, ISessionConfig> =
        mapOf<SessionType, SessionConfig>(
            SessionType.CHAT_REPLY_RECALL to
                SessionConfig(
                    sessionSchedulingConfig =
                        SessionSchedulingConfig(
                            priority = SessionPriority.HIGH.value,
                            isInteractive = true,
                        )
                )
        )

    @Provides
    @Singleton
    fun provideSessionConfigs(): Map<SessionType, ISessionConfig> = SESSION_CONFIGS
}
