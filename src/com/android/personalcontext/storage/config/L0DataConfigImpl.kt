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

package com.android.personalcontext.storage.config

import com.android.personalcontext.common.utils.Constants
import com.android.personalcontext.storage.appsearch.documents.l0.AccountUserProfileDocument
import com.android.personalcontext.storage.appsearch.documents.l0.EmailMessage
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import javax.inject.Inject
import javax.inject.Singleton

/** Configuration for L0 data, which need to read from external AppSearch. */
@Singleton
@Suppress("TikTok.Overscoping")
class L0DataConfigImpl @Inject internal constructor() : L0DataConfig {
    override fun getL0DataConfig(l0DataNamespace: L0DataNamespace): L0DataReadConfig? {
        return getL0DataNamespaceToStorageConfig()[l0DataNamespace]
    }

    override fun getAccountReadConfig(): L0DataReadConfig {
        return L0DataReadConfig(
            namespace = AccountUserProfileDocument.NAMESPACE,
            packageName = Constants.GMSCORE_PKG_NAME,
            databaseName = "",
            schemaNames =
                listOf(
                    AccountUserProfileDocument.SCHEMA_NAME,
                    AccountUserProfileDocument.EMPTY_ACCOUNT_SCHEMA_NAME,
                ),
            dataClass = AccountUserProfileDocument::class.java,
        )
    }

    private companion object {
        /**
         * If enables AppSearch observer (not enabled in prod yet), please updates
         * //depot/google3/googledata/experiments/mobile/android_platform/device_personalization_services/features/app_search_observer.gcl
         * based on this file and adds IfThisThenThat checks, and make sure the changes in this file
         * are released before submitting the flag changes in app_search_observer.gcl.
         */
        private val L0_DATA_TYPE_TO_STORAGE_CONFIG: Map<DataSource, L0DataReadConfig> =
            mapOf(
                DataSource.EMAIL to
                    L0DataReadConfig(
                        namespace = Constants.LEGACY_ICING_NAMESPACE,
                        packageName = Constants.GMSCORE_PKG_NAME,
                        databaseName = Constants.LEGACY_ICING_DB_NAME,
                        schemaNames = listOf(Constants.EMAIL_MESSAGE_SCHEMA),
                        dataClass = EmailMessage::class.java,
                    ),
                DataSource.MESSAGE to
                    L0DataReadConfig(
                        namespace = Constants.MESSAGE_NAMESPACE,
                        packageName = Constants.MESSAGE_PKG_NAME,
                        databaseName = Constants.MESSAGE_DB_NAME,
                        schemaNames = listOf(Constants.MESSAGE_SCHEMA),
                        dataClass = Message::class.java,
                    ),
            )

        private val PRELOAD_L0_DATA_TYPE_TO_STORAGE_CONFIG: Map<DataSource, L0DataReadConfig> =
            L0_DATA_TYPE_TO_STORAGE_CONFIG.mapValues {
                it.value.copy(
                    packageName = Constants.PERSONAL_CONTEXT_PKG_NAME,
                    databaseName = Constants.PERSONAL_CONTEXT_APPSEARCH_DB_NAME,
                    // Use AppSearch for preload data.
                    useAppSearch = true,
                )
            }

        private fun getL0DataNamespaceToStorageConfig(): Map<L0DataNamespace, L0DataReadConfig> =
            (L0_DATA_TYPE_TO_STORAGE_CONFIG.map {
                        L0DataTypeUtils.getProdL0Namespace(it.key) to it.value
                    }
                    .toList() +
                    PRELOAD_L0_DATA_TYPE_TO_STORAGE_CONFIG.map {
                            L0DataTypeUtils.getPreloadL0Namespace(it.key) to it.value
                        }
                        .toList())
                .toMap()
    }
}
