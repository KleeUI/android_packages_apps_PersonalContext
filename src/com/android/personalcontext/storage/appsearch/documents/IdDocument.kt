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

package com.android.personalcontext.storage.appsearch.documents

import androidx.annotation.StringDef
import androidx.appsearch.annotation.Document
import androidx.appsearch.annotation.Document.StringProperty
import androidx.appsearch.app.AppSearchSchema.StringPropertyConfig
import java.util.Objects

/** An identification document. */
@Document
data class IdDocument(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES) val idNumber: String,
  /** The type of the ID. */
  @IdDocumentType
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val type: String,
  /** The custom type of the ID. Set when [type] is [ID_DOCUMENT_TYPE_CUSTOM]. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val customType: String? = null,
) {
  public companion object {
    /** The id document is a drivers license. */
    public const val ID_DOCUMENT_TYPE_DRIVERS_LICENSE = "DRIVERS_LICENSE"
    /** The id document is a passport. */
    public const val ID_DOCUMENT_TYPE_PASSPORT = "PASSPORT"
    /** The id document's type does not fit into any other predefined categories. */
    public const val ID_DOCUMENT_TYPE_OTHER = "OTHER"
    /** The id document's type is a custom id type. */
    public const val ID_DOCUMENT_TYPE_CUSTOM = "CUSTOM"

    /** The type of an email address. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      ID_DOCUMENT_TYPE_DRIVERS_LICENSE,
      ID_DOCUMENT_TYPE_PASSPORT,
      ID_DOCUMENT_TYPE_OTHER,
      ID_DOCUMENT_TYPE_CUSTOM,
    )
    internal annotation class IdDocumentType
  }
}
