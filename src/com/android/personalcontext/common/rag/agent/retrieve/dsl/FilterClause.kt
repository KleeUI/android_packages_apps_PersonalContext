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

/**
 * Represents any node in a filter expression tree. This can be an atomic (leaf) condition or a
 * composite (branch) logical group.
 */
sealed interface FilterClause

// Helper enum for numeric comparisons (from previous step)
enum class NumericOperator {
  GREATER_THAN,
  GREATER_THAN_OR_EQUAL,
  LESS_THAN,
  LESS_THAN_OR_EQUAL,
  EQUAL,
  NOT_EQUAL,
}

// --- ATOMIC CLAUSES (Leaf Nodes) ---
data class NumericCompare(val field: NumericField, val operator: NumericOperator, val value: Long) :
  FilterClause

data class BooleanCheck(val field: BooleanField, val expectedValue: Boolean = true) : FilterClause

data class MatchString(val field: StringField, val pattern: String) : FilterClause

data class MatchAnyStrings(val field: StringField, val patterns: Set<String>) : FilterClause

data class MatchAllStrings(val field: StringField, val patterns: Set<String>) : FilterClause

data class ConstValue(val value: Boolean) : FilterClause

// --- COMPOSITE CLAUSES (Branch Nodes) ---

/** Represents a logical AND of two other clauses. */
data class AndOp(val left: FilterClause, val right: FilterClause) : FilterClause

/** Represents a logical OR of two other clauses. */
data class OrOp(val left: FilterClause, val right: FilterClause) : FilterClause

/** Represents a logical NOT (negation) of another clause. */
data class NotOp(val clause: FilterClause) : FilterClause

/**
 * A helper class that holds the field and provides the infix operator functions to build an atomic
 * FilterClause for numeric fields. Only Long type number support is provided for now.
 */
class NumericField(val name: String) {
  // --- Numeric Operators ---
  infix fun isGreaterThan(value: Long): FilterClause =
    NumericCompare(this, NumericOperator.GREATER_THAN, value)

  infix fun isGreaterThanOrEqual(value: Long): FilterClause =
    NumericCompare(this, NumericOperator.GREATER_THAN_OR_EQUAL, value)

  infix fun isLessThan(value: Long): FilterClause =
    NumericCompare(this, NumericOperator.LESS_THAN, value)

  infix fun isLessThanOrEqual(value: Long): FilterClause =
    NumericCompare(this, NumericOperator.LESS_THAN_OR_EQUAL, value)

  infix fun isEqualTo(value: Long): FilterClause =
    NumericCompare(this, NumericOperator.EQUAL, value)
}

typealias LongField = NumericField

typealias DoubleField = NumericField

/**
 * A helper class that holds the field and provides the infix operator functions to build an atomic
 * FilterClause for string fields.
 */
class StringField(val name: String, val isVerbatim: Boolean = false) {
  // --- String Operators ---
  infix fun match(pattern: String): FilterClause = MatchString(this, pattern)

  infix fun matchAny(patterns: Collection<String>): FilterClause =
    MatchAnyStrings(this, patterns.toSet())

  infix fun matchAll(patterns: Collection<String>): FilterClause =
    MatchAllStrings(this, patterns.toSet())

  infix fun notMatch(pattern: String): FilterClause = NotOp(MatchString(this, pattern))
}

/**
 * A helper class that holds the field and provides the infix operator functions to build an atomic
 * FilterClause for boolean fields.
 */
class BooleanField(val name: String) {
  val isTrue: FilterClause
    get() = BooleanCheck(this, true)

  val isFalse: FilterClause
    get() = BooleanCheck(this, false)
}

/** Enables the `(clause1) and (clause2)` syntax. */
infix fun FilterClause.and(other: FilterClause): FilterClause = AndOp(this, other)

/** Enables the `(clause1) or (clause2)` syntax. */
infix fun FilterClause.or(other: FilterClause): FilterClause = OrOp(this, other)