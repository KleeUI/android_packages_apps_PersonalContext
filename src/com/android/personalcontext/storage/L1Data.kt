/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.personalcontext.storage

import com.android.personalcontext.common.rag.document.Document
import com.android.personalcontext.common.rag.document.DocumentId
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType

/** Interface for L1 data. */
interface L1Data: Document<L1Data> {
  val id: String
  val sourceNamespace: String?
  // The time representing the source data creation time or last update time.
  // Set to 0 or null if the source data time is not available (CALENDAR, CONTACT).
  val lastUpdateTimeMs: Long?
  val summary: String?
  val tag: String?
  val schemaType: String

  override val documentId: DocumentId<L1Data>
    get() = TYPE.createId(id)

  fun getField(fieldName: String): String?

  fun getFieldLong(fieldName: String): Long?

  fun getFieldFromIntentDataType(intentDataType: IntentDataType): String?

  fun getFieldNameFromIntentDataType(intentDataType: IntentDataType): String?

  fun getContextSnippets(): List<String>?

  fun toDebugString(): String =
    """
      L1Data:
      id: ${id},
      sourceNamespace: ${sourceNamespace},
      summary: ${summary},
      lastUpdateTimeMs: ${lastUpdateTimeMs},
      """
      .trimIndent()

  fun toNonPiiDebugString(): String =
    """
      L1Data:
      id: ${id},
      sourceNamespace: ${sourceNamespace},
      lastUpdateTimeMs: ${lastUpdateTimeMs},
      """
      .trimIndent()

  companion object {
    val TYPE: DocumentType<L1Data> =
      object : DocumentType<L1Data>("L1Data", L1Data::class) {}
  }
}