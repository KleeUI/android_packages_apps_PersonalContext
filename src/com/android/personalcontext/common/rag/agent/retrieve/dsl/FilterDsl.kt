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

/** Defines the scope for the filter DSL. Provides the main entry points like field() and not(). */
interface FilterDslContext {
  fun stringField(name: String): StringField = StringField(name)

  fun verbatimStringField(name: String): StringField = StringField(name, isVerbatim = true)

  fun longField(name: String): NumericField = NumericField(name)

  fun booleanField(name: String): BooleanField = BooleanField(name)

  fun not(clause: FilterClause): FilterClause = NotOp(clause)

  fun trueValue(): FilterClause = ConstValue(true)

  fun falseValue(): FilterClause = ConstValue(false)
}

/**
 * Private object that implements the DSL context. This is what will be used as the receiver for the
 * lambda.
 */
object FilterDsl : FilterDslContext {}

// --- LOGICAL EXTENSIONS ---

/**
 * The main user-facing entry point for the DSL. It takes a lambda with [FilterDslContext] as its
 * receiver.
 */
fun condition(builder: FilterDslContext.() -> FilterClause): FilterClause {
  // Calls the builder lambda, using our singleton FilterDsl as the receiver.
  return FilterDsl.builder()
}