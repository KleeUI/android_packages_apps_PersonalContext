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

package com.android.personalcontext.shared

import android.app.PendingIntent
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Icon
import com.android.personalcontext.common.utils.SaferPendingIntent
import com.android.personalcontext.magicactions.util.IconInfo

object RemoteActionUtils {
    const val DEFAULT_ICON_RESOURCE_ID: Int = android.R.drawable.ic_menu_more

    /**
     * Builds a [RemoteAction] with the given parameters.
     *
     * @param appContext The application context.
     * @param title The title of the remote action.
     * @param description The description of the remote action.
     * @param requestCode The request code for the pending intent.
     * @param launchIntent The intent to launch when the remote action is clicked.
     * @param packageResolveIntent The intent to query for the package icon.
     * @param flag The flags to use when creating the pending intent.
     * @param iconId [Optional] Id for an icon. If set, will use the icon instead of resolving via
     *   intent
     * @param iconPackageName [Optional] package name to find an icon. If set, will use icon instead
     *   of resolving via intent
     * @return The built [RemoteAction] or null if it cannot be built.
     */
    fun buildRemoteAction(
        appContext: Context,
        title: String,
        description: String,
        requestCode: Int,
        launchIntent: Intent,
        packageResolveIntent: Intent? = null,
        flag: Int = PendingIntent.FLAG_UPDATE_CURRENT,
        iconId: Int = 0,
        iconPackageName: String = "",
    ): RemoteAction? {
        val pendingIntent =
            SaferPendingIntent.getActivityImmutable(appContext, requestCode, launchIntent, flag)
        return buildRemoteAction(
            appContext,
            title,
            description,
            pendingIntent,
            packageResolveIntent ?: launchIntent,
            iconId,
            iconPackageName,
        )
    }

    /**
     * Builds a [RemoteAction] with a pending intent and given parameters
     *
     * @param appContext The application context.
     * @param title The title of the remote action.
     * @param description The description of the remote action.
     * @param pendingIntent The intent to launch when the remote action is clicked.
     * @param iconId Id for an icon, must be set to resolve icon intent
     * @param iconPackageName package name to find an icon, must be set to resolve icon
     * @return The built [RemoteAction] or null if it cannot be built.
     */
    fun buildRemoteAction(
        appContext: Context,
        title: String,
        description: String,
        pendingIntent: PendingIntent?,
        intent: Intent,
        iconId: Int,
        iconPackageName: String,
    ): RemoteAction? {
        if (pendingIntent == null) {
            return null
        }
        val bestMatchResolveInfo = getBestMatchResolveInfo(appContext, intent)
        return RemoteAction(
                buildIcon(appContext, bestMatchResolveInfo, iconId, iconPackageName),
                title,
                description,
                pendingIntent,
            )
            .apply {
                setShouldShowIcon(
                    bestMatchResolveInfo != null || (iconId != 0 && iconPackageName.isNotBlank())
                )
            }
    }

    private fun buildIcon(
        appContext: Context,
        bestMatchResolveInfo: ResolveInfo?,
        iconId: Int,
        iconPackageName: String,
    ): Icon {
        if (iconId != 0 && iconPackageName.isNotBlank()) {
            return Icon.createWithResource(iconPackageName, iconId)
        }

        return if (bestMatchResolveInfo != null) {
            Icon.createWithResource(
                bestMatchResolveInfo.activityInfo.packageName,
                bestMatchResolveInfo.activityInfo.iconResource,
            )
        } else {
            Icon.createWithResource(appContext, DEFAULT_ICON_RESOURCE_ID)
        }
    }

    /**
     * Gets the best match ResolveInfo for the given intent.
     *
     * @param appContext The application context.
     * @param intent The intent to query for.
     * @return The icon resource id or 0 if not found.
     */
    fun getBestMatchResolveInfo(appContext: Context, intent: Intent): ResolveInfo? {
        val packageManager = appContext.packageManager

        val bestMatchResolveInfo =
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL).firstOrNull()
        if (bestMatchResolveInfo?.activityInfo == null) {
            return null
        }

        val packageName = bestMatchResolveInfo.activityInfo.packageName
        val className = bestMatchResolveInfo.activityInfo.name
        if (packageName.isNullOrBlank() || className.isNullOrBlank()) {
            return null
        }

        return bestMatchResolveInfo
    }

    fun getBestMatchAppName(appContext: Context, intent: Intent): String? {
        val bestMatchResolveInfo = getBestMatchResolveInfo(appContext, intent)
        return bestMatchResolveInfo?.loadLabel(appContext.packageManager)?.toString()
    }

    fun PendingIntent.buildRemoteAction(
        title: String,
        description: String,
        iconInfo: IconInfo,
    ): RemoteAction? {
        val icon = Icon.createWithResource(iconInfo.packageName, iconInfo.id)
        return RemoteAction(icon, title, description, this).apply {
            setShouldShowIcon(iconInfo.packageName.isNotBlank() && iconInfo.id != 0)
        }
    }
}
