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

import android.Manifest
import android.app.PendingIntent
import android.app.RemoteAction
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Icon
import android.os.Bundle
import android.service.personalcontext.hint.PublishedContextHint
import android.service.personalcontext.insight.ActionableInsight
import android.service.personalcontext.insight.InsightActionDetails
import android.service.personalcontext.insight.InsightDisplayDetails
import android.util.Log
import com.android.personalcontext.R
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.attribution.proto.AttributionDialogData
import com.android.personalcontext.common.proto.SessionResultsProto.SuggestionMetadata
import com.android.personalcontext.model.proto.ActionParamExtractionProto.ActionType
import com.android.personalcontext.model.proto.magicactions.ActionParametersProto.CallOrTextParameters.CallOrTextMethod as CallOrTextMethodProto
import com.android.personalcontext.shared.proto.ActionIntent
import com.android.personalcontext.storage.proto.UserInteractionKtProto.SourceData
import com.android.personalcontext.task.processor.magicactions.PipelineType
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.Instant
import java.util.Date
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "OSIAction"

/** Represents a specific Android [Intent] required to execute an action. */
sealed class Action {
    protected abstract val appContext: Context
    private val usageStatsManager: UsageStatsManager by lazy {
        appContext.getSystemService(UsageStatsManager::class.java)
    }

    /*
     * Builds the [ActionData] for this [Action] given the [Parameters].
     */
    abstract suspend fun buildActionData(
        actionType: ActionType,
        parameters: Parameters,
        pipelineType: PipelineType,
        trampolineActivitySessionId: Long?,
        rejectPastTime: Boolean,
        sourceDataList: List<SourceData>,
        checkAppUsage: Boolean,
    ): ActionData?

    /**
     * Gets the package usage stats for the given package names.
     *
     * @param packageNames The package names to get usage stats for.
     * @param duration The duration to get usage stats for.
     * @return A map of package name to usage stats, or null if an error occurred.
     */
    protected suspend fun getPackageUsageStats(
        packageNames: Collection<String>,
        duration: Duration = DEFAULT_APP_USAGE_DURATION,
    ): Map<String, UsageStats>? {
        if (
            appContext.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            Log.d(TAG, "Permission not granted to Query package stats")
            return null
        }

        val currentTimeMillis = Instant.now().toEpochMilli()
        val durationStartTimeMillis = currentTimeMillis - duration.toMillis()

        val packageUsageStats =
            withTimeoutOrNull(QUERY_USAGE_STATS_MANAGER_TIMEOUT_MILLIS) {
                usageStatsManager.queryAndAggregateUsageStats(
                    durationStartTimeMillis,
                    currentTimeMillis,
                )
            }

        if (packageUsageStats == null) {
            Log.d(TAG, "Usage stats not found")
            return null
        }

        return packageUsageStats.filterKeys { packageNames.contains(it) }
    }

    /**
     * Checks if the app is used in the given duration.
     *
     * @param clock The clock to use for timing.
     * @param duration The duration to check app usage for.
     * @return True if the app is used in the given duration, false otherwise.
     */
    protected suspend fun isAppUsedInDuration(
        packageName: String,
        duration: Duration = DEFAULT_APP_USAGE_DURATION,
    ): Boolean {
        val installedTimestamp = getInstalledTimestamp(packageName)
        if (installedTimestamp == null || installedTimestamp == 0L) {
            return false
        }
        if (Instant.now().toEpochMilli() - installedTimestamp < duration.toMillis()) {
            return true
        }
        val packageUsageStats =
            getPackageUsageStats(setOf(packageName), duration)?.get(packageName) ?: return false
        return packageUsageStats.lastTimeUsed >= Instant.now().toEpochMilli() - duration.toMillis()
    }

    protected fun buildTrampolineActivityIntentWithExtras(
        appContext: Context,
        bundleExtras: Bundle,
    ): Intent {
        val intent =
            Intent().apply {
                setClassName(appContext.packageName, TRAMPOLINE_ACTIVITY)
                putExtras(bundleExtras)
            }
        return intent
    }

    /**
     * Gets the timestamp when the app was first installed.
     *
     * @return The timestamp when the app was first installed, or null if an error occurred.
     */
    protected fun getInstalledTimestamp(packageName: String): Long? {
        val packageManager = appContext.packageManager
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        return packageInfo?.firstInstallTime
    }

    /** Format a date time into something human readable. */
    fun formatDateTime(epochMillis: Long): String {
        return SimpleDateFormat.getDateTimeInstance().format(Date(epochMillis))
    }

    companion object {
        const val SESSION_ID_KEY = "session_id"
        const val ACTION_KEY = "action"
        const val TARGET_INTENT = "target_intent"
        private const val TRAMPOLINE_ACTIVITY =
            "com.android.personalcontext.magicactions.MagicActionsTrampolineActivity"
        val DEFAULT_APP_USAGE_DURATION: Duration = Duration.ofDays(14)
        private const val QUERY_USAGE_STATS_MANAGER_TIMEOUT_MILLIS = 50L
    }
}

data class ActionInput(
    val actionType: ActionType,
    val parameters: Parameters,
    val pipelineType: PipelineType,
    val trampolineActivitySessionId: Long?,
    val sourceDataList: List<SourceData> = emptyList(),
    val showShortTitle: Boolean = false,
    val rejectPastTime: Boolean = false,
    val checkAppUsage: Boolean = false,
    val shouldAutoSubmit: Boolean = false,
    val fallbackToWeb: Boolean = false,
    val accountName: String? = null,
)

object TrampolineActivityUtils {
    private const val TRAMPOLINE_ACTIVITY =
        "com.google.android.apps.pixel.psi.magicactions.MagicActionsTrampolineActivity"
    private const val ASTREA_PACKAGE_NAME = "com.google.android.as.oss"
    private const val ASTREA_ACTION_LAUNCHER_ACTIVITY =
        "com.google.android.apps.miphone.astrea.actionlauncher.ActionLauncherActivity"

    fun buildTrampolineActivityIntentWithStringExtras(
        appContext: Context,
        stringExtras: Map<String, String>,
    ): Intent {
        val intent =
            Intent().apply {
                setClassName(appContext.packageName, TRAMPOLINE_ACTIVITY)
                for ((key, value) in stringExtras) {
                    putExtra(key, value)
                }
            }
        return intent
    }

    fun buildTrampolineActivityIntentWithLongExtras(
        appContext: Context,
        longExtras: Map<String, Long>,
    ): Intent {
        val intent =
            Intent().apply {
                setClassName(appContext.packageName, TRAMPOLINE_ACTIVITY)
                for ((key, value) in longExtras) {
                    putExtra(key, value)
                }
            }
        return intent
    }

    fun buildAstreaActionLauncherActivityIntentWithExtras(
        appContext: Context,
        extras: Bundle,
    ): Intent {
        val intent =
            Intent().apply {
                setClassName(ASTREA_PACKAGE_NAME, ASTREA_ACTION_LAUNCHER_ACTIVITY)
                putExtras(extras)
            }
        return intent
    }

    /**
     * Builds the trampoline activity intent and put the target intent as an extra.
     *
     * @param appContext The application context.
     * @param sessionId The action session id for trampoline activity PsiStatsLog, null value won't
     *   impact the business logic because this function requires a non-null target intent.
     * @param targetIntent The target intent which need to put into extra for trampoline activity to
     *   launch.
     * @param actionType The type of the action.
     * @param requestCode The request code of the target intent.
     * @param flag The flag to use for the target intent.
     * @return The trampoline activity intent.
     */
    fun buildTrampolineActivityIntentWithTargetIntentExtra(
        appContext: Context,
        sessionId: Long?,
        targetIntent: Intent,
        actionType: ActionType,
        requestCode: Int,
        flag: Int = PendingIntent.FLAG_UPDATE_CURRENT,
    ): Intent {
        val targetPendingIntent =
            PendingIntent.getActivity(appContext, requestCode, targetIntent, flag)
        val intent =
            Intent().apply {
                setClassName(appContext.packageName, TRAMPOLINE_ACTIVITY)
                putExtra(Action.SESSION_ID_KEY, sessionId ?: 0L)
                putExtra(Action.ACTION_KEY, actionType.number.toLong())
                putExtra(Action.TARGET_INTENT, targetPendingIntent)
            }
        return intent
    }
}

/**
 * Parses the target pending intent from the intent extras.
 *
 * @return The pending intent which needs to be launched, or null if not found.
 */
fun Intent.parseTargetIntent(): PendingIntent? {
    val targetIntent = this.getParcelableExtra(Action.TARGET_INTENT, PendingIntent::class.java)
    return targetIntent
}

/**
 * Data class representing the user facing text_selection.proto and intent associated with an
 * [Action].
 *
 * @property actionType The type of action.
 * @property text The user facing title specifying the action.
 * @property description The detailed description of the action, used for accessibility.
 * @property intent The associated [Intent] to execute this action.
 * @property actionIntent The [ActionIntent] to launch when this [ActionData] is clicked.
 * @property remoteAction The [RemoteAction] associated with this [ActionData].
 * @property extras additional data regarding this action.
 * @property attributionDialogData used by DUI CUJs to launch the attribution dialog. Requires
 *   attributionChipData to be provided by DUI Infra before launching the dialog.
 * @property enableOneTapForCueBar True if the action is a one-tap action when the action is clearly
 *   presented, its outcome is obvious. (e.g., long-press not necessary to get the explanation of
 *   the action).
 * @property attributionChipData An optional [AttributionChipData] that, if provided, will be used
 *   to render a chip that represents the data that will be egressed on click.
 * @property attributionPendingIntent The pending intent to launch the attribution dialog. Used for
 *   non DUI CUJs.
 */
data class ActionData(
    val actionType: ActionType,
    val text: String,
    val icon: Icon,
    val description: String,
    val intent: Intent,
    val actionIntent: ActionIntent,
    val remoteAction: RemoteAction?,
    // TODO(b/425470332): make it immutable after the flag is cleaned up.
    var enableOneTapForCueBar: Boolean = false,
    val extras: Bundle? = null,
    val attributionDialogData: AttributionDialogData? = null,
    val attributionChipData: AttributionChipData? = null,
    val attributionPendingIntent: PendingIntent? = null,
    val suggestionMetadata: SuggestionMetadata? = null,
    val parameters: Parameters? = null,
)

fun List<ActionData>.toActionableInsights(
    context: Context,
    hint: PublishedContextHint,
): List<ActionableInsight> = this.map { it.toActionableInsight(context, hint) }

private fun ActionData.toActionableInsight(
    context: Context,
    hint: PublishedContextHint,
): ActionableInsight {
    Log.i(TAG, "text=$text")
    Log.i(TAG, "actionType=$actionType")
    val insightActionDetails =
        with(InsightActionDetails.Builder()) {
            if (remoteAction != null) {
                Log.i(TAG, "remoteAction=$remoteAction")
                setRemoteAction(remoteAction)
            } else {
                Log.i(TAG, "intent=$intent")
                setPendingIntent(
                    PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
                )
            }
            build()
        }

    val insightDisplayDetails =
        with(InsightDisplayDetails.Builder(text, icon)) {
            setContentDescription(description)
            build()
        }

    return with(ActionableInsight.Builder(insightActionDetails, insightDisplayDetails)) {
        // TODO: b/454377988 - Should we add render token from hint to the ActionableInsight?
        addOriginHint(hint)
        build()
    }
}

internal fun iconFromResolveInfo(resolveInfo: ResolveInfo, ctx: Context): Icon {
    // Use a default label for the action chip when the resolve info isn't finalized.
    if (
        resolveInfo.isCrossProfileIntentForwarderActivity ||
            resolveInfo.activityInfo.isResolverActivity()
    ) {
        Icon.createWithResource(ctx, R.drawable.magic_cue_icon)
    }

    return Icon.createWithResource(
        resolveInfo.activityInfo.packageName,
        resolveInfo.activityInfo.iconResource,
    )
}

private fun ActivityInfo.isResolverActivity(): Boolean {
    // This happens when the default app is not set and the intent is resolved to the
    // ResolverActivity which lets the user choose the app.
    return packageName == "android" && name == "com.android.internal.app.ResolverActivity"
}

/**
 * Wrapper data class for the parameters required to execute an [Action]. This enforces uses of the
 * sealed class to ensure that the correct parameters are passed to the correct action as well as
 * type checking
 */
sealed class Parameters {
    /**
     * Data class for parameters required to set a reminder.
     *
     * @property title The title of the reminder.
     * @property startTimeEpochMillis The start time of the reminder in milliseconds since the
     *   epoch.
     * @property location The location for the reminder.
     */
    data class SetReminderParameters(
        val title: String?,
        val startTimeEpochMillis: Long?,
        val location: String,
    ) : Parameters()

    /**
     * Data class for parameters required to create or view a calendar event.
     *
     * @property startTimeEpochMillis The start time of the event in milliseconds since the epoch.
     * @property endTimeEpochMillis The end time of the event in milliseconds since the epoch.
     * @property title The title of the event.
     * @property location The location of the event.
     */
    data class CalendarEventParameters(
        val startTimeEpochMillis: Long?,
        val endTimeEpochMillis: Long?,
        val title: String?,
        val location: String?,
    ) : Parameters()

    /**
     * Data class for parameters required to open Google Maps.
     *
     * @property query The search query for Google Maps.
     */
    data class OpenMapsParameters(val query: String?) : Parameters()

    /**
     * Data class for parameters required to send a payment.
     *
     * @property payee The recipient of the payment.
     * @property amount The amount of the payment.
     * @property title The title or description of the payment.
     * @property paymentApp The name of the payment app to use.
     */
    data class SendPaymentParameters(
        val payee: String,
        val amount: Float,
        val title: String,
        val paymentApp: String,
    ) : Parameters()

    /**
     * Data class for parameters required to make a call or send a text_selection.proto message.
     *
     * @property phoneNumber The phone number to call or text_selection.proto.
     * @property personName The name of the person to call or text_selection.proto.
     * @property method The method to use, either call or text_selection.proto.
     * @property summary The summary of the call or text_selection.proto.
     */
    data class CallOrTextParameters(
        val phoneNumber: String?,
        val personName: String?,
        val method: CallOrTextMethod,
        val summary: String?,
    ) : Parameters()

    /**
     * Data class for parameters required to share a photo.
     *
     * @property query The query to use to find the photo to share.
     */
    data class SharePhotoParameters(val query: String?) : Parameters()

    /**
     * Data class for parameters required to get a place recommendation via Gemini.
     *
     * @property query The query to use to search for place recommendations.
     */
    data class PlaceRecommendationParameters(val query: String) : Parameters()

    /**
     * Data class for parameters required to generate summary url via Gemini
     *
     * @property url The URL sent to floaty for summarization
     */
    data class SVParameters(val url: String) : Parameters()

    /**
     * Data class for parameters required to deeplink to an email
     *
     * @property emailDeeplink the link that is returned from the Personal Context Database
     */
    data class OpenEmailParameters(
        val emailDeeplink: String?,
        val emailTitle: String?,
        val emailAppPackage: String?,
    ) : Parameters()
}

/** Data class that contains data to help package manager look for an icon */
data class IconInfo(val id: Int, val packageName: String)

enum class CallOrTextMethod {
    CALL,
    TEXT,
}

private fun CallOrTextMethod.toProto(): CallOrTextMethodProto =
    when (this) {
        CallOrTextMethod.CALL -> CallOrTextMethodProto.METHOD_CALL
        CallOrTextMethod.TEXT -> CallOrTextMethodProto.METHOD_TEXT
    }

private fun CallOrTextMethodProto.toKotlin(): CallOrTextMethod =
    when (this) {
        CallOrTextMethodProto.METHOD_CALL -> CallOrTextMethod.CALL
        CallOrTextMethodProto.METHOD_TEXT -> CallOrTextMethod.TEXT
        CallOrTextMethodProto.METHOD_UNKNOWN,
        CallOrTextMethodProto.UNRECOGNIZED ->
            throw IllegalArgumentException(
                "Unknown or Unrecognized CallOrTextMethodProto value: $this"
            )
    }
