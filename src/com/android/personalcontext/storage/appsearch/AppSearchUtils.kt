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

import android.util.Log
import androidx.appsearch.app.AppSearchSession
import androidx.appsearch.app.GenericDocument
import androidx.appsearch.app.GetByDocumentIdRequest
import androidx.appsearch.app.GlobalSearchSession
import androidx.appsearch.app.PutDocumentsRequest
import androidx.appsearch.app.RemoveByDocumentIdRequest
import androidx.appsearch.app.SearchResult
import androidx.appsearch.app.SearchSpec
import com.android.personalcontext.storage.appsearch.AppSearchQuerySpec.GlobalGetDocSpec
import kotlinx.coroutines.guava.await

/** A common AppSearch utils shared by Pixel Screenshot, PSI, and Shared RAG Infra. */
object AppSearchUtils {
    private const val TAG = "AppSearchUtils"

    // The number of items to fetch per page.
    // If not set, default AppSearch page size is 10. Small page size increases getAll latency.
    private const val NUM_PAGE_SIZE = 1000

    // ==========================================
    //       AppSearchSession utils
    // ==========================================
    /**
     * Gets all data from a AppSearch namespace (table).
     *
     * @param appSearchSession the session to access to the AppSearch database.
     * @param namespace the namespace to search.
     * @param projections if not empty, only needs to fetch the fields in the projections.
     * @param schemaName the document schema name, need if projections is set.
     */
    suspend fun getAll(
        appSearchSession: AppSearchSession,
        namespace: String,
        projections: List<String> = emptyList(),
        schemaName: String = "",
    ): List<GenericDocument> {
        val allResults = mutableListOf<GenericDocument>()
        val searchSpecBuilder =
            SearchSpec.Builder()
                .addFilterNamespaces(namespace)
                .setResultCountPerPage(NUM_PAGE_SIZE)
                .setListFilterQueryLanguageEnabled(true)
                .setVerbatimSearchEnabled(true)
        if (projections.isNotEmpty()) {
            searchSpecBuilder.addProjection(schemaName, projections)
        }
        val searchResults = appSearchSession.search("", searchSpecBuilder.build())
        var pageResults: List<SearchResult> = searchResults.nextPageAsync.await()
        while (pageResults.isNotEmpty()) {
            allResults.addAll(pageResults.map { it.genericDocument })
            pageResults = searchResults.nextPageAsync.await() // Call next page until empty.
        }
        return allResults
    }

    /** Gets all data from a AppSearch namespace (table). Return in given class type. */
    suspend fun <T : Any> getAll(
        appSearchSession: AppSearchSession,
        namespace: String,
        clazz: Class<T>,
    ): List<T> = getAll(appSearchSession, namespace).map { it.toDocumentClass(clazz) }

    /** Gets all data from a AppSearch namespace (table). Return in given class type. */
    suspend inline fun <reified T> getAllTyped(
        appSearchSession: AppSearchSession,
        namespace: String,
    ): List<T> = getAll(appSearchSession, namespace).map { it.toDocumentClass(T::class.java) }

    /** Gets data by IDs from a AppSearch namespace (table). */
    suspend fun getByIds(
        appSearchSession: AppSearchSession,
        ids: List<String>,
        namespace: String,
    ): List<GenericDocument> {
        val getByIdsRequest = GetByDocumentIdRequest.Builder(namespace).addIds(ids).build()
        val document = appSearchSession.getByDocumentIdAsync(getByIdsRequest).await()
        return document.successes.values.toList()
    }

    /** Gets data by IDs from a AppSearch namespace (table), return in given class type. */
    suspend inline fun <reified T> getByIdsTyped(
        appSearchSession: AppSearchSession,
        ids: List<String>,
        namespace: String,
    ): List<T> =
        getByIds(appSearchSession, ids, namespace).map { it.toDocumentClass(T::class.java) }

    /** Deletes all data from a AppSearch namespace (table). */
    suspend fun deleteAll(
        appSearchSession: AppSearchSession,
        namespace: String,
        schemaNames: List<String> = emptyList(),
    ) {
        // removeAsync only respect search spec about namespace and query, will ignore the spec
        // about
        // scoring, ordering, snippet etc.
        val searchSpecBuilder = SearchSpec.Builder().addFilterNamespaces(namespace)
        if (schemaNames.isNotEmpty()) {
            searchSpecBuilder.addFilterSchemas(schemaNames)
        }
        appSearchSession.removeAsync("", searchSpecBuilder.build()).await()
        Log.i(
            TAG,
            String.format(
                "Removed all items from AppSearch namespace=%s, schemaNames=%s",
                namespace,
                schemaNames,
            ),
        )
    }

    suspend fun deleteByIds(
        appSearchSession: AppSearchSession,
        namespace: String,
        ids: List<String>,
    ) {
        val deleteRequest = RemoveByDocumentIdRequest.Builder(namespace).addIds(ids).build()
        appSearchSession.removeAsync(deleteRequest).await()
    }

    suspend fun <T : Any> save(appSearchSession: AppSearchSession, documents: List<T>) {
        val putRequest = PutDocumentsRequest.Builder().addDocuments(documents).build()
        appSearchSession.putAsync(putRequest).await()
    }

    // ==========================================
    //       GlobalSearchSession utils
    // ==========================================
    /**
     * Gets all data from a global AppSearch namespace (table) ordered by creation timestamp desc.
     * Caller needs to ensure it has reader access.
     */
    suspend fun getAll(
        globalSearchSession: GlobalSearchSession,
        querySpec: GlobalGetDocSpec,
    ): List<GenericDocument> {
        val namespace = querySpec.namespace
        val packageName = querySpec.packageName
        val schemaNames = querySpec.schemaNames
        val databaseName = querySpec.databaseName

        val allResults = mutableListOf<GenericDocument>()
        val searchSpecBuilder =
            SearchSpec.Builder()
                .addFilterPackageNames(listOf(packageName))
                .addFilterNamespaces(namespace)
                .setResultCountPerPage(NUM_PAGE_SIZE)
                .setListFilterQueryLanguageEnabled(true)
                .setVerbatimSearchEnabled(true)
                .setRankingStrategy("this.creationTimestamp()")
        if (schemaNames.isNotEmpty()) {
            searchSpecBuilder.addFilterSchemas(schemaNames)
        }
        val searchResults = globalSearchSession.search("", searchSpecBuilder.build())
        val maxResultCount = querySpec.maxResult
        var pageResults: List<SearchResult> = searchResults.nextPageAsync.await()
        while (pageResults.isNotEmpty()) {
            allResults.addAll(
                pageResults
                    // Filter by database name if set.
                    .filter { databaseName == null || it.databaseName == databaseName }
                    .map { it.genericDocument }
            )
            if (maxResultCount != null && allResults.size >= maxResultCount) {
                break
            }
            pageResults = searchResults.nextPageAsync.await() // Call next page until empty.
        }
        return if (maxResultCount == null) allResults else allResults.take(maxResultCount)
    }

    /**
     * Gets all data in given class format from a global AppSearch namespace (table). Caller needs
     * to ensure it has reader access.
     */
    suspend fun <T : Any> getAll(
        globalSearchSession: GlobalSearchSession,
        querySpec: GlobalGetDocSpec,
        clazz: Class<T>,
    ): List<T> = getAll(globalSearchSession, querySpec).map { it.toDocumentClass(clazz) }

    /**
     * Gets all data in given class format from a global AppSearch namespace (table). Caller needs
     * to ensure it has reader access.
     */
    suspend inline fun <reified T> getAllTyped(
        globalSearchSession: GlobalSearchSession,
        querySpec: GlobalGetDocSpec,
    ): List<T> = getAll(globalSearchSession, querySpec).map { it.toDocumentClass(T::class.java) }

    /** Gets data by IDs from a AppSearch namespace (table). */
    suspend fun getByIds(
        globalSearchSession: GlobalSearchSession,
        ids: List<String>,
        namespace: String,
        packageName: String,
        databaseName: String,
    ): List<GenericDocument> {
        val getByIdsRequest = GetByDocumentIdRequest.Builder(namespace).addIds(ids).build()
        val document =
            globalSearchSession
                .getByDocumentIdAsync(packageName, databaseName, getByIdsRequest)
                .await()
        return document.successes.values.toList()
    }

    /** Gets data by IDs from a AppSearch namespace (table), return in given class type. */
    suspend inline fun <reified T> getByIdsTyped(
        globalSearchSession: GlobalSearchSession,
        ids: List<String>,
        namespace: String,
        packageName: String,
        databaseName: String,
    ): List<T> =
        getByIds(globalSearchSession, ids, namespace, packageName, databaseName).map {
            it.toDocumentClass(T::class.java)
        }
}

// Wrap all query specs used by AppSearchUtils.
object AppSearchQuerySpec {
    /**
     * The query spec for fetching documents.
     *
     * @property namespace the namespace to search.
     * @property packageName The package to fetch data from.
     * @property schemaNames the document schema names.
     * @property maxResult Num of max results to fetch. Null means not set maxResult.
     * @property databaseName The database name to fetch data from. Null means all databases.
     */
    data class GlobalGetDocSpec(
        val namespace: String,
        val packageName: String,
        val schemaNames: List<String> = emptyList(),
        val maxResult: Int? = null,
        val databaseName: String? = null,
    )
}
