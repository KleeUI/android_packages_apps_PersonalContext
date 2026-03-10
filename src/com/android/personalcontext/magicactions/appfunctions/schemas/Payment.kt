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

package com.android.personalcontext.magicactions.appfunctions.schemas

import android.app.PendingIntent
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionSchemaDefinition
import androidx.appfunctions.AppFunctionSerializable

/** Current StartSendPayment schema category */
private const val APP_FUNCTION_SCHEMA_CATEGORY_PAYMENT = "payment"
/** Current StartSendPayment schema name */
private const val APP_FUNCTION_SCHEMA_NAME_START_SEND_PAYMENT = "startSendPayment"
/** Current StartSendPayment schema version. */
const val APP_FUNCTION_SCHEMA_VERSION_PAYMENT: Int = 1

/**
 * Invocation to start a "Send Payment" flow. The flow is expected to be able to open a UI that
 * should allow the user to inspect (1) Payment Amount (2) Payee name (3) Payment Reason and confirm
 * or decline if they would like to continue with the payment flow.
 *
 * This will be implemented by a payment app that is able to fulfill the CUJs for sending payments.
 * The callers of this AppFunction will only be privileged components holding permissions to
 * discover and execute AppFunctions.
 *
 * TODO: b/473760056 Ensure Privacy and Security concerns are addressed.
 */
@AppFunctionSchemaDefinition(
    name = APP_FUNCTION_SCHEMA_NAME_START_SEND_PAYMENT,
    version = APP_FUNCTION_SCHEMA_VERSION_PAYMENT,
    category = APP_FUNCTION_SCHEMA_CATEGORY_PAYMENT,
)
interface StartSendPayment {
    /**
     * Starts a send payment flow within an associated payment app.
     *
     * Since this method returns a PendingIntent, providers of this AppFunction are recommended to
     * set the immutable flags FLAG_IMMUTABLE & FLAG_ONE_SHOT on the return value. This prevents
     * mutability and replay attacks.
     *
     * The implementing app should throw an appropriate [androidx.appfunctions.AppFunctionException]
     * in exceptional cases.
     *
     * @param appFunctionContext The AppFunction execution context.
     * @param sendPaymentParams The parameters for which a send payment flow has to be started
     * @return PendingIntent that will start the activity for a "Send Payment" flow.
     */
    suspend fun startSendPayment(
        appFunctionContext: AppFunctionContext,
        sendPaymentParams: SendPaymentParams,
    ): PendingIntent
}

/** Params to start a "Send Payment" flow. */
@AppFunctionSerializable
data class SendPaymentParams(
    /**
     * The base value of the payment. This amount might have more decimal places than standard for
     * the currency. It will be rounded using `paymentAmountPrecision`. For example, 10.755.
     */
    val paymentAmount: Double,
    /**
     * The number of decimal places to round the `paymentAmount` to. This depends on the smallest
     * unit of the `paymentCurrency`. For example, 2 for USD (cents), 0 for JPY.
     */
    val paymentAmountPrecision: Long,
    /** The ISO 4217 currency code. E.g: USD, INR etc. */
    val paymentCurrency: String,
    val payeeDetails: PaymentContactInfo,
)

/**
 * Details to represent a contact that is capable of sending or receiving money. Each app may choose
 * to apply a different resolution strategy when finding contacts for payment.
 */
@AppFunctionSerializable
data class PaymentContactInfo(
    /**
     * A unique identification string that can be used to specify an individual. May vary across
     * different apps/countries etc. This maybe an email, a number of a standard like UPI.
     */
    val contactId: String,
    /** The name of the individual. This maybe used to lookup the contact. */
    val contactName: String,
)
