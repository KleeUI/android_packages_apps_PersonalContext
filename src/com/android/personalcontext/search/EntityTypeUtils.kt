/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.personalcontext.search

import com.android.personalcontext.shared.proto.EntityTypeProto.MemoryEntityType.EntityType
import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType

object EntityTypeUtils {
    val ENTITY_TYPE_TO_INTENT_DATA_TYPE: Map<EntityType, IntentDataType> =
        mapOf(
            EntityType.PERSON_NAME to IntentDataType.PERSON_NAME,
            EntityType.PERSON_EMAIL to IntentDataType.EMAIL,
            EntityType.PERSON_BIRTHDAY to IntentDataType.BIRTHDAY,
            EntityType.PERSON_DRIVERS_LICENSE_NUMBER to IntentDataType.DRIVERS_LICENSE_NUMBER,
            EntityType.PERSON_ID_NUMBER to IntentDataType.ID_NUMBER,
            EntityType.PERSON_PASSPORT_NUMBER to IntentDataType.PASSPORT_NUMBER,
            EntityType.PERSON_PHONE to IntentDataType.PHONE_NUMBER,
            EntityType.PERSON_ADDRESS to IntentDataType.ADDRESS,
            EntityType.BUSINESS_LOCATION_NAME to IntentDataType.LOCATION_NAME,
            EntityType.BUSINESS_ORGANIZATION to IntentDataType.BUSINESS_NAME,
            EntityType.BUSINESS_URL to IntentDataType.URL,
            EntityType.BUSINESS_ADDRESS to IntentDataType.ADDRESS,
            EntityType.BUSINESS_PHONE to IntentDataType.PHONE_NUMBER,
            EntityType.BUSINESS_EMAIL to IntentDataType.EMAIL,
            EntityType.BUSINESS_MEMBERSHIP_NUMBER to IntentDataType.MEMBERSHIP_NUMBER,
            EntityType.BUSINESS_COUPON_CODE to IntentDataType.COUPON_CODE,
            EntityType.EVENT_NAME to IntentDataType.EVENT_NAME,
            EntityType.EVENT_BUSINESS_ORGANIZATION to IntentDataType.BUSINESS_NAME,
            EntityType.EVENT_START_DATETIME to IntentDataType.START_DATETIME,
            EntityType.EVENT_END_DATETIME to IntentDataType.END_DATETIME,
            EntityType.EVENT_LOCATION to IntentDataType.LOCATION_NAME,
            EntityType.EVENT_ADDRESS to IntentDataType.ADDRESS,
            EntityType.EVENT_PARTICIPANT to IntentDataType.PERSON_NAME,
            EntityType.EVENT_PHONE to IntentDataType.PHONE_NUMBER,
            EntityType.EVENT_EMAIL to IntentDataType.EMAIL,
            EntityType.RESERVATION_BUSINESS_ORGANIZATION to IntentDataType.BUSINESS_NAME,
            EntityType.RESERVATION_SEAT_NUMBER to IntentDataType.SEAT_NUMBER,
            EntityType.RESERVATION_CONFIRMATION_NUMBER to IntentDataType.CONFIRMATION_NUMBER,
            EntityType.RESERVATION_PLATFORM to IntentDataType.PLATFORM,
            EntityType.RESERVATION_START_DATETIME to IntentDataType.START_DATETIME,
            EntityType.RESERVATION_END_DATETIME to IntentDataType.END_DATETIME,
            EntityType.RESERVATION_LOCATION to IntentDataType.LOCATION_NAME,
            EntityType.RESERVATION_ADDRESS to IntentDataType.ADDRESS,
            EntityType.RESERVATION_PHONE to IntentDataType.PHONE_NUMBER,
            EntityType.RESERVATION_EMAIL to IntentDataType.EMAIL,
            EntityType.RESERVATION_HOLDER_NAME to IntentDataType.PERSON_NAME,
            EntityType.RESERVATION_PRICE to IntentDataType.PRICE,
            EntityType.RESERVATION_GROUP_SIZE to IntentDataType.QUANTITY,
            EntityType.LOCATION_NAME to IntentDataType.LOCATION_NAME,
            EntityType.LOCATION_REGION to IntentDataType.LOCATION_NAME,
            EntityType.LOCATION_ADDRESS to IntentDataType.ADDRESS,
            EntityType.TRANSPORTATION_PROVIDER to IntentDataType.BUSINESS_NAME,
            EntityType.TRANSPORTATION_TYPE to IntentDataType.TRANSPORTATION_TYPE,
            EntityType.TRANSPORTATION_FLIGHT_NUMBER to IntentDataType.FLIGHT_NUMBER,
            EntityType.TRANSPORTATION_CONFIRMATION_NUMBER to IntentDataType.CONFIRMATION_NUMBER,
            EntityType.TRANSPORTATION_DEPARTURE to IntentDataType.TRANSPORTATION_DEPARTURE_LOCATION,
            EntityType.TRANSPORTATION_ARRIVAL to IntentDataType.TRANSPORTATION_ARRIVAL_LOCATION,
            EntityType.TRANSPORTATION_DEPARTURE_DATETIME to IntentDataType.START_DATETIME,
            EntityType.TRANSPORTATION_ARRIVAL_DATETIME to IntentDataType.END_DATETIME,
            EntityType.TRANSPORTATION_SEAT_NUMBER to IntentDataType.SEAT_NUMBER,
            EntityType.TRANSPORTATION_DEPARTURE_GATE to
                IntentDataType.TRANSPORTATION_DEPARTURE_GATE,
            EntityType.TRANSPORTATION_ARRIVAL_GATE to IntentDataType.TRANSPORTATION_ARRIVAL_GATE,
            EntityType.TRANSPORTATION_DEPARTURE_TERMINAL to
                IntentDataType.TRANSPORTATION_DEPARTURE_TERMINAL,
            EntityType.TRANSPORTATION_ARRIVAL_TERMINAL to
                IntentDataType.TRANSPORTATION_ARRIVAL_TERMINAL,
            EntityType.TRANSPORTATION_TRAVELER to IntentDataType.PERSON_NAME,
            EntityType.TRANSPORTATION_VEHICLE_LICENSE_PLATE to IntentDataType.VEHICLE_LICENSE_PLATE,
            EntityType.HOTEL_NAME to IntentDataType.LOCATION_NAME,
            EntityType.HOTEL_ADDRESS to IntentDataType.ADDRESS,
            EntityType.HOTEL_START_DATETIME to IntentDataType.START_DATETIME,
            EntityType.HOTEL_END_DATETIME to IntentDataType.END_DATETIME,
            EntityType.HOTEL_NIGHTS to IntentDataType.DURATION,
            EntityType.HOTEL_CONFIRMATION_NUMBER to IntentDataType.CONFIRMATION_NUMBER,
            EntityType.HOTEL_PHONE to IntentDataType.PHONE_NUMBER,
            EntityType.HOTEL_EMAIL to IntentDataType.EMAIL,
            EntityType.HOTEL_GUEST to IntentDataType.PERSON_NAME,
            EntityType.MOVIE_TITLE to IntentDataType.MEDIA_TITLE,
            EntityType.MUSIC_TITLE to IntentDataType.MEDIA_TITLE,
            EntityType.MUSIC_ARTIST to IntentDataType.PERSON_NAME,
            EntityType.MUSIC_ALBUM to IntentDataType.MEDIA_ALBUM,
            EntityType.BOOK_TITLE to IntentDataType.MEDIA_TITLE,
            EntityType.VIDEO_TITLE to IntentDataType.MEDIA_TITLE,
            EntityType.VIDEO_AUTHOR to IntentDataType.PERSON_NAME,
            EntityType.VIDEO_URL to IntentDataType.URL,
            EntityType.ARTICLE_TITLE to IntentDataType.MEDIA_TITLE,
            EntityType.ARTICLE_AUTHOR to IntentDataType.PERSON_NAME,
            EntityType.ARTICLE_URL to IntentDataType.URL,
            EntityType.TV_TITLE to IntentDataType.MEDIA_TITLE,
            EntityType.PRODUCT_NAME to IntentDataType.PRODUCT_NAME,
            EntityType.PRODUCT_BRAND to IntentDataType.BRAND,
            EntityType.PRODUCT_CATEGORY to IntentDataType.PRODUCT_CATEGORY,
            EntityType.PRODUCT_PRICE to IntentDataType.PRICE,
            EntityType.PRODUCT_URL to IntentDataType.URL,
            EntityType.PRODUCT_PURCHASED to IntentDataType.PURCHASED,
            EntityType.ORDER_BUSINESS_NAME to IntentDataType.BUSINESS_NAME,
            EntityType.ORDER_CREATION_DATETIME to IntentDataType.START_DATETIME,
            EntityType.ORDER_FULFILLMENT_DATETIME to IntentDataType.END_DATETIME,
            EntityType.ORDER_ITEM_NAME_QUANTITY to IntentDataType.PRODUCT_NAME,
            EntityType.ORDER_CONFIRMATION_NUMBER to IntentDataType.CONFIRMATION_NUMBER,
            EntityType.ORDER_PRICE to IntentDataType.PRICE,
            EntityType.ORDER_TRACKING_NUMBER to IntentDataType.TRACKING_NUMBER,
            EntityType.ORDER_CARRIER to IntentDataType.ORDER_CARRIER,
            EntityType.ORDER_PHONE to IntentDataType.PHONE_NUMBER,
            EntityType.ORDER_EMAIL to IntentDataType.EMAIL,
            EntityType.SOCIAL_MEDIA_ACCOUNT_NAME to IntentDataType.ACCOUNT_NAME,
            EntityType.SOCIAL_MEDIA_ACCOUNT_ID to IntentDataType.ACCOUNT_ID,
            EntityType.CREDENTIALS_WIFI_NAME to IntentDataType.WIFI_SSID,
            EntityType.CREDENTIALS_WIFI_PASSWORD to IntentDataType.WIFI_PASSWORD,
            EntityType.PAYMENT_CARD_NUMBER to IntentDataType.CARD_NUMBER,
            EntityType.PAYMENT_CARD_EXPIRATION_DATE to IntentDataType.END_DATETIME,
            EntityType.PAYMENT_CARD_CVV to IntentDataType.CARD_CVV,
        )

    val ALL_TIME_INTENT_DATA_TYPES: Set<IntentDataType> =
        setOf(IntentDataType.START_DATETIME, IntentDataType.END_DATETIME)

    fun getEntityTypesInTypes(intentDataTypes: Set<IntentDataType>): Set<EntityType> =
        ENTITY_TYPE_TO_INTENT_DATA_TYPE.filter { intentDataTypes.contains(it.value) }.keys.toSet()

    fun allTimeEntityTypes(): Set<EntityType> = getEntityTypesInTypes(ALL_TIME_INTENT_DATA_TYPES)

    /** Get [EntityType] from the string, or null for invalid input. */
    fun getEntityTypeValue(entityTypeString: String?): EntityType? {
        if (entityTypeString == null) return null
        return try {
            EntityType.valueOf(entityTypeString)
        } catch (_: Exception) {
            null
        }
    }

    fun allLocationEntityTypes(): Set<EntityType> =
        getEntityTypesInTypes(setOf(IntentDataType.LOCATION_NAME, IntentDataType.ADDRESS))

    fun allUrlEntityTypes(): Set<EntityType> = getEntityTypesInTypes(setOf(IntentDataType.URL))

    /** Get [EntityType] from the string, or [EntityType.ENTITY_TYPE_UNKNOWN] for invalid input. */
    fun getNonNullEntityType(entityTypeString: String?): EntityType =
        getEntityTypeValue(entityTypeString) ?: EntityType.ENTITY_TYPE_UNKNOWN

    /**
     * The list of entity types set to containsPii if the L1 memory is identified as contains PII.
     */
    val CONTAINS_PII_ENTITY_TYPES: Set<EntityType> =
        setOf(
            EntityType.PERSON_NAME,
            EntityType.PERSON_ADDRESS,
            EntityType.PAYMENT_CARD_NUMBER,
            EntityType.PERSON_PHONE,
            EntityType.PERSON_BIRTHDAY,
            EntityType.LOCATION_NAME,
            EntityType.PERSON_EMAIL,
            EntityType.PERSON_ID_NUMBER,
            EntityType.PERSON_DRIVERS_LICENSE_NUMBER,
            EntityType.PAYMENT_CARD_CVV,
            EntityType.SOCIAL_MEDIA_ACCOUNT_NAME,
            EntityType.EVENT_NAME,
            EntityType.EVENT_LOCATION,
        )
}
