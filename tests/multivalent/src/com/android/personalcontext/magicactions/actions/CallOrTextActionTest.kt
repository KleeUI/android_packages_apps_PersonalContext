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
import android.net.Uri
import android.os.LocaleList
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.personalcontext.common.task.processor.magicactions.PipelineType
import com.android.personalcontext.magicactions.actions.Parameters.CallOrTextParameters
import com.android.personalcontext.magicactions.actions.Parameters.SetReminderParameters
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.shared.proto.Action as OsiAction
import com.android.personalcontext.shared.proto.ActionIntent
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class CallOrTextActionTest {
    private val mockPackageManager: PackageManager = mock()
    private val applicationContext =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getPackageManager() = mockPackageManager

            override fun createConfigurationContext(
                overrideConfiguration: android.content.res.Configuration
            ): android.content.Context {
                super.createConfigurationContext(overrideConfiguration)
                return this
            }
        }

    private val callOrTextActionBuilder: CallOrTextAction = CallOrTextAction(applicationContext)

    private val fakePhoneNumber = "(650) 253-0000"
    private val fakePhoneNumberE164 = "+16502530000"
    private val personName = "J Doe"

    @Before
    fun setUp() {
        val exampleActivityInfo =
            ActivityInfo().apply {
                packageName = "com.example.dialer"
                name = "ExampleDialerActivity"
                applicationInfo = ApplicationInfo().apply { packageName = "com.example.dialer" }
            }
        val exampleResolveInfo = ResolveInfo().apply { activityInfo = exampleActivityInfo }
        whenever(mockPackageManager.queryIntentActivities(any<Intent>(), any<Int>())) doReturn
            listOf(exampleResolveInfo)
        whenever(mockPackageManager.resolveActivity(any<Intent>(), any<Int>())) doReturn
            exampleResolveInfo

        // Set default locale to US for consistent phone number formatting
        Locale.setDefault(Locale.US)
        val localeList = LocaleList(Locale.US)
        LocaleListCompat.wrap(localeList)
        applicationContext.resources.configuration.setLocales(localeList)
    }

    @Test
    fun buildActionData_notCallOrTextParameters_returnsNull() = runBlocking {
        val actionData =
            callOrTextActionBuilder.buildActionData(
                ActionType.ACTION_TYPE_CALL,
                SetReminderParameters("Wrong type", null, ""), // Incorrect parameter type
                PipelineType.E2E,
                trampolineActivitySessionId = 1234,
                rejectPastTime = false,
                sourceDataList = emptyList(),
                checkAppUsage = false,
            )
        assertThat(actionData).isNull()
    }

    @Test
    fun buildActionData_callType_returnsCorrectActionData() = runBlocking {
        val params = CallOrTextParameters(fakePhoneNumber, personName, CallOrTextMethod.CALL, "")
        val actionData =
            callOrTextActionBuilder.buildActionData(
                ActionType.ACTION_TYPE_CALL,
                params,
                PipelineType.E2E,
                trampolineActivitySessionId = 1234,
                rejectPastTime = false,
                sourceDataList = emptyList(),
                checkAppUsage = false,
            )

        assertThat(actionData).isNotNull()
        assertThat(actionData?.actionType).isEqualTo(ActionType.ACTION_TYPE_CALL)
        assertThat(actionData?.text).isEqualTo("Call $personName")
        assertThat(actionData?.intent?.action).isEqualTo(Intent.ACTION_DIAL)
        assertThat(actionData?.intent?.data).isEqualTo(Uri.parse("tel:$fakePhoneNumberE164"))
        assertThat(actionData?.actionIntent?.action).isEqualTo(OsiAction.ACTION_DIAL)
        assertThat(actionData?.actionIntent?.dataUri).isEqualTo("tel:$fakePhoneNumberE164")
        assertThat(actionData?.remoteAction).isNotNull()
        assertThat(actionData?.attributionChipData?.chipLabel)
            .isEqualTo("Call $fakePhoneNumberE164")
    }

    @Test
    fun buildActionData_textType_returnsCorrectActionData() = runBlocking {
        val summary = "See you later"
        val params =
            CallOrTextParameters(fakePhoneNumber, personName, CallOrTextMethod.TEXT, summary)
        val actionData =
            callOrTextActionBuilder.buildActionData(
                ActionType.ACTION_TYPE_TEXT,
                params,
                PipelineType.E2E,
                trampolineActivitySessionId = 1234,
                rejectPastTime = false,
                sourceDataList = emptyList(),
                checkAppUsage = false,
            )

        assertThat(actionData).isNotNull()
        assertThat(actionData?.actionType).isEqualTo(ActionType.ACTION_TYPE_TEXT)
        assertThat(actionData?.text).isEqualTo("Text $personName")
        assertThat(actionData?.intent?.action).isEqualTo(Intent.ACTION_SENDTO)
        assertThat(actionData?.intent?.data).isEqualTo(Uri.parse("smsto:$fakePhoneNumberE164"))
        assertThat(actionData?.intent?.getStringExtra("sms_body")).isEqualTo(summary)
        assertThat(actionData?.actionIntent?.action).isEqualTo(OsiAction.ACTION_SENDTO)
        assertThat(actionData?.actionIntent?.dataUri).isEqualTo("smsto:$fakePhoneNumberE164")
        assertThat(actionData?.remoteAction).isNotNull()
        assertThat(actionData?.attributionChipData?.chipLabel)
            .isEqualTo("Message $fakePhoneNumberE164")
    }

    @Test
    fun buildActionData_tokenIntentType_returnsTrampolineActivityData() = runBlocking {
        val params = CallOrTextParameters(fakePhoneNumber, personName, CallOrTextMethod.CALL, "")
        val actionData =
            callOrTextActionBuilder.buildActionData(
                ActionType.ACTION_TYPE_CALL,
                params,
                PipelineType.TOKEN_INTENT, // PipelineType is TOKEN_INTENT
                trampolineActivitySessionId = 1234,
                rejectPastTime = false,
                sourceDataList = emptyList(),
                checkAppUsage = false,
            )

        assertThat(actionData).isNotNull()
        assertThat(actionData?.intent?.component?.className)
            .isEqualTo("com.android.personalcontext.magicactions.MagicActionsTrampolineActivity")
        assertThat(actionData?.actionIntent).isEqualTo(ActionIntent.getDefaultInstance())
        assertThat(actionData?.text).isEqualTo("Call $personName")
        assertThat(actionData?.remoteAction).isNotNull()
    }
}
