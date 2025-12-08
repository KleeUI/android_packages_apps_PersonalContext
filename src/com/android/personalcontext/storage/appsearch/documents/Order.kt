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

/** An order entity. */
@Document
data class Order(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val businessName: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val type: String? = null,
  @ProductStatus
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val status: String? = null,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val orderCreationTime: Long,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE)
  val orderFulfillmentTime: Long,
  @DocumentProperty(indexNestedProperties = true) val items: List<Item> = emptyList(),
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val confirmationNumber: String? = null,
  @DocumentProperty(indexNestedProperties = true) val price: CurrencyUnit? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val trackingNumber: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val carrier: String? = null,
  /** The phone numbers of the order. */
  @DocumentProperty(indexNestedProperties = true) val phoneNumbers: List<PhoneNumber> = emptyList(),
  /** The email addresses of the order. */
  @DocumentProperty(indexNestedProperties = true)
  val emailAddresses: List<EmailAddress> = emptyList(),

  /** Summary and context data for the order. */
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

  /** Property metadata for the order. */
  @DocumentProperty(indexNestedProperties = true)
  val businessNameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val typeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val eventStatusMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val orderCreationTimeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val orderFulfillmentTimeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val itemsMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val confirmationNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val priceMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val trackingNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val carrierMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val phoneNumbersMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val emailAddressesMetadata: PropertyMetadata? = null,
) {
  public companion object {
    /** The event is cancelled. */
    public const val PRODUCT_STATUS_CANCELLED = "CANCELLED"
    /** The event is rescheduled. */
    public const val PRODUCT_STATUS_RESCHEDULED = "RESCHEDULED"
    /** The event is active. */
    public const val PRODUCT_STATUS_ACTIVE = "ACTIVE"
    /** The event is completed. */
    public const val PRODUCT_STATUS_COMPLETED = "COMPLETED"

    /** The status of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      PRODUCT_STATUS_CANCELLED,
      PRODUCT_STATUS_RESCHEDULED,
      PRODUCT_STATUS_ACTIVE,
      PRODUCT_STATUS_COMPLETED,
    )
    internal annotation class ProductStatus
  }
}