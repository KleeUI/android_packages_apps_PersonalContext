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

package com.android.personalcontext.common.utils

import java.util.regex.Pattern
import javax.inject.Inject
import org.json.JSONException
import org.json.JSONObject

/** Memory Generation LLM parser utils. */
class MemoryGenerationLlmUtils
@Inject
internal constructor(private val memoryGenerationSanitizer: MemoryGenerationSanitizer) {
    companion object {
        private const val REGEX_FLAG = Pattern.CASE_INSENSITIVE or Pattern.DOTALL
        private val MG_GENERIC_RESULT_PATTERN: Pattern =
            Pattern.compile("""Info\{text=(.*)\}""", REGEX_FLAG)
        private val MG_REMOTE_RESULT_PATTERN: Pattern =
            Pattern.compile(""".*```json\s*(.*?)\s*```.*""", REGEX_FLAG)
        // Nano v3 outputs random instances of "<binary data, 1 bytes>" along with the output. The
        // random
        // output value is constant. Context: b/419337932.
        private const val NANO_V3_OUTPUT_ERROR_CONSTANT = "<binary data, 1 bytes>"

        // JSON keys
        private const val KEY_SOURCE = "source"
        private const val KEY_TITLE = "title"
        private const val KEY_SUMMARY = "summary"
        private const val KEY_ENTITIES = "entities"
        private const val KEY_ENTITY_TYPE = "entity_type"
        private const val KEY_ENTITY_VALUE = "entity_value"
        private const val KEY_ENTITY_DESCRIPTION = "entity_description"
        private const val KEY_TAG = "tag"
    }

    /**
     * Parses the response from Memory Generation (MG) LLM output.
     *
     * @param mgLlmResponse The MG LLM response from AICore.
     * @param aiCoreFeatureIdWithVersion The AI Core feature ID and version.
     * @param sourceDataTimeMs The timestamp in milliseconds of the source data.
     * @return A [MgResultData] object containing the parsed data.
     * @throws IllegalArgumentException if the response cannot parse.
     */
    // TODO(desmondyao): b/474496705 - Remove this once we fully migrate to the new parser.
    fun parseMgLlmResponse(mgLlmResponse: String, sourceDataTimeMs: Long): MgResultData {
        val parsedMgLlmResult: MgResultData
        if (mgLlmResponse.isEmpty()) {
            throw IllegalArgumentException("Failed to parse MG LLM response because it's empty.")
        }
        // Nano v3 outputs random instances of "<binary data, 1 bytes>" along with the output. Check
        // and
        // replace such instances with " ". Context: b/419337932.
        val llmResponse = mgLlmResponse.replace(NANO_V3_OUTPUT_ERROR_CONSTANT, " ")

        val aiCoreLlmResultMatcher = MG_GENERIC_RESULT_PATTERN.matcher(llmResponse)

        if (aiCoreLlmResultMatcher.find()) {
            parsedMgLlmResult = parseTsvMgLlmResult(aiCoreLlmResultMatcher.group(1)!!)
        } else {
            throw IllegalArgumentException(
                "Failed to parse MG LLM response, response failed to match with MG_RESULT_PATTERN"
            )
        }
        // PC MG may evolve to have no title or summary, only entities are needed.
        require(
            !parsedMgLlmResult.summary.isNullOrBlank() ||
                !parsedMgLlmResult.title.isNullOrBlank() ||
                !parsedMgLlmResult.entities.isNullOrEmpty()
        ) {
            "Failed to parse any useful information from MG LLM."
        }
        // Sanitize entities in place.
        memoryGenerationSanitizer.sanitizeEntitiesInMgResultData(
            parsedMgLlmResult,
            sourceDataTimeMs,
        )

        return parsedMgLlmResult
    }

    private fun parseJsonMgLlmResult(mgLlmResponse: String): MgResultData {
        try {
            val jsonObject = JSONObject(mgLlmResponse)

            val source = jsonObject.optString(KEY_SOURCE).ifEmpty { null }
            val title = jsonObject.optString(KEY_TITLE).ifEmpty { null }
            val summary = jsonObject.optString(KEY_SUMMARY).ifEmpty { null }

            val entitiesArray = jsonObject.optJSONArray(KEY_ENTITIES)
            val entitiesList = mutableListOf<MgEntityData>()

            if (entitiesArray != null) {
                for (i in 0 until entitiesArray.length()) {
                    val entityObject = entitiesArray.getJSONObject(i)
                    val entityType = entityObject.optString(KEY_ENTITY_TYPE).ifEmpty { null }
                    val entityValue = entityObject.optString(KEY_ENTITY_VALUE).ifEmpty { null }
                    val entityDescription =
                        entityObject.optString(KEY_ENTITY_DESCRIPTION).ifEmpty { null }
                    val entityTag = entityObject.optString(KEY_TAG).ifEmpty { null }

                    entitiesList.add(
                        MgEntityData(
                            entityType = entityType,
                            entityValue = entityValue,
                            entityDescription = entityDescription,
                            entityTag = entityTag,
                        )
                    )
                }
            }

            return MgResultData(
                source = source,
                title = title,
                summary = summary,
                entities = entitiesList.ifEmpty { null },
            )
        } catch (e: JSONException) {
            // Log a warning if you have a logger instance
            // logger.atNonPii(Level.WARNING).withCause(e).log("Parse error")
            throw IllegalArgumentException(
                "Failed to parse MG LLM JSON response: $mgLlmResponse",
                e,
            )
        }
    }

    /**
     * Parses the JSON response from Memory Generation (MG) LLM output from server.
     *
     * @return A [MgResultData] object containing the parsed data.
     * @throws IllegalArgumentException if the response cannot parse.
     */
    fun parseMgLlmResponseFromRemote(mgLlmResponse: String, sourceDataTimeMs: Long): MgResultData {
        if (mgLlmResponse.isEmpty()) {
            throw IllegalArgumentException("Failed to parse empty MG LLM response from server.")
        }

        val remoteResultMatcher = MG_REMOTE_RESULT_PATTERN.matcher(mgLlmResponse)
        if (!remoteResultMatcher.find()) {
            throw IllegalArgumentException(
                "Failed to find MG LLM JSON block in response: $mgLlmResponse"
            )
        }

        val jsonContent = remoteResultMatcher.group(1)!!
        val parsedMgLlmResult = parseJsonMgLlmResult(jsonContent)

        // PC MG may evolve to have no title or summary, only entities are needed.
        require(
            !parsedMgLlmResult.summary.isNullOrBlank() ||
                !parsedMgLlmResult.title.isNullOrBlank() ||
                !parsedMgLlmResult.entities.isNullOrEmpty()
        ) {
            "Failed to parse any useful information from MG LLM."
        }

        // Sanitizes entities, and drops if the entity doesn't follow required format.
        // Apply it to all MG outputs.
        val originalEntities = parsedMgLlmResult.entities
        if (originalEntities != null) {
            parsedMgLlmResult.entities =
                memoryGenerationSanitizer.sanitizeEntities(originalEntities, sourceDataTimeMs)
        }

        return parsedMgLlmResult
    }

    // TODO(desmondyao): b/474496705 - Remove this once we fully migrate to the new adapter.
    private fun parseTsvMgLlmResult(mgLlmResponse: String): MgResultData {
        val validSections = setOf("TITLE", "SUMMARY", "ENTITIES")
        // This is to ensure to take the first value of the entire section in the case of a
        // repetition.
        // Taking the first value of the entire section as the probability that the data is complete
        // would be higher.
        val completedSections = mutableListOf<String>()
        var currentSection: String? = null
        val title: StringBuilder = StringBuilder()
        var summary: StringBuilder = StringBuilder()
        val entities = mutableListOf<MgEntityData>()
        // entity_type	entity_value	entity_description	tag will be the first row after [ENTITIES].
        // We
        // need to skip this row.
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
                                    MgEntityData(
                                        entityType = entityFields[0],
                                        entityValue = entityFields[1],
                                        entityDescription = entityFields[2],
                                        entityTag = entityFields[3],
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        return MgResultData(
            title = title.toString().trim(),
            summary = summary.toString().trim(),
            entities = if (entities.isEmpty()) null else entities,
        )
    }
}
