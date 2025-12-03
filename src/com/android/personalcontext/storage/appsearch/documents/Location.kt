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

import androidx.appsearch.annotation.Document
import androidx.appsearch.annotation.Document.DocumentProperty
import androidx.appsearch.annotation.Document.EmbeddingProperty
import androidx.appsearch.annotation.Document.StringProperty
import androidx.appsearch.app.AppSearchSchema.EmbeddingPropertyConfig
import androidx.appsearch.app.AppSearchSchema.StringPropertyConfig
import androidx.appsearch.app.EmbeddingVector
import java.util.Objects

/** A location entity. */
@Document
data class Location(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,

  /** The name of the location. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val name: String? = null,
  /** The address of the location. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val address: String? = null,
  /** The name of the location. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val region: String? = null,

  /** Summary and context data for the location. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val summary: String? = null,
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val summaryEmbedding: EmbeddingVector? = null,
  // TODO: Remove this property (or stop populating) once contextEmbeddings are being
  // generated server-side.
  @StringProperty
  val contextSnippets: List<String> = emptyList(),
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val contextEmbeddings: List<EmbeddingVector> = emptyList(),

  /** Property metadata for the location. */
  @DocumentProperty(indexNestedProperties = true) val nameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val addressMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val regionMetadata: PropertyMetadata? = null,
) {}
