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

package com.android.personalcontext.model.inference.actionparamextraction

import android.text.TextUtils
import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.IntentExtraction
import com.android.personalcontext.aicore.intentextraction.IntentExtractionRequest
import com.android.personalcontext.aicore.intentextraction.IntentExtractionResponse
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.inference.helper.IntentData
import com.android.personalcontext.model.inference.helper.PrePostProcessHelper.cleanText
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionRequest
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionParamExtractionResponse
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ActionParamExtraction and IntentQueryGeneration share the same model but have different
 * preprocess and postprocess.
 */
@Singleton
class ActionParamExtraction
@Inject
internal constructor(
    @IntentExtraction
    private val intentExtractor: ApiEndpoint<IntentExtractionRequest, IntentExtractionResponse>
) : GenericModelInferenceRunner {

    override suspend fun download() {
        intentExtractor.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "intentExtractor download progress=$status")
            } else {
                Log.i(TAG, "intentExtractor download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            intentExtractor.warmup()
            Log.i(TAG, "intentExtractor warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "intentExtractor warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? {
        return intentExtractor.getBaseModelName()
    }

    override suspend fun checkStatus(): Int {
        return intentExtractor.checkStatus()
    }

    suspend fun runInference(request: ActionParamExtractionRequest): ActionParamExtractionResponse {
        try {
            val featureStatus = intentExtractor.checkStatus()
            Log.d(TAG, "intentExtractor featureStatus=$featureStatus")

            val modelInput = preprocess(request)
            Log.d(TAG, "modelInput=$modelInput")

            val rawResponse = intentExtractor.runInference(IntentExtractionRequest(modelInput))
            Log.d(TAG, "rawResponse=$rawResponse")

            return postprocess(rawResponse?.result, request.actionType)
        } catch (e: Throwable) {
            Log.e(TAG, "Error running inference", e)
        }

        return ActionParamExtractionResponse.newBuilder().build()
    }

    // actionparamextraction/ModelAdapterImplV7
    private fun preprocess(input: ActionParamExtractionRequest): String {
        val actionTypeStr = PreprocessUtils.convertActionTypeToString(input.actionType)
        if (actionTypeStr.isEmpty()) {
            Log.e(TAG, "Unsupported action type received $input")
            throw IllegalArgumentException("Empty action type is unsupported: $input")
        }

        val inputText =
            when (input.usecaseCase) {
                ActionParamExtractionRequest.UsecaseCase.CHAT_MESSAGES ->
                    PreprocessUtils.parseModelInputFromChatMessagesWithSelfTag(input.chatMessages)
                ActionParamExtractionRequest.UsecaseCase.NOTIFICATION_DATA ->
                    PreprocessUtils.parseModelInputFromNotificationDataWithSelfTag(
                        input.notificationData
                    )
                ActionParamExtractionRequest.UsecaseCase.TEXT_SELECTION_DATA ->
                    PreprocessUtils.parseModelInputFromTextSelection(input.textSelectionData)
                else -> {
                    throw IllegalArgumentException("Unsupported input: $input")
                }
            }

        // The format of action param extraction model input is: "$inputText <Action>
        // $actionTypeStr"
        val response = "$inputText <Action> $actionTypeStr"
        return response.cleanText(skipEscapeSequences = true)
    }

    /**
     * Parse the [Model rawOutput] into ActionParamExtractionResponse.
     *
     * The output format from the model is: $PARAM_NAME $PARAM_VALUE | $PARAM_NAME $PARAM_VALUE |
     *
     * PARAM_NAME: Name of the magic action params. Required field
     *
     * PARAM_VALUE: Holds complete value or query or complex query
     *
     * ** Complete value: No PC query is required E.g., location San Francisco
     *
     * ** Query only: {param_name} <extra_id_10> I {intent_type_index} # Q {query} <extra_id_19>
     */
    private fun postprocess(
        rawModelOutput: String?,
        actionType: ActionType,
    ): ActionParamExtractionResponse {
        val responseBuilder = ActionParamExtractionResponse.newBuilder()
        if (TextUtils.isEmpty(rawModelOutput)) {
            Log.e(TAG, "Empty rawModelOutput")
            return responseBuilder.build()
        }

        val output = IntentData.parseStringToActionExtractionData(rawModelOutput!!)
        // TODO(jiuyu): inputTokenLength and outputTokenLength
        return responseBuilder.setActionType(actionType).addAllActionExtractionDatas(output).build()
    }

    private companion object {
        const val TAG = "ActionParamExtraction"
    }
}
