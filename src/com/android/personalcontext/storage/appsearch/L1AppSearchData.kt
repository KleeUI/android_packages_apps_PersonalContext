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
  override val tag: String? = genericDocument.getPropertyString("tag")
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
      "Reservation_ANDROID_CONTEXT_ENGINE_CONFIRMATION_NUMBER" to "confirmationNumber",
      "Reservation_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "business.name",
      "Reservation_ANDROID_CONTEXT_ENGINE_EVENT_NAME" to "name",
      "Reservation_ANDROID_CONTEXT_ENGINE_LOCATION_NAME" to "venue.name",
      "Reservation_ANDROID_CONTEXT_ENGINE_ADDRESS" to "venue.address.formattedAddress",
      "Reservation_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "startDateTime.displayTime",
      "Reservation_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "endDateTime.displayTime",
      "Reservation_ANDROID_CONTEXT_ENGINE_DURATION" to "hotelNights",
      "Reservation_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "contactPhone.phoneNumber",
      "Reservation_ANDROID_CONTEXT_ENGINE_EMAIL" to "contactEmail.emailAddress",
      "Reservation_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "holder.fullName",
      "Reservation_ANDROID_CONTEXT_ENGINE_PLATFORM" to "platform",
      "Reservation_ANDROID_CONTEXT_ENGINE_PRICE" to "price.displayValue",
      "Reservation_ANDROID_CONTEXT_ENGINE_QUANTITY" to "groupSize",
      "Transportation_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "provider.name",
      "Transportation_ANDROID_CONTEXT_ENGINE_FLIGHT_NUMBER" to "transportationNumber",
      "Transportation_ANDROID_CONTEXT_ENGINE_CONFIRMATION_NUMBER" to "confirmationNumber",
      "Transportation_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "travelers.fullName",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_DEPARTURE_LOCATION" to "departureLocation.name",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_ARRIVAL_LOCATION" to "arrivalLocation.name",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_TYPE" to "type",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_DEPARTURE_GATE" to "departureGatePlatform",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_ARRIVAL_GATE" to "arrivalGatePlatform",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_DEPARTURE_TERMINAL" to "departureTerminal",
      "Transportation_ANDROID_CONTEXT_ENGINE_TRANSPORTATION_ARRIVAL_TERMINAL" to "arrivalTerminal",
      "Transportation_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "departureDateTime.displayTime",
      "Transportation_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "arrivalDateTime.displayTime",
      "Transportation_ANDROID_CONTEXT_ENGINE_SEAT_NUMBER" to "seatNumber",
      "Transportation_ANDROID_CONTEXT_ENGINE_VEHICLE_LICENSE_PLATE" to "vehicle.licensePlate",
      "Vehicle_ANDROID_CONTEXT_ENGINE_VEHICLE_LICENSE_PLATE" to "licensePlate",
      "Order_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "merchantBusiness.name",
      "Order_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "orderDateTime.displayTime",
      "Order_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "deliveryDateTime.displayTime",
      "Order_ANDROID_CONTEXT_ENGINE_PRODUCT_NAME" to "orderedItems.productName",
      "Order_ANDROID_CONTEXT_ENGINE_CONFIRMATION_NUMBER" to "orderNumber",
      "Order_ANDROID_CONTEXT_ENGINE_PRICE" to "totalPrice.displayValue",
      "Order_ANDROID_CONTEXT_ENGINE_TRACKING_NUMBER" to "trackingNumber",
      "Order_ANDROID_CONTEXT_ENGINE_ORDER_CARRIER" to "carrierBusiness.name",
      "Order_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "contactPhone.phoneNumber",
      "Order_ANDROID_CONTEXT_ENGINE_EMAIL" to "contactEmail.emailAddress",
      "Event_ANDROID_CONTEXT_ENGINE_EVENT_NAME" to "name",
      "Event_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "organizer.name",
      "Event_ANDROID_CONTEXT_ENGINE_START_DATETIME" to "startDateTime.displayTime",
      "Event_ANDROID_CONTEXT_ENGINE_END_DATETIME" to "endDateTime.displayTime",
      "Event_ANDROID_CONTEXT_ENGINE_ADDRESS" to "location.address.formattedAddress",
      "Event_ANDROID_CONTEXT_ENGINE_LOCATION_NAME" to "location.name",
      "Event_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "participantList.fullName",
      "Event_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "contactPhone.phoneNumber",
      "Event_ANDROID_CONTEXT_ENGINE_EMAIL" to "contactEmail.emailAddress",
      "Event_ANDROID_CONTEXT_ENGINE_PRICE" to "price.displayValue",
      "Person_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "fullName",
      "Person_ANDROID_CONTEXT_ENGINE_EMAIL" to "email.emailAddress",
      "Person_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "phoneNumber.phoneNumber",
      "Person_ANDROID_CONTEXT_ENGINE_ADDRESS" to "address.formattedAddress",
      "Person_ANDROID_CONTEXT_ENGINE_BIRTHDAY" to "birthday.displayDate",
      "Person_ANDROID_CONTEXT_ENGINE_DRIVERS_LICENSE_NUMBER" to "driversLicense.idNumber",
      "Person_ANDROID_CONTEXT_ENGINE_ID_NUMBER" to "idDocuments.idNumber",
      "Person_ANDROID_CONTEXT_ENGINE_PASSPORT_NUMBER" to "passport.passportNumber",
      "Business_ANDROID_CONTEXT_ENGINE_LOCATION_NAME" to "name",
      "Business_ANDROID_CONTEXT_ENGINE_BUSINESS_NAME" to "organization.name",
      "Business_ANDROID_CONTEXT_ENGINE_URL" to "websiteUrl",
      "Business_ANDROID_CONTEXT_ENGINE_ADDRESS" to "location.address.formattedAddress",
      "Business_ANDROID_CONTEXT_ENGINE_PHONE_NUMBER" to "phoneNumbers.phoneNumber",
      "Business_ANDROID_CONTEXT_ENGINE_EMAIL" to "supportEmail.emailAddress",
      "Membership_ANDROID_CONTEXT_ENGINE_MEMBERSHIP_NUMBER" to "membershipNumber",
      "Coupon_ANDROID_CONTEXT_ENGINE_COUPON_CODE" to "couponCode",
      "Location_ANDROID_CONTEXT_ENGINE_LOCATION_NAME" to "name",
      "Location_ANDROID_CONTEXT_ENGINE_ADDRESS" to "address.formattedAddress",
      "Product_ANDROID_CONTEXT_ENGINE_PRODUCT_NAME" to "productName",
      "Product_ANDROID_CONTEXT_ENGINE_BRAND" to "brand",
      "Product_ANDROID_CONTEXT_ENGINE_PRODUCT_CATEGORY" to "categoryGcid",
      "Product_ANDROID_CONTEXT_ENGINE_PRICE" to "price.displayValue",
      "Product_ANDROID_CONTEXT_ENGINE_URL" to "productUrl",
      "Product_ANDROID_CONTEXT_ENGINE_PURCHASED" to "purchasedStatus",
      "SocialMedia_ANDROID_CONTEXT_ENGINE_ACCOUNT_NAME" to "account.accountName",
      "SocialMedia_ANDROID_CONTEXT_ENGINE_ACCOUNT_ID" to "account.accountHandle",
      "Credentials_ANDROID_CONTEXT_ENGINE_WIFI_NAME" to "name",
      "Credentials_ANDROID_CONTEXT_ENGINE_WIFI_PASSWORD" to "password",
      "Media_ANDROID_CONTEXT_ENGINE_MEDIA_TITLE" to "title",
      "Media_ANDROID_CONTEXT_ENGINE_PERSON_NAME" to "authorArtistName",
      "Media_ANDROID_CONTEXT_ENGINE_MEDIA_ALBUM" to "albumName",
      "Media_ANDROID_CONTEXT_ENGINE_URL" to "contentUrl",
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
