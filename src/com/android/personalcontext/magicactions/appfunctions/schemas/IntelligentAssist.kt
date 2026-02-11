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

import androidx.annotation.StringDef
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionSchemaDefinition
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionStringValueConstraint

/** Current Schema names defined in this file */
const val APP_FUNCTION_SCHEMA_NAME_INVOKE_INTELLIGENT_ASSIST = "invokeIntelligentAssist"
const val APP_FUNCTION_SCHEMA_NAME_CHECK_INTELLIGENT_ASSIST_AVAILABILITY =
    "checkIntelligentAssistAvailability"
/** Current IntelligentAssist schema category */
const val APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST = "intelligent_assist"
/** Current IntelligentAssist schema version. */
const val APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST: Int = 1

/**
 * Invocation method to trigger and leverage the intelligence capabilities of an assistant app i.e.
 * apps that implement the VoiceInteractionService.
 *
 * This will be implemented by the Assistant app and will be invoked by privileged components that
 * holds permissions to discover & execute AppFunctions. The invocation will usually be a result of
 * fulfilling a user intent or need which will be determined by intelligence components such as the
 * Android System Intelligence or even other Assistant apps possibly.
 *
 * Examples:
 * 1. Freeform queries such as "Find places to eat near me"
 * 2. Provide attachments and summarize them. etc.
 *
 * The donor of this AppFunction can assume only privileged/audited components can invoke this API.
 * CTS tests and CDD best effort enforce components that execute AppFunctions do so only due to
 * fulfilling user needs anticipated by intelligence components.
 */
@AppFunctionSchemaDefinition(
    name = APP_FUNCTION_SCHEMA_NAME_INVOKE_INTELLIGENT_ASSIST,
    version = APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST,
    category = APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST,
)
interface InvokeIntelligentAssist {
    /**
     * Bring up the assistant app by executing the specified intelligence capabilities.
     *
     * The implementing app should throw an appropriate [androidx.appfunctions.AppFunctionException]
     * in exceptional cases.
     *
     * @param appFunctionContext The AppFunction execution context.
     * @param invokeIntelligentAssistParams The parameters for starting an invocation.
     * @return nothing. The assistant app has the right to start activities from background threads
     *   and must use the same to bring up the assistant.
     */
    suspend fun invokeIntelligentAssist(
        appFunctionContext: AppFunctionContext,
        invokeIntelligentAssistParams: InvokeIntelligentAssistParams,
    )
}

/**
 * Check if intelligent assist is available for the given assist params.
 *
 * This can be used at runtime to check if a particular assistant can handle the given assist params
 * before invoking the intelligent assist with the same params. For e.g: if a certain assistant app
 * does not support summarizing attachments, another appropriate assistant can be invoked instead or
 * the associated UI could choose to not be shown.
 */
@AppFunctionSchemaDefinition(
    name = APP_FUNCTION_SCHEMA_NAME_CHECK_INTELLIGENT_ASSIST_AVAILABILITY,
    version = APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST,
    category = APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST,
)
interface CheckIntelligentAssistAvailability {
    /**
     * Check if intelligent assist is available for the given assist params.
     *
     * The implementing app should throw an appropriate [androidx.appfunctions.AppFunctionException]
     * in exceptional cases.
     *
     * @param appFunctionContext The AppFunction execution context.
     * @param invokeIntelligentAssistParams The parameters for which availability has to be checked
     * @return IntelligentAssistAvailabilityResult Details of availability and associated reason if
     *   unavailable.
     */
    suspend fun checkIntelligentAssistAvailability(
        appFunctionContext: AppFunctionContext,
        checkIntelligentAssistAvailabilityParams: InvokeIntelligentAssistParams,
    ): IntelligentAssistAvailabilityResult
}

/** Base params for invoking intelligent assist. Each specific use case will extend this */
@AppFunctionSerializable
sealed interface InvokeIntelligentAssistParams {
    /*
    This is the package name of the app that is invoking the intelligent assist.

    Maybe required for the intelligence provider to do attribution or validation. Ideally,
    the AppFunc donors should not use this to discriminate against different invocations.
    The donors may or may not service requests if this field is empty.
    */
    val callingPackageName: String // e.g: com.android.systemui

    /** Account to be used in the intelligence app. If empty, the default account will be used. */
    // TODO: b/473760056 Ensure Privacy and Security concerns are addressed.
    val accountEmail: String? // e.g: johndoe@gmail.com
}

/** Params for text query based intelligent assist. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TextQueryIntelligentAssistParams(
    override val callingPackageName: String,
    // TODO: b/473760056 Ensure Privacy and Security concerns are addressed.
    override val accountEmail: String?,
    /**
     * The text query to be executed by the intelligent assist. No safety checks have been run on
     * the query. It is up to the assistant app to sanitize this text query.
     */
    val textQuery: String,
    /**
     * If true, the assistant app should submit the query as is without prompting the user for
     * clarification.
     */
    val autoSubmit: Boolean,
) : InvokeIntelligentAssistParams

// Internal/Unknown reason assigned by the AppFunc provider
const val UNAVAILABLE_INTERNAL = "UNAVAILABLE_INTERNAL"
// The user has not yet completed onboarding(accepting ToS) onto the assistant app.
const val UNAVAILABLE_NOT_ONBOARDED = "UNAVAILABLE_NOT_ONBOARDED"
// The user has not logged in with an account within the assistant app.
const val UNAVAILABLE_NOT_AUTHENTICATED = "UNAVAILABLE_NOT_AUTHENTICATED"
// The caller has been rate-limited due to resource exhaustion.
const val UNAVAILABLE_RESOURCE_EXHAUSTED = "UNAVAILABLE_RESOURCE_EXHAUSTED"

@Retention(AnnotationRetention.SOURCE)
@StringDef(
    UNAVAILABLE_INTERNAL,
    UNAVAILABLE_NOT_ONBOARDED,
    UNAVAILABLE_NOT_AUTHENTICATED,
    UNAVAILABLE_RESOURCE_EXHAUSTED,
)
internal annotation class UnavailabilityReason

/** Return type for the availability check for a given IntelligentAssistParams */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class IntelligentAssistAvailabilityResult(
    /** True or False specifying if the given params were able to be fulfilled. */
    val isAvailable: Boolean,
    /** Error code specifying why a fulfillment was not possible. */
    @property:AppFunctionStringValueConstraint(
        enumValues =
            [
                UNAVAILABLE_INTERNAL,
                UNAVAILABLE_NOT_ONBOARDED,
                UNAVAILABLE_NOT_AUTHENTICATED,
                UNAVAILABLE_RESOURCE_EXHAUSTED,
            ]
    )
    @UnavailabilityReason
    val unavailabilityReason: String,
    /** Reason or debug data specifying why a fulfillment was not possible. */
    val additionalDebugData: String?,
)
