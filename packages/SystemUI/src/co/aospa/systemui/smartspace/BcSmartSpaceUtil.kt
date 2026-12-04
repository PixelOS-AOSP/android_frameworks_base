/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.PendingIntent
import android.app.smartspace.SmartspaceAction
import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.SmartspaceTargetEvent
import android.app.smartspace.uitemplatedata.TapAction
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Bundle
import android.provider.CalendarContract
import android.util.Log
import android.view.View
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.plugins.FalsingManager

object BcSmartSpaceUtil {

    const val FEATURE_COMBINATION = -1
    const val FEATURE_COMBINATION_AT_STORE = -2

    @JvmField var falsingManager: FalsingManager? = null

    @JvmField
    val FEATURE_TYPE_TO_SECONDARY_CARD_RESOURCE_MAP: Map<Int, Int> =
        mapOf(
            FEATURE_COMBINATION to R.layout.smartspace_card_combination,
            FEATURE_COMBINATION_AT_STORE to R.layout.smartspace_card_combination_at_store,
            3 to R.layout.smartspace_card_generic_landscape_image,
            18 to R.layout.smartspace_card_generic_landscape_image,
            4 to R.layout.smartspace_card_flight,
            14 to R.layout.smartspace_card_loyalty,
            13 to R.layout.smartspace_card_shopping_list,
            9 to R.layout.smartspace_card_sports,
            10 to R.layout.smartspace_card_weather_forecast,
            30 to R.layout.smartspace_card_doorbell,
            20 to R.layout.smartspace_card_doorbell,
        )

    @JvmStatic
    fun getFeatureType(target: SmartspaceTarget): Int {
        val chips = target.actionChips
        val featureType = target.featureType
        if (chips.isNullOrEmpty()) return featureType
        return if (featureType == 13 && chips.size == 1) FEATURE_COMBINATION_AT_STORE
        else FEATURE_COMBINATION
    }

    @JvmStatic
    fun getDimensionRatio(bundle: Bundle): String? {
        if (!bundle.containsKey("imageRatioWidth") || !bundle.containsKey("imageRatioHeight")) {
            return null
        }
        val w = bundle.getInt("imageRatioWidth")
        val h = bundle.getInt("imageRatioHeight")
        return if (w > 0 && h > 0) "$w:$h" else null
    }

    @JvmStatic
    fun getIconDrawableWithCustomSize(icon: Icon?, context: Context, size: Int): Drawable? {
        if (icon == null) return null
        val drawable =
            if (icon.type == Icon.TYPE_BITMAP || icon.type == Icon.TYPE_ADAPTIVE_BITMAP) {
                BitmapDrawable(context.resources, icon.bitmap)
            } else {
                icon.loadDrawable(context)
            }
        drawable?.setBounds(0, 0, size, size)
        return drawable
    }

    @JvmStatic
    fun getAttrColor(context: Context, attr: Int): Int {
        val a = context.obtainStyledAttributes(intArrayOf(attr))
        val color = a.getColor(0, 0)
        a.recycle()
        return color
    }

    @JvmStatic
    fun getOpenCalendarIntent(): Intent =
        Intent(Intent.ACTION_VIEW)
            .setData(
                ContentUris.appendId(
                        CalendarContract.CONTENT_URI.buildUpon().appendPath("time"),
                        System.currentTimeMillis(),
                    )
                    .build()
            )
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    @JvmStatic
    fun getIntentStarter(
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        tag: String,
    ): BcSmartspaceDataPlugin.IntentStarter =
        notifier?.intentStarter
            ?: object : BcSmartspaceDataPlugin.IntentStarter {
                override fun startIntent(v: View, i: Intent, showOnLockscreen: Boolean) {
                    try {
                        v.context.startActivity(i)
                    } catch (e: ActivityNotFoundException) {
                        Log.e(tag, "Cannot invoke smartspace intent", e)
                    } catch (e: SecurityException) {
                        Log.e(tag, "Cannot invoke smartspace intent", e)
                    }
                }

                override fun startPendingIntent(
                    v: View,
                    pi: PendingIntent,
                    showOnLockscreen: Boolean,
                ) {
                    try {
                        pi.send()
                    } catch (e: PendingIntent.CanceledException) {
                        Log.e(tag, "Cannot invoke canceled smartspace intent", e)
                    }
                }
            }

    @JvmStatic
    fun setOnClickListener(
        view: View?,
        target: SmartspaceTarget,
        action: SmartspaceAction?,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        tag: String,
    ) {
        if (view == null || action == null) {
            Log.e(tag, "No tap action can be set up")
            return
        }
        val showOnLockscreen = action.extras?.getBoolean("show_on_lockscreen") == true
        val hasIntent = action.intent != null || action.pendingIntent != null
        val starter = getIntentStarter(notifier, tag)
        view.setOnClickListener { v ->
            if (falsingManager?.isFalseTap(FalsingManager.LOW_PENALTY) == true) {
                return@setOnClickListener
            }
            if (hasIntent) starter.startFromAction(action, v, showOnLockscreen)
            notifyClick(notifier, tag, target, action.id)
        }
    }

    @JvmStatic
    fun setOnClickListener(
        view: View?,
        target: SmartspaceTarget,
        action: TapAction?,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        tag: String,
    ) {
        if (view == null || action == null) {
            Log.e(tag, "No tap action can be set up")
            return
        }
        val showOnLockscreen = action.shouldShowOnLockscreen()
        view.setOnClickListener { v ->
            if (falsingManager?.isFalseTap(FalsingManager.LOW_PENALTY) == true) {
                return@setOnClickListener
            }
            if (action.intent != null || action.pendingIntent != null) {
                getIntentStarter(notifier, tag).startFromAction(action, v, showOnLockscreen)
            }
            notifyClick(notifier, tag, target, action.id.toString())
        }
    }

    private fun notifyClick(
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        tag: String,
        target: SmartspaceTarget,
        actionId: String,
    ) {
        if (notifier == null) {
            Log.w(tag, "Cannot notify target interaction smartspace event: event notifier null.")
            return
        }
        notifier.notifySmartspaceEvent(
            SmartspaceTargetEvent.Builder(SmartspaceTargetEvent.EVENT_TARGET_INTERACTION)
                .setSmartspaceTarget(target)
                .setSmartspaceActionId(actionId)
                .build()
        )
    }
}
