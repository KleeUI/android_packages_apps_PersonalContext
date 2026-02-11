/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.personalcontext.storage.appsearch.documents.l1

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

/** An event entity. */
@Document
data class Event(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,

  /** The ID of the event (as a property). */
  @StringProperty(name = "id", indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val eventId: String? = null,
  /** The title of the event. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val title: String? = null,
  /** The type of the event. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val type: String? = null,
  @EventEnvironment
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val environment: String? = null,
  @EventStatus
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_EXACT_TERMS)
  val eventStatus: String? = null,
  @DocumentProperty(indexableNestedPropertiesList = ["organization"])
  val business: Business? = null,
  // just startDate: DateTime serializable in AppFunctions event
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val startDate: Long,
  // just endDate: DateTime serializable in AppFunctions event
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val endDate: Long,
  // just location: String in AppFunctions event
  @DocumentProperty(indexableNestedPropertiesList = ["name", "address"])
  val location: Location? = null,
  /** attendeeIds in AppFunctions event */
  @DocumentProperty(indexableNestedPropertiesList = ["displayName"])
  val participants: List<Person> = emptyList(),
  /** The number of attendees for the event. */
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE)
  val numberOfParticipants: Long? = null,
  /** The phone numbers related to the event. */
  @DocumentProperty(indexNestedProperties = true) val phoneNumbers: List<PhoneNumber> = emptyList(),
  /** The email addresses related to the event. */
  @DocumentProperty(indexNestedProperties = true)
  val emailAddresses: List<EmailAddress> = emptyList(),
  @DocumentProperty(indexableNestedPropertiesList = ["value"]) val price: CurrencyUnit? = null,

  /** Summary and context data for the event. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val summary: String? = null,
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val summaryEmbedding: EmbeddingVector? = null,
  @StringProperty val contextSnippets: List<String> = emptyList(),
  @EmbeddingProperty(indexingType = EmbeddingPropertyConfig.INDEXING_TYPE_SIMILARITY)
  val contextEmbeddings: List<EmbeddingVector> = emptyList(),

  /** Property metadata for the event. */
  @DocumentProperty(indexNestedProperties = true) val titleMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val typeMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val environmentMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val eventStatusMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val businessMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val startDateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val endDateMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val locationMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val participantsMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val phoneNumbersMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val emailAddressesMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val currencyMetadata: PropertyMetadata? = null,
) {
  public companion object {
    /** The event is an outdoor event. */
    public const val EVENT_ENVIRONMENT_OUTDOOR = "OUTDOOR"
    /** The event is an indoor event. */
    public const val EVENT_ENVIRONMENT_INDOOR = "INDOOR"
    /** The event's environment does not fit into any other predefined categories. */
    public const val EVENT_ENVIRONMENT_OTHER = "OTHER"

    /** The environment of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(EVENT_ENVIRONMENT_OUTDOOR, EVENT_ENVIRONMENT_INDOOR, EVENT_ENVIRONMENT_OTHER)
    internal annotation class EventEnvironment

    /** The event is cancelled. */
    public const val EVENT_STATUS_CANCELLED = "CANCELLED"
    /** The event is rescheduled. */
    public const val EVENT_STATUS_RESCHEDULED = "RESCHEDULED"
    /** The event is active. */
    public const val EVENT_STATUS_ACTIVE = "ACTIVE"
    /** The event is completed. */
    public const val EVENT_STATUS_COMPLETED = "COMPLETED"

    /** The status of an event. */
    @Retention(AnnotationRetention.SOURCE)
    @StringDef(
      EVENT_STATUS_CANCELLED,
      EVENT_STATUS_RESCHEDULED,
      EVENT_STATUS_ACTIVE,
      EVENT_STATUS_COMPLETED,
    )
    internal annotation class EventStatus
  }
}
