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

import android.net.Uri
import androidx.annotation.StringDef
import androidx.appsearch.annotation.Document
import androidx.appsearch.annotation.Document.BooleanProperty
import androidx.appsearch.annotation.Document.DocumentProperty
import androidx.appsearch.annotation.Document.EmbeddingProperty
import androidx.appsearch.annotation.Document.LongProperty
import androidx.appsearch.annotation.Document.StringProperty
import androidx.appsearch.app.AppSearchSchema.EmbeddingPropertyConfig
import androidx.appsearch.app.AppSearchSchema.LongPropertyConfig
import androidx.appsearch.app.AppSearchSchema.StringPropertyConfig
import androidx.appsearch.app.EmbeddingVector
import java.util.Arrays
import java.util.Objects

/** A payment entity. */
@Document
data class Payment(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val cardNumber: String? = null,
  @StringProperty val cardCVV: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val cardIssuer: String? = null,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val cardExpirationDate: Long,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val voucherCode: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val voucherIssuer: String? = null,

  /** Summary and context data for the payment. */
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

  /** Property metadata for the payment. */
  @DocumentProperty(indexNestedProperties = true) val cardNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val cardCvvMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val cardIssuerMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val cardExpirationDateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val voucherCodeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val voucherIssuerMetadata: PropertyMetadata? = null,
) {}