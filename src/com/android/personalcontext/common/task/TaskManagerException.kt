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

import com.android.personalcontext.common.task.proto.SessionStatusProto.SessionStatus

/**
 * The exception thrown by the TaskManager. The example usage is to let the caller to handle the
 * specific exception. For example,
 * ```
 * runCatching {
 *
 *  ..
 * }.OnFailure{e->
 *  if(e is TaskManagerException) {
 *    when(e) {
 *      is SessionEventNotFoundException -> ..
 *      is /* SomeFutureException */ -> ..
 *      is /* SomeFutureException */ -> ..
 *   }
 *  }
 *
 * }
 * ```
 */
sealed interface TaskManagerException {
    /** The exception thrown when the session event is not found. */
    class SessionEventNotFoundException(val sessionStatus: SessionStatus? = null) :
        TaskManagerException, Exception("Session event not found due to: $sessionStatus")
}
