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

package com.android.personalcontext.storage.l0data

import com.android.personalcontext.storage.appsearch.L0GenericDocument
import com.android.personalcontext.storage.appsearch.documents.l0.Contact
import com.android.personalcontext.storage.appsearch.documents.l0.EmailMessage
import com.android.personalcontext.storage.appsearch.documents.l0.Message
import com.android.personalcontext.storage.config.DataSource

// import com.android.personalcontext.storage.config.L0DataNamespace.Companion.isPreload

object L0DataAdapter {
    fun toL0Data(l0GenericDocument: L0GenericDocument): L0Data? =
        l0GenericDocument.run {
            val isPreloaded = false // l0DataNamespace.isPreload()
            when (dataSource) {
                DataSource.EMAIL ->
                    EmailL0Data(doc.toDocumentClass(EmailMessage::class.java), isPreloaded)
                DataSource.MESSAGE ->
                    MessageL0Data(doc.toDocumentClass(Message::class.java), isPreloaded)
                DataSource.CONTACT ->
                    ContactL0Data(doc.toDocumentClass(Contact::class.java), isPreloaded)
                else -> null
            }
        }
}
