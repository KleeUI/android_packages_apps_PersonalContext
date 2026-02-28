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

package com.android.personalcontext.model.inference.textclassifier

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.textclassifier.TextClassification
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextClassifier
import android.view.textclassifier.TextClassifier.TYPE_DATE
import android.view.textclassifier.TextClassifier.TYPE_DATE_TIME
import android.view.textclassifier.TextLanguage
import android.view.textclassifier.TextLinks
import com.android.personalcontext.aicore.Status
import com.android.personalcontext.common.utils.TimeSource
import com.android.personalcontext.dagger.ApplicationContext
import com.android.personalcontext.model.error.NonLlmException
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.proto.ErrorProto
import com.android.personalcontext.model.proto.TextClassifierProto
import com.android.personalcontext.model.proto.TextClassifierProto.DetectLanguageResponse
import com.android.personalcontext.model.proto.TextClassifierProto.TextClassifierRequest
import com.android.personalcontext.model.proto.TextClassifierProto.TextClassifierResponse
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class TextClassifier
@Inject
internal constructor(@ApplicationContext val context: Context, val timeSource: TimeSource) :
    GenericModelInferenceRunner {
    private val mutex = Mutex()

    private val textClassifier by lazy {
        val textClassificationManager =
            context.getSystemService(TextClassificationManager::class.java)
        if (textClassificationManager == null) {
            Log.w(
                TAG,
                "Failed to initialize TextClassifier. Falling back to the no-op implementation.",
            )
        }
        textClassificationManager?.textClassifier ?: TextClassifier.NO_OP
    }

    override suspend fun download() {}

    override suspend fun warmup() {}

    override suspend fun getBaseModelName(): String = "TextClassifier"

    override suspend fun checkStatus(): @Status Int = Status.AVAILABLE

    suspend fun runInference(input: TextClassifierRequest): TextClassifierResponse {
        mutex.withLock {
            when (input.inputCase) {
                TextClassifierRequest.InputCase.EPOCH_TIME_REQUEST -> {
                    val epochTime =
                        getEpochTime(input.epochTimeRequest.input)
                            ?: return TextClassifierResponse.newBuilder().build()
                    return TextClassifierResponse.newBuilder()
                        .setEpochTimeResponse(
                            TextClassifierProto.EpochTimeResponse.newBuilder()
                                .setOutput(epochTime)
                                .build()
                        )
                        .build()
                }

                TextClassifierRequest.InputCase.DETECT_LANGUAGE_REQUEST -> {
                    return TextClassifierResponse.newBuilder()
                        .setDetectLanguageResponse(detectLanguage(input.detectLanguageRequest.text))
                        .build()
                }

                else -> {
                    throw NonLlmException(
                        ErrorProto.NonLlmErrorCode.NON_LLM_ERROR_BAD_REQUEST,
                        "text classifier does not support this request",
                    )
                }
            }
        }
    }

    private fun getEpochTime(input: String): Long? {
        try {
            val links =
                textClassifier.generateLinks(
                    TextLinks.Request.Builder(input)
                        .setReferenceTime(timeSource.instant().atZone(ZoneId.systemDefault()))
                        .setEntityConfig(
                            TextClassifier.EntityConfig.Builder()
                                .includeTypesFromTextClassifier(false)
                                .setIncludedTypes(INCLUDE_ENTITY_TYPES)
                                .build()
                        )
                        .build()
                )
            Log.i(TAG, "generateLinks request result: $links")
            for (link in links.links) {
                val classificationResult =
                    textClassifier.classifyText(
                        TextClassification.Request.Builder(input, link.start, link.end).build()
                    )
                val extraEntities =
                    classificationResult.extras.getParcelableArrayList<Bundle>(EXTRA_ENTITIES_KEY)
                        ?: listOf()
                for (entity in extraEntities) {
                    val dateTimeEntity = extractDateTimeEntity(entity)
                    if (dateTimeEntity != -1L) {
                        Log.d(TAG, "Extracted datetime entity: $dateTimeEntity")
                        return dateTimeEntity
                    }
                }
            }
            return null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get epoch time", e)
            throw NonLlmException.getDefaultException(e)
        }
    }

    /**
     * Attempts to extract a datetime entity from a text classification response's extras.
     *
     * @return The extracted datetime entity, or -1L if no datetime entity was found.
     */
    private fun extractDateTimeEntity(entity: Bundle): Long {
        val innerExtras = entity.getBundle(EXTRA_KEY) ?: return -1L
        return innerExtras.getLong(EXTRA_DATETIME_MS_UTC, -1L)
    }

    private fun detectLanguage(input: String): DetectLanguageResponse {
        try {
            val detectLanguageResult =
                textClassifier.detectLanguage(TextLanguage.Request.Builder(input).build())
            Log.i(TAG, "detectLanguage request result: $detectLanguageResult")
            return detectLanguageResult.let { result ->
                val responseBuilder = DetectLanguageResponse.newBuilder()

                for (i in 0 until result.localeHypothesisCount) {
                    val locale = result.getLocale(i)
                    val scoredLanguage =
                        DetectLanguageResponse.ScoredLanguageResult.newBuilder()
                            .setLanguage(locale.toLanguageTag())
                            .setScore(result.getConfidenceScore(locale))
                            .build()

                    responseBuilder.addScoredLanguageResults(scoredLanguage)
                }

                responseBuilder.build()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to complete detectLanguage request", e)
            throw NonLlmException.getDefaultException(e)
        }
    }

    private companion object {
        const val TAG = "TextClassifier"
        const val EXTRA_ENTITIES_KEY = "gms.textclassifier.entities"
        const val EXTRA_KEY = "extras"
        const val EXTRA_DATETIME_MS_UTC = "textclassifier.extras.DATETIME_MS_UTC"
        val INCLUDE_ENTITY_TYPES: List<String> = listOf(TYPE_DATE_TIME, TYPE_DATE)
    }
}
