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

import android.accounts.Account
import androidx.appfunctions.AppFunctionContext
import androidx.appfunctions.AppFunctionSchemaDefinition
import androidx.appfunctions.AppFunctionSerializable

/** Current Schema names defined in this file */
const val APP_FUNCTION_SCHEMA_NAME_INVOKE_TEXT_QUERY_INTELLIGENT_ASSIST =
    "invokeTextQueryIntelligentAssist"

/** Current IntelligentAssist schema category */
const val APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST = "intelligent_assist"
/** Current IntelligentAssist schema version. */
const val APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST: Int = 1

/**
 * Invocation methods to trigger and leverage the intelligence capabilities of an assistant app i.e.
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
 */

/** Invoke intelligent assist with a text query. */
@AppFunctionSchemaDefinition(
    name = APP_FUNCTION_SCHEMA_NAME_INVOKE_TEXT_QUERY_INTELLIGENT_ASSIST,
    version = APP_FUNCTION_SCHEMA_VERSION_INTELLIGENT_ASSIST,
    category = APP_FUNCTION_SCHEMA_CATEGORY_INTELLIGENT_ASSIST,
)
interface InvokeTextQueryIntelligentAssist {
    /**
     * Bring up the assistant app by executing the text query
     *
     * The implementing app should throw an appropriate [androidx.appfunctions.AppFunctionException]
     * in exceptional cases.
     *
     * @param appFunctionContext The AppFunction execution context.
     * @param textQueryIntelligentAssistParams The parameters for starting an invocation.
     * @return nothing. The assistant app has the right to start activities from background threads
     *   and must use the same to bring up the assistant.
     */
    suspend fun invokeTextQueryIntelligentAssist(
        appFunctionContext: AppFunctionContext,
        textQueryIntelligentAssistParams: TextQueryIntelligentAssistParams,
    )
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
    val account: Account?
}

/** Params for text query based intelligent assist. */
@AppFunctionSerializable
data class TextQueryIntelligentAssistParams(
    override val callingPackageName: String,
    // TODO: b/473760056 Ensure Privacy and Security concerns are addressed.
    override val account: Account?,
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
