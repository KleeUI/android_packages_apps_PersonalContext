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

package com.android.personalcontext.common.task.testing

import com.android.personalcontext.common.task.SessionMetadata
import com.android.personalcontext.common.task.SessionType
import com.android.personalcontext.common.task.TaskMetadata
import com.android.personalcontext.common.task.TaskName
import com.android.personalcontext.common.task.proto.SessionTagProto
import java.time.Instant

/** Fake [TaskMetadata]s for testing only. */
object FakeTaskMetadata {
    val DEFAULT: TaskMetadata =
        TaskMetadata(
            sessionId = 12345678L,
            sessionMetadata =
                SessionMetadata(
                    referencedSessionId = 12345678L,
                    sessionType = SessionType.UNKNOWN,
                    sessionCreationTime = Instant.EPOCH,
                    sessionTag =
                        SessionTagProto.SessionTag.newBuilder()
                            .setClientSessionId("abcdefg123456")
                            .build(),
                ),
            taskId = "task_id_123",
            taskName = TaskName("DEFAULT_TASK"),
            taskConfig = FakeTaskConfig.DEFAULT,
            submitTime = Instant.EPOCH,
        )
}
