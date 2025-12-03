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
import java.util.Arrays
import java.util.Objects

/** A reservation entity. */
@Document
data class Reservation(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,

  /** The display name of the reservation. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES) val name: String,
  /** The display name of the reservation. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS) val type: String,
  @DocumentProperty(indexableNestedPropertiesList = ["organization"])
  val business: Business? = null,
  @ReservationStatus
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val reservationStatus: String? = null,
  @ReservationEnvironment
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val environment: String? = null,
  @StringProperty val seatNumber: String? = null,
  @StringProperty val confirmationNumber: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val platform: String? = null,
  // just startDate: DateTime serializable in AppFunctions event
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val startDate: Long,
  // just endDate: DateTime serializable in AppFunctions event
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val endDate: Long,
  @DocumentProperty(indexableNestedPropertiesList = ["name", "address"])
  val startLocation: Location? = null,
  @DocumentProperty(indexableNestedPropertiesList = ["name", "address"])
  val endLocation: Location? = null,
  /** The phone numbers of the reservation. */
  @DocumentProperty(indexNestedProperties = true) val phoneNumbers: List<PhoneNumber> = emptyList(),
  /** The email addresses of the reservation. */
  @DocumentProperty(indexNestedProperties = true)
  val emailAddresses: List<EmailAddress> = emptyList(),
  @DocumentProperty(indexableNestedPropertiesList = ["displayName"])
  val reservationHolder: Person? = null,
  @DocumentProperty(indexableNestedPropertiesList = ["value"]) val price: CurrencyUnit? = null,
  @LongProperty val groupSize: Long? = null,

  /** Summary and context data for the reservation. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val summary: String? = null,
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val summaryEmbedding: EmbeddingVector? = null,
  // TODO: Remove this property (or stop populating) once contextEmbeddings are being
  // generated server-side.
  @StringProperty val contextSnippets: List<String> = emptyList(),
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val contextEmbeddings: List<EmbeddingVector> = emptyList(),

  /** Property metadata for the reservation. */
  @DocumentProperty(indexNestedProperties = true) val nameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val typeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val businessMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val reservationStatusMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val environmentMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val seatNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val confirmationNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val platformMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val startDateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val endDateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val startLocationMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val endLocationMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val phoneNumbersMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val emailAddressesMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val reservationHolderMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val priceMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val groupSizeMetadata: PropertyMetadata? = null,
) {
  public companion object {
    /** The event is an outdoor event. */
    public const val RESERVATION_ENVIRONMENT_OUTDOOR = "OUTDOOR"
    /** The event is an indoor event. */
    public const val RESERVATION_ENVIRONMENT_INDOOR = "INDOOR"
    /** The event's environment does not fit into any other predefined categories. */
    public const val RESERVATION_ENVIRONMENT_OTHER = "OTHER"

    /** The environment of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      RESERVATION_ENVIRONMENT_OUTDOOR,
      RESERVATION_ENVIRONMENT_INDOOR,
      RESERVATION_ENVIRONMENT_OTHER,
    )
    internal annotation class ReservationEnvironment

    /** The event is cancelled. */
    public const val RESERVATION_STATUS_CANCELLED = "CANCELLED"
    /** The event is rescheduled. */
    public const val RESERVATION_STATUS_RESCHEDULED = "RESCHEDULED"
    /** The event is active. */
    public const val RESERVATION_STATUS_ACTIVE = "ACTIVE"
    /** The event is completed. */
    public const val RESERVATION_STATUS_COMPLETED = "COMPLETED"

    /** The status of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      RESERVATION_STATUS_CANCELLED,
      RESERVATION_STATUS_RESCHEDULED,
      RESERVATION_STATUS_ACTIVE,
      RESERVATION_STATUS_COMPLETED,
    )
    internal annotation class ReservationStatus
  }
}
