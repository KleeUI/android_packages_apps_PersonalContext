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

import android.os.Trace
import android.util.Log
import androidx.appsearch.app.GenericDocument
import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.config.memorygeneration.MemoryGenerationConfig
import com.android.personalcontext.storage.config.DataSource
import com.android.personalcontext.storage.config.DataSourceMode
import com.android.personalcontext.storage.config.L0DataConfig
import com.android.personalcontext.storage.config.L0DataNamespace
import com.android.personalcontext.storage.config.L0DataTypeUtils
import com.android.personalcontext.systrace.SysTraceConstants
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class L0DataReaderImpl
@Inject
internal constructor(
    private val appSearchSessionProvider: AppSearchSessionProvider,
    private val l0DataConfig: L0DataConfig,
    private val mgConfigReader: MemoryGenerationConfig,
) : L0DataReader {
    override suspend fun getByIds(
        dataSource: DataSource,
        ids: List<String>,
    ): List<L0GenericDocument> {
        val namespaces =
            L0DataTypeUtils.getValidNamespaceForL0DataType(dataSource, DataSourceMode.REAL_ONLY)
        return namespaces.map { namespace -> getByIds(namespace, ids) }.flatMap { it }
    }

    override suspend fun getByIds(
        l0DataNamespace: L0DataNamespace,
        ids: List<String>,
    ): List<L0GenericDocument> {
        return getByIdsInternal(l0DataNamespace, ids).map {
            L0GenericDocument(doc = it, l0DataNamespace = l0DataNamespace)
        }
    }

    private suspend fun getByIdsInternal(
        l0DataNamespace: L0DataNamespace,
        ids: List<String>,
    ): List<GenericDocument> {
        if (l0DataNamespace == L0DataNamespace.UNKNOWN || !isEligible(l0DataNamespace)) {
            return emptyList()
        }
        Trace.beginAsyncSection(
            SysTraceConstants.L0_GET_BY_IDS_LABEL,
            SysTraceConstants.L0_GET_BY_IDS_COOKIE,
        )
        val appSearchConfig = l0DataConfig.getL0DataConfig(l0DataNamespace)
        if (appSearchConfig == null) {
            Log.i(TAG, String.format("appSearchConfig for %s is missing", l0DataNamespace))
            return listOf()
        }

        val results =
            if (l0DataNamespace == L0DataNamespace.CONTACT) {
                //                getPWMContactsByIds(ids)
                emptyList()
            } else {
                getByIDsFromAppSearch(
                    ids = ids,
                    namespace = appSearchConfig.namespace,
                    packageName = appSearchConfig.packageName,
                    databaseName = getDatabaseName(l0DataNamespace, appSearchConfig.databaseName),
                )
            }

        val joinedResults =
            if (l0DataNamespace == L0DataNamespace.MESSAGE) {
                joinParticipantToMessage(results)
            } else {
                results
            }

        Trace.endAsyncSection(
            SysTraceConstants.L0_GET_BY_IDS_LABEL,
            SysTraceConstants.L0_GET_BY_IDS_COOKIE,
        )
        return joinedResults
    }

    override suspend fun getAll(dataSource: DataSource): List<L0GenericDocument> {
        val namespaces =
            L0DataTypeUtils.getValidNamespaceForL0DataType(dataSource, DataSourceMode.REAL_ONLY)
        return namespaces.map { namespace -> getAll(namespace) }.flatMap { it }
    }

    override suspend fun getAll(l0DataNamespace: L0DataNamespace): List<L0GenericDocument> =
        getAllInternal(l0DataNamespace).map { L0GenericDocument(it, l0DataNamespace) }

    private suspend fun getAllInternal(l0DataNamespace: L0DataNamespace): List<GenericDocument> {
        if (!isEligible(l0DataNamespace)) {
            return emptyList()
        }
        Log.i(TAG, String.format("Begin to get all L0 for %s", l0DataNamespace))
        Trace.beginAsyncSection(
            SysTraceConstants.L0_GET_ALL_LABEL,
            SysTraceConstants.L0_GET_ALL_COOKIE,
        )
        val appSearchConfig = l0DataConfig.getL0DataConfig(l0DataNamespace)
        if (appSearchConfig == null) {
            Log.i(TAG, String.format("appSearchConfig for %s is unsupported", l0DataNamespace))
            return listOf()
        }
        Log.i(TAG, String.format("appSearchConfig databaseName %s", appSearchConfig.databaseName))
        Log.i(TAG, String.format("appSearchConfig packageName %s", appSearchConfig.packageName))
        val results =
            if (l0DataNamespace == L0DataNamespace.CONTACT) {
                emptyList()
            } else {
                val querySpec =
                    AppSearchQuerySpec.GlobalGetDocSpec(
                        namespace = appSearchConfig.namespace,
                        packageName = appSearchConfig.packageName,
                        schemaNames = appSearchConfig.schemaNames,
                        maxResult = mgConfigReader.l0DataReadCap,
                        // WONDER_CARD data is account scoped.
                        databaseName =
                            getDatabaseName(l0DataNamespace, appSearchConfig.databaseName),
                    )

                getAllFromAppSearch(querySpec)
            }

        Log.i(
            TAG,
            String.format("Got %s L0 before account filter for %s", results.size, l0DataNamespace),
        )

        val joinedResults =
            if (l0DataNamespace == L0DataNamespace.MESSAGE) {
                joinParticipantToMessage(results, queryAllParticipants = true)
            } else {
                results
            }

        Trace.endAsyncSection(
            SysTraceConstants.L0_GET_ALL_LABEL,
            SysTraceConstants.L0_GET_ALL_COOKIE,
        )
        Log.i(TAG, String.format("Got %s L0 for %s", joinedResults.size, l0DataNamespace))

        return joinedResults
    }

    private suspend fun joinParticipantToMessage(
        results: List<GenericDocument>,
        queryAllParticipants: Boolean = false,
    ): List<GenericDocument> {
        val participantQuerySpec =
            AppSearchQuerySpec.GlobalGetDocSpec(
                namespace = Constants.PARTICIPANT_NAMESPACE,
                packageName = Constants.MESSAGE_PKG_NAME,
                schemaNames = listOfNotNull(Constants.PARTICIPANT_SCHEMA),
                maxResult = mgConfigReader.l0DataReadCap,
            )

        val participantResults =
            if (queryAllParticipants) {
                getAllFromAppSearch(participantQuerySpec)
            } else {
                getByIDsFromAppSearch(
                    ids = results.map { it.getPropertyString("participantId") }.filterNotNull(),
                    namespace = Constants.PARTICIPANT_NAMESPACE,
                    packageName = Constants.MESSAGE_PKG_NAME,
                    databaseName = Constants.MESSAGE_DB_NAME,
                )
            }
        val idToParticipant = participantResults.associateBy { it.id }

        return results.map {
            val participantId = it.getPropertyString("participantId")
            val participant = idToParticipant[participantId]
            if (participant != null) {
                GenericDocument.Builder<GenericDocument.Builder<*>>(it)
                    .setPropertyDocument("participant", participant)
                    .build()
            } else {
                it
            }
        }
    }

    private suspend fun getAllFromAppSearch(
        querySpec: AppSearchQuerySpec.GlobalGetDocSpec
    ): List<GenericDocument> {
        val globalSearchSession = appSearchSessionProvider.getGlobalSearchSession()
        return AppSearchUtils.getAll(globalSearchSession, querySpec = querySpec)
    }

    private suspend fun getByIDsFromAppSearch(
        ids: List<String>,
        namespace: String,
        packageName: String,
        databaseName: String,
    ): List<GenericDocument> {
        val globalSearchSession = appSearchSessionProvider.getGlobalSearchSession()
        return AppSearchUtils.getByIds(
            globalSearchSession,
            ids = ids,
            namespace = namespace,
            packageName = packageName,
            databaseName = databaseName,
        )
    }

    private fun isEligible(dataNamespace: L0DataNamespace): Boolean {
        val dataSource = L0DataTypeUtils.getDataSourceFromNamespace(dataNamespace)
        // If the data source delegated eligibility to another data source, we should check the
        // eligibility of the delegated data source instead.
        val dataSourceToCheck = dataSource.delegatedDataSource ?: dataSource
        if (!mgConfigReader.enabledDataSources.contains(dataSourceToCheck)) {
            Log.i(TAG, String.format("Data source %s not enabled by flag", dataSource))
            return false
        }
        return true
    }

    private fun getDatabaseName(l0DataNamespace: L0DataNamespace, databaseName: String): String =
        databaseName

    companion object {
        private const val TAG = "L0DataReaderImpl"
    }
}
