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

package com.android.personalcontext.understander

import android.service.personalcontext.hint.ContextHintWithSignature
import android.service.personalcontext.hint.HintFilter
import android.service.personalcontext.hint.HintFilter.FILTER_TYPE_REQUIRED
import android.service.personalcontext.hint.UserInputHint
import android.service.personalcontext.insight.ContextInsight
import android.service.personalcontext.understander.ContextUnderstanderService
import android.util.Log
import com.android.personalcontext.PersonalContextApplication
import com.android.personalcontext.dagger.BackgroundExecutor
import com.android.personalcontext.model.service.OsiModelService
import com.android.personalcontext.shared.PreloadModelsRequestsProvider
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * This understander service is responsible for triggering model downloads when ACE first connects
 * to OSI. This is a temporary implementation that will be replaced by a BroadcastReceiver.
 */
class InitializationUnderstanderService : ContextUnderstanderService() {

    @Inject lateinit var modelService: OsiModelService
    @Inject lateinit var preloadModelsRequestsProvider: PreloadModelsRequestsProvider
    @Inject @BackgroundExecutor lateinit var backgroundScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        (application as PersonalContextApplication).applicationComponent.inject(this)
    }

    override fun onInitializeFilter(): HintFilter {
        // Add a hint type that OSI doesn't handle for now to prevent this understander from
        // receiving all the hint types.
        return HintFilter.Builder()
            .addHintType(UserInputHint::class.java, FILTER_TYPE_REQUIRED)
            .build()
    }

    override fun onUnderstand(hints: List<ContextHintWithSignature>): List<ContextInsight> {
        // do nothing
        return emptyList<ContextInsight>()
    }

    override fun onConnected() {
        Log.i(TAG, "onConnected")
        backgroundScope.launch {
            modelService.downloadModels(preloadModelsRequestsProvider.getDownloadModelsRequest())
        }
    }

    private companion object {
        const val TAG = "InitializationUnderstanderService"
    }
}
