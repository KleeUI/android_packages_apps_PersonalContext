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
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.magicactions.actions.Parameters.SetReminderParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.shared.proto.ActionIntent
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class SetReminderActionTest {
    private val mockPackageManager: PackageManager = mock()
    private val applicationContext =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getPackageManager() = mockPackageManager
        }

    private val setReminderActionBuilder: SetReminderAction =
        SetReminderAction(applicationContext, /* showShortTitle= */ false)

    private val fakeNow = Instant.now()
    private val fakePastTime = fakeNow.minusSeconds(3600).toEpochMilli()
    private val fakeFutureTime = fakeNow.plusSeconds(3600).toEpochMilli()

    @Before
    fun setUp() {
        // Create a fake ResolveInfo for a reminder app
        val exampleActivityInfo =
            ActivityInfo().apply {
                packageName = "com.example.reminders"
                name = "ExampleReminderActivity"
                applicationInfo = ApplicationInfo().apply { packageName = "com.example.reminders" }
            }
        val exampleResolveInfo = ResolveInfo().apply { activityInfo = exampleActivityInfo }
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            listOf(exampleResolveInfo)
        whenever(mockPackageManager.resolveActivity(any<Intent>(), any<Int>())) doReturn
            exampleResolveInfo
    }

    @Test
    fun reminderAppUnavailable_returnsNullActionData() {
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            emptyList()
        whenever(mockPackageManager.resolveActivity(any<Intent>(), any<Int>())) doReturn null

        runBlocking {
            val actionData =
                setReminderActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SET_REMINDER,
                    SetReminderParameters("Buy milk", fakeFutureTime, "Sainsbury"),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )
            assertNull(actionData)
        }
    }

    @Test
    fun reminderAppAvailable_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                setReminderActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SET_REMINDER,
                    SetReminderParameters("Buy milk", fakeFutureTime, "Sainsbury"),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )
            assertNotEquals(null, actionData)
            assertEquals("Buy milk", actionData?.intent?.getStringExtra(Intent.EXTRA_TITLE))
            assertEquals(fakeFutureTime, actionData?.intent?.getLongExtra(Intent.EXTRA_TIME, 0L))
        }
    }

    @Test
    fun magicActionForContextMenu_generatesActionDataForTrampolineActivity() {
        runBlocking {
            val actionData =
                setReminderActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SET_REMINDER,
                    SetReminderParameters("Buy milk", fakeFutureTime, "Sainsbury"),
                    PipelineType.TOKEN_INTENT,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )
            assertNotEquals(null, actionData)
            assertEquals(
                "com.android.personalcontext.magicactions.MagicActionsTrampolineActivity",
                actionData?.intent?.component?.className,
            )
            assertEquals(ActionIntent.getDefaultInstance(), actionData?.actionIntent)
        }
    }

    @Test
    fun rejectPastTime_withPastTime_returnsNullActionData() {
        runBlocking {
            val actionData =
                setReminderActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SET_REMINDER,
                    SetReminderParameters("Buy milk", fakePastTime, "Sainsbury"),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ true,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )
            assertNull(actionData)
        }
    }

    @Test
    fun rejectPastTime_withFutureTime_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                setReminderActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SET_REMINDER,
                    SetReminderParameters("Buy milk", fakeFutureTime, "Sainsbury"),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ true,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )
            assertNotEquals(null, actionData)
        }
    }

    @Test
    fun noStartTime_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                setReminderActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SET_REMINDER,
                    SetReminderParameters("Buy milk", null, "Sainsbury"),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )
            assertNotEquals(null, actionData)
            assertEquals("Buy milk", actionData?.intent?.getStringExtra(Intent.EXTRA_TITLE))
            assertEquals(false, actionData?.intent?.hasExtra(Intent.EXTRA_TIME))
        }
    }
}
