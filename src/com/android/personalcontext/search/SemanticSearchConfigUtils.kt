/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.personalcontext.search

import android.content.Context
import android.util.Log
import com.android.personalcontext.search.proto.SearchConfigsProto.RecencyFactorConfig
import com.android.personalcontext.search.proto.SearchConfigsProto.SemanticSearchConfig
import com.android.personalcontext.search.proto.SearchConfigsProto.SemanticSearchConfigs

object SemanticSearchConfigUtils {

  val DEFAULT_SEMANTIC_SEARCH_CONFIG =
    SemanticSearchConfig.newBuilder().apply {
      shouldUseProperNounsForKeywordHitRateFilter = false
      maxMemoryCount = 10
    }.build()

  val LOCALE_TO_SEMANTIC_SEARCH_CONFIG_MAP =
    mapOf(
      "en" to DEFAULT_SEMANTIC_SEARCH_CONFIG.toBuilder().apply {
          textMatchScoreWeight = 0.001
          embeddingThreshold = 0.7
          embeddingDynamicThresholdFactor = 0.95
          keywordHitRateThreshold = 0.05
          entityEmbeddingDynamicThresholdFactor = 0.0
          entityCutOffThreshold = 1.5
        }.build(),
      "ja" to DEFAULT_SEMANTIC_SEARCH_CONFIG.toBuilder().apply {
          textMatchScoreWeight = 0.001
          embeddingThreshold = 0.7
          embeddingDynamicThresholdFactor = 0.98
          keywordHitRateThreshold = 0.0
          entityEmbeddingDynamicThresholdFactor = 0.0
          entityCutOffThreshold = 1.5
        }.build(),
      "de" to DEFAULT_SEMANTIC_SEARCH_CONFIG.toBuilder().apply {
          textMatchScoreWeight = 0.002
          embeddingThreshold = 0.725
          embeddingDynamicThresholdFactor = 0.95
          keywordHitRateThreshold = 0.0
          entityEmbeddingDynamicThresholdFactor = 0.0
          entityCutOffThreshold = 1.5
        }.build(),
    )

  val LOCALE_TO_SEMANTIC_SEARCH_CONFIG_MAP_FOR_POST_PROCESS_WITH_MINI_RG_SKIPPED =
    mapOf(
      "en" to DEFAULT_SEMANTIC_SEARCH_CONFIG.toBuilder().apply {
          textMatchScoreWeight = 0.001
          embeddingThreshold = 0.7
          embeddingDynamicThresholdFactor = 0.95
          keywordHitRateThreshold = 0.05
          entityEmbeddingDynamicThresholdFactor = 0.0
          entityCutOffThreshold = 1.5
        }.build(),
      "ja" to DEFAULT_SEMANTIC_SEARCH_CONFIG.toBuilder().apply {
          textMatchScoreWeight = 0.001
          embeddingThreshold = 0.7
          embeddingDynamicThresholdFactor = 0.98
          keywordHitRateThreshold = 0.0
          entityEmbeddingDynamicThresholdFactor = 0.0
          entityCutOffThreshold = 1.663
        }.build(),
      "de" to DEFAULT_SEMANTIC_SEARCH_CONFIG.toBuilder().apply {
          textMatchScoreWeight = 0.002
          embeddingThreshold = 0.725
          embeddingDynamicThresholdFactor = 0.95
          keywordHitRateThreshold = 0.0
          entityEmbeddingDynamicThresholdFactor = 0.0
          entityCutOffThreshold = 1.65
        }.build(),
    )

  fun getSemanticSearchConfig(isMiniRgSkipped: Boolean, locale: String): SemanticSearchConfig {
    Log.i(TAG, "Semantic search config for locale: $locale, isMiniRgSkipped: $isMiniRgSkipped")
    val semanticConfigMap =
      if (isMiniRgSkipped) {
        LOCALE_TO_SEMANTIC_SEARCH_CONFIG_MAP_FOR_POST_PROCESS_WITH_MINI_RG_SKIPPED
      } else {
        LOCALE_TO_SEMANTIC_SEARCH_CONFIG_MAP
      }
    return semanticConfigMap.getOrDefault(locale, SemanticSearchConfig.getDefaultInstance())
  }

  fun getDefaultRecencyFactorConfig(): RecencyFactorConfig = RecencyFactorConfig.newBuilder().apply {
    recencyDecayConstant = 2.0
    recencyDecayRate = 0.1
    recencyPastDecayRate = 0.05
    recencyFutureDecayRate = 0.01
    shouldUseTwoPhaseDecayRate = false
  }.build()

  fun allSupportedLocale(): List<String> = LOCALE_TO_SEMANTIC_SEARCH_CONFIG_MAP.keys.toList()

  fun getSearchConfig(
    searchConfigs: SemanticSearchConfigs?,
    locale: String,
    isMiniRgSkipped: Boolean = false,
  ): SemanticSearchConfig {
    // If the search config is provided, use it directly. Please note that if cannot find the
    // search config for the locale, we will use DEFAULT_SEMANTIC_SEARCH_CONFIG.
    val searchConfigInput =
      searchConfigs
        ?.semanticSearchConfigPerLocaleList
        ?.firstOrNull { it.locale == locale }
        ?.semanticSearchConfig
    Log.i(TAG, "Use search config from request input directly if provided: $searchConfigInput")
    return searchConfigInput ?: getSemanticSearchConfig(isMiniRgSkipped, locale) ?: DEFAULT_SEMANTIC_SEARCH_CONFIG
  }

  fun getDecayConfig(searchConfigs: SemanticSearchConfigs?): RecencyFactorConfig {
    val decayConfigInput =
      if (searchConfigs != null && searchConfigs.hasRecencyFactorConfig()) {
        // If the decay config is provided, use it directly.
        searchConfigs.recencyFactorConfig
      } else {
        null
      }
    Log.i(TAG, "Use decay config from search configs if provided: $decayConfigInput")
    return decayConfigInput ?: getDefaultRecencyFactorConfig()
  }

  suspend fun getTargetLocale(context: Context, localeInput: String? = null): String {
    // If the locale is provided, use it directly. Otherwise, use the system default locale.
    val locale =
      if (localeInput.isNullOrEmpty()) {
        context.resources.configuration.locales[0]?.language ?: ""
      } else {
        localeInput
      }
    // If the locale is not supported, use the default locale "en".
    return if (locale in allSupportedLocale()) {
      locale
    } else {
      "en"
    }
  }

  private const val TAG = "SemanticSearchConfigUtils"
}