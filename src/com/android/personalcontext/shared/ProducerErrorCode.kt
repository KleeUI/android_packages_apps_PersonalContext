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

package com.android.personalcontext.shared

import com.android.personalcontext.common.producer.ProducerErrorCode as IProducerErrorCode

/**
 * The error code of a Producer execution. All ProducerOutput that may have an error should define
 * the error code in this enum.
 */
enum class ProducerErrorCode(override val message: String) : IProducerErrorCode {
    UNKNOWN("Unknown"),
    CANCELED("Canceled"),
    FAILED("Failed"),
    INVALID("Invalid"),
    UNHANDLED_CONVERTER("Converter for namespace not implemented"),
    FAILED_TO_RUN_SAFETY_CHECK("Failed to run safety check"),
    OUT_OF_BUDGET("travel plan is too expensive"),
    INVALID_FLIGHT_PRICE("Flight price is invalid"),
    FLIGHT_UNAVAILABLE("Flight unavailable"),
    INVALID_HOTEL_PRICE("Hotel price is invalid"),
    HOTEL_UNAVAILABLE("Hotel unavailable"),
    NOT_ALLOWLISTED_WEBSITE("Not allowlisted website"),
    LABELS_SIZE_MISMATCH("Labels size mismatch"),
    // The model request failed due to LLM internal error, unknown error etc.
    ERROR_INFERENCE("MG LLM request failed."),
    // The model is unavailable temporarily.
    ERROR_MODEL_UNAVAILABLE("MG LLM model is unavailable now."),
    // The model request or response is unsafe.
    ERROR_UNSAFE("MG LLM request or response is unsafe."),
    // The image bitmap conversion failed.
    ERROR_CONVERT_BITMAP("MG image bitmap conversion failed."),
    // Unsupported format leads to parser error.
    UNSUPPORTED_FORMAT("MG LLM response format is unsupported."),
    // MG LORA model marks it as unsafe.
    // TODO(b/414699721): Fill it when lora is safety-aware and parser handles <K_UNSAFE>.
    UNSAFE_CONTENT_LORA("MG LORA model marks it as unsafe."),
    // MINI RG producer related errors.
    MINI_RG_DISABLED("MINI RG is disabled"),
    UNSUPPORTED_MINI_RG_SESSION_TYPE("Unsupported MINI RG session type"),
    MINI_RG_NO_ENOUGH_TIME_TO_TRIGGER("Not enough remaining time to trigger MINI RG"),
    POST_FILTERING_SUPPRESSED_BY_SUCCESSFUL_MINI_RG(
        "Skip retrieval post filter by successful Mini-RG run"
    ),
    ERROR_UNSUPPORTED_MODEL("ERROR_UNSUPPORTED_MODEL"),
    ERROR_UNSUPPORTED_FORMAT("ERROR_UNSUPPORTED_FORMAT"),
    ERROR_INELIGIBLE_INPUT("ERROR_INELIGIBLE_INPUT"),
    ERROR_INFERENCE_TIMEOUT("ERROR_INFERENCE_TIMEOUT"),
    ERROR_INFERENCE_GENERIC("ERROR_INFERENCE_GENERIC"),
    ERROR_UNSAFE_CONTENT("ERROR_UNSAFE_CONTENT"),
    ERROR_UNSAFE_CONTENT_REGEX_CHECK("ERROR_UNSAFE_CONTENT_REGEX_CHECK"),
    ERROR_UNSAFE_CONTENT_LORA("ERROR_UNSAFE_CONTENT_LORA"),
    ERROR_UNSAFE_CONTENT_AI_CORE_ERROR("ERROR_UNSAFE_CONTENT_AI_CORE_ERROR"),
    ERROR_UNSAFE_CONTENT_FACE_DETECTED_AND_NO_OCR("ERROR_UNSAFE_CONTENT_FACE_DETECTED_AND_NO_OCR"),
    ERROR_UNSAFE_CONTENT_AI_CORE_RESULT("ERROR_UNSAFE_CONTENT_AI_CORE_RESULT"),
    ERROR_UNAVAILABLE("ERROR_UNAVAILABLE"),
    ERROR_ELIGIBILITY_CHECK_FAILED("ERROR_ELIGIBILITY_CHECK_FAILED"),
    ERROR_UNSUPPORTED_TOOL("ERROR_UNSUPPORTED_TOOL"),
    ERROR_ILLEGAL_PARAMS("ERROR_ILLEGAL_PARAMS"),
    ERROR_RUNTIME("ERROR_RUNTIME"),
    ERROR_EXECUTION("ERROR_EXECUTION"),
    ERROR_LANGUAGE_NOT_SUPPORTED("ERROR_LANGUAGE_NOT_SUPPORTED"),
    ERROR_MLKIT_TIMEOUT("ERROR_MLKIT_TIMEOUT"),
    ERROR_MLKIT_FAILED("ERROR_MLKIT_FAILED"),
    ERROR_CANCELLATION("ERROR_CANCELLATION"),
    ERROR_NO_IMAGE("ERROR_NO_IMAGE"),
    ERROR_BARHOPPER_FAILED("ERROR_BARHOPPER_FAILED"),
    ERROR_SERVICE_TIMED_OUT("ERROR_SERVICE_TIMED_OUT"),
    ERROR_SERVICE_PROCESSING_ERROR("ERROR_SERVICE_PROCESSING_ERROR"),
    ERROR_RESPONSE_PROCESSING_ERROR("ERROR_RESPONSE_PROCESSING_ERROR"),
    ERROR_OCR_TPU_PIPELINE("ERROR_OCR_TPU_PIPELINE"),
    ERROR_OCR_TPU_EMPTY_RESULTS("ERROR_OCR_TPU_EMPTY_RESULTS"),
    // Memory Recall errors
    ERROR_QUERY_UNDERSTAND_UNKNOWN("ERROR_QUERY_UNDERSTAND_UNKNOWN"),
    ERROR_EMBEDDING_FAILED("ERROR_EMBEDDING_FAILED"),
    ERROR_KEYWORDS_EXTRACTION_FAILED("ERROR_KEYWORDS_EXTRACTION_FAILED"),
    ERROR_SEARCH_FAILED("ERROR_SEARCH_FAILED"),
    // Safety checker errors
    HADES_FAILURE("HADES_FAILURE"),
    HADES_TIMEOUT("HADES_TIMEOUT"),
    // Personal info retrieval errors
    PERSONAL_INFO_RETRIEVAL_DISABLED("PERSONAL_INFO_RETRIEVAL_DISABLED"),
    NO_PERSONAL_INFO_CATEGORY("NO_PERSONAL_INFO_CATEGORY"),
    MEMORY_RETRIEVAL_SUPPRESSED_BY_PERSONAL_INFO_RETRIEVAL(
        "MEMORY_RETRIEVAL_SUPPRESSED_BY_PERSONAL_INFO_RETRIEVAL"
    ),
}
