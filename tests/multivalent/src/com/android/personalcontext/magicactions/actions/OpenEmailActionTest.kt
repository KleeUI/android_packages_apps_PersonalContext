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

import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.R
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.magicactions.actions.Parameters.OpenEmailParameters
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
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class OpenEmailActionTest {
    private val mockPackageManager: PackageManager = mock()
    private val applicationContext =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getPackageManager() = mockPackageManager
        }
    private val openEmailActionBuilder: OpenEmailAction = OpenEmailAction(applicationContext)

    private val EMAIL_PKG = "com.example.email"
    private val EMAIL_ACTIVITY = "ExampleEmailActivity"
    private val EMAIL_APP_NAME = "Example Mail"
    private val DEEPLINK = "https://mail.example.com/some/email/id"
    private val EMAIL_APP_PACKAGE = "com.example.email"
    private val EMAIL_TITLE = "Team Update"
    private val DRAWABLE: Drawable = mock()

    @Before
    fun setUp() {
        val exampleActivityInfo =
            ActivityInfo().apply {
                packageName = EMAIL_PKG
                name = EMAIL_ACTIVITY
                applicationInfo = ApplicationInfo().apply { packageName = EMAIL_PKG }
                icon = 12345
            }
        val exampleResolveInfo: ResolveInfo =
            ResolveInfo().apply {
                activityInfo = exampleActivityInfo
                // loadLabel is final, so can't mock on ResolveInfo itself.
                // We'll mock the packageManager.getApplicationLabel instead.
            }

        val intentMatcher: (Intent) -> Boolean = { intent ->
            intent.action == Intent.ACTION_VIEW && intent.data == DEEPLINK.toUri()
        }

        whenever(
            mockPackageManager.queryIntentActivities(argThat(intentMatcher), any<Int>())
        ) doReturn listOf(exampleResolveInfo)
        whenever(mockPackageManager.resolveActivity(argThat(intentMatcher), any<Int>())) doReturn
            exampleResolveInfo

        // Mocking for loadLabel
        // whenever(exampleResolveInfo.activityInfo.loadLabel(mockPackageManager)) doReturn
        // EMAIL_APP_NAME
        whenever(mockPackageManager.getApplicationLabel(any())) doReturn EMAIL_APP_NAME
        whenever(mockPackageManager.getActivityIcon(any<ComponentName>())) doReturn DRAWABLE
        whenever(mockPackageManager.getApplicationIcon(any<String>())) doReturn DRAWABLE

        // Mock for DeeplinkUtils.createPendingIntent
        // Assuming it tries to launch the resolved activity
        val launchIntent =
            Intent(Intent.ACTION_VIEW).setData(DEEPLINK.toUri()).setPackage(EMAIL_PKG)
        whenever(mockPackageManager.getLaunchIntentForPackage(EMAIL_PKG)) doReturn launchIntent
    }

    @Test
    fun emailAppUnavailable_returnsNullActionData() {
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            emptyList()
        runBlocking {
            val actionData =
                openEmailActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SEARCH_EMAIL,
                    OpenEmailParameters(DEEPLINK, EMAIL_TITLE, EMAIL_APP_PACKAGE),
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
    fun emptyDeeplinkE2E_returnsNullActionData() {
        runBlocking {
            val actionData =
                openEmailActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SEARCH_EMAIL,
                    OpenEmailParameters(null, EMAIL_TITLE, EMAIL_APP_PACKAGE),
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
    fun validDeeplinkE2E_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                openEmailActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SEARCH_EMAIL,
                    OpenEmailParameters(DEEPLINK, EMAIL_TITLE, EMAIL_APP_PACKAGE),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )

            assertNotEquals(null, actionData)
            assertEquals(applicationContext.getString(R.string.open_email_title), actionData?.text)
            assertEquals(
                applicationContext.getString(
                    R.string.open_email_description,
                    EMAIL_TITLE,
                    EMAIL_APP_NAME,
                ),
                actionData?.description,
            )
            assertNotEquals(null, actionData?.remoteAction)
            assertEquals(
                applicationContext.getString(R.string.open_email_action_chip_label, EMAIL_TITLE),
                actionData?.attributionChipData?.chipLabel,
            )
            assertEquals(ActionIntent.getDefaultInstance(), actionData?.actionIntent)
        }
    }

    @Test
    fun validDeeplinkE2E_NoEmailTitle_returnsNonNullActionData() {
        runBlocking {
            val actionData =
                openEmailActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SEARCH_EMAIL,
                    OpenEmailParameters(DEEPLINK, null, EMAIL_APP_PACKAGE),
                    PipelineType.E2E,
                    /* trampolineActivitySessionId= */ 1234,
                    /* rejectPastTime= */ false,
                    /* sourceDataList= */ emptyList(),
                    /* checkAppUsage= */ false,
                )

            assertNotEquals(null, actionData)
        }
    }

    @Test
    fun magicActionForContextMenu_generatesActionDataForTrampolineActivity() {
        runBlocking {
            val actionData =
                openEmailActionBuilder.buildActionData(
                    ActionType.ACTION_TYPE_SEARCH_EMAIL,
                    OpenEmailParameters(DEEPLINK, EMAIL_TITLE, EMAIL_APP_PACKAGE),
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
}
