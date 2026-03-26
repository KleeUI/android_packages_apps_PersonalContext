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

package com.android.personalcontext.task.processor.memorygeneration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.utils.MgEntityData
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.storage.appsearch.documents.l1.Person
import com.android.personalcontext.task.processor.memorygeneration.entitymappers.MapperType
import com.android.personalcontext.task.processor.memorygeneration.entitymappers.PersonMapper
import com.google.common.truth.Truth.assertThat
import javax.inject.Provider
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AceDocumentConverterImplTest {

    private val converter =
        AceDocumentConverterImpl(
            mapOf(MapperType.PERSON to Provider { PersonMapper }),
            object : UuidGenerator<String> {
                override fun randomUUID(): String = PERSON_ID
            },
        )

    @Test
    fun convertMgEntitiesToAceDocuments_emptyList_returnsEmpty() {
        val result = converter.convertMgEntitiesToAceDocuments("", emptyList())

        assertThat(result).isEmpty()
    }

    @Test
    fun convertMgEntitiesToAceDocuments_noSuitableMapper_returnsEmpty() {
        val entities = listOf(MgEntityData("UNKNOWN_TYPE", "some value", entityTag = "tag1"))

        val result = converter.convertMgEntitiesToAceDocuments("", entities)

        assertThat(result).isEmpty()
    }

    @Test
    fun convertMgEntitiesToAceDocuments_blankTag_isSkipped() {
        val entities = listOf(MgEntityData("PERSON_NAME", "Test User", entityTag = "  "))

        val result = converter.convertMgEntitiesToAceDocuments("", entities)

        assertThat(result).isEmpty()
    }

    @Test
    fun convertMgEntitiesToAceDocuments_personEntities_usesPersonMapper() {
        val entities = listOf(MgEntityData("PERSON_NAME", "Test User", entityTag = "p1"))
        val expectedPerson =
            Person(
                id = PERSON_ID,
                namespace = "ANDROID_CONTEXT_ENGINE",
                fullName = "Test User",
                summary = "Test User",
            )

        val result = converter.convertMgEntitiesToAceDocuments("Test User", entities)

        assertThat(result).containsExactly(expectedPerson)
    }

    companion object {
        private const val PERSON_ID = "FAKE_RANDOM_ID"
    }
}
