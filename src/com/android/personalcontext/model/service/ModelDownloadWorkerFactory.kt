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
package com.android.personalcontext.model.service

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.android.personalcontext.model.inference.actionclassifier.ActionClassifier
import com.android.personalcontext.model.inference.embedding.Embedding
import com.android.personalcontext.model.inference.intentclassifier.IntentClassifier
import com.android.personalcontext.model.inference.intentkeywordextraction.IntentKeywordExtraction
import com.android.personalcontext.model.inference.intentquerygenerator.IntentQueryGenerator
import com.android.personalcontext.model.inference.memorygeneration.MemoryGenerationModel
import com.android.personalcontext.model.inference.miniresponsegeneration.MiniResponseGenerationModel
import javax.inject.Inject

class ModelDownloadWorkerFactory
@Inject
constructor(
    private val intentClassifier: IntentClassifier,
    private val intentQueryGenerator: IntentQueryGenerator,
    private val intentKeywordExtraction: IntentKeywordExtraction,
    private val actionClassifier: ActionClassifier,
    private val embedding: Embedding,
    private val memoryGenerationModel: MemoryGenerationModel,
    private val miniResponseGenerationModel: MiniResponseGenerationModel,
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? {
        return when (workerClassName) {
            ModelDownloadWorker::class.java.name -> {
                ModelDownloadWorker(
                    appContext,
                    workerParameters,
                    intentClassifier,
                    intentQueryGenerator,
                    intentKeywordExtraction,
                    actionClassifier,
                    embedding,
                    memoryGenerationModel,
                    miniResponseGenerationModel,
                )
            }
            else -> null
        }
    }
}
