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

package com.android.personalcontext.common.rag.agent.retrieve.dsl

/** Represents any node in a text match expression tree. */
sealed interface TextMatchExpr

/** Represents a single token to match. */
data class TextMatchToken(val token: String) : TextMatchExpr

/** Represents a logical AND of two other clauses. */
data class AndTextMatchExpr(val left: TextMatchExpr, val right: TextMatchExpr) : TextMatchExpr

/** Represents a logical OR of two other clauses. */
data class OrTextMatchExpr(val left: TextMatchExpr, val right: TextMatchExpr) : TextMatchExpr

/** Represents a logical NOT (negation) of another clause. */
data class NotTextMatchExpr(val clause: TextMatchExpr) : TextMatchExpr

data class ConstTextMatchExpr(val value: Boolean) : TextMatchExpr

/** Enables the `(token1) and (token2)` syntax. */
infix fun TextMatchExpr.and(other: TextMatchExpr): TextMatchExpr = AndTextMatchExpr(this, other)

/** Enables the `(token1) or (token2)` syntax. */
infix fun TextMatchExpr.or(other: TextMatchExpr): TextMatchExpr = OrTextMatchExpr(this, other)

/** Defines the scope for the filter DSL. Provides the main entry points like field() and not(). */
interface TextMatchDslContext {
  fun token(token: String): TextMatchExpr = TextMatchToken(token)

  fun not(expr: TextMatchExpr): TextMatchExpr = NotTextMatchExpr(expr)

  // Creates a text match expression that matches all of the given tokens.
  fun allTokens(tokens: Collection<String>): TextMatchExpr =
    if (tokens.isEmpty()) {
      ConstTextMatchExpr(true)
    } else {
      tokens.map { token(it) }.reduce { acc, token -> acc.and(token) }
    }

  fun anyTokens(tokens: Collection<String>): TextMatchExpr =
    if (tokens.isEmpty()) {
      ConstTextMatchExpr(false)
    } else {
      tokens.map { token(it) }.reduce { acc, token -> acc.or(token) }
    }
}

/**
 * Private object that implements the DSL context. This is what will be used as the receiver for the
 * lambda.
 */
object TextMatchDsl : TextMatchDslContext {}

// --- LOGICAL EXTENSIONS ---

/**
 * The main user-facing entry point for the DSL. It takes a lambda with [FilterDslContext] as its
 * receiver.
 */
fun textMatchTo(builder: TextMatchDslContext.() -> TextMatchExpr): TextMatchExpr {
  // Calls the builder lambda, using our singleton FilterDsl as the receiver.
  return TextMatchDsl.builder()
}