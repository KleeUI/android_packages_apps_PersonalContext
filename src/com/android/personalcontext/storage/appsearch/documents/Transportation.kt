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

/* A transportation entity. */
@Document
class Transportation(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES) val provider: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS) val type: String,
  @TransportationStatus
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val status: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val flightNumber: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val seatNumber: String,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val confirmationNumber: String,
  @DocumentProperty(indexableNestedPropertiesList = ["displayName"])
  val travelers: List<Person> = emptyList(),
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val vehicleLicensePlate: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val departure: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val departureTerminal: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val departureGate: String? = null,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val departureTime: Long,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val arrival: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val arrivalTerminal: String? = null,
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val arrivalGate: String? = null,
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val arrivalTime: Long,

  /** Summary and context data for the transportation. */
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

  /** Property metadata for the transportation. */
  @DocumentProperty(indexNestedProperties = true) val providerMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val typeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val transportationStatusMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val flightNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val seatNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val confirmationNumberMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val travelersMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val vehicleLicensePlateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val departureMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val departureTerminalMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val departureGateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val departureTimeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val arrivalMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val arrivalTerminalMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val arrivalGateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val arrivalTimeMetadata: PropertyMetadata? = null,
) {
  public companion object {
    /** The event is cancelled. */
    public const val TRANSPORTATION_STATUS_CANCELLED = "CANCELLED"
    /** The event is rescheduled. */
    public const val TRANSPORTATION_STATUS_RESCHEDULED = "RESCHEDULED"
    /** The event is active. */
    public const val TRANSPORTATION_STATUS_ACTIVE = "ACTIVE"
    /** The event is completed. */
    public const val TRANSPORTATION_STATUS_COMPLETED = "COMPLETED"
    /** The event is travel for someone other than the user. */
    public const val TRANSPORTATION_STATUS_NON_USER_TRAVEL = "NON_USER_TRAVEL"

    /** The status of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      TRANSPORTATION_STATUS_CANCELLED,
      TRANSPORTATION_STATUS_RESCHEDULED,
      TRANSPORTATION_STATUS_ACTIVE,
      TRANSPORTATION_STATUS_COMPLETED,
      TRANSPORTATION_STATUS_NON_USER_TRAVEL,
    )
    internal annotation class TransportationStatus
  }
}