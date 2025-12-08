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

package com.android.personalcontext.magicactions.actions

import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.magicactions.actions.Parameters.OpenMapsParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.shared.proto.ActionIntent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class OpenMapsActionTest {
    private val mockPackageManager: PackageManager = mock()
    private val applicationContext =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getPackageManager() = mockPackageManager
        }
    private val openMapsActionDataBuilder: OpenMapsAction =
        OpenMapsAction(applicationContext, /* showShortTitle= */ false)

    @Before
    fun setUp() {
        // Create a fake ResolveInfo for Maps app
        val exampleActivityInfo =
            ActivityInfo().apply {
                packageName = "com.example.maps"
                name = "ExampleMaps"
                applicationInfo = ApplicationInfo().apply { packageName = "com.example.maps" }
            }
        val exampleResolveInfo = ResolveInfo().apply { activityInfo = exampleActivityInfo }
        whenever(
            mockPackageManager.queryIntentActivities(any<Intent>(), eq(PackageManager.MATCH_ALL))
        ) doReturn listOf(exampleResolveInfo)
    }

    @Test
    fun mapsAppUnavailable_returnsNullActionData() {
        whenever(
            mockPackageManager.queryIntentActivities(any<Intent>(), eq(PackageManager.MATCH_ALL))
        ) doReturn listOf()
        runBlocking {
            val actionData =
                openMapsActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_BROWSE_LOCATION,
                    OpenMapsParameters("Places to eat near me"),
                    PipelineType.E2E,
                    /* tramplineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ listOf(),
                    /* checkAppUsage- */ false,
                )
            assertEquals(null, actionData)
        }
    }

    @Test
    fun mapsAppAvailable_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                openMapsActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_BROWSE_LOCATION,
                    OpenMapsParameters("Places to eat near me"),
                    PipelineType.E2E,
                    /* tramplineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ listOf(),
                    /* checkAppUsage- */ false,
                )
            assertNotEquals(null, actionData)
            assertEquals("geo:0,0?q=Places to eat near me".toUri(), actionData?.intent?.data)
        }
    }

    @Test
    fun mapsAppAvailable_nullQuery_returnsNullActionData() {
        runBlocking {
            val actionData =
                openMapsActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_BROWSE_LOCATION,
                    OpenMapsParameters(null),
                    PipelineType.E2E,
                    /* tramplineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ listOf(),
                    /* checkAppUsage- */ false,
                )
            assertEquals(null, actionData)
        }
    }

    @Test
    fun magicActionForContextMenu_generatesActionDataForTrampolineActivity() {
        runBlocking {
            val actionData =
                openMapsActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_BROWSE_LOCATION,
                    OpenMapsParameters("Places to eat near me"),
                    PipelineType.TOKEN_INTENT,
                    /* tramplineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ listOf(),
                    /* checkAppUsage- */ false,
                )
            assertNotEquals(null, actionData)
            assertEquals(
                "com.android.personalcontext.magicactions.MagicActionsTrampolineActivity",
                actionData?.intent?.component?.className,
            )
            assertEquals(ActionIntent.newBuilder().build(), actionData?.actionIntent)
        }
    }
}
