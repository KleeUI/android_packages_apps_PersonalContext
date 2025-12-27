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

package com.android.personalcontext.magicactions.appfunctions

import android.util.Slog
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.metadata.AppFunctionMetadata
import kotlinx.coroutines.flow.first

object AppFunctionUtils {
    const val TAG = "AppFunctionUtils"

    // Return the first and singular matching AppFunction for a given search spec or null.
    suspend fun getAppFunctionMetadataOrNull(
        appFunctionManager: AppFunctionManager,
        searchSpec: AppFunctionSearchSpec,
    ): AppFunctionMetadata? {
        val observeAppFunctionsResult = appFunctionManager.observeAppFunctions(searchSpec)?.first()

        if (observeAppFunctionsResult == null) {
            Slog.d(TAG, "Unable to find matching AppFunction")
            return null
        }

        return observeAppFunctionsResult.flatMap { it.appFunctions }.firstOrNull()
    }

    fun packAppFunctionExecutionRequest(
        appFunctionMetadata: AppFunctionMetadata,
        appFunctionData: AppFunctionData,
        paramName: String,
    ) =
        ExecuteAppFunctionRequest(
            appFunctionMetadata.packageName,
            appFunctionMetadata.id,
            AppFunctionData.Builder(appFunctionMetadata.parameters, appFunctionMetadata.components)
                .setAppFunctionData(paramName, appFunctionData)
                .build(),
        )
}
