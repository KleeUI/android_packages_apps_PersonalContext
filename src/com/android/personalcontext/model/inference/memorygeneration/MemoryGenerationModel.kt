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

package com.android.personalcontext.model.inference.memorygeneration

import android.graphics.BitmapFactory
import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.InfoExtraction
import com.android.personalcontext.aicore.PreferredImageSize
import com.android.personalcontext.aicore.infoextraction.Info
import com.android.personalcontext.aicore.infoextraction.InfoExtractionInput
import com.android.personalcontext.aicore.infoextraction.InfoExtractionRequest
import com.android.personalcontext.aicore.infoextraction.InfoExtractionResponse
import com.android.personalcontext.model.error.LlmException
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.proto.ErrorProto
import com.android.personalcontext.model.proto.MemoryGenerationProto
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationRequest
import com.android.personalcontext.model.proto.MemoryGenerationProto.MemoryGenerationResponse
import com.android.personalcontext.model.proto.MemoryGenerationProto.MgEntityData
import java.io.IOException
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

// Model used for memory generation
@Singleton
class MemoryGenerationModel
@Inject
internal constructor(
    @param:InfoExtraction
    private val infoExtractor: ApiEndpoint<InfoExtractionRequest, InfoExtractionResponse>
) : GenericModelInferenceRunner {
    override suspend fun download() {
        Log.i(TAG, "downloading info extractor")
        infoExtractor.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "InfoExtraction download progress=$status")
            } else {
                Log.i(TAG, "InfoExtraction download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            infoExtractor.warmup()
            Log.i(TAG, "infoExtractor warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "infoExtractor warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? = infoExtractor.getBaseModelName()

    override suspend fun checkStatus(): Int = infoExtractor.checkStatus()

    suspend fun runInference(input: MemoryGenerationRequest): MemoryGenerationResponse {
        val featureStatus = infoExtractor.checkStatus()
        Log.d(TAG, "infoExtraction featureStatus=$featureStatus")

        val modelInput = preprocess(input)
        Log.d(TAG, "modelInput=$modelInput")

        val modelResponse = infoExtractor.runInference(modelInput)
        Log.d(TAG, "modelResponse=$modelResponse")

        return postprocess(modelResponse?.infos)
    }

    // MemoryGenerationAdapterTsvImpl
    private fun preprocess(input: MemoryGenerationRequest): InfoExtractionRequest {
        return InfoExtractionRequest(
            inputs =
                buildList {
                    if (!input.imageBytes.isEmpty) {
                        val byteArray = input.imageBytes.toByteArray()
                        add(
                            InfoExtractionInput(
                                null,
                                BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size),
                            )
                        )
                    }
                    if (input.textContent.isNotEmpty()) {
                        add(InfoExtractionInput(input.textContent, null))
                    }
                    if (input.systemLanguage.isNotEmpty()) {
                        add(InfoExtractionInput(input.systemLanguage, null))
                    }
                    if (input.metadata.isNotEmpty()) {
                        add(InfoExtractionInput(input.metadata, null))
                    }
                    if (input.data.isNotEmpty()) {
                        add(InfoExtractionInput(input.data, null))
                    }
                },
            preferredImageHeight = PreferredImageSize.SIZE_768,
            preferredImageWidth = PreferredImageSize.SIZE_768,
        )
    }

    // TODO(samcackett@): Should ideally be private but @VisibleForTesting doesn't work
    fun postprocess(rawModelOutput: List<Info>?): MemoryGenerationResponse {
        val result = rawModelOutput?.joinToString("\n")?.trim()
        if (result.isNullOrEmpty()) {
            throw LlmException(
                listOf(ErrorProto.LlmErrorCode.LLM_ERROR_BAD_DATA),
                message = "MG LLM response is empty.",
            )
        }
        if (result.contains("<K_UNSAFE>")) {
            throw LlmException(listOf(ErrorProto.LlmErrorCode.LLM_ERROR_RESPONSE_NOT_SAFE))
        }
        val llmResponse = result.replace(NANO_V3_OUTPUT_ERROR_CONSTANT, " ")
        val resultMatcher = MG_GENERIC_RESULT_PATTERN.matcher(llmResponse)
        if (resultMatcher.find()) {
            val parsedResult = parseTsvMgLlmResult(resultMatcher.group(1)!!)
            // PC MG may evolve to have no title or summary, only entities are needed.
            require(
                !parsedResult.summary.isBlank() ||
                    !parsedResult.title.isBlank() ||
                    !parsedResult.entitiesList.isEmpty()
            ) {
                "Failed to parse any useful information from MG LLM result."
            }
            return parsedResult
        }
        throw LlmException(
            listOf(ErrorProto.LlmErrorCode.LLM_ERROR_BAD_DATA),
            message =
                "Failed to parse MG LLM response, response failed to match with MG_RESULT_PATTERN",
        )
    }

    private fun parseTsvMgLlmResult(mgLlmResponse: String): MemoryGenerationResponse {
        val validSections = setOf("TITLE", "SUMMARY", "ENTITIES")
        // This is to ensure to take the first value of the entire section in the case of a
        // repetition.
        // Taking the first value of the entire section as the probability that the data is complete
        // would be higher.
        val completedSections = mutableListOf<String>()
        var currentSection: String? = null
        val title: StringBuilder = StringBuilder()
        val summary: StringBuilder = StringBuilder()
        val entities = mutableListOf<MemoryGenerationProto.MgEntityData>()
        // entity_type	entity_value	entity_description	tag will be the first row after [ENTITIES].
        // We need to skip this row.
        var entityFieldHeaderLineSkipped = false

        for (line in mgLlmResponse.lines()) {
            if (line.startsWith("[") && line.endsWith("]")) {
                val maybeValidSection = line.substring(1, line.length - 1)
                when {
                    maybeValidSection in validSections &&
                        maybeValidSection !in completedSections -> {
                        currentSection = maybeValidSection
                        completedSections.add(currentSection)
                    }
                    maybeValidSection in validSections &&
                        maybeValidSection in completedSections -> {
                        currentSection = ""
                    }
                }
            } else {
                when (currentSection) {
                    "TITLE" -> {
                        title.append(line)
                        title.append("\n")
                    }
                    "SUMMARY" -> {
                        summary.append(line)
                        summary.append("\n")
                    }
                    "ENTITIES" -> {
                        if (!entityFieldHeaderLineSkipped) {
                            entityFieldHeaderLineSkipped = true
                        } else {
                            val entityFields = line.split("\t")
                            if (
                                entityFields.size == 4 &&
                                    entityFields[0].isNotBlank() &&
                                    entityFields[1].isNotBlank()
                            ) {
                                entities.add(
                                    MgEntityData.newBuilder()
                                        .setEntityType(entityFields[0])
                                        .setEntityValue(entityFields[1])
                                        .setEntityDescription(entityFields[2])
                                        .setEntityTag(entityFields[3])
                                        .build()
                                )
                            }
                        }
                    }
                }
            }
        }

        return MemoryGenerationResponse.newBuilder()
            .setTitle(title.toString().trim())
            .setSummary(summary.toString().trim())
            .addAllEntities(entities)
            .build()
    }

    companion object {
        private const val TAG = "InfoExtraction"
        // Nano v3 outputs random instances of "<binary data, 1 bytes>" along with the output. The
        // random output value is constant. Context: b/419337932.
        private const val NANO_V3_OUTPUT_ERROR_CONSTANT = "<binary data, 1 bytes>"

        private const val REGEX_FLAG = Pattern.CASE_INSENSITIVE or Pattern.DOTALL
        private val MG_GENERIC_RESULT_PATTERN: Pattern =
            Pattern.compile("""Info\{text=(.*)\}""", REGEX_FLAG)
    }
}
