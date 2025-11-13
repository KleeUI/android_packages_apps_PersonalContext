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

package com.android.personalcontext.shared.attribution

import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmapOrNull
import com.android.personalcontext.R
import com.android.personalcontext.attribution.DataAttributionApi
import com.android.personalcontext.attribution.proto.AttributionCardData
import com.android.personalcontext.attribution.proto.AttributionChipData
import com.android.personalcontext.attribution.proto.AttributionDialogData
import com.android.personalcontext.attribution.proto.FeedbackDialogCommonData
import com.android.personalcontext.common.utils.DeeplinkUtils
import com.android.personalcontext.common.utils.SaferPendingIntent
import com.android.personalcontext.common.utils.dataSourceEnumToProto
import com.android.personalcontext.common.utils.dataSourceProtoToEnum
import com.android.personalcontext.search.AttributionInfo
import com.android.personalcontext.search.SourceDataApp
import com.android.personalcontext.shared.proto.PsiAttributionProto.PsiAttributionDeeplink
import com.android.personalcontext.shared.proto.PsiAttributionProto.PsiAttributionDialogData
import com.android.personalcontext.storage.config.DataSource
import com.google.protobuf.ByteString

object AttributionUtils {

    /**
     * Creates a [PendingIntent] to launch the DataAttributionActivity.
     *
     * This is just a wrapper of [AttributionUtils] and should only be used for non DUI surfaces.
     *
     * @param context The context.
     * @param attributionInfoList The list of [AttributionInfo] to be included in the dialog. Can be
     *   empty.
     * @param clientSessionId Task infra session id, used to collect all the data/logging, which
     *   will be used for later feedback flow.
     * @param attributionChipData An optional [AttributionChipData] that, if provided, will be used
     *   to render a chip in the attribution dialog.
     * @param useOnDeviceDataOnly Whether to use on-device data only.
     * @param requestCode The request code for the pending intent. If the requestCode is not unique,
     *   the pending intent will be canceled and a new one will be created.
     * @return A [PendingIntent] configured to start the DataAttributionActivity with the
     *   attribution data, or null if the intent creation fails.
     */
    fun createAttributionPendingIntent(
        context: Context,
        attributionInfoList: List<AttributionInfo>,
        clientSessionId: String,
        attributionChipData: AttributionChipData? = null,
        useOnDeviceDataOnly: Boolean = false,
        requestCode: Int,
    ): PendingIntent? {
        val psiAttributionDialogData =
            createPsiAttributionDialogData(
                context = context,
                attributionInfoList = attributionInfoList,
                clientSessionId = clientSessionId,
                useOnDeviceDataOnly = useOnDeviceDataOnly,
            )
        return getDataAttributionPendingIntent(
            context = context,
            psiAttributionDialogData = psiAttributionDialogData,
            attributionChipData = attributionChipData,
            requestCode = requestCode,
        )
    }

    /**
     * Creates a PendingIntent to launch the DataAttributionActivity.
     *
     * @param context The context.
     * @param psiAttributionDialogData The [AttributionDialogData] used to render the attribution
     *   dialog.
     * @param attributionChipData An optional [AttributionChipData] that, if provided, will be used
     *   to render a chip that represents the data that will be egressed on click.
     * @param requestCode The request code to associate with the PendingIntent.
     * @param flags Flags to use when creating the PendingIntent (defaults to FLAG_UPDATE_CURRENT |
     *   FLAG_IMMUTABLE).
     * @return A [PendingIntent] configured to start the DataAttributionActivity with the given
     *   attribution data, or null if the intent creation fails.
     */
    fun getDataAttributionPendingIntent(
        context: Context,
        psiAttributionDialogData: PsiAttributionDialogData,
        attributionChipData: AttributionChipData?,
        requestCode: Int,
        flags: Int = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    ): PendingIntent? {

        val intent =
            DataAttributionApi.createDataAttributionIntent(
                context = context,
                attributionDialogData = psiAttributionDialogData.dialog,
                attributionChipData = attributionChipData,
                sourceDeepLinks =
                    psiAttributionDialogData.getSourceDeepLinks(context).toTypedArray(),
            )

        return SaferPendingIntent.getActivityImmutable(
            /* context = */ context,
            /* requestCode = */ requestCode,
            /* intent = */ intent,
            /* flags = */ flags,
        )
    }

    fun createPsiAttributionDialogData(
        context: Context,
        attributionInfoList: List<AttributionInfo>,
        clientSessionId: String,
        useOnDeviceDataOnly: Boolean = false,
    ): PsiAttributionDialogData {
        val dataBuilder = PsiAttributionDialogData.newBuilder()

        // Set the dialog field using setDialog()
        dataBuilder.setDialog(
            attributionInfoList.toAttributionDialogDataProto(
                context = context,
                clientSessionId = clientSessionId,
                useOnDeviceDataOnly = useOnDeviceDataOnly,
            )
        )

        // Add deeplinks to the repeated field
        for (attributionInfo in attributionInfoList) {
            val deeplinkBuilder = PsiAttributionDeeplink.newBuilder()

            deeplinkBuilder?.let {
                attributionInfo.sourceApp?.packageName?.let { sourcePackageName: String ->
                    it.setSourcePackageName(sourcePackageName)
                }
                attributionInfo.deeplinkInfo?.let { deeplinkInfo: String ->
                    it.setDeeplink(deeplinkInfo)
                }
                attributionInfo.dataSource?.let { dataSource ->
                    it.setDataSource(dataSourceEnumToProto(dataSource))
                }
            }

            dataBuilder.addDeeplinks(deeplinkBuilder.build())
        }

        return dataBuilder.build()
    }

    /**
     * Creates a [AttributionDialogData] to launch the DataAttributionActivity.
     *
     * This function constructs the necessary [AttributionDialogData] based on the provided
     * [AttributionInfo] and packages it into an Intent targeted at the attribution activity.
     *
     * @param context The context.
     * @param this@createAttributionDialogDataProto Optional information about the source of the
     *   suggestion, used to populate the attribution card.
     * @param clientSessionId Task infra session id, used to collect all the data/logging, which
     *   will be used for later feedback flow.
     * @return A [AttributionDialogData] configured to start the DataAttributionActivity with the
     *   attribution data, or null if the intent creation fails.
     */
    fun List<AttributionInfo>.toAttributionDialogDataProto(
        context: Context,
        clientSessionId: String,
        useOnDeviceDataOnly: Boolean = false,
    ): AttributionDialogData {
        val attributions = this
        val builder = AttributionDialogData.newBuilder()

        builder?.let {
            it.setTitle(context.getString(R.string.attribution_dialog_title))

            context
                .getDrawable(R.drawable.magic_cue_icon)
                ?.toBitmapOrNull()
                ?.serializeToByteString()
                ?.let { logoBytes -> it.setLogo(logoBytes) }

            it.setMessage(
                context.getString(
                    if (useOnDeviceDataOnly) {
                        R.string.attribution_dialog_message_on_device_data_only
                    } else {
                        R.string.attribution_dialog_message
                    }
                )
            )

            it.setAttributionHeader(context.getString(R.string.attribution_header))

            val attributionCardDataList =
                attributions.mapNotNull { it.getAttributionCardDataProto(context) }
            it.addAllAttributions(attributionCardDataList)

            it.setSessionId(clientSessionId)
            it.setDismissButtonText(context.getString(R.string.attribution_dismiss_button_text))
            it.setSettingsButtonText(context.getString(R.string.attribution_settings_button_text))
            it.setThumbsUpButtonContentDescription(
                context.getString(R.string.attribution_thumbs_up_button_content_description)
            )
            it.setThumbsDownButtonContentDescription(
                context.getString(R.string.attribution_thumbs_down_button_content_description)
            )

            val feedbackBuilder = FeedbackDialogCommonData.newBuilder()
            feedbackBuilder.setDonationDataFailureLabel(
                context.getString(R.string.feedback_dialog_donation_data_failure_label)
            )
            feedbackBuilder.setDonationDataFailureButtonText(
                context.getString(R.string.feedback_dialog_donation_data_failure_button_text)
            )
            feedbackBuilder.setDonationDataFailureBackButtonContentDescription(
                context.getString(
                    R.string.feedback_dialog_view_data_back_button_content_description
                )
            )
            it.setFeedbackDialogCommonData(feedbackBuilder.build())
        }

        return builder.build()
    }

    /**
     * Creates a [AttributionCardData] based on this [AttributionInfo].
     *
     * @param context The context.
     */
    private fun AttributionInfo.getAttributionCardDataProto(
        context: Context
    ): AttributionCardData? {
        val attributionTexts = this.getAttributionTexts(context) ?: return null

        val sourcePackageName: String? = sourceApp?.packageName
        val attributionIcon: Bitmap? =
            if (this.dataSource == DataSource.FOUNDATIONAL) {
                context.getDrawable(R.drawable.ic_logo_googleg)?.toBitmapOrNull()
            } else {
                getAppIconBitmapFromPackage(context, sourcePackageName)
            }

        val builder = AttributionCardData.newBuilder()

        attributionIcon?.serializeToByteString()?.let { byteString ->
            builder.setBitmap(byteString)
        }

        builder.setTitle(attributionTexts.title)

        attributionTexts.subtitle?.let { sub -> builder.setSubtitle(sub) }

        return builder.build()
    }

    /**
     * Extracts the primary attribution text from [AttributionInfo].
     *
     * It prioritizes the `attributionText` field if it's not blank. Otherwise, it attempts to
     * retrieve the application name using `getAppName` if the `sourceApp` is not UNKNOWN. If
     * neither is available or suitable, it returns an empty string.
     *
     * @param appContext The application context.
     * @param this@getAttributionTexts Optional information about the source of the suggestion.
     * @return The determined attribution text, or an empty string if none could be determined.
     */
    fun AttributionInfo.getAttributionTexts(appContext: Context): AttributionTexts? {
        val appName =
            if (dataSource == DataSource.FOUNDATIONAL) {
                appContext.getString(R.string.personal_information_attribution_card_subtitle)
            } else {
                sourceApp?.getAppName(appContext.packageManager)
            }

        val validTexts = listOfNotNull(attributionText, appName).filter { it.isNotBlank() }
        if (validTexts.isEmpty()) return null
        return AttributionTexts(validTexts[0], validTexts.getOrNull(1))
    }

    /**
     * Retrieves the application name for a given source app.
     *
     * @return The app's name as a String, eg. "Gmail", or an empty string if it cannot be
     *   retrieved.
     */
    private fun SourceDataApp.getAppName(packageManager: PackageManager): String? {
        if (this == SourceDataApp.UNKNOWN) {
            return null
        }

        val packageName = packageName
        return try {
            val appInfo =
                packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    /**
     * Attempts to retrieve the application icon bitmap for a given package name.
     *
     * @param context Context.
     * @param packageName The package name of the target application. Can be null or empty.
     * @return The app's icon as a Bitmap, or null if it cannot be retrieved.
     */
    private fun getAppIconBitmapFromPackage(context: Context, packageName: String?): Bitmap? {
        if (packageName.isNullOrBlank()) {
            return null
        }
        val packageManager = context.packageManager
        return try {
            val appInfo =
                packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            packageManager.getApplicationIcon(appInfo).toBitmapOrNull()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        } catch (e: Exception) {
            null
        }
    }

    /** Converts a [Bitmap] to a [ByteString]. */
    fun Bitmap.serializeToByteString(
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
        quality: Int = 100,
    ): ByteString {
        val output = ByteString.newOutput()
        compress(format, quality, output)
        return output.toByteString()
    }

    /**
     * Gets the source deep links from the [PsiAttributionDialogData].
     *
     * @param context The context.
     * @return A list of [PendingIntent]s, each representing a deep link to the source of the data.
     */
    fun PsiAttributionDialogData.getSourceDeepLinks(context: Context): List<PendingIntent?> =
        deeplinksList.map { deeplink ->
            DeeplinkUtils.createPendingIntent(
                context = context,
                deeplink = deeplink.deeplink,
                dataSourceType = dataSourceProtoToEnum(deeplink.dataSource),
            )
        }

    /** Holds the title and subtitle of a single attribution. */
    data class AttributionTexts(val title: String, val subtitle: String?)
}
