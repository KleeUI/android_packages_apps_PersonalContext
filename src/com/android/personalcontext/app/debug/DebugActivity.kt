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

package com.android.personalcontext.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint(ComponentActivity::class)
class DebugActivity : Hilt_DebugActivity() {

    /*@Inject
    @IntentKeywordExtraction
    lateinit var keywordExtractor: ApiEndpoint<KeywordExtractionRequest, KeywordExtractionResponse>
    @Inject
    @MemoryEntityExtraction
    lateinit var entityExtractor: ApiEndpoint<KeywordExtractionRequest, KeywordExtractionResponse>
    @Inject
    @IntentClassification
    lateinit var intentClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>
    @Inject
    @ActionClassification
    lateinit var actionClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>
    @Inject
    @IntentExtraction
    lateinit var intentExtractor: ApiEndpoint<IntentExtractionRequest, IntentExtractionResponse>

    @Inject
    @TextEmbedding
    lateinit var textEmbedder: ApiEndpoint<TextEmbeddingRequest, TextEmbeddingResponse>

    @Inject
    @MgGating
    lateinit var mgGatingClassifier:
        ApiEndpoint<ContextClassificationRequest, ContextClassificationResponse>

    @Inject
    @Prompt
    lateinit var generativeModel: ApiEndpoint<GenerateContentRequest, GenerateContentResponse>

    companion object {
        private const val TAG = "DebugActivity"
    }*/

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { DebugDrawerContent() } }
    }

    override fun onStart() {
        super.onStart()

        // ----------IntentKeywordExtraction----------
        /*val job1 =
        lifecycleScope.launch {
            keywordExtractor.runInference(
                KeywordExtractionRequest("Dr. Smith's office closing time")
            )
        }*/

        // ----------MemoryEntityExtraction----------
        /*val job2 = lifecycleScope.launch {
            job1.join()
            entityExtractor.runInference(
                KeywordExtractionRequest("[TASK: Browser] [SEP]  Read More  [unused1] Eater LA [unused1] This Hand Roll Bar From a Sushi Master Is Opening in Highland Park [unused1] A James Beard Award-Winning Chef Opens a Charming American Bistro in South Pasadena [unused1] Two Local Musicians Just Opened a Sprawling Restaurant and Music Venue in Yucca Valley [unused1] More From [unused1] New York’s Acclaimed Superiority Burger Is Coming to LA for One Day Only [unused1] Inside the Bull Pen, Redondo Beach’s Classic 77-Year-Old Steakhouse [unused1] Terms of Service")
            )
        }*/

        // ----------IntentClassification----------
        /*val job3 =
        lifecycleScope.launch {
            job1.join()
            // job2.join()
            intentClassifier.runInference(
                ContextClassificationRequest(
                    "<self>: Hey John, how's the holiday party planning going?\n" +
                        "<other>: Hey Alice, it's going alright. Still need to finalize a few things.\n" +
                        "<self>: Like what? Maybe I can help.\n" +
                        "<other>: Well, I'm trying to remember what time the venue said they close. I have it written down somewhere..."
                )
            )
        }*/

        // ----------ActionClassification----------
        /*val job4 =
        lifecycleScope.launch {
            job1.join()
            // job2.join()
            job3.join()
            actionClassifier.runInference(
                ContextClassificationRequest(
                    "Early Bird Tickets On Sale Now!\n" +
                        "Available until August 1st\n" +
                        "Join us <B>Friday, October 28<E>th and Saturday, October 29th from 5:00 pm to 9:30 pm for the most exciting Halloween event the Valley has ever seen!!! <TEXT_SELECTION>"
                )
            )
        }*/

        // ----------IntentExtraction----------
        /* val job5 =
        lifecycleScope.launch {
            // job1.join()
            // job2.join()
            // job3.join()
            // job4.join()
            intentExtractor.runInference(
                IntentExtractionRequest(
                    "User A: Hey, do you know any good Italian restaurants in Mountain View?\\n<self>: I'm not sure, let me search.\\nUser A: Maybe something good for a birthday dinner? <Action> Chat to Query"
                )
            )
        }*/

        // ----------TextEmbedder----------
        /*val job6 =
        lifecycleScope.launch {
            // job1.join()
            // job2.join()
            // job3.join()
            // job4.join()
            job5.join()
            textEmbedder.runInference(
                TextEmbeddingRequest(
                    listOf(
                        TextEmbeddingMessage(
                            "<self>: Hey John, how's the holiday party planning going?\n" +
                                "<other>: Hey Alice, it's going alright. Still need to finalize a few things.\n" +
                                "<self>: Like what? Maybe I can help.\n" +
                                "<other>: Well, I'm trying to remember what time the venue said they close. I have it written down somewhere..."
                        )
                    ),
                    OverrideRequestKind.NON_INTERACTIVE,
                )
            )
        }*/

        // ----------GenerativeModel----------
        /*val job =
            lifecycleScope.launch {
                android.util.Log.d(TAG, "generativeModel start running inference")
                val response =
                    (generativeModel as? GenerativeModel)?.runInference(
                        "Repeat below sentences 4 times: this is a test"
                    )
                android.util.Log.d(
                    TAG,
                    "generativeModel response: ${response?.candidates?.firstOrNull()?.text}"
                )
            }*/

        // ----------MgGating----------
        /*val job7 =
        lifecycleScope.launch {
            // job1.join()
            // job2.join()
            // job3.join()
            // job4.join()
            // job5.join()
            // job6.join()
            mgGatingClassifier.runInference(
                ContextClassificationRequest(
                    "User A: Hey, do you know any good Italian restaurants in Mountain View?\\n<self>: I'm not sure, let me search.\\nUser A: Maybe something good for a birthday dinner? <Action> Chat to Query"
                )
            )
        }*/
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugDrawerContent() {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // Default to Entity Screen
    var currentScreen by remember { mutableStateOf(DebugScreen.Entity) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    "Choose a screen",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                NavigationDrawerItem(
                    label = { Text(text = "Entity Debug") },
                    selected = currentScreen == DebugScreen.Entity,
                    onClick = {
                        currentScreen = DebugScreen.Entity
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(text = "Chat CUJ") },
                    selected = currentScreen == DebugScreen.ChatCuj,
                    onClick = {
                        currentScreen = DebugScreen.ChatCuj
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        },
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text =
                                when (currentScreen) {
                                    DebugScreen.Entity -> "Entity Debug"
                                    DebugScreen.ChatCuj -> "Chat CUJ"
                                }
                        )
                    },
                    navigationIcon = {
                        TextButton(onClick = { scope.launch { drawerState.open() } }) {
                            Text("Menu")
                        }
                    },
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (currentScreen) {
                    DebugScreen.Entity -> {
                        EntityDebugScreen()
                    }
                    DebugScreen.ChatCuj -> {
                        ChatCujScreen()
                    }
                }
            }
        }
    }
}

enum class DebugScreen {
    Entity,
    ChatCuj,
}
