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

package com.android.personalcontext.memorygeneration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.memorygeneration.annotators.syncer.DataSyncerImpl
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DataSyncerImplTest {

    @get:Rule val hiltRule = HiltAndroidRule(this)
    @Inject lateinit var dataSyncer: DataSyncerImpl

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun syncL0Data_returns_empty_list() = runBlocking {
        val result = dataSyncer.syncL0Data()

        assertTrue(result.first.isEmpty())
    }

    @Test
    fun computeL0DataDiff_returns_empty_list() = runBlocking {
        val result = dataSyncer.computeL0DataDiff()

        assertTrue(result.isEmpty())
    }
}
