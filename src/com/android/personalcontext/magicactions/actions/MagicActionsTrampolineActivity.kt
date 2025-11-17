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

package com.android.personalcontext.magicactions.actions

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/**
 * Provides a trampoline activity to launch MagicActions from Context Menu.
 *
 * This is needed primarily to address low latency requirements for rendering Context menu. Initial
 * rendering only fills in package name + action text. The rest of the processing to extract params
 * happens in the background and the trampoline activity provides a way to access the results of the
 * background computation job and optionally show a loading spinner if required.
 */
class MagicActionsTrampolineActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }
}
