/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.android.personalcontext.PersonalContextApplication
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.shared.PreloadModelsRequestsProvider
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Receiver responsible for triggering model downloads upon boot completion or package replacement.
 */
class InitializationReceiver : BroadcastReceiver() {

    @Inject lateinit var modelService: OsiModelService
    @Inject lateinit var preloadModelsRequestsProvider: PreloadModelsRequestsProvider
    @Inject @BackgroundExecutor lateinit var backgroundScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.i(TAG, "Received action: $action")
        if (Intent.ACTION_BOOT_COMPLETED == action || Intent.ACTION_MY_PACKAGE_REPLACED == action) {
            (context.applicationContext as PersonalContextApplication)
                .applicationComponent
                .inject(this)
            backgroundScope.launch {
                modelService.downloadModels(
                    preloadModelsRequestsProvider.getDownloadModelsRequest()
                )
            }
        }
    }

    private companion object {
        const val TAG = "InitializationReceiver"
    }
}
