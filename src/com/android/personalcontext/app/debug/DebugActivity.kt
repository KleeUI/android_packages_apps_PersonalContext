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
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.NavigationDrawerItemDefaults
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.personalcontext.app.debug.memorygeneration.MemoryGenerationScreen
import com.android.personalcontext.app.debug.memorygeneration.MemoryGenerationViewModel
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.launch

class DebugActivity : ComponentActivity() {

    @Inject lateinit var entityDebugViewModelProvider: Provider<EntityDebugViewModel>

    @Inject lateinit var chatCujViewModelProvider: Provider<ChatCujViewModel>

    @Inject lateinit var memoryGenerationViewModelProvider: Provider<MemoryGenerationViewModel>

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
        (application as DebugApplication).applicationComponent.let {
            if (it is DebugComponent) {
                it.inject(this)
            }
        }

        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                DebugDrawerContent(
                    entityDebugViewModelProvider = entityDebugViewModelProvider,
                    chatCujViewModelProvider = chatCujViewModelProvider,
                    memoryGenerationViewModelProvider = memoryGenerationViewModelProvider,
                )
            }
        }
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
fun DebugDrawerContent(
    entityDebugViewModelProvider: Provider<EntityDebugViewModel>,
    chatCujViewModelProvider: Provider<ChatCujViewModel>,
    memoryGenerationViewModelProvider: Provider<MemoryGenerationViewModel>,
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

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
                DebugScreen.entries.forEach { screen ->
                    NavigationDrawerItem(
                        label = { Text(text = screen.label) },
                        selected = currentScreen == screen,
                        onClick = {
                            currentScreen = screen
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(currentScreen.label) },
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
                        EntityDebugScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        object : ViewModelProvider.Factory {
                                            override fun <T : ViewModel> create(
                                                modelClass: Class<T>
                                            ): T {
                                                @Suppress("UNCHECKED_CAST")
                                                return entityDebugViewModelProvider.get() as T
                                            }
                                        }
                                )
                        )
                    }
                    DebugScreen.ChatCuj -> {
                        ChatCujScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        object : ViewModelProvider.Factory {
                                            override fun <T : ViewModel> create(
                                                modelClass: Class<T>
                                            ): T {
                                                @Suppress("UNCHECKED_CAST")
                                                return chatCujViewModelProvider.get() as T
                                            }
                                        }
                                )
                        )
                    }
                    DebugScreen.MemoryGeneration -> {
                        MemoryGenerationScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        object : ViewModelProvider.Factory {
                                            override fun <T : ViewModel> create(
                                                modelClass: Class<T>
                                            ): T {
                                                @Suppress("UNCHECKED_CAST")
                                                return memoryGenerationViewModelProvider.get() as T
                                            }
                                        }
                                )
                        )
                    }
                }
            }
        }
    }
}

enum class DebugScreen(val label: String) {
    Entity("Entity Debug"),
    ChatCuj("Chat CUJ"),
    MemoryGeneration("Memory Generation"),
}
