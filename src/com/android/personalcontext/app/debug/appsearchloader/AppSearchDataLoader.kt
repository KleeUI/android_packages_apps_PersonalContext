/*
 * Copyright 2026 The Android Open Source Project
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

package com.android.personalcontext.app.debug;

import android.app.appsearch.AppSearchBatchResult
import android.app.appsearch.AppSearchSchema
import android.app.appsearch.AppSearchSession
import android.app.appsearch.GenericDocument
import android.app.appsearch.PutDocumentsRequest
import android.app.appsearch.SetSchemaRequest
import android.app.appsearch.SetSchemaResponse
import com.google.android.icing.proto.DocumentProto
import com.google.android.icing.proto.SchemaProto
import com.google.android.icing.proto.SchemaTypeConfigProto
import android.content.Context
import com.google.protobuf.ExtensionRegistryLite
import java.io.File
import java.io.FileInputStream
import java.util.Arrays
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**  */
object AppSearchPreloader {
    var schema: SchemaProto? = null;

    fun loadSchema(schemaFile: File, session: AppSearchSession, executor: Executor) {
        val localSchema = AppSearchPreloader.parseSchema(schemaFile)
        if (localSchema == null) {
            throw RuntimeException("SetSchema was not successfully called!")
        }
        AppSearchPreloader.setSchema(localSchema, session, executor)
        schema = localSchema
    }

    fun loadDocuments(documentFile: File, session: AppSearchSession, executor: Executor) {
        val localSchema = schema
        if (localSchema == null) {
            throw RuntimeException("SetSchema was not successfully called!")
        }
        val schemaCache: SchemaCache = AppSearchPreloader.createSchemaCache(localSchema)
        AppSearchPreloader.loadDocuments(documentFile, schemaCache, session, executor)
    }

    private fun setSchema(schema: SchemaProto, session: AppSearchSession, executor: Executor) {
        val request: SetSchemaRequest =
            AppSearchPreloader.convertSchema(schema)
        try {
            val response: SetSchemaResponse = runBlocking {
                setSchemaAwait(request, session, executor)
            }
            println("SetSchemaResponse: " + response)
        } catch (e: Exception) {
            throw java.lang.RuntimeException(e)
        }
    }

    private suspend fun setSchemaAwait(
        request: SetSchemaRequest,
        session: AppSearchSession,
        executor: Executor
    ): SetSchemaResponse {
        return suspendCancellableCoroutine { continuation ->
            session.setSchema(request, executor, executor) { result ->
                val resultValue = result.resultValue
                if (result.isSuccess && resultValue != null) {
                    continuation.resume(resultValue)
                } else {
                    continuation.resumeWithException(RuntimeException(result.errorMessage))
                }
            }
        }
    }

    private fun createSchemaCache(schema: SchemaProto): SchemaCache {
        val schemaCache: SchemaCache = SchemaCache()
        for (schemaType in schema.getTypesList()) {
            schemaCache.addToSchemaMap( /* prefix= */"", schemaType)
        }
        return schemaCache
    }

    private fun loadDocuments(
        documentFile: File, schemaCache: SchemaCache, session: AppSearchSession, executor: Executor
    ) {
        val documents: MutableList<DocumentProto> =
            AppSearchPreloader.parseDocuments(documentFile)
        val request: PutDocumentsRequest =
            AppSearchPreloader.convertDocuments(
                documents,
                schemaCache
            )
        try {
            val response: AppSearchBatchResult<String, java.lang.Void> = runBlocking {
                putAwait(request, session, executor)
            }
            println("SetSchemaResponse: " + response)
        } catch (e: Exception) {
            throw java.lang.RuntimeException(e)
        }
    }

    private suspend fun putAwait(
        request: PutDocumentsRequest,
        session: AppSearchSession,
        executor: Executor
    ): AppSearchBatchResult<String, java.lang.Void> {
        return suspendCancellableCoroutine { continuation ->
            session.put(request, executor) { result ->
                if (result.isSuccess) {
                    continuation.resume(result)
                } else {
                    continuation.resumeWithException(RuntimeException("Put failed!"))
                }
            }
        }
    }

    private fun parseSchema(schemaFile: File): SchemaProto {
        try {
            FileInputStream(schemaFile).use { inputStream ->
                return SchemaProto.parseFrom(
                    inputStream,
                    ExtensionRegistryLite.getEmptyRegistry(),
                )
            }
        } catch (e: java.lang.Exception) {
            // Handle exception
            e.printStackTrace()
            return SchemaProto.getDefaultInstance()
        }
    }

    private fun parseDocuments(documentFile: File): MutableList<DocumentProto> {
        var document: DocumentProto
        try {
            FileInputStream(documentFile).use { inputStream ->
                document = DocumentProto.parseFrom(
                    inputStream,
                    ExtensionRegistryLite.getEmptyRegistry(),
                )
            }
        } catch (e: java.lang.Exception) {
            // Handle exception
            e.printStackTrace()
            document = DocumentProto.getDefaultInstance()
        }
        return Arrays.asList<DocumentProto>(document)
    }

    private fun convertSchema(schema: SchemaProto): SetSchemaRequest {
        val appsearchSchemas: MutableList<AppSearchSchema> =
            java.util.ArrayList<AppSearchSchema>()
        for (schemaType in schema.getTypesList()) {
            appsearchSchemas.add(SchemaToProtoConverter.toAppSearchSchema(schemaType))
        }
        return SetSchemaRequest.Builder().addSchemas(appsearchSchemas).build()
    }

    private fun convertDocuments(
        documents: MutableList<DocumentProto>, schemaCache: SchemaCache
    ): PutDocumentsRequest {
        val appsearchDocuments: MutableList<GenericDocument?> =
            java.util.ArrayList<GenericDocument?>()
        // prefix is not relevant here because the protos haven't had it added.
        val prefix = ""
        for (document in documents) {
            try {
                appsearchDocuments.add(
                    GenericDocumentToProtoConverter.toGenericDocument(
                        document, prefix, schemaCache
                    )
                )
            } catch (e: java.lang.Exception) {
                throw java.lang.RuntimeException(e)
            }
        }
        return PutDocumentsRequest.Builder().addGenericDocuments(appsearchDocuments).build()
    }
}