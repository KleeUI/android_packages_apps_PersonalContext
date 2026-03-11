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

package com.android.personalcontext.common.rag.logger

import androidx.annotation.VisibleForTesting
import com.android.personalcontext.common.logger.LoggerUtils.LOG_TYPE_NON_PII
import com.android.personalcontext.common.logger.LoggerUtils.LOG_TYPE_PII
import com.android.personalcontext.common.rag.document.DocumentType
import com.android.personalcontext.environment.buildtype.BuildType
import com.android.personalcontext.environment.buildtype.BuildTypeEnum
import android.os.SystemClock
import java.util.logging.Level
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ThreadContextElement
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import android.util.Log

/**
 * A logger class for debugging and tracing the execution of suspendable functions in coroutines.
 *
 * This class provides functionality to log spans of execution, including their start and end times,
 * and to associate custom attributes with these spans. It supports linking of nested spans through
 * the use of [TraceState] and [TraceContext], which are propagated through the coroutine context.
 *
 * @property buildType The build type of the application, used to disable logging in release builds.
 */
@Singleton
class RagDebugLogger
@Inject
internal constructor(@BuildType private val buildType: BuildTypeEnum) {
  /**
   * Holds the tracing information for the current coroutine context.
   *
   * @property parentId The ID of the parent span. This is used to link nested spans together. If
   *   null, this represents a root span.
   * @property parentName The name of the parent span.
   */
  private data class TraceState(val parentId: String?, val parentName: String)

  /**
   * A [ThreadContextElement] that propagates the [TraceState] through coroutine suspensions.
   *
   * This allows the [TraceState] to be associated with the current coroutine and be accessible even
   * across different threads.
   *
   * @property state The [TraceState] to be propagated.
   */
  private class TraceContext(val state: TraceState) : ThreadContextElement<TraceState> {
    override val key: CoroutineContext.Key<TraceContext> = Key

    override fun updateThreadContext(context: CoroutineContext): TraceState {
      val oldState = THREAD_DATA.get()!!
      THREAD_DATA.set(state)
      return oldState
    }

    override fun restoreThreadContext(context: CoroutineContext, oldState: TraceState) {
      THREAD_DATA.set(oldState)
    }
  }

  /**
   * Logs the execution of a suspendable block as a span.
   *
   * This function records the start and end times of the [block]'s execution. It also propagates a
   * [TraceState] through the coroutine context, allowing nested spans to be linked together.
   *
   * @param level The log level to use.
   * @param name A name for the span, used to derive its ID.
   * @param block The suspendable block of code to be logged.
   * @return The result of the [block].
   */
  suspend fun <T> logSpan(
    level: Level,
    name: String,
    documentType: DocumentType<*>?,
    block: suspend () -> T,
  ): T {
    if (buildType == BuildTypeEnum.RELEASE) return block.invoke()

    val startTime = SystemClock.elapsedRealtime()
    val id = computeId(name)
    logInternal(
      level,
      LOG_TYPE_NON_PII,
      id,
      getParentId(),
      if (documentType != null) {
        mapOf(KEY_NAME to name, KEY_ACTION to "START", KEY_DOCUMENT_TYPE to documentType.name)
      } else {
        mapOf(KEY_NAME to name, KEY_ACTION to "START")
      },
    )

    val result = runCatching { withContext(TraceContext(TraceState(id, name))) { block.invoke() } }
    val endTime = SystemClock.elapsedRealtime()
    val duration = endTime - startTime
    val endAttributes =
      mutableMapOf<String, Any>(KEY_NAME to name, KEY_ACTION to "END", KEY_DURATION to duration)
    result.onSuccess {
      if (it is List<*>) {
        endAttributes[KEY_RESULT_SIZE] = it.size
      }
    }
    logInternal(level, LOG_TYPE_NON_PII, null, id, endAttributes)
    return result.getOrThrow()
  }

  /**
   * Logs a set of attributes associated with the current span.
   *
   * This function automatically retrieves the parent ID from the current coroutine context and
   * includes it in the logged attributes.
   *
   * @param level The log level to use.
   * @param builder A map builder of attribute names to their values.
   */
  suspend fun logNonPii(level: Level, builder: MutableMap<String, Any>.() -> Unit) {
    if (buildType == BuildTypeEnum.RELEASE) return
    logAttributesInternal(level, LOG_TYPE_NON_PII, buildMap(builder))
  }

  /** A variant of [logNonPii] for logging PII messages. */
  suspend fun logPii(level: Level, builder: MutableMap<String, Any>.() -> Unit) {
    if (buildType == BuildTypeEnum.RELEASE) return
    logAttributesInternal(level, LOG_TYPE_PII, buildMap(builder))
  }

  private suspend fun logAttributesInternal(
    level: Level,
    piiType: String,
    attributes: Map<String, Any>,
  ) {
    val parentId = getParentId()
    require(parentId != null) { "Must be inside a logSpan() call" }
    val parentName = getParentName()!!
    logInternal(level, piiType, null, parentId, mapOf(KEY_NAME to parentName) + attributes)
  }

  private fun logInternal(
    level: Level,
    piiType: String,
    currentId: String?,
    parentId: String?,
    attributes: Map<String, Any>,
  ) {
    val logMessage = "[LogType=$piiType, id=$currentId, parent_id=$parentId] $attributes"
    when (level) {
      Level.SEVERE -> Log.e(TAG, logMessage)
      Level.WARNING -> Log.w(TAG, logMessage)
      Level.INFO -> Log.i(TAG, logMessage)
      Level.FINE -> Log.d(TAG, logMessage)
      else -> Log.v(TAG, logMessage)
    }
  }

  companion object {
    private const val TAG = "RagDebugLogger"

    private object Key : CoroutineContext.Key<TraceContext>

    private val THREAD_DATA: ThreadLocal<TraceState> =
      ThreadLocal<TraceState>.withInitial { TraceState(null, "") }

    const val KEY_ID = "id"
    const val KEY_ACTION = "action"
    const val KEY_NAME = "name"
    const val KEY_DURATION = "duration"
    const val KEY_MESSAGE = "message"
    const val KEY_RESULT = "result"
    const val KEY_FILTER_RESULT = "filter_result"
    const val KEY_RANKER_RESULT = "ranker_result"
    const val KEY_MAPPER_RESULT = "mapper_result"
    const val KEY_PASSED = "passed"
    const val KEY_REASON = "reason"
    const val KEY_SCORE = "score"
    const val KEY_DOCUMENT_TYPE = "document_type"
    const val KEY_NAMESPACE = "namespace"
    const val KEY_STORAGE_TYPE = "storage_type"
    const val KEY_RESULT_SIZE = "result_size"

    private suspend fun getParentId() = currentCoroutineContext()[Key]?.state?.parentId

    private suspend fun getParentName() = currentCoroutineContext()[Key]?.state?.parentName

    // TODO: Return different IDs for the same name to better handle concurrency.
    @VisibleForTesting fun computeId(name: String): String = name

    /**
     * Logs a simple message as an attribute of the current span.
     *
     * This is a convenience extension function for logging a single string message.
     *
     * @param level The log level to use.
     * @param builder The message builder.
     */
    suspend fun RagDebugLogger.logMessage(level: Level, builder: () -> String) {
      this.logNonPii(level) { put(KEY_MESSAGE, builder()) }
    }
  }
}