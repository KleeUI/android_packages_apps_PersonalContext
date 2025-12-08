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

/** A person entity. */
@Document
data class Person(
  @Document.Id val id: String,
  @Document.Namespace val namespace: String,
  /** The display name of the person. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val displayName: String,
  /** The given name of the person. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val givenName: String? = null,
  /** The middle name of the person. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val middleName: String? = null,
  /** The family name of the person. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val familyName: String? = null,
  /**
   * An external URI for this [Person]. It should be a
   * [android.provider.ContactsContract.Contacts.CONTENT_LOOKUP_URI].
   */
  @StringProperty(
    indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES,
    serializer = UriAsStringSerializer::class,
  )
  val externalUri: Uri? = null,
  /** The phone numbers of the person. */
  @DocumentProperty(indexNestedProperties = true) val phoneNumbers: List<PhoneNumber> = emptyList(),
  /** The email addresses of the person. */
  @DocumentProperty(indexNestedProperties = true)
  val emailAddresses: List<EmailAddress> = emptyList(),
  /** The address of the person. */
  @StringProperty(indexingType = StringPropertyConfig.INDEXING_TYPE_PREFIXES)
  val address: String? = null,
  /** The birthday of the person. */
  @LongProperty(indexingType = LongPropertyConfig.INDEXING_TYPE_RANGE) val birthday: LongArray? = null,
  /** The drivers license number of the person. */
  @DocumentProperty(indexNestedProperties = true) val driversLicense: IdDocument? = null,
  /** The ID number of the person. */
  @DocumentProperty(indexNestedProperties = true) val otherId: IdDocument? = null,
  /** The passport number of the person. */
  @DocumentProperty(indexNestedProperties = true) val passport: IdDocument? = null,
  /** Summary and context data for the person. */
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
  /** Property metadata for the person. */
  @DocumentProperty(indexNestedProperties = true) val displayNameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val givenNameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val middleNameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val familyNameMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val externalUriMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val birthdayMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true)
  val driversLicenseMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val otherIdMetadata: PropertyMetadata? = null,
  @DocumentProperty(indexNestedProperties = true) val passportMetadata: PropertyMetadata? = null,
) {
  companion object {
    /**
     * A type identifier for [AssistContent.structuredData], which expects data in JSON-LD format.
     * This value should be used for the '@type' property within your JSON-LD structure to indicate
     * there is a person on the screen.
     */
    public const val ASSIST_FOREGROUND_TYPE =
      "com.google.android.appfunctions.schema.persons.v1.PersonForeground"
  }
}
