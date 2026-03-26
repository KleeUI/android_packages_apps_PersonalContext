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

package com.android.personalcontext.storage.appsearch

import androidx.appsearch.app.AppSearchBatchResult
import androidx.appsearch.app.AppSearchSession
import androidx.appsearch.app.Features
import androidx.appsearch.app.GenericDocument
import androidx.appsearch.app.GetByDocumentIdRequest
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.RemoveByDocumentIdRequest
import androidx.appsearch.app.SearchResult
import androidx.appsearch.app.SearchResults
import androidx.appsearch.app.SearchSpec
import androidx.appsearch.exceptions.AppSearchException
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.common.uuidgenerator.UuidGenerator
import com.android.personalcontext.storage.appsearch.documents.MemoryDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryEntityDocument
import com.android.personalcontext.storage.appsearch.documents.MemoryWrapperDocument
import com.google.common.collect.ImmutableList
import com.google.common.truth.Truth.assertThat
import com.google.common.util.concurrent.Futures
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MemoryAppSearchManagerImplTest {

    private lateinit var memoryAppSearchManager: MemoryAppSearchManagerImpl
    private val mockAppSearchSession: AppSearchSession = mock()
    private val mockGlobalSearchSession: GlobalSearchSession = mock()
    private val mockAppSearchSessionProvider: AppSearchSessionProvider = mock {
        onBlocking { getAppSearchSession() } doReturn mockAppSearchSession
        onBlocking { getGlobalSearchSession() } doReturn mockGlobalSearchSession
    }
    private val mockUuidGenerator: UuidGenerator<String> = mock()
    private val mockFeatures: Features = mock()
    private val mockSearchResults: SearchResults = mock()

    @Before
    fun setUp() {
        memoryAppSearchManager =
            MemoryAppSearchManagerImpl(mockUuidGenerator, mockAppSearchSessionProvider)

        // Stub feature checks
        whenever(mockAppSearchSession.features).thenReturn(mockFeatures)
        whenever(mockFeatures.isFeatureSupported(Features.VERBATIM_SEARCH)).thenReturn(true)

        // Stub AppSearchSession removeAsync to return a successful empty result
        val emptyRemoveResult = AppSearchBatchResult.Builder<String, Void>().build()
        val removeResultFuture = Futures.immediateFuture(emptyRemoveResult)

        whenever(mockAppSearchSession.removeAsync(any<RemoveByDocumentIdRequest>()))
            .thenReturn(removeResultFuture)
    }

    private fun createMockGenericDocument(id: String, entityIds: List<String>): GenericDocument {
        return GenericDocument.Builder<GenericDocument.Builder<*>>(
                MemoryDocument.NAMESPACE,
                id,
                MemoryDocument.SCHEMA_NAME,
            )
            .setPropertyString("entityIds", *entityIds.toTypedArray())
            .setPropertyString("memoryGenerationTag", Constants.MEMORY_GENERATION_TAG)
            .build()
    }

    @Test
    fun deleteMemoryByGenerationTag_featureNotSupported_doesNotDelete() = runTest {
        whenever(mockFeatures.isFeatureSupported(Features.VERBATIM_SEARCH)).thenReturn(false)
        val testTag = "TEST_TAG"

        memoryAppSearchManager.deleteMemoryByGenerationTag(testTag)

        verify(mockAppSearchSession, never()).search(any(), any())
        verify(mockAppSearchSession, never()).removeAsync(any<RemoveByDocumentIdRequest>())
    }

    @Test
    fun deleteMemoryByGenerationTag_noMatchingDocs_doesNotDelete() = runTest {
        val testTag = "NON_EXISTENT_TAG"
        val query = "memoryGenerationTag:\"$testTag\""

        whenever(mockAppSearchSession.search(eq(query), any())).thenReturn(mockSearchResults)
        whenever(mockSearchResults.nextPageAsync)
            .thenReturn(Futures.immediateFuture(ImmutableList.of()))

        memoryAppSearchManager.deleteMemoryByGenerationTag(testTag)

        verify(mockAppSearchSession).search(eq(query), any())
        verify(mockAppSearchSession, never()).removeAsync(any<RemoveByDocumentIdRequest>())
    }

    @Test
    fun deleteMemoryByGenerationTag_matchingDocsFound_deletesMemoriesAndEntities() = runTest {
        val testTag = Constants.MEMORY_GENERATION_TAG
        val query = "memoryGenerationTag:\"$testTag\""

        val searchSpecCaptor = argumentCaptor<SearchSpec>()
        val removeByIdRequestCaptor = argumentCaptor<RemoveByDocumentIdRequest>()

        // Mock Generic Documents representing the fetched Memories
        val doc1 = createMockGenericDocument("mem1", listOf("entity1", "person1"))
        val doc2 = createMockGenericDocument("mem2", listOf("person2"))
        val doc3 = createMockGenericDocument("mem3", listOf("person1")) // Duplicate entityId

        // Mock Search Results
        val result1 = SearchResult.Builder("pkg", "db").setGenericDocument(doc1).build()
        val result2 = SearchResult.Builder("pkg", "db").setGenericDocument(doc2).build()
        val result3 = SearchResult.Builder("pkg", "db").setGenericDocument(doc3).build()

        whenever(mockAppSearchSession.search(eq(query), any())).thenReturn(mockSearchResults)
        whenever(mockSearchResults.nextPageAsync)
            .thenReturn(Futures.immediateFuture(ImmutableList.of(result1, result2)))
            .thenReturn(Futures.immediateFuture(ImmutableList.of(result3)))
            .thenReturn(Futures.immediateFuture(ImmutableList.of()))

        // Mock getByIdsTyped for deleteMemory so it can successfully extract the entityIds
        val batchResult =
            AppSearchBatchResult.Builder<String, GenericDocument>()
                .setSuccess("mem1", doc1)
                .setSuccess("mem2", doc2)
                .setSuccess("mem3", doc3)
                .build()

        whenever(mockAppSearchSession.getByDocumentIdAsync(any<GetByDocumentIdRequest>()))
            .thenReturn(Futures.immediateFuture(batchResult))

        memoryAppSearchManager.deleteMemoryByGenerationTag(testTag)

        // Verify search was called correctly
        verify(mockAppSearchSession).search(eq(query), searchSpecCaptor.capture())
        val spec = searchSpecCaptor.firstValue
        assertThat(spec.filterNamespaces).containsExactly(MemoryDocument.NAMESPACE)
        assertThat(spec.getProjections()).containsExactly(MemoryDocument.SCHEMA_NAME, listOf("id"))
        assertThat(spec.isVerbatimSearchEnabled).isTrue()

        // Verify deleteMemory calls (MemoryDocuments + bridged entities)
        // Called exactly 3 times for: MemoryDocument, MemoryEntityDocument and AceEntityDocument
        verify(mockAppSearchSession, times(3)).removeAsync(removeByIdRequestCaptor.capture())

        val memoryIdsToDelete = listOf("mem1", "mem2", "mem3")
        val entityIdsToDelete = listOf("entity1", "person1", "person2")

        val removedMemoryIds = removeByIdRequestCaptor.allValues[0].ids
        val removedEntityIds = removeByIdRequestCaptor.allValues[1].ids

        // Assert Memories deletion
        assertThat(removedMemoryIds).containsExactlyElementsIn(memoryIdsToDelete)
        assertThat(removeByIdRequestCaptor.allValues[0].namespace)
            .isEqualTo(MemoryDocument.NAMESPACE)

        // Assert Entities deletion
        assertThat(removedEntityIds).containsExactlyElementsIn(entityIdsToDelete)
        assertThat(removeByIdRequestCaptor.allValues[1].namespace)
            .isEqualTo(MemoryEntityDocument.NAMESPACE)
        assertThat(removeByIdRequestCaptor.allValues[2].namespace)
            .isEqualTo(Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME)
    }

    @Test
    fun deleteMemoryByGenerationTag_searchFails_handlesException() = runTest {
        val testTag = "FAIL_TAG"
        val query = "memoryGenerationTag:\"$testTag\""

        whenever(mockAppSearchSession.search(eq(query), any())).thenReturn(mockSearchResults)
        whenever(mockSearchResults.nextPageAsync)
            .thenReturn(Futures.immediateFailedFuture(AppSearchException(0, "Search failed")))

        // Expect function to complete without throwing, and not attempt deletion
        memoryAppSearchManager.deleteMemoryByGenerationTag(testTag)

        verify(mockAppSearchSession).search(eq(query), any())
        verify(mockAppSearchSession, never()).removeAsync(any<RemoveByDocumentIdRequest>())
    }

    @Test
    fun insertMemory_successfullyInserts() = runTest {
        val memoryId = "memId1"
        val entityId = "entityId1"
        val aceEntityId = "aceEntityId1"
        val sourceNamespace = "MESSAGES"

        val memoryDocument = MemoryDocument(id = memoryId, sourceNamespace = sourceNamespace)
        val memoryEntityDocument =
            MemoryEntityDocument(
                id = entityId,
                parentMemoryId = memoryId,
                sourceNamespace = sourceNamespace,
            )
        val aceEntityDocument =
            GenericDocument.Builder<GenericDocument.Builder<*>>(
                    Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME,
                    aceEntityId,
                    "AceSchema",
                )
                .build()

        val memoryWrapperDocument =
            MemoryWrapperDocument(
                memoryDocument = memoryDocument,
                memoryEntityDocuments = listOf(memoryEntityDocument),
                aceEntityDocuments = listOf(aceEntityDocument),
            )

        // Mock getByIdsTyped for deleteMemory (called within insertMemory)
        val batchResult =
            AppSearchBatchResult.Builder<String, GenericDocument>()
                .setSuccess(
                    memoryId,
                    createMockGenericDocument(memoryId, listOf(entityId, aceEntityId)),
                )
                .build()
        whenever(mockAppSearchSession.getByDocumentIdAsync(any<GetByDocumentIdRequest>()))
            .thenReturn(Futures.immediateFuture(batchResult))

        // Mock putAsync
        val putResult = AppSearchBatchResult.Builder<String, Void>().build()
        whenever(mockAppSearchSession.putAsync(any()))
            .thenReturn(Futures.immediateFuture(putResult))

        memoryAppSearchManager.insertMemory(memoryWrapperDocument)

        // Verify deleteMemory was called for the existing memory
        verify(mockAppSearchSession, times(3)).removeAsync(any<RemoveByDocumentIdRequest>())

        // Verify putAsync was called with the correct documents
        val putRequestCaptor = argumentCaptor<PutDocumentsRequest>()
        verify(mockAppSearchSession).putAsync(putRequestCaptor.capture())
        val putRequest = putRequestCaptor.firstValue

        val documents = putRequest.genericDocuments
        assertThat(documents).hasSize(3)

        val putMemoryDoc = documents.find { it.schemaType == MemoryDocument.SCHEMA_NAME }!!
        val putMemoryEntityDoc =
            documents.find { it.schemaType == MemoryEntityDocument.SCHEMA_NAME }!!
        val putAceEntityDoc = documents.find { it.schemaType == "AceSchema" }!!

        assertThat(putMemoryDoc.id).isEqualTo(memoryId)
        assertThat(putMemoryDoc.namespace).isEqualTo(MemoryDocument.NAMESPACE)
        assertThat(putMemoryDoc.getPropertyStringArray("entityIds"))
            .asList()
            .containsExactly(entityId, aceEntityId)

        assertThat(putMemoryEntityDoc.id).isEqualTo(entityId)
        assertThat(putMemoryEntityDoc.namespace).isEqualTo(MemoryEntityDocument.NAMESPACE)
        assertThat(putMemoryEntityDoc.getPropertyString("parentMemoryId")).isEqualTo(memoryId)

        assertThat(putAceEntityDoc.id).isEqualTo(aceEntityId)
        assertThat(putAceEntityDoc.namespace)
            .isEqualTo(Constants.PERSONAL_CONTEXT_APPSEARCH_CONTEXT_NAME)
    }
}
