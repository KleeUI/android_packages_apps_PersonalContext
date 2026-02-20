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

package com.android.personalcontext.common.utils

import com.google.errorprone.annotations.CheckReturnValue
import com.google.errorprone.annotations.ThreadSafe
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.intercepted
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex

/**
 * A [CoroutineSequence] tracks the execution of coroutines in order.
 *
 * An instance of a [CoroutineSequence] is passed to [sequenceAsync] to *sequence* the execution of
 * suspend blocks in the given [CoroutineSequence]. See [sequenceAsync] for the contract.
 *
 * A [CoroutineSequence] is intended to sequence asynchronous tasks started by non-suspend functions
 * (as well as suspend functions, in async/await style), such as Android event handlers. It can be
 * used to mutually exclude access to resources in a way that's both safer and more efficient than
 * Java intrinsic locks, and easier to use from a plain `fun` without starting a data race.
 *
 * For example:
 * ```
 * class SquirrelHolder(
 *   val scope: CoroutineScope,
 *   val backgroundContext: CoroutineContext,
 * ) {
 *   // Note: For tasks to be sequenced, they must use the same CoroutineSequence *instance*
 *   private val coroutineSequence = CoroutineSequence()
 *   private val squirrels = mutableMapOf<Key, Squirrel>() // Guarded by coroutineSequence.
 *
 *   fun generateSquirrelAsync(key: Key): Deferred<Unit> {
 *     return scope.sequenceAsync(coroutineSequence) {
 *       // Runs in a coroutine, in isolation.
 *       withContext(backgroundContext) {
 *         squirrels.add(
 *           key,
 *           machineLearningGenerateSquirrelFromSeed(
 *             key
 *           )
 *         )
 *         Unit
 *       }
 *     }
 *   }
 *
 *   fun getSquirrelAsync(key: Key): Deferred<Squirrel?> {
 *     return scope.sequenceAsync(coroutineSequence) {
 *       squirrels[key]
 *     }
 *   }
 * }
 * ```
 *
 * The above class implements _read your writes consistency_.
 *
 * Note that a [CoroutineSequence] is a task queue of infinite size. Since the last task will not
 * start until every prior task has finished, in order, using a `CoroutineSequence` can cause
 * head-of-line blocking, and may lead to additional memory pressure. If possible, decide whether or
 * not running something asynchronously is necessary _before_ executing it as part of the sequence.
 *
 * Suspend functions can also sequence tasks in async/await style. Note that to set up cancellation,
 * the suspend function must use its _own_ `CoroutineScope` rather than a global one:
 * ```
 * class SquirrelHolder (
 *   val scope: CoroutineScope,
 *   val backgroundContext: CoroutineContext,
 * ) {
 *   private val coroutineSequence = CoroutineSequence()
 *   private val squirrels = mutableMapOf<Key, Squirrel>() // Guarded by coroutineSequence.
 *
 *   fun generateSquirrelAsync(key: Key): Deferred<Unit> {
 *     // ... as in prior example.
 *   }
 *
 *   suspend fun getSquirrel(key: Key): Squirrel? {
 *     return coroutineScope { // Creates a local CoroutineScope to participate in sequencing.
 *       sequenceAsync(coroutineSequence) { // `sequenceAsync {}` is called with _this_ `CoroutineScope`.
 *         squirrels[key]
 *       }.await()
 *     }
 *   }
 * }
 * ```
 */
@ThreadSafe
class CoroutineSequence {
    internal val mutex = Mutex()
}

/**
 * Executes [block] as part of [coroutineSequence].
 *
 * Each `block` is executed and awaited in first in, first out order. For any first call to
 * [sequenceAsync] that happens-before any second call to [sequenceAsync], the first call's `block`
 * parameter execution returns and its `Deferred` completes happening-before the second call's
 * `block` parameter starts executing.
 *
 * [block] is executed using a new `CoroutineScope` that has this `CoroutineScope` as its parent.
 * This means that [block] will wait until all of its child tasks finish before it completes and the
 * `CoroutineSequence` starts the next task.
 *
 * [CoroutineSequence] can sequence using any number of different [CoroutineScope]s. If a scope is
 * cancelled, all blocks using that scope will be retained by the sequence until they are reached in
 * order, but will complete in a cancelled state as soon as they are reached.
 *
 * Reentrantly awaiting a `Deferred` returned by `sequenceAsync` from a running [block] will
 * deadlock.
 *
 * Each `block` fails independently. A [CoroutineSequence] has no context or `Job` and cannot be
 * cancelled.
 */
@CheckReturnValue
fun <T> CoroutineScope.sequenceAsync(
    coroutineSequence: CoroutineSequence,
    block: suspend CoroutineScope.() -> T,
): Deferred<T> {
    return async(start = CoroutineStart.UNDISPATCHED) {
        ensureActive()
        // The block is called within a new CoroutineScope within the lock. This is critical so that
        // any child coroutines started by block complete before the lock gets released and the next
        // sequenced block starts.
        @Suppress("UnsafeCoroutineCrossing") // Function parameter called asynchronously.
        coroutineSequence.mutex.withLockSuspending { coroutineScope(block) }
    }
}

/**
 * Calls [Mutex.lock] passing a null value for the owner parameter.
 *
 * This function allows the implementation of [Mutex.lockSuspending] to call the overload of
 * [startCoroutineUninterceptedOrReturn] that takes a receiver, which saves an allocation and allows
 * the compiler to elide the coroutine state machine in [Mutex.lockSuspending].
 */
private suspend fun Mutex.lockWithoutOwner() = lock(owner = null)

/**
 * Same as [kotlinx.coroutines.sync.withLock], but guarantees that the coroutine is suspended before
 * the lock is acquired whether or not the lock is locked at the time this function is called.
 */
private suspend inline fun <T> Mutex.withLockSuspending(action: () -> T): T {
    lockSuspending()
    try {
        return action()
    } finally {
        unlock()
    }
}

/**
 * Same as [Mutex.lock], but guarantees that the coroutine is suspended before the lock is acquired
 * whether or not the lock is locked at the time this function is called.
 */
private suspend fun Mutex.lockSuspending() {
    val func = Mutex::lockWithoutOwner
    return suspendCoroutineUninterceptedOrReturn { continuation ->
        if (func.startCoroutineUninterceptedOrReturn(this, continuation) !== COROUTINE_SUSPENDED) {
            continuation.intercepted().resume(Unit)
        }
        COROUTINE_SUSPENDED
    }
}