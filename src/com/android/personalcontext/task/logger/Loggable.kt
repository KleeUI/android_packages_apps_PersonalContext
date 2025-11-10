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

package com.android.personalcontext.task.logger

import com.android.personalcontext.common.task.TaskMetadata

/**
 * Interface for classes that can be logged.
 * - [TaskEvent]: log when the task is emitted.
 * - [TaskRequest]: log when the task is started to run.
 * - [TaskResponse]: log when the task is completed.
 * - [ProducerInput]: log when the producer is started to run.
 * - [ProducerOutput]: log when the producer is completed.
 */
interface Loggable {
    fun isLoggedInEvaluation(): Boolean = false

    /**
     * Logs data. It should not be used to log [PsiStatsLog.PSI_TASK_EVENT],
     * [PsiStatsLog.PSI_TASK_COMPLETION_REPORTED] or [PsiStatsLog.PSI_NODE_COMPLETED].
     */
    fun logData(taskMetadata: TaskMetadata) {}
}
