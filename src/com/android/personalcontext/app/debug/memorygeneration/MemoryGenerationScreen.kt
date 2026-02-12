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

package com.android.personalcontext.app.debug.memorygeneration

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

@Composable
fun MemoryGenerationScreen(viewModel: MemoryGenerationViewModel = hiltViewModel()) {
    val state by viewModel.syncState.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(scrollState),
        horizontalAlignment = Alignment.Start,
    ) {
        when (val s = state) {
            is SyncState.Loading -> CircularProgressIndicator()
            is SyncState.Success -> {
                Column {
                    Text(
                        modifier = Modifier.padding(16.dp),
                        text = "Success. Found ${s.stats.l0MemoryCount} L0 memories to process.",
                    )
                    Text(modifier = Modifier.padding(16.dp), text = "Stats: ")
                    Text(s.stats.toString())
                }
            }

            is SyncState.Error -> Text("Error: ${s.message}", color = Color.Red)
            else -> Button(onClick = { viewModel.processL0Data() }) { Text("Start Sync") }
        }
    }
}
