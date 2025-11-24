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
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.magicactions.actions.Parameters.CalendarEventParameters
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
class CreateCalendarEventActionTest {
    private val mockPackageManager: PackageManager = mock()
    private val applicationContext =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getPackageManager() = mockPackageManager
        }
    private val calendarEventActionDataBuilder: CreateCalendarEventAction =
        CreateCalendarEventAction(applicationContext, /* showShortTitle= */ false)

    @Before
    fun setUp() {
        // Create a fake ResolveInfo for CalendarApp
        val exampleActivityInfo =
            ActivityInfo().apply {
                packageName = "com.example.calendar"
                name = "ExampleCalendar"
                applicationInfo = ApplicationInfo().apply { packageName = "com.example.calendar" }
            }
        val exampleResolveInfo = ResolveInfo().apply { activityInfo = exampleActivityInfo }
        whenever(
            mockPackageManager.queryIntentActivities(any<Intent>(), eq(PackageManager.MATCH_ALL))
        ) doReturn listOf(exampleResolveInfo)
    }

    @Test
    fun calendarAppUnavailable_returnsNullActionData() {
        whenever(
            mockPackageManager.queryIntentActivities(any<Intent>(), eq(PackageManager.MATCH_ALL))
        ) doReturn listOf()
        runBlocking {
            val actionData =
                calendarEventActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_CREATE_CALENDAR,
                    CalendarEventParameters(1765727588, 1765827588, "Meeting", "Office"),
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
    fun calendarAppAvailable_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                calendarEventActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_CREATE_CALENDAR,
                    CalendarEventParameters(1765727588, 1765827588, "Meeting", "Office"),
                    PipelineType.E2E,
                    /* tramplineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ listOf(),
                    /* checkAppUsage- */ false,
                )
            assertNotEquals(null, actionData)
            assertEquals(CalendarContract.Events.CONTENT_URI, actionData?.intent?.data)
            assertEquals(
                "Meeting",
                actionData?.intent?.getStringExtra(CalendarContract.Events.TITLE),
            )
        }
    }

    @Test
    fun magicActionForContextMenu_generatesActionDataForTrampolineActivity() {
        runBlocking {
            val actionData =
                calendarEventActionDataBuilder.buildActionData(
                    ActionType.ACTION_TYPE_CREATE_CALENDAR,
                    CalendarEventParameters(1765727588, 1765827588, "Meeting", "Office"),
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
