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

package com.android.personalcontext.storage.appsearch

import com.android.personalcontext.common.rag.document.AppSearchStorageSchemaConfig
import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType
import com.android.personalcontext.storage.L1Data
import androidx.appsearch.app.GenericDocument
import android.util.Log

class L1AppSearchData(private val genericDocument: GenericDocument) : L1Data {
  override val id: String = genericDocument.getId()
  override val sourceNamespace: String? = genericDocument.getNamespace()
  override val lastUpdateTimeMs: Long? = genericDocument.getPropertyLong("lastUpdateTimeMs")
  override val summary: String? = genericDocument.getPropertyString("summary")
  override val schemaType: String = genericDocument.getSchemaType()

  override fun getField(fieldName: String): String? {
    if (fieldName.isEmpty()) return null
    return genericDocument.getPropertyString(fieldName)
  }

  override fun getFieldLong(fieldName: String): Long? {
    if (fieldName.isEmpty()) return null
    return genericDocument.getPropertyLong(fieldName)
  }

  override fun getFieldFromIntentDataType(intentDataType: IntentDataType): String? {
    val fieldName = getFieldNameFromIntentDataType(intentDataType)
    if (fieldName != null) {
      return getField(fieldName)
    }
    return null
  }

  override fun getFieldNameFromIntentDataType(intentDataType: IntentDataType): String? {
    val schemaName = genericDocument.getSchemaType()
    val intentString = "${schemaName}_${intentDataType.toString()}"
    val fieldName = intentMapping[intentString]
    Log.i("L1AppSearchData", "intentString: $intentString, fieldName: $fieldName")
    return fieldName
  }

  override fun getContextSnippets(): List<String>? {
    return genericDocument.getPropertyStringArray("contextSnippets")?.toList()
  }

  companion object {
    private val intentMapping = mapOf(
        "Hotel_ANDROID_CONTEXT_ENGINE_CONFIRMATION_NUMBER" to "confirmationNumber",
        "Hotel_ANDROID_CONTEXT_ENGINE_LOCATION_NAME" to "name",
        "Hotel_ANDROID_CONTEXT_ENGINE_ADDRESS" to "address",
        "Hotel_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "startDatetime",
        "Hotel_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "endDatetime",
        "Hotel_ANDROID_CONTEXT_ENGINE_DURATION" to "nights",
        "Hotel_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "phoneNumber",
        "Hotel_ANDROID_CONTEXT_ENGINE_EMAIL" to "emailAddresses",
        "Hotel_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "guests",
        "Flight_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "provider",
        "Flight_ANDROID_CONTEXT_ENGINE_FLIGHT_NUMBER" to "TransportationNumber",
        "Flight_ANDROID_CONTEXT_ENGINE_CONFIRMATION_NUMBER" to "confirmationNumber",
        //  person.displayName
        "Flight_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "displayName",
        "Flight_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_DEPARTURE_LOCATION" to "departure",
        "Flight_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_ARRIVAL_LOCATION" to "arrival",
        "Flight_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_DEPARTURE_GATE" to "departureGate",
        "Flight_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_ARRIVAL_GATE" to "arrivalGate",
        "Flight_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_DEPARTURE_TERMINAL" to "departureTerminal",
        "Flight_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_ARRIVAL_TERMINAL" to "arrivalTerminal",
        "Flight_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "departureDatetime",
        "Flight_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "arrivalDatetime",
        "Order_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "businessName",
        "Order_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "orderCreationTime",
        "Order_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "orderFulfillmentTime",
        "Order_ANDROID_CONTEXT_ENGINE_PRODUCT_NAME" to "name",
        "Order_ANDROID_CONTEXT_ENGINE_CONFIRMATION_NUMBER" to "confirmationNumber",
        "Order_ANDROID_CONTEXT_ENGINE_PRICE" to "price",
        "Order_ANDROID_CONTEXT_ENGINE_TRACKING_NUMBER" to "trackingNumber",
        "Order_ANDROID_CONTEXT_ENGINE_ORDER_CARRIER" to "carrier",
        //  phoneNumbers.phoneNumber
        "Order_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "phoneNumber",
        "Order_ANDROID_CONTEXT_ENGINE_EMAIL" to "emailAddresses",
        "Event_ANDROID_CONTEXT_ENGINE_EVENT_NAME" to "title",
        "Event_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "business",
        "Event_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "startDate",
        "Event_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "endDate",
        //  Under location.address
        "Event_ANDROID_CONTEXT_ENGINE_ADDRESS" to "address",
        //  Under location.name
        "Event_ANDROID_CONTEXT_ENGINE_LOCATION_NAME" to "name",
        "Event_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "participants",
        //  phoneNumbers.phoneNumber
        "Event_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "phoneNumber",
        "Event_ANDROID_CONTEXT_ENGINE_EMAIL" to "emailAddresses",
        "Event_ANDROID_CONTEXT_ENGINE_PRICE" to "price",
    )

    val NAMESPACE = "ANDROID_CONTEXT_ENGINE"

    fun buildAppSearchStorageSchemaConfig(
      databaseName: String? = null,
      usePlatformStorage: Boolean = true,
    ): AppSearchStorageSchemaConfig {
      return AppSearchStorageSchemaConfig(
        storageSchemaClass = L1AppSearchData::class,
        databaseName = databaseName,
        namespace = L1AppSearchData.NAMESPACE,
        usePlatformStorage = usePlatformStorage,
        useGlobalSearchSession = true,
      )
    }
  }
}
