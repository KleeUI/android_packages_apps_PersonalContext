/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.personalcontext.model.inference.miniresponsegeneration

import android.util.Log
import com.android.personalcontext.aicore.ApiEndpoint
import com.android.personalcontext.aicore.DownloadStatus
import com.android.personalcontext.aicore.QuestionToAnswer
import com.android.personalcontext.aicore.questiontoanswer.Answer
import com.android.personalcontext.aicore.questiontoanswer.QuestionToAnswerRequest
import com.android.personalcontext.aicore.questiontoanswer.QuestionToAnswerResponse
import com.android.personalcontext.model.error.LlmException
import com.android.personalcontext.model.inference.GenericModelInferenceRunner
import com.android.personalcontext.model.proto.ErrorProto
import com.android.personalcontext.search.EntityPropertyResultRelatedInfo
import java.io.IOException
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

// Model used for mini RG
@Singleton
class MiniResponseGenerationModel
@Inject
internal constructor(
    @param:QuestionToAnswer
    private val questionToAnswer: ApiEndpoint<QuestionToAnswerRequest, QuestionToAnswerResponse>
) : GenericModelInferenceRunner {
    override suspend fun download() {
        Log.i(TAG, "downloading question to answer")
        questionToAnswer.download().collect { status ->
            if (status is DownloadStatus.DownloadProgress) {
                Log.d(TAG, "QuestionToAnswer download progress=$status")
            } else {
                Log.i(TAG, "QuestionToAnswer download status=$status")
            }
            if (status is DownloadStatus.DownloadFailed) {
                throw IOException("Model download failed: $TAG")
            }
        }
    }

    override suspend fun warmup() {
        try {
            questionToAnswer.warmup()
            Log.i(TAG, "questionToAnswer warmup done")
        } catch (e: Exception) {
            Log.e(TAG, "questionToAnswer warmup failed", e)
        }
    }

    override suspend fun getBaseModelName(): String? = questionToAnswer.getBaseModelName()

    override suspend fun checkStatus(): Int = questionToAnswer.checkStatus()

    suspend fun runInference(input: MiniResponseGenerationModelRequest): MiniResponseGenerationModelResponse {
        val featureStatus = questionToAnswer.checkStatus()
        Log.d(TAG, "questionToAnswer featureStatus=$featureStatus")

        val modelInput = preprocess(input)
        Log.d(TAG, "modelInput=$modelInput")

        val modelResponse = questionToAnswer.runInference(modelInput)
        Log.d(TAG, "modelResponse=$modelResponse")

        return postprocess(modelResponse?.results ?: emptyList())
    }

    fun preprocess(input: MiniResponseGenerationModelRequest): QuestionToAnswerRequest {
        // TODO: Implement
        return QuestionToAnswerRequest(promptValues = emptyList())
    }


    @Throws(LlmException::class)
    suspend fun postprocess(
      rawModelOutput: List<Answer>,
    ): MiniResponseGenerationModelResponse {
        var resultResponse: Int? =
            rawModelOutput
                .map { it.text.toIntOrNull() }
                .firstOrNull()
        if (resultResponse == null) {
            throw LlmException(errorCodeList = listOf(ErrorProto.LlmErrorCode.LLM_ERROR_BAD_DATA))
        }
        Log.i(TAG, "resultResponse index: $resultResponse")

        // TODO: implement
        return MiniResponseGenerationModelResponse(
            selectedEntityPropertyResultRelatedInfoList = emptyList(),
            records = "",
            selectedIndicesList = listOf(resultResponse),
        )
    }

    private companion object {
        private const val TAG = "MiniResponseGenerationModel"
    }
}

data class MiniResponseGenerationModelRequest(
    val date: String,
    val query: String,
    val entityPropertyResultRelatedInfoList: List<EntityPropertyResultRelatedInfo>,
)

data class MiniResponseGenerationModelResponse(
    val errorCodes: List<ErrorCode> = emptyList(),
    val selectedEntityPropertyResultRelatedInfoList: List<EntityPropertyResultRelatedInfo> = emptyList(),
    val records: String,
    val selectedIndicesList: List<Int>,
) {
  enum class ErrorCode {
    ERROR_INFERENCE_UNKNOWN,
    ERROR_INFERENCE_GENERIC,
    ERROR_IGNORE_MODEL_OUTPUT,
    ERROR_UNSAFE_MODEL_OUTPUT,
    ERROR_PARSING_MODEL_OUTPUT,
    ERROR_EMPTY_MODEL_OUTPUT,
    ERROR_MODEL_OUTPUT_NOT_EXPECTED_FORMAT,
  }
}