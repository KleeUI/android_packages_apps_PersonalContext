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
import androidx.appsearch.annotation.Document.DocumentProperty
import androidx.appsearch.annotation.Document.EmbeddingProperty
import androidx.appsearch.annotation.Document.LongProperty
import androidx.appsearch.annotation.Document.StringProperty
import androidx.appsearch.app.AppSearchSchema.EmbeddingPropertyConfig
import androidx.appsearch.app.AppSearchSchema.LongPropertyConfig
import androidx.appsearch.app.AppSearchSchema.StringPropertyConfig
import androidx.appsearch.app.EmbeddingVector
import java.util.Objects

/** A hotel entity. */
@Document
data class Hotel(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,

  /** The name of the hotel. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val name: String? = null,
  /** The address of the hotel. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val address: String? = null,
  @HotelStatus
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val status: String? = null,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val startDatetime: Long,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val endDatetime: Long,
  @LongProperty val nights: Long? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val confirmationNumber: String? = null,
  /** The phone numbers of the hotel. */
  @DocumentProperty(indexNestedProperties = true) val phoneNumbers: List<PhoneNumber> = emptyList(),
  /** The email addresses of the hotel. */
  @DocumentProperty(indexNestedProperties = true)
  val emailAddresses: List<EmailAddress> = emptyList(),
  /** The guests of the hotel. */
  @DocumentProperty(indexableNestedPropertiesList = ["displayName"])
  val guests: List<Person> = emptyList(),

  /** Summary and context data for the hotel. */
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

  /** Property metadata for the hotel. */
  @DocumentProperty(indexNestedProperties = true) val nameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val addressMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val statusMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val startDatetimeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val endDatetimeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val nightsMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val confirmationNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val phoneNumbersMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val emailAddressesMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val guestsMetadata: PropertyMetadata? = null,
) {
  public companion object {
    /** The event is cancelled. */
    public const val HOTEL_STATUS_CANCELLED = "CANCELLED"
    /** The event is rescheduled. */
    public const val HOTEL_STATUS_RESCHEDULED = "RESCHEDULED"
    /** The event is active. */
    public const val HOTEL_STATUS_ACTIVE = "ACTIVE"
    /** The event is completed. */
    public const val HOTEL_STATUS_COMPLETED = "COMPLETED"

    /** The status of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      HOTEL_STATUS_CANCELLED,
      HOTEL_STATUS_RESCHEDULED,
      HOTEL_STATUS_ACTIVE,
      HOTEL_STATUS_COMPLETED,
    )
    internal annotation class HotelStatus
  }
}
