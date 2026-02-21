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

package com.android.personalcontext.common.document

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.task.document.testing.FakeDocument
import com.android.personalcontext.task.document.testing.FakeDocumentAccessor
import com.google.common.truth.Truth.assertThat
import javax.inject.Provider
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentManagerTest {

    private val fakeDocumentAccessor: FakeDocumentAccessor = FakeDocumentAccessor()
    private val testAccessorMap: Map<Class<*>, Provider<DocumentAccessor<*>>> =
        mapOf(FakeDocument::class.java to Provider { fakeDocumentAccessor })
    private val documentManager: CachedDocumentManager = CachedDocumentManagerImpl(testAccessorMap)

    @Before
    fun setUp() = runTest {
        val unused1 =
            fakeDocumentAccessor.createDocument(FakeDocument(id = "123", content = "test123"))
        val unused2 =
            fakeDocumentAccessor.createDocument(FakeDocument(id = "456", content = "test456"))
    }

    @Test
    fun openExistingDocument_expectedResult() = runTest {
        val documentId = FakeDocument.TYPE.createId("1000")
        documentManager.openDocument(documentId)
        // open document again.
        documentManager.openDocument(documentId)
    }

    @Test
    fun getDocumentOnce_expectedResult() = runTest {
        val documentId = FakeDocument.TYPE.createId("123")
        val document =
            documentManager.getImmutableDocuments<FakeDocument>(listOf(documentId)).firstOrNull()
        assertThat(document).isNotNull()
        assertThat(document?.content).isEqualTo("test123")
    }

    @Test
    fun getDocumentMultipleTimes_expectedResult() = runTest {
        val documentId = FakeDocument.TYPE.createId("123")
        var document =
            documentManager.getImmutableDocuments<FakeDocument>(listOf(documentId)).firstOrNull()
        // Access another 10 times from data manager, and check the result comes from cache, not the
        // accessor again.
        for (i in 1..10) {
            document =
                documentManager
                    .getImmutableDocuments<FakeDocument>(listOf(documentId))
                    .firstOrNull()
        }

        assertThat(document).isNotNull()
        assertThat(document?.content).isEqualTo("test123")
        assertThat(fakeDocumentAccessor.getDocumentCount(documentId)).isEqualTo(1)
    }

    @Test
    fun getMultipleDocuments_expectedResult() = runTest {
        val documentId = FakeDocument.TYPE.createId("123")
        var document =
            documentManager.getImmutableDocuments<FakeDocument>(listOf(documentId)).firstOrNull()
        // Access another 10 times from data manager, and check the result comes from cache, not the
        // accessor again.
        for (i in 1..10) {
            document =
                documentManager
                    .getImmutableDocuments<FakeDocument>(listOf(documentId))
                    .firstOrNull()
        }

        assertThat(document).isNotNull()
        assertThat(document?.content).isEqualTo("test123")
        assertThat(fakeDocumentAccessor.getDocumentCount(documentId)).isEqualTo(1)

        // Get another document.
        val documentId2 = FakeDocument.TYPE.createId("456")
        var document2 =
            documentManager.getImmutableDocuments<FakeDocument>(listOf(documentId2)).firstOrNull()
        // Access another 10 times from data manager, and check the result comes from cache, not the
        // accessor again.
        for (i in 1..10) {
            document2 =
                documentManager
                    .getImmutableDocuments<FakeDocument>(listOf(documentId2))
                    .firstOrNull()
        }

        assertThat(document2).isNotNull()
        assertThat(document2?.content).isEqualTo("test456")
        assertThat(fakeDocumentAccessor.getDocumentCount(documentId2)).isEqualTo(1)
    }

    @Test
    fun updateDocument_expectedResult() = runTest {
        val documentId = FakeDocument.TYPE.createId("1000")
        val unused = documentManager.openDocument(documentId)
        documentManager.updateDocument(
            partialUpdate = FakeDocument(documentId.id, content = "new content"),
            fieldsToUpdate = setOf(FakeDocumentAccessor.CONTENT_FIELD),
        )
        documentManager.commit()
        val document = documentManager.getMutatingDocument<FakeDocument>()
        assertThat(document).isNotNull()
        assertThat(document?.content).isEqualTo("new content")
        // Get accessor should not be called.
        assertThat(fakeDocumentAccessor.getDocumentCount(documentId)).isEqualTo(0)
        // Check the document is committed.
        assertThat(fakeDocumentAccessor.getDocument(documentId)?.content).isEqualTo("new content")
    }

    @Test
    fun updateWholeDocument_expectedResult() = runTest {
        val documentId = FakeDocument.TYPE.createId("1000")
        val unused = documentManager.openDocument(documentId)
        documentManager.updateDocument(
            documentWithUpdates = FakeDocument(documentId.id, content = "new content")
        )
        documentManager.commit()
        val document = documentManager.getMutatingDocument<FakeDocument>()
        assertThat(document).isNotNull()
        assertThat(document?.content).isEqualTo("new content")
        // Get accessor should not be called.
        assertThat(fakeDocumentAccessor.getDocumentCount(documentId)).isEqualTo(0)
        // Check the document is committed.
        assertThat(fakeDocumentAccessor.getDocument(documentId)?.content).isEqualTo("new content")
    }

    @Test
    fun updateDocument_withoutCreationFirst() = runTest {
        val documentId = FakeDocument.TYPE.createId("non-existent")
        documentManager.updateDocument(
            partialUpdate = FakeDocument(documentId.id, content = "test"),
            fieldsToUpdate = setOf(FakeDocumentAccessor.CONTENT_FIELD),
        )
    }
}
