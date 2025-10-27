/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.personalcontext.common.producer

/**
 * The interface that represents the input type of a Producer execution.
 *
 * Each specific Producer implementation should define its own ProducerInput.
 */
interface ProducerInput {
    fun calculateCacheKey(): Int = this.hashCode()

    // If recoverableOnly is true, will try to recover the Producer from the cache and skip the
    // execution if the cache is not found.
    val recoverableOnly: Boolean
        get() = false
}

/**
 * ErrorProducerInput which means the producer has an error and the task should be terminated.
 *
 * @property message The message to be logged.
 * @property errorCode The error code of the error producer input.
 */
data class ErrorProducerInput(val message: String = "", val errorCode: ProducerErrorCode? = null) :
    ProducerInput

/**
 * Skip producer input which means the producer should be skipped.
 *
 * @property message The message to be logged.
 * @property errorCode The error code of the skip producer input.
 */
data class SkipProducerInput(val message: String = "", val errorCode: ProducerErrorCode? = null) :
    ProducerInput
