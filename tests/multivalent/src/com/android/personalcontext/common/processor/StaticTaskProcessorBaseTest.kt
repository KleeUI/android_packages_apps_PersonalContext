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

package com.android.personalcontext.common.processor

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.processor.ProcessorSignal.NodeCompletion
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
interface StaticTaskProcessorBaseTest {

    val processor: StaticTaskProcessor
    val graph: ProcessorGraph

    fun populateNodeCompletionSignals(context: ProcessorContext) {
        graph.resetCompletedSignals(
            (context.producerOutputMap.keys.map { NodeCompletion(it) } +
                    context.producerEventMap.keys.map { NodeCompletion(it.nodeName) })
                .toSet()
        )
    }

    @Test
    fun allNodes_noDuplicateNodeName() {
        val nodeNames = processor.allNodes.map { it.nodeName }.toList()

        assertThat(nodeNames.size).isEqualTo(nodeNames.distinct().size)
    }

    @Test
    fun allNodes_noCyclicDependencies() {
        val graphMap = processor.allNodes.associateBy { it.nodeName }
        val visited = mutableSetOf<NodeName>()
        val recursionStack = mutableSetOf<NodeName>()
        fun isCyclic(node: BaseNode): Boolean {
            if (node.nodeName in recursionStack) {
                return true
            }
            if (node.nodeName in visited) {
                return false
            }
            visited.add(node.nodeName)
            recursionStack.add(node.nodeName)
            for (neighbor in node.requiredSignals + node.nullableSignals) {
                if (neighbor !is NodeCompletion) {
                    continue
                }
                val neighborNode = graphMap[neighbor.nodeName] ?: continue
                if (isCyclic(neighborNode)) {
                    return true
                }
            }
            recursionStack.remove(node.nodeName)
            return false
        }

        for (node in processor.allNodes) {
            assertThat(isCyclic(node)).isFalse()
        }
    }
}
