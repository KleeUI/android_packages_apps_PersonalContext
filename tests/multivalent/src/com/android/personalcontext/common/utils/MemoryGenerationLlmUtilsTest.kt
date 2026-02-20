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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.memorygeneration.annotators.syncer.MessageGrouperImplTest.FakeTimeSource
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.util.TimeZone
import kotlin.test.assertFailsWith
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class MemoryGenerationLlmUtilsTest {
    private lateinit var timeSource: FakeTimeSource
    private val genericDatetimeHelper = mock<GenericDatetimeHelper>()
    private val airportTimezoneRepo = AirportTimezoneRepo(mock())
    private val memoryGenerationSanitizer =
        MemoryGenerationSanitizer(genericDatetimeHelper, airportTimezoneRepo)
    private val memoryGenerationLlmUtils: MemoryGenerationLlmUtils =
        MemoryGenerationLlmUtils(memoryGenerationSanitizer)

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        timeSource = FakeTimeSource()
        timeSource.setNow(Instant.ofEpochMilli(1000L))
    }

    @Test
    fun parseTsvLlmResponse_validTsvAllSections_returnResult() {
        val tsvAllSections =
            "[TITLE]\n" +
                "Lost Watch at The Nines Hotel\n" +
                "[SUMMARY]\n" +
                "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].\n" +
                "[ENTITIES]\n" +
                "entity_type\tentity_value\tentity_description\ttag\n" +
                "PERSON_NAME\tRobert Jones\tRobert Jones reported losing his watch at The Nines hotel.\tRobert Jones\n" +
                "PERSON_EMAIL\trobert.jones@email.com\tThe email address of Robert Jones is robert.jones@email.com.\tRobert Jones\n"
        val validTsvAllSectionsParserInput = "Info{text= \n${tsvAllSections}\n }"
        val validTsvAllSectionsParserOutput =
            MgResultData(
                source = null,
                title = "Lost Watch at The Nines Hotel",
                summary =
                    "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].",
                entities =
                    listOf(
                        MgEntityData(
                            entityType = "PERSON_NAME",
                            entityValue = "Robert Jones",
                            entityDescription =
                                "Robert Jones reported losing his watch at The Nines hotel.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                        MgEntityData(
                            entityType = "PERSON_EMAIL",
                            entityValue = "robert.jones@email.com",
                            entityDescription =
                                "The email address of Robert Jones is robert.jones@email.com.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                    ),
            )

        assertThat(
                memoryGenerationLlmUtils.parseMgLlmResponse(
                    validTsvAllSectionsParserInput,
                    SOURCE_TIME_MS,
                )
            )
            .isEqualTo(validTsvAllSectionsParserOutput)
    }

    @Test
    fun parseTsvLlmResponse_validTsvAllSections_ignoreNoEntityTypeRow_returnResult() {
        val tsvAllSections =
            "[TITLE]\n" +
                "Lost Watch at The Nines Hotel\n" +
                "[SUMMARY]\n" +
                "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].\n" +
                "[ENTITIES]\n" +
                "entity_type\tentity_value\tentity_description\ttag\n" +
                " \tRobert Jones\tRobert Jones reported losing his watch at The Nines hotel.\tRobert Jones\n" +
                "PERSON_EMAIL\trobert.jones@email.com\tThe email address of Robert Jones is robert.jones@email.com.\tRobert Jones\n"
        val validTsvAllSectionsParserInput = "Info{text= \n${tsvAllSections}\n }"
        val validTsvAllSectionsParserOutput =
            MgResultData(
                source = null,
                title = "Lost Watch at The Nines Hotel",
                summary =
                    "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].",
                entities =
                    listOf(
                        MgEntityData(
                            entityType = "PERSON_EMAIL",
                            entityValue = "robert.jones@email.com",
                            entityDescription =
                                "The email address of Robert Jones is robert.jones@email.com.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        )
                    ),
            )

        assertThat(
                memoryGenerationLlmUtils.parseMgLlmResponse(
                    validTsvAllSectionsParserInput,
                    SOURCE_TIME_MS,
                )
            )
            .isEqualTo(validTsvAllSectionsParserOutput)
    }

    @Test
    fun parseTsvLlmResponse_validTsvNoTitle_returnResult() {
        val tsvNoTitle =
            "[SUMMARY]\n" +
                "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].\n" +
                "[ENTITIES]\n" +
                "entity_type\tentity_value\tentity_description\ttag\n" +
                "PERSON_NAME\tRobert Jones\tRobert Jones reported losing his watch at The Nines hotel.\tRobert Jones\n" +
                "PERSON_EMAIL\trobert.jones@email.com\tThe email address of Robert Jones is robert.jones@email.com.\tRobert Jones\n"
        val validTsvNoTitleParserInput = "Info{text= \n${tsvNoTitle}\n }"
        val validTsvNoTitleParserOutput =
            MgResultData(
                source = null,
                title = "",
                summary =
                    "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].",
                entities =
                    listOf(
                        MgEntityData(
                            entityType = "PERSON_NAME",
                            entityValue = "Robert Jones",
                            entityDescription =
                                "Robert Jones reported losing his watch at The Nines hotel.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                        MgEntityData(
                            entityType = "PERSON_EMAIL",
                            entityValue = "robert.jones@email.com",
                            entityDescription =
                                "The email address of Robert Jones is robert.jones@email.com.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                    ),
            )

        assertThat(
                memoryGenerationLlmUtils.parseMgLlmResponse(
                    validTsvNoTitleParserInput,
                    SOURCE_TIME_MS,
                )
            )
            .isEqualTo(validTsvNoTitleParserOutput)
    }

    @Test
    fun parseTsvLlmResponse_validTsvNoEntities_returnResult() {
        val tsvAllSections =
            "[TITLE]\n" +
                "Lost Watch at The Nines Hotel\n" +
                "[SUMMARY]\n" +
                "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].\n"
        val validTsvNoEntitiesParserInput = "Info{text= \n${tsvAllSections}\n }"
        val validTsvNoEntitiesParserOutput =
            MgResultData(
                source = null,
                title = "Lost Watch at The Nines Hotel",
                summary =
                    "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].",
            )

        assertThat(
                memoryGenerationLlmUtils.parseMgLlmResponse(
                    validTsvNoEntitiesParserInput,
                    SOURCE_TIME_MS,
                )
            )
            .isEqualTo(validTsvNoEntitiesParserOutput)
    }

    @Test
    fun parseTsvLlmResponse_invalidTsvOnlyEntities_returnResult() {
        val tsvOnlyEntities =
            "[ENTITIES]\n" +
                "entity_type\tentity_value\tentity_description\ttag\n" +
                "PERSON_NAME\tRobert Jones\tRobert Jones reported losing his watch at The Nines hotel.\tRobert Jones\n" +
                "PERSON_EMAIL\trobert.jones@email.com\tThe email address of Robert Jones is robert.jones@email.com.\tRobert Jones\n"
        val validTsvOnlyEntitiesParserInput = "Info{text= \n${tsvOnlyEntities}\n }"
        val validTsvOnlyEntitiesParserOutput =
            MgResultData(
                title = "",
                summary = "",
                entities =
                    listOf(
                        MgEntityData(
                            entityType = "PERSON_NAME",
                            entityValue = "Robert Jones",
                            entityDescription =
                                "Robert Jones reported losing his watch at The Nines hotel.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                        MgEntityData(
                            entityType = "PERSON_EMAIL",
                            entityValue = "robert.jones@email.com",
                            entityDescription =
                                "The email address of Robert Jones is robert.jones@email.com.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                    ),
            )

        assertThat(
                memoryGenerationLlmUtils.parseMgLlmResponse(
                    validTsvOnlyEntitiesParserInput,
                    SOURCE_TIME_MS,
                )
            )
            .isEqualTo(validTsvOnlyEntitiesParserOutput)
    }

    @Test
    fun parseTsvLlmResponse_invalidTsv_returnResult() {
        val tsvAllSections =
            "[TITLE]\n" +
                "Lost Watch at The Nines Hotel\n" +
                "[SUMMARY]\n" +
                "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].\n" +
                "[ENTITIES]\n" +
                "entity_type\tentity_value\tentity_description\ttag\n" +
                "PERSON_NAME\tRobert Jones\tRobert Jones reported losing his watch at The Nines hotel.\tRobert Jones\n" +
                "PERSON_EMAIL\trobert.jones@email.com\tThe email address of Robert Jones is robert.jones@email.com.\tRobert Jones\n"
        val validTsvAllSectionsParserInput = "Info{text= \n${tsvAllSections}\n "

        assertFailsWith<IllegalArgumentException> {
            memoryGenerationLlmUtils.parseMgLlmResponse(
                validTsvAllSectionsParserInput,
                SOURCE_TIME_MS,
            )
        }
    }

    @Test
    fun parseMgLlmResponse_emptyInput_throwsException() {
        assertFailsWith<IllegalArgumentException>(
            "Failed to parse MG LLM response because it's empty."
        ) {
            memoryGenerationLlmUtils.parseMgLlmResponse("", SOURCE_TIME_MS)
        }
    }

    @Test
    fun parseMgLlmResponse_noMatcherFound_throwsException() {
        val responseWithoutPattern = "This response is not valid"
        assertFailsWith<IllegalArgumentException>(
            "Failed to parse MG LLM response, response failed to match with MG_RESULT_PATTERN"
        ) {
            memoryGenerationLlmUtils.parseMgLlmResponse(responseWithoutPattern, SOURCE_TIME_MS)
        }
    }

    @Test
    fun parseMgLlmResponse_removesNanoErrorConstant_parsesCorrectly() {
        val responseWithNanoError =
            "Info{text=[TITLE]\nMy Title<binary data, 1 bytes>\n[SUMMARY]\nMy Summary}"
        val result =
            memoryGenerationLlmUtils.parseMgLlmResponse(responseWithNanoError, SOURCE_TIME_MS)
        assertThat(result.title).isEqualTo("My Title")
        assertThat(result.summary).isEqualTo("My Summary")
    }

    @Test
    fun parseMgLlmResponseFromServer_invalidJsonInBlock_throwsException() {
        val input = "```json\n{ not_valid_json: }\n```"
        val exception =
            assertThrows(IllegalArgumentException::class.java) {
                memoryGenerationLlmUtils.parseMgLlmResponseFromRemote(input, SOURCE_TIME_MS)
            }
        assertThat(exception).hasMessageThat().startsWith("Failed to parse MG LLM JSON response:")
    }

    @Test
    fun mgData_getTextForSafety_returnsCombinedText() {
        val entity1 =
            MgEntityData(
                entityValue = "Value1",
                entityDescription = "Description1",
                entityTag = "Tag1",
            )
        val entity2 = MgEntityData(entityValue = "Value2", entityDescription = "Description2")
        val mgData =
            MgResultData(title = "Title", summary = "Summary", entities = listOf(entity1, entity2))

        val expectedSafetyText = "Title\nSummary\nValue1\nDescription1\nTag1\nValue2\nDescription2"
        assertThat(mgData.getTextForSafety()).isEqualTo(expectedSafetyText)
    }

    @Test
    fun mgResultData_toDebugString_returnsCorrectString() {
        val mgResultData =
            MgResultData(
                source = "test_source",
                title = "test_title",
                summary = "test_summary",
                entities =
                    listOf(
                        MgEntityData(
                            entityType = "test_entity_type",
                            entityValue = "test_entity_value",
                            entityDescription = "test_entity_description",
                            entityTag = "test_entity_tag",
                            entityTimeMs = 1234567890L,
                        )
                    ),
            )
        val expectedDebugString =
            """
                Source: test_source
                Title: test_title
                Summary: test_summary
                entityType: test_entity_type
            entityValue: test_entity_value
            entityDescription: test_entity_description
            entityTag: test_entity_tag
            entityTimeMs: 1234567890
            """
                .trimIndent()

        assertThat(mgResultData.toDebugString()).isEqualTo(expectedDebugString)
    }

    @Test
    fun mgEntityData_toDebugString_returnsCorrectString() {
        val mgEntityData =
            MgEntityData(
                entityType = "test_entity_type",
                entityValue = "test_entity_value",
                entityDescription = "test_entity_description",
                entityTag = "test_entity_tag",
                entityTimeMs = 1234567890L,
            )
        val expectedDebugString =
            """
            entityType: test_entity_type
            entityValue: test_entity_value
            entityDescription: test_entity_description
            entityTag: test_entity_tag
            entityTimeMs: 1234567890
            """
                .trimIndent()

        assertThat(mgEntityData.toDebugString()).isEqualTo(expectedDebugString)
    }

    @Test
    fun parseTsvLlmResponse_pixelAiFeature8_returnResult() {
        val tsvAllSections =
            "[TITLE]\n" +
                "Lost Watch at The Nines Hotel\n" +
                "[SUMMARY]\n" +
                "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].\n" +
                "[ENTITIES]\n" +
                "entity_type\tentity_value\tentity_description\ttag\n" +
                "PERSON_NAME\tRobert Jones\tRobert Jones reported losing his watch at The Nines hotel.\tRobert Jones\n" +
                "PERSON_EMAIL\trobert.jones@email.com\tThe email address of Robert Jones is robert.jones@email.com.\tRobert Jones\n"
        val validTsvAllSectionsParserInput = "Info{text= \n${tsvAllSections}\n }"
        val validTsvAllSectionsParserOutput =
            MgResultData(
                source = null,
                title = "Lost Watch at The Nines Hotel",
                summary =
                    "Robert Jones (robert.jones@email.com) lost his watch on Sunday, October 15, 2023 at The Nines hotel, where he was a guest earlier that day. The watch is a [Watch Description - e.g., silver Citizen Eco-Drive with a brown leather strap].",
                entities =
                    listOf(
                        MgEntityData(
                            entityType = "PERSON_NAME",
                            entityValue = "Robert Jones",
                            entityDescription =
                                "Robert Jones reported losing his watch at The Nines hotel.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                        MgEntityData(
                            entityType = "PERSON_EMAIL",
                            entityValue = "robert.jones@email.com",
                            entityDescription =
                                "The email address of Robert Jones is robert.jones@email.com.",
                            entityTag = "Robert Jones",
                            entityTimeMs = null,
                        ),
                    ),
            )

        assertThat(
                memoryGenerationLlmUtils.parseMgLlmResponse(
                    validTsvAllSectionsParserInput,
                    SOURCE_TIME_MS,
                )
            )
            .isEqualTo(validTsvAllSectionsParserOutput)
    }

    private companion object {
        const val SOURCE_TIME_MS = 1000L
    }
}
