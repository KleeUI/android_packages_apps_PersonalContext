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
import android.graphics.drawable.Drawable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.magicactions.actions.Parameters.SharePhotoParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.shared.proto.ActionIntent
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
class SharePhotoActionTest {
    private val mockPackageManager: PackageManager = mock()
    private val applicationContext =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getPackageManager() = mockPackageManager
        }

    private val sharePhotoAction: SharePhotoAction = SharePhotoAction(applicationContext)

    private val fakeQuery = "Vacation photos"
    private val drawable: Drawable = mock()

    @Before
    fun setUp() {
        // Create a fake ResolveInfo for a photo app
        val exampleApplicationInfo =
            ApplicationInfo().apply {
                packageName = "com.example.photos"
                icon = 12345
            }
        val exampleActivityInfo =
            ActivityInfo().apply {
                packageName = "com.example.photos"
                name = "ExamplePhotoActivity"
                applicationInfo = exampleApplicationInfo
                icon = 12345
            }
        val exampleResolveInfo: ResolveInfo = mock()
        exampleResolveInfo.apply {
            activityInfo = exampleActivityInfo
            icon = 12345
        }

        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            listOf(exampleResolveInfo)
        whenever(exampleResolveInfo.loadLabel(any<PackageManager>())) doReturn "Example Photos"
        whenever(exampleResolveInfo.loadIcon(any<PackageManager>())) doReturn drawable
        whenever(mockPackageManager.getApplicationIcon(any<ApplicationInfo>())) doReturn drawable
        whenever(mockPackageManager.getApplicationIcon(any<String>())) doReturn drawable
    }

    @Test
    fun buildActionData_noMatchingApp_returnsNullActionData() {
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            emptyList()
        whenever(mockPackageManager.resolveActivity(any<Intent>(), any<Int>())) doReturn null

        runBlocking {
            val actionData =
                sharePhotoAction.buildActionData(
                    ActionType.ACTION_TYPE_SHARE_PHOTO,
                    SharePhotoParameters(fakeQuery),
                    PipelineType.E2E,
                    trampolineActivitySessionId = 1234L,
                    rejectPastTime = false,
                    sourceDataList = emptyList(),
                    checkAppUsage = false,
                )
            assertNull(actionData)
        }
    }

    @Test
    fun buildActionData_nullQuery_returnsNullActionData() {
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            emptyList()
        whenever(mockPackageManager.resolveActivity(any<Intent>(), any<Int>())) doReturn null

        runBlocking {
            val actionData =
                sharePhotoAction.buildActionData(
                    ActionType.ACTION_TYPE_SHARE_PHOTO,
                    SharePhotoParameters(null),
                    PipelineType.E2E,
                    trampolineActivitySessionId = 1234L,
                    rejectPastTime = false,
                    sourceDataList = emptyList(),
                    checkAppUsage = false,
                )
            assertNull(actionData)
        }
    }

    @Test
    fun buildActionData_emptyQuery_returnsNullActionData() {
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            emptyList()
        whenever(mockPackageManager.resolveActivity(any<Intent>(), any<Int>())) doReturn null

        runBlocking {
            val actionData =
                sharePhotoAction.buildActionData(
                    ActionType.ACTION_TYPE_SHARE_PHOTO,
                    SharePhotoParameters(""),
                    PipelineType.E2E,
                    trampolineActivitySessionId = 1234L,
                    rejectPastTime = false,
                    sourceDataList = emptyList(),
                    checkAppUsage = false,
                )
            assertNull(actionData)
        }
    }

    @Test
    fun buildActionData_matchingApp_returnsNonNullData() {
        runBlocking {
            val actionData =
                sharePhotoAction.buildActionData(
                    ActionType.ACTION_TYPE_SHARE_PHOTO,
                    SharePhotoParameters(fakeQuery),
                    PipelineType.E2E,
                    trampolineActivitySessionId = 1234L,
                    rejectPastTime = false,
                    sourceDataList = emptyList(),
                    checkAppUsage = false,
                )
            assertNotEquals(null, actionData)
            assertEquals(Intent.ACTION_GET_CONTENT, actionData?.intent?.action)
            assertEquals(
                "Vacation photos",
                actionData?.intent?.getStringExtra(Intent.EXTRA_CONTENT_QUERY),
            )
        }
    }

    @Test
    fun buildActionData_forContextMenu_returnsTrampolineActivityIntent() {
        runBlocking {
            val actionData =
                sharePhotoAction.buildActionData(
                    ActionType.ACTION_TYPE_SHARE_PHOTO,
                    SharePhotoParameters(fakeQuery),
                    PipelineType.TOKEN_INTENT,
                    trampolineActivitySessionId = 1234L,
                    rejectPastTime = false,
                    sourceDataList = emptyList(),
                    checkAppUsage = false,
                )
            assertNotEquals(null, actionData)
            assertEquals(
                "com.android.personalcontext.magicactions.MagicActionsTrampolineActivity",
                actionData?.intent?.component?.className,
            )
            assertEquals(ActionIntent.getDefaultInstance(), actionData?.actionIntent)
        }
    }
}
