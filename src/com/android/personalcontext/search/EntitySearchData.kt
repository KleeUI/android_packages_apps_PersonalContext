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

import com.android.personalcontext.common.rag.agent.retrieve.ScoredDocument
import com.android.personalcontext.storage.L1Data
import com.android.personalcontext.storage.appsearch.documents.l1.PropertyMetadata
import com.android.personalcontext.storage.common.EntityWrapperData

data class EntitySearchResult(
    val resultText: String?,
    val attributionInfo: AttributionInfo? = null,
    val entityWrapperResult: EntityWrapperResultData? = null,
) {
    val lastUpdateTimeMs: Long?
        get() = entityWrapperResult?.entityResult?.l1Data?.lastUpdateTimeMs

    fun toDebugString(): String =
        """
    EntitySearchResult:
      resultText: $resultText,
      attributionInfo: $attributionInfo,
      entityWrapperResult: ${entityWrapperResult?.toDebugString()},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntitySearchResult:
      entityWrapperResult: ${entityWrapperResult?.toNonPiiDebugString()},
    """
            .trimIndent()

    override fun toString(): String = toDebugString()
}

data class EntityResult(
    val l1Data: L1Data,
    val score: Double,
    val textMatchScore: Double,
    val embeddingMatchScore: Double,
) {
    fun toDebugString(): String =
        """
    EntityResult:
    entityDocument: ${l1Data.toDebugString()}.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntityResult:
    entityDocument: ${l1Data.toNonPiiDebugString()}.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()
}

data class EntityPropertyResult(
    val propertyName: String,
    val propertyValue: String,
    val propertyMetadata: PropertyMetadata? = null,
    val entityResult: ScoredDocument<L1Data>,

    val score: Double,
    val textMatchScore: Double,
    val embeddingMatchScore: Double,
) {
  fun toDebugString(): String =
        """
    EntityPropertyResult:
    propertyName: $propertyName.
    propertyValue: $propertyValue.
    propertyMetadata: $propertyMetadata.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()

  fun toNonPiiDebugString(): String =
        """
    EntityPropertyResult:
    propertyName: $propertyName.
    score: $score. textScore: $textMatchScore. embeddingScore: $embeddingMatchScore.
    """
            .trimIndent()

}


data class EntityPropertyResultRelatedInfo(
    val entityPropertyResult: EntityPropertyResult,
    val relatedEntityResult: EntityResult,
    val entityPropertyDecayRate: Double = 0.0,
    val relatedEntityDecayRate: Double = 0.0,
    val entityWrapperResult: EntityWrapperResultData? = null,
) {
    fun toDebugString(): String =
        """
    EntityPropertyResultRelatedInfo:
      entityPropertyResult: ${entityPropertyResult.toDebugString()},
      entityResult: ${relatedEntityResult.toDebugString()},
      entityPropertyDecayRate: $entityPropertyDecayRate,
      relatedEntityDecayRate: $relatedEntityDecayRate,
      entityWrapperResult: ${entityWrapperResult?.toDebugString()},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntityPropertyResultRelatedInfo:
      entityPropertyResult: ${entityPropertyResult.toNonPiiDebugString()},
      entityResult: ${relatedEntityResult.toNonPiiDebugString()},
      entityPropertyDecayRate: $relatedEntityDecayRate,
      relatedEntityDecayRate: $relatedEntityDecayRate,
      entityWrapperResult: ${entityWrapperResult?.toNonPiiDebugString()},
    """
            .trimIndent()
}

data class EntityWrapperResultData(
    val entityPropertyResult: EntityPropertyResult,
    val entityResult: EntityResult,
    val entityWrapperData: EntityWrapperData,
    val score: Double = 0.0,
) {
    fun toDebugString(): String =
        """
    EntityWrapperResultData:
      entityPropertyResult: ${entityPropertyResult.toDebugString()},
      entityResult: ${entityResult.toDebugString()},
      entityWrapperData: ${entityWrapperData.toDebugString()},
      score: $score,
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntityWrapperResultData:
      entityPropertyResult: ${entityPropertyResult.toNonPiiDebugString()},
      entityResult: ${entityResult.toNonPiiDebugString()},
      entityWrapperData: ${entityWrapperData.toNonPiiDebugString()},
      score: $score,
    """
            .trimIndent()
}

/**
 * Additional result built from the retrieval results.
 *
 * @property entityWrapperData is built from entity level retrieval results
 * @property entityPropertyResultRelatedInfos is built from property level retrieval results before
 *   type-specific filtering.
 */
data class AdditionalResult(
    val entityWrapperData: List<EntityWrapperData> = emptyList(),
    val entityPropertyResultRelatedInfos: List<EntityPropertyResultRelatedInfo> = emptyList(),
    val entityResultRelatedInfos: List<EntityRelatedInfo> = emptyList(),
) {
    fun toDebugString(): String =
        """
    AdditionalResult:
      entityWrapperData: ${entityWrapperData.map { it.toDebugString() }},
      entityPropertyResultRelatedInfos: ${entityPropertyResultRelatedInfos.map { it.toDebugString() }},
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    AdditionalResult:
      entityWrapperData: ${entityWrapperData.map { it.toNonPiiDebugString() }},
      entityPropertyResultRelatedInfos: ${entityPropertyResultRelatedInfos.map { it.toNonPiiDebugString() }},
    """
            .trimIndent()

    override fun toString(): String = toDebugString()
}

data class EntityRelatedInfo(
    val entityId: String,
    var entityResult: EntityResult,
    var l1Data: L1Data? = null,
    var entityDecayRate: Double = 0.0,
) {
    fun toDebugString(): String =
        """
    EntityRelatedInfo:
    entityId: $entityId.
    entityResult: ${entityResult.toDebugString()}.
    entityDecayRate: $entityDecayRate.
    """
            .trimIndent()

    fun toNonPiiDebugString(): String =
        """
    EntityRelatedInfo:
    entityId: $entityId.
    entityResult: ${entityResult.toNonPiiDebugString()}.
    entityDecayRate: $entityDecayRate.
    """
            .trimIndent()
}
