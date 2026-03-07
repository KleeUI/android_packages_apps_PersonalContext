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

package com.android.personalcontext.common.rag.storage.appsearch

import com.android.personalcontext.common.rag.agent.retrieve.EmbeddingMatchOperation
import com.android.personalcontext.common.rag.agent.retrieve.EmbeddingQuery
import com.android.personalcontext.common.rag.agent.retrieve.dsl.AndOp
import com.android.personalcontext.common.rag.agent.retrieve.dsl.AndTextMatchExpr
import com.android.personalcontext.common.rag.agent.retrieve.dsl.BooleanCheck
import com.android.personalcontext.common.rag.agent.retrieve.dsl.ConstTextMatchExpr
import com.android.personalcontext.common.rag.agent.retrieve.dsl.ConstValue
import com.android.personalcontext.common.rag.agent.retrieve.dsl.FilterClause
import com.android.personalcontext.common.rag.agent.retrieve.dsl.MatchAllStrings
import com.android.personalcontext.common.rag.agent.retrieve.dsl.MatchAnyStrings
import com.android.personalcontext.common.rag.agent.retrieve.dsl.MatchString
import com.android.personalcontext.common.rag.agent.retrieve.dsl.NotOp
import com.android.personalcontext.common.rag.agent.retrieve.dsl.NotTextMatchExpr
import com.android.personalcontext.common.rag.agent.retrieve.dsl.NumericCompare
import com.android.personalcontext.common.rag.agent.retrieve.dsl.NumericOperator
import com.android.personalcontext.common.rag.agent.retrieve.dsl.OrOp
import com.android.personalcontext.common.rag.agent.retrieve.dsl.OrTextMatchExpr
import com.android.personalcontext.common.rag.agent.retrieve.dsl.StringField
import com.android.personalcontext.common.rag.agent.retrieve.dsl.TextMatchExpr
import com.android.personalcontext.common.rag.agent.retrieve.dsl.TextMatchToken

/** The handler for DSL to AppSearch query conversion. */
object AppsearchDslHandler {

  // --- TextMatchExpr Functions ---

  /**
   * Recursively simplifies the TextMatchExpr AST. Handles boolean pruning:
   * - AND: A AND True -> A; A AND False -> False
   * - OR: A OR True -> True; A OR False -> A
   * - NOT: NOT A -> A; NOT True -> False; NOT False -> True
   *
   * @return the simplified TextMatchExpr
   */
  fun TextMatchExpr.simplify(): TextMatchExpr {
    return when (this) {
      // 1. Base Case: Const
      is ConstTextMatchExpr -> this

      // 2. Base Case: Token
      is TextMatchToken -> {
        if (token.isEmpty()) {
          // Empty token will be ignored in the text match query.
          ConstTextMatchExpr(true)
        } else {
          this
        }
      }

      // 3. Recursive Case: NOT
      is NotTextMatchExpr -> {
        val sInner = clause.simplify()
        when (sInner) {
          // NOT(NOT(A)) -> A
          is NotTextMatchExpr -> sInner.clause
          // NOT(Const(True)) -> Const(False); NOT(Const(False)) -> Const(True)
          is ConstTextMatchExpr -> ConstTextMatchExpr(!sInner.value)
          else -> NotTextMatchExpr(sInner)
        }
      }

      // 4. Recursive Case: AND
      is AndTextMatchExpr -> {
        val sLeft = left.simplify()
        val sRight = right.simplify()
        when {
          // False AND Any -> False
          (sLeft is ConstTextMatchExpr && !sLeft.value) ||
            (sRight is ConstTextMatchExpr && !sRight.value) -> ConstTextMatchExpr(false)

          // True AND Any -> Any
          sLeft is ConstTextMatchExpr && sLeft.value -> sRight
          sRight is ConstTextMatchExpr && sRight.value -> sLeft

          else -> AndTextMatchExpr(sLeft, sRight)
        }
      }

      // 5. Recursive Case: OR
      is OrTextMatchExpr -> {
        val sLeft = left.simplify()
        val sRight = right.simplify()
        when {
          // True OR Any -> True
          (sLeft is ConstTextMatchExpr && sLeft.value) ||
            (sRight is ConstTextMatchExpr && sRight.value) -> ConstTextMatchExpr(true)

          // False OR Any -> Any
          sLeft is ConstTextMatchExpr && !sLeft.value -> sRight
          sRight is ConstTextMatchExpr && !sRight.value -> sLeft

          else -> OrTextMatchExpr(sLeft, sRight)
        }
      }
    }
  }

  /**
   * Recursively evaluatess the TextMatchExpr Abstract Syntax Tree (AST).
   *
   * In a real-world application, this function might accept a set of documents/text and return a
   * appsearch query string.
   *
   * @param expr The TextMatchExpr node to evaluate.
   * @return A string representing the logic of the expression.
   */
  fun evaluateTextMatchExpr(expr: TextMatchExpr): String {
    return when (expr) {
      // 1. Base Case: Empty expression
      is ConstTextMatchExpr ->
        if (expr.value) {
          MATCH_ALL_QUERY
        } else {
          MATCH_NONE_QUERY
        }

      // 2. Base Case: Match Token
      is TextMatchToken -> "(${expr.token})"

      // 3. Recursive Case: AND Logic
      is AndTextMatchExpr -> {
        val leftString = evaluateTextMatchExpr(expr.left)
        val rightString = evaluateTextMatchExpr(expr.right)

        // Use parentheses to ensure correct operator precedence
        "($leftString AND $rightString)"
      }

      // 4. Recursive Case: OR Logic
      is OrTextMatchExpr -> {
        val leftString = evaluateTextMatchExpr(expr.left)
        val rightString = evaluateTextMatchExpr(expr.right)

        "($leftString OR $rightString)"
      }

      // 5. Recursive Case: NOT Logic
      is NotTextMatchExpr -> {
        val clauseString = evaluateTextMatchExpr(expr.clause)

        "(-$clauseString)"
      }
    }
  }

  /**
   * Builds a text match query string from a TextMatchExpr.
   *
   * @param textMatchExpr The TextMatchExpr node to build the query from.
   * @return A string representing the text match query.
   */
  fun buildTextMatchQuery(textMatchExpr: TextMatchExpr?): String? {
    // If no text match, return null.
    return textMatchExpr?.simplify()?.let { evaluateTextMatchExpr(it) }?.ifEmpty { null }
  }

  // --- EmbeddingQuery Functions ---

  /** @throws IllegalArgumentException if validation fails */
  fun EmbeddingQuery.validate() {
    val embeddingsSize = embeddings?.size ?: 0
    val thresholdsSize = thresholds?.size ?: 0
    if (thresholds != null && thresholdsSize != embeddingsSize) {
      throw IllegalArgumentException(
        "THRESHOLD_SIZE_MISMATCH: thresholds size $thresholdsSize != embeddings size $embeddingsSize"
      )
    }
  }

  fun buildEmbeddingQuery(embeddingQuery: EmbeddingQuery?): String? {
    if (embeddingQuery == null || embeddingQuery.embeddings.isNullOrEmpty()) return null

    embeddingQuery.validate() // Throws if invalid

    val embeddings = embeddingQuery.embeddings ?: emptyList()
    val thresholds = embeddingQuery.thresholds ?: List(embeddings.size) { 0.0 }
    val op =
      when (embeddingQuery.matchOperation) {
        EmbeddingMatchOperation.OR -> " OR "
        EmbeddingMatchOperation.AND -> " AND "
        else -> " OR "
      }

    return (embeddings.indices)
      .joinToString(op, "(", ")") {
        "semanticSearch(getEmbeddingParameter($it), ${thresholds[it]}, 1.05)"
      }
      .ifEmpty { null }
  }

  // --- FilterClause Functions ---

  /**
   * Recursively simplifies the FilterClause. This function applies various simplifications to the
   * FilterClause, such as:
   * - NOT(NOT(A)) -> A
   * - A != num -> NOT(A = num)
   * - MatchAnyStrings -> Empty -> ConstValue(false)
   * - MatchAllStrings -> Empty -> ConstValue(true)
   * - ConstValue -> remove leaf node if the value is obvious
   *
   * @param clause The FilterClause node to simplify.
   * @return A pair of the simplified FilterClause and an ErrorType enum.
   * @throws IllegalArgumentException if unsupported nodes like BooleanCheck are found.
   */
  fun FilterClause.simplify(): FilterClause {
    return when (this) {
      // error check: BooleanCheck is not supported in AppSearch filter.
      is BooleanCheck -> throw IllegalArgumentException("BOOLEAN_CHECK_NOT_SUPPORTED")

      // --- 1. NOT ---
      is NotOp -> {
        val sInner = clause.simplify()
        when (sInner) {
          is ConstValue -> ConstValue(!sInner.value)
          is NotOp -> sInner.clause
          else -> NotOp(sInner)
        }
      }

      // --- 2. AND ---
      is AndOp -> {
        val sLeft = left.simplify()
        val sRight = right.simplify()
        when {
          sLeft.isAlwaysFalse() || sRight.isAlwaysFalse() -> ConstValue(false)
          sLeft.isAlwaysTrue() -> sRight
          sRight.isAlwaysTrue() -> sLeft
          else -> AndOp(sLeft, sRight)
        }
      }

      // --- 3. OR ---
      is OrOp -> {
        val sLeft = left.simplify()
        val sRight = right.simplify()
        when {
          sLeft.isAlwaysTrue() || sRight.isAlwaysTrue() -> ConstValue(true)
          sLeft.isAlwaysFalse() -> sRight
          sRight.isAlwaysFalse() -> sLeft
          else -> OrOp(sLeft, sRight)
        }
      }

      // --- 4. NumericCompare ---
      is NumericCompare -> {
        if (operator == NumericOperator.NOT_EQUAL) {
          NotOp(NumericCompare(field, NumericOperator.EQUAL, value))
        } else {
          this
        }
      }

      is MatchAnyStrings -> if (patterns.isEmpty()) ConstValue(false) else this
      is MatchAllStrings -> if (patterns.isEmpty()) ConstValue(true) else this

      else -> this
    }
  }

  /**
   * Recursively evaluates (formats) the FilterClause Abstract Syntax Tree (AST).
   *
   * This function converts the DSL structure into a AppSearch query string.
   *
   * @param clause The FilterClause node to evaluate.
   * @return A string representing the logic of the filter.
   */
  fun evaluateFilterClause(clause: FilterClause): String {
    return when (clause) {
      is NumericCompare -> "(${clause.field.name} ${clause.operator.toSymbol()} ${clause.value})"
      is BooleanCheck -> throw IllegalArgumentException("BooleanCheck is not supported")
      is MatchString -> clause.field.evaluateMatchString(setOf(clause.pattern), " AND ")
      is MatchAnyStrings -> clause.field.evaluateMatchString(clause.patterns, " OR ")
      is MatchAllStrings -> clause.field.evaluateMatchString(clause.patterns, " AND ")
      is ConstValue -> if (clause.value) MATCH_ALL_QUERY else MATCH_NONE_QUERY

      is AndOp -> {
        val l = evaluateFilterClause(clause.left)
        val r = evaluateFilterClause(clause.right)
        "($l AND $r)"
      }
      is OrOp -> {
        val l = evaluateFilterClause(clause.left)
        val r = evaluateFilterClause(clause.right)
        "($l OR $r)"
      }
      is NotOp -> {
        val s = evaluateFilterClause(clause.clause)
        "(-$s)"
      }
    }
  }

  fun buildFilterQuery(filterClause: FilterClause?): String? {
    return filterClause?.simplify()?.let { evaluateFilterClause(it) }?.ifEmpty { null }
  }

  // --- Helpers ---

  private fun FilterClause.isAlwaysTrue() = this is ConstValue && value

  private fun FilterClause.isAlwaysFalse() = this is ConstValue && !value

  private fun StringField.evaluateMatchString(patterns: Set<String>, op: String): String {
    val quote = if (isVerbatim) "\"" else ""
    return patterns.joinToString(op, "(${this.name}: (", "))") { "$quote$it$quote" }
  }

  private fun NumericOperator.toSymbol() =
    when (this) {
      NumericOperator.GREATER_THAN -> ">"
      NumericOperator.GREATER_THAN_OR_EQUAL -> ">="
      NumericOperator.LESS_THAN -> "<"
      NumericOperator.LESS_THAN_OR_EQUAL -> "<="
      NumericOperator.EQUAL -> "=="
      else -> throw IllegalArgumentException("Unsupported operator: $this")
    }

  const val MATCH_ALL_QUERY = ""
  const val MATCH_NONE_QUERY = "(empty - empty)"
}