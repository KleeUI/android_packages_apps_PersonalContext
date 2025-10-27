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
package com.android.personalcontext.common.task

/**
 * The config of the task.
 *
 * Different [TaskConfig]s may have the same [TaskLabel]. E.g. some tasks may share the same rate
 * limit pool but have different priorities.
 *
 * @property priority the priority of the task. Bigger number means higher priority.
 * @property taskLabel the label of the task.
 */
interface TaskConfig {
    val priority: Int
    val taskLabel: TaskLabel
}

/**
 * The label of the task.
 *
 * Main use cases of [TaskLabel]:
 * - Shared rate limit pool: Tasks with the same [TaskLabel] will share the same rate limit pool. If
 *   the limit is reached, later tasks will be queued and wait for previous tasks to finish.
 * - Interactive: If this [TaskLabel] is interactive, later tasks (based on the timestamp of
 *   `submitTask`) of the same [TaskLabel] will cancel previous tasks, regardless of rateLimit.
 * - Cancel by [TaskLabel] is supported by TaskManager.
 *
 * Different [Processor]s can map to the same [TaskLabel] if any of the use cases above applies.
 *
 * @property interactive whether tasks with this [TaskLabel] is interactive. If true, later tasks
 *   will cancel previous tasks.
 * @property rateLimit maximum concurrently running tasks of this [TaskLabel]. If the limit is
 *   reached, later tasks will be queued and wait for previous tasks to finish.
 */
interface TaskLabel {
    val interactive: Boolean
    val rateLimit: Int
}
