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
package com.android.personalcontext.aicore

import android.app.ondeviceintelligence.FeatureDetails.Status

/** Defines common APIs for all endpoints. */
interface ApiEndpoint<RequestT, ResponseT> {
    /**
     * Returns [String] representing the base model name.
     *
     * The model name may be used for logging, debugging, or feature gating purposes.
     *
     * @throws [android.app.ondeviceintelligence.OnDeviceIntelligenceException] for errors when
     *   getting the base model name or unsupported version.
     */
    suspend fun getBaseModelName(): String?

    /**
     * Checks the current availability status of the feature.
     *
     * @throws [android.app.ondeviceintelligence.OnDeviceIntelligenceException] if there is an error
     *   when checking the status.
     */
    suspend fun checkStatus(): @Status Int

    // TODO(b/469509640): implement downloading model.
    fun download()

    /**
     * Warms up the inference engine for use by loading necessary models and initializing runtime
     * components.
     *
     * While calling this method is optional, we recommend invoking it well before the first
     * inference call to reduce the latency of the initial inference.
     *
     * @throws [android.app.ondeviceintelligence.OnDeviceIntelligenceException] if the preparation
     *   failed.
     */
    suspend fun warmup()

    /**
     * Performs asynchronous inference on the provided input request.
     *
     * @throws [android.app.ondeviceintelligence.OnDeviceIntelligenceException] if the inference
     *   failed.
     */
    suspend fun runInference(request: RequestT): ResponseT?
}
