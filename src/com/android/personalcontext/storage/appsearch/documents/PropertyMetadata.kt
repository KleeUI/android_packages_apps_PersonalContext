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
import androidx.appsearch.annotation.Document.EmbeddingProperty
import androidx.appsearch.annotation.Document.StringProperty
import androidx.appsearch.app.AppSearchSchema.EmbeddingPropertyConfig
import androidx.appsearch.app.EmbeddingVector
import java.util.Objects

/** Metadata for entity property. */
@Document
class PropertyMetadata(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,
  @StringProperty val deeplink: List<String> = emptyList(),
  @StringProperty val description: String? = null,
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val contentEmbedding: EmbeddingVector? = null,
) {
  override fun equals(other: Any?) =
    other is PropertyMetadata &&
      id == other.id &&
      namespace == other.namespace &&
      deeplink == other.deeplink &&
      description == other.description &&
      contentEmbedding == other.contentEmbedding

  override fun hashCode() = Objects.hash(id, namespace, deeplink, description, contentEmbedding)
}