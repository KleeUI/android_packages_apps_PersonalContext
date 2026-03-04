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

package com.android.personalcontext

import android.app.Application
import androidx.work.Configuration
import com.android.personalcontext.app.receiver.InitializationReceiver
import com.android.personalcontext.model.service.ModelDownloadWorkerFactory
import com.android.personalcontext.understander.ChatUnderstanderService
import com.android.personalcontext.understander.InitializationUnderstanderService
import com.android.personalcontext.understander.NotificationUnderstanderService
import com.android.personalcontext.understander.TextClassifierUnderstanderService
import javax.inject.Inject

/** Interface for the application components that support injection of services. */
interface ApplicationComponent {
    fun inject(service: ChatUnderstanderService)

    fun inject(service: InitializationUnderstanderService)

    fun inject(service: NotificationUnderstanderService)

    fun inject(service: TextClassifierUnderstanderService)

    fun inject(receiver: InitializationReceiver)

    fun getWorkerFactory(): ModelDownloadWorkerFactory
}

/** Implementation of the [Application] class for PersonalContext. */
open class PersonalContextApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: ModelDownloadWorkerFactory

    open val applicationComponent: ApplicationComponent by lazy {
        DaggerPersonalContextApplicationComponent.factory().create(this)
    }

    override val workManagerConfiguration: Configuration
        get() =
            Configuration.Builder()
                .setWorkerFactory(applicationComponent.getWorkerFactory())
                .build()
}
