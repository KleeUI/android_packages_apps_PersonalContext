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

import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType
import com.android.personalcontext.storage.L1Data
import androidx.appsearch.app.GenericDocument
import android.util.Log

class L1AppSearchData(private val genericDocument: GenericDocument) : L1Data {
  override fun getField(fieldName: String): String? {
    return genericDocument.getPropertyString(fieldName)
  }

  override fun getFieldFromIntentDataType(intentDataType: IntentDataType): String? {
    val schemaName = genericDocument.getSchemaType()
    val intentString = "${schemaName}_${intentDataType.toString()}"
    val fieldName = intentMapping[intentString]
    Log.i("L1AppSearchData", "intentString: $intentString, fieldName: $fieldName")
    if (fieldName != null) {
      return getField(fieldName)
    }
    return null
  }

  override fun getContextSnippets(): List<String>? {
    return genericDocument.getPropertyStringArray("contextSnippets")?.toList()
  }

  private companion object {
    val intentMapping = mapOf(
        "Hotel_CONFIRMATION_NUMBER" to "confirmationNumber",
        "Hotel_LOCATION_NAME" to "name",
        "Hotel_ADDRESS" to "address",
        "Hotel_START_DATETIME" to "startDatetime",
        "Hotel_END_DATETIME" to "endDatetime",
        "Hotel_DURATION" to "nights",
        "Hotel_PHONE_NUMBER" to "phoneNumber",
        "Hotel_EMAIL" to "emailAddresses",
        "Hotel_PERSON_NAME" to "guests",
        "Transportation_BUSINESS_NAME" to "provider",
        "Transportation_Transportation_NUMBER" to "TransportationNumber",
        "Transportation_CONFIRMATION_NUMBER" to "confirmationNumber",
        //  person.displayName
        "Transportation_PERSON_NAME" to "displayName",
        "Transportation_TRANSPORTATION_DEPARTURE_LOCATION" to "departure",
        "Transportation_TRANSPORTATION_ARRIVAL_LOCATION" to "arrival",
        "Transportation_TRANSPORTATION_DEPARTURE_GATE" to "departureGate",
        "Transportation_TRANSPORTATION_ARRIVAL_GATE" to "arrivalGate",
        "Transportation_TRANSPORTATION_DEPARTURE_TERMINAL" to "departureTerminal",
        "Transportation_TRANSPORTATION_ARRIVAL_TERMINAL" to "arrivalTerminal",
        "Transportation_START_DATETIME" to "departureDatetime",
        "Transportation_END_DATETIME" to "arrivalDatetime",
        "Order_BUSINESS_NAME" to "businessName",
        "Order_START_DATETIME" to "orderCreationTime",
        "Order_END_DATETIME" to "orderFulfillmentTime",
        "Order_PRODUCT_NAME" to "name",
        "Order_CONFIRMATION_NUMBER" to "confirmationNumber",
        "Order_PRICE" to "price",
        "Order_TRACKING_NUMBER" to "trackingNumber",
        "Order_ORDER_CARRIER" to "carrier",
        //  phoneNumbers.phoneNumber
        "Order_PHONE_NUMBER" to "phoneNumber",
        "Order_EMAIL" to "emailAddresses",
        "Event_EVENT_NAME" to "title",
        "Event_BUSINESS_NAME" to "business",
        "Event_START_DATETIME" to "startDate",
        "Event_END_DATETIME" to "endDate",
        //  Under location.address
        "Event_ADDRESS" to "address",
        //  Under location.name
        "Event_LOCATION_NAME" to "name",
        "Event_PERSON_NAME" to "participants",
        //  phoneNumbers.phoneNumber
        "Event_PHONE_NUMBER" to "phoneNumber",
        "Event_EMAIL" to "emailAddresses",
        "Event_PRICE" to "price",
    )
  }
}
