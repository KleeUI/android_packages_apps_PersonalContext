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

package com.android.personalcontext.model.inference.helper

import android.util.Log
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionExtractionData
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue.PlainValue
import com.android.personalcontext.shared.proto.ActionExtractionDataProto.ActionParameter.ParameterValue.QueryBasedValue
import com.android.personalcontext.shared.proto.EntityCategoryProto.MemoryEntityCategory.EntityCategory
import com.android.personalcontext.shared.proto.IntentDataTypeProto.IntentDataTypeMessage.IntentDataType

object IntentData {
    private const val TAG = "IntentData"
    private const val RAW_MODEL_OUTPUT_DELIMITER = "|"
    private const val PARAMETER_DELIMITER = " "
    private const val QUERY_START_TAG = "<extra_id_10>"
    private const val QUERY_END_TAG = "<extra_id_19>"
    private const val INTENT_QUERY_DELIMITER = "#"
    private const val INTENT_TYPE_KEY = "I"
    private const val INTENT_ENTITY_KEY = "E"
    private const val INTENT_QUERY_KEY = "Q"
    private const val MULTIPLE_INTENT_DELIMITER = ","

    private const val LOCATION_PARAM = "location"
    private const val END_PARAM = "end"
    private const val START_PARAM = "start"
    private const val TITLE_PARAM = "title"
    private const val PAYEE_PARAM = "payee"
    private const val AMOUNT_PARAM = "amount"
    private const val ACCOUNT_PARAM = "account"
    private const val METHOD_PARAM = "method"
    private const val PERSON_PARAM = "person"
    private const val APPLICATION_PARAM = "application"
    private const val PHONE_PARAM = "phone"
    private const val QUERY_PARAM = "query"
    private const val EMAIL_PARAM = "email"
    private const val PHOTO_PARAM = "photo"
    private const val RECOMMEND_PARAM = "recommend"
    private const val MR_SEARCH_PARAM = "search"
    private const val APP_PARAM = "app"
    private const val FROM_PARAM = "from"
    private const val TO_PARAM = "to"
    private const val ITEM_PARAM = "item"
    private const val STORE_PARAM = "store"

    // Refer to intent_type_to_id_mapping_20250215 in go/kiki-pc-mg-entity-types
    private val INTENT_ID_TO_TYPE_MAPPING: Map<Int, IntentDataType> =
        mapOf(
            0 to IntentDataType.INTENT_DATA_TYPE_UNKNOWN,
            1 to IntentDataType.ACCOUNT_ID,
            2 to IntentDataType.ACCOUNT_NAME,
            3 to IntentDataType.ADDRESS,
            4 to IntentDataType.BIRTHDAY,
            5 to IntentDataType.BRAND,
            6 to IntentDataType.BUSINESS_NAME,
            7 to IntentDataType.CARD_CVV,
            8 to IntentDataType.CARD_NUMBER,
            9 to IntentDataType.CONFIRMATION_NUMBER,
            10 to IntentDataType.COUPON_CODE,
            11 to IntentDataType.DRIVERS_LICENSE_NUMBER,
            12 to IntentDataType.DURATION,
            13 to IntentDataType.EMAIL,
            14 to IntentDataType.END_DATETIME,
            15 to IntentDataType.EVENT_NAME,
            16 to IntentDataType.FLIGHT_NUMBER,
            17 to IntentDataType.ID_NUMBER,
            18 to IntentDataType.LOCATION_NAME,
            19 to IntentDataType.LOCATION_REGION,
            20 to IntentDataType.MEDIA_ALBUM,
            21 to IntentDataType.MEDIA_TITLE,
            22 to IntentDataType.MEMBERSHIP_NUMBER,
            23 to IntentDataType.ORDER_CARRIER,
            24 to IntentDataType.ORDER_ITEM_NAME_QUANTITY,
            25 to IntentDataType.PASSPORT_NUMBER,
            26 to IntentDataType.PERSON_NAME,
            27 to IntentDataType.PHONE_NUMBER,
            28 to IntentDataType.PLATFORM,
            29 to IntentDataType.PRICE,
            30 to IntentDataType.PRODUCT_CATEGORY,
            31 to IntentDataType.PRODUCT_NAME,
            32 to IntentDataType.PURCHASED,
            33 to IntentDataType.QUANTITY,
            34 to IntentDataType.SEAT_NUMBER,
            35 to IntentDataType.START_DATETIME,
            36 to IntentDataType.TRACKING_NUMBER,
            37 to IntentDataType.TRANSPORTATION_ARRIVAL_GATE,
            38 to IntentDataType.TRANSPORTATION_ARRIVAL_LOCATION,
            39 to IntentDataType.TRANSPORTATION_ARRIVAL_TERMINAL,
            40 to IntentDataType.TRANSPORTATION_DEPARTURE_GATE,
            41 to IntentDataType.TRANSPORTATION_DEPARTURE_LOCATION,
            42 to IntentDataType.TRANSPORTATION_DEPARTURE_TERMINAL,
            43 to IntentDataType.TRANSPORTATION_TYPE,
            44 to IntentDataType.URL,
            45 to IntentDataType.VEHICLE_LICENSE_PLATE,
            46 to IntentDataType.WIFI_PASSWORD,
            47 to IntentDataType.WIFI_SSID,
        )

    private val ENTITY_CATEGORY_ID_TO_TYPE_MAPPING: Map<Int, EntityCategory> =
        mapOf(
            0 to EntityCategory.ENTITY_CATEGORY_UNKNOWN,
            1 to EntityCategory.PERSON,
            2 to EntityCategory.BUSINESS,
            3 to EntityCategory.EVENT,
            4 to EntityCategory.RESERVATION,
            5 to EntityCategory.LOCATION,
            6 to EntityCategory.TRANSPORTATION,
            7 to EntityCategory.HOTEL,
            8 to EntityCategory.MOVIE,
            9 to EntityCategory.MUSIC,
            10 to EntityCategory.BOOK,
            11 to EntityCategory.VIDEO,
            12 to EntityCategory.ARTICLE,
            13 to EntityCategory.TV,
            14 to EntityCategory.PRODUCT,
            15 to EntityCategory.ORDER,
            16 to EntityCategory.SOCIAL_MEDIA,
            17 to EntityCategory.CREDENTIALS,
            18 to EntityCategory.PAYMENT,
            19 to EntityCategory.PERSONAL_INFO,
            20 to EntityCategory.DOCUMENT,
        )

    fun parseStringToActionExtractionData(rawModelOutput: String): List<ActionExtractionData> {
        if (rawModelOutput.isBlank()) return listOf<ActionExtractionData>()
        Log.i(TAG, "rawModelOutput: $rawModelOutput")
        val output = mutableListOf<ActionExtractionData>()
        val sections = rawModelOutput.split(RAW_MODEL_OUTPUT_DELIMITER)
        for (section in sections) {
            val trimmedSection = section.trim()
            if (trimmedSection.isEmpty()) {
                continue
            }

            // Split by space to separate components
            val components = trimmedSection.split(PARAMETER_DELIMITER, limit = 2)
            if (components.isEmpty()) {
                Log.e(TAG, "Section is empty after split: $section")
                continue
            }

            val paramNameStr = components[0]
            val paramName = convertParameterNameStringToParameterType(paramNameStr)
            if (paramName == ActionParameter.ParameterName.PARAMETER_NAME_UNKNOWN) {
                Log.e(TAG, "Unknown parameter name observed with: $paramNameStr")
                continue
            }

            if (components.size == 1) {
                when (paramName) {
                    ActionParameter.ParameterName.PARAMETER_NAME_ACCOUNT -> {
                        val person =
                            output
                                .find {
                                    it.actionParameter.parameterName ==
                                        ActionParameter.ParameterName.PARAMETER_NAME_PAYEE
                                }
                                ?.actionParameter
                                ?.parameterValue
                                ?.plainValue
                                ?.value
                        val application =
                            output
                                .find {
                                    it.actionParameter.parameterName ==
                                        ActionParameter.ParameterName.PARAMETER_NAME_APPLICATION
                                }
                                ?.actionParameter
                                ?.parameterValue
                                ?.plainValue
                                ?.value
                        if (person.isNullOrEmpty()) {
                            Log.d(TAG, "Person is null or empty")
                            output.add(
                                ActionExtractionData.newBuilder()
                                    .setActionParameter(
                                        ActionParameter.newBuilder()
                                            .setParameterName(paramName)
                                            .setParameterValue(
                                                ParameterValue.newBuilder()
                                                    .setPlainValue(
                                                        PlainValue.newBuilder().setValue("")
                                                    )
                                            )
                                            .build()
                                    )
                                    .build()
                            )
                            continue
                        }
                        val query =
                            if (application.isNullOrEmpty()) {
                                "payment account id for $person"
                            } else {
                                "payment account id for $person in $application"
                            }
                        output.add(
                            ActionExtractionData.newBuilder()
                                .setActionParameter(
                                    ActionParameter.newBuilder()
                                        .setParameterName(paramName)
                                        .setParameterValue(
                                            ParameterValue.newBuilder()
                                                .setQueryBasedValue(
                                                    QueryBasedValue.newBuilder()
                                                        .setValueTemplate("%s")
                                                        .addQueryToResolve(query)
                                                )
                                        )
                                        .addIntentDataType(IntentDataType.ACCOUNT_ID)
                                        .build()
                                )
                                .build()
                        )
                    }
                    ActionParameter.ParameterName.PARAMETER_NAME_PHONE -> {
                        val person =
                            output
                                .find {
                                    it.actionParameter.parameterName ==
                                        ActionParameter.ParameterName.PARAMETER_NAME_PERSON
                                }
                                ?.actionParameter
                                ?.parameterValue
                                ?.plainValue
                                ?.value
                        if (person.isNullOrEmpty()) {
                            Log.d(TAG, "Person is null or empty")
                            output.add(
                                ActionExtractionData.newBuilder()
                                    .setActionParameter(
                                        ActionParameter.newBuilder()
                                            .setParameterName(paramName)
                                            .setParameterValue(
                                                ParameterValue.newBuilder()
                                                    .setPlainValue(
                                                        PlainValue.newBuilder().setValue("")
                                                    )
                                            )
                                            .build()
                                    )
                                    .build()
                            )
                            continue
                        }
                        val query = "phone number for $person"
                        output.add(
                            ActionExtractionData.newBuilder()
                                .setActionParameter(
                                    ActionParameter.newBuilder()
                                        .setParameterName(paramName)
                                        .setParameterValue(
                                            ParameterValue.newBuilder()
                                                .setQueryBasedValue(
                                                    QueryBasedValue.newBuilder()
                                                        .setValueTemplate("%s")
                                                        .addQueryToResolve(query)
                                                )
                                        )
                                        .addIntentDataType(IntentDataType.PHONE_NUMBER)
                                        .build()
                                )
                                .build()
                        )
                    }
                    // No parameter value, treat as plain value with empty value
                    else -> {
                        output.add(
                            ActionExtractionData.newBuilder()
                                .setActionParameter(
                                    ActionParameter.newBuilder()
                                        .setParameterName(paramName)
                                        .setParameterValue(
                                            ParameterValue.newBuilder()
                                                .setPlainValue(PlainValue.newBuilder().setValue(""))
                                        )
                                        .build()
                                )
                                .build()
                        )
                    }
                }
                continue
            }

            val paramValueStr = components[1].trim()
            if (
                paramValueStr.startsWith(QUERY_START_TAG) && paramValueStr.endsWith(QUERY_END_TAG)
            ) {
                val intentAndEntityAndQueryStr =
                    paramValueStr.split(QUERY_START_TAG, QUERY_END_TAG)[1]
                var intentTypeIndex = ""
                var entityTypeIndex = ""
                var query = ""
                for (intentComponent in intentAndEntityAndQueryStr.split(INTENT_QUERY_DELIMITER)) {
                    if (intentComponent.trim().startsWith(INTENT_TYPE_KEY)) {
                        intentTypeIndex =
                            intentComponent.split(INTENT_TYPE_KEY, limit = 2)[1].trim()
                    } else if (intentComponent.trim().startsWith(INTENT_ENTITY_KEY)) {
                        entityTypeIndex =
                            intentComponent.split(INTENT_ENTITY_KEY, limit = 2)[1].trim()
                    } else if (intentComponent.trim().startsWith(INTENT_QUERY_KEY)) {
                        query = intentComponent.split(INTENT_QUERY_KEY, limit = 2)[1].trim()
                    }
                }
                val intentDataTypes =
                    intentTypeIndex.split(MULTIPLE_INTENT_DELIMITER).mapNotNull { intent ->
                        intent.toIntOrNull()?.let { INTENT_ID_TO_TYPE_MAPPING[it] }
                    }
                val entityDataTypes =
                    entityTypeIndex.split(MULTIPLE_INTENT_DELIMITER).mapNotNull { entity ->
                        entity.toIntOrNull()?.let { ENTITY_CATEGORY_ID_TO_TYPE_MAPPING[it] }
                    }
                output.add(
                    ActionExtractionData.newBuilder()
                        .setActionParameter(
                            ActionParameter.newBuilder()
                                .setParameterName(paramName)
                                .setParameterValue(
                                    ParameterValue.newBuilder()
                                        .setQueryBasedValue(
                                            QueryBasedValue.newBuilder()
                                                .setValueTemplate("%s")
                                                .addQueryToResolve(query)
                                        )
                                )
                                .addAllIntentDataType(intentDataTypes)
                                .addAllEntityCategory(entityDataTypes)
                                .build()
                        )
                        .build()
                )
            } else {
                // Plain value
                output.add(
                    ActionExtractionData.newBuilder()
                        .setActionParameter(
                            ActionParameter.newBuilder()
                                .setParameterName(paramName)
                                .setParameterValue(
                                    ParameterValue.newBuilder()
                                        .setPlainValue(
                                            PlainValue.newBuilder().setValue(paramValueStr)
                                        )
                                )
                                .build()
                        )
                        .build()
                )
            }
        }
        return output
    }

    private fun convertParameterNameStringToParameterType(
        parameterName: String
    ): ActionParameter.ParameterName {
        return when (parameterName) {
            LOCATION_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_LOCATION
            START_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_START
            END_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_END
            TITLE_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_TITLE
            PAYEE_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_PAYEE
            AMOUNT_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_AMOUNT
            ACCOUNT_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_ACCOUNT
            PERSON_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_PERSON
            METHOD_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_METHOD
            APPLICATION_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_APPLICATION
            PHONE_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_PHONE
            QUERY_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_QUERY
            PHOTO_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_PHOTO
            RECOMMEND_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_RECOMMEND
            EMAIL_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_EMAIL
            MR_SEARCH_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_SEARCH
            APP_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_APP
            FROM_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_FROM
            TO_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_TO
            ITEM_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_ITEM
            STORE_PARAM -> ActionParameter.ParameterName.PARAMETER_NAME_STORE
            else -> ActionParameter.ParameterName.PARAMETER_NAME_UNKNOWN
        }
    }
}
