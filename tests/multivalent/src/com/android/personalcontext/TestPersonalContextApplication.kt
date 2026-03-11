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

package com.android.personalcontext

import android.util.Log

class TestPersonalContextApplication : PersonalContextApplication() {

    override val applicationComponent: ApplicationComponent by lazy {
        // TODO(b/491785886): We should use a test component
        DaggerPersonalContextApplicationComponent.factory().create(this)
    }

    override fun onCreate() {
        // super.onCreate() // Don't call super.onCreate() directly as it kicks off work
        applicationComponent.inject(this)
        Log.i(TAG, "onCreate: SKIPPING automatic model download.")
    }

    private companion object {
        const val TAG = "TestPCApplication"
    }
}
