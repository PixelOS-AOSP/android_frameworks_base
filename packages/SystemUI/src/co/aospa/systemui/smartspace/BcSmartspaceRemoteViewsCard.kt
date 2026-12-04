/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.SmartspaceTargetEvent
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class BcSmartspaceRemoteViewsCard(context: Context) : AppWidgetHostView(context), SmartspaceCard {

    var uiSurface: String? = null

    override val view: View
        get() = this

    init {
        setOnLongClickListener(null)
    }

    override fun bindData(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        usePageIndicatorUi: Boolean,
    ) {
        updateAppWidget(null)
        updateAppWidget(target.remoteViews)
        val headerAction = target.headerAction
        if (headerAction == null) {
            setOnClickListener(null)
            setInteractionHandler(null)
            return
        }
        BcSmartSpaceUtil.setOnClickListener(this, target, headerAction, notifier, TAG)
        if (uiSurface == BcSmartspaceDataPlugin.UI_SURFACE_LOCK_SCREEN_AOD) {
            setInteractionHandler(
                RemoteViews.InteractionHandler { v, pendingIntent, _ ->
                    if (pendingIntent != null) {
                        notifier?.notifySmartspaceEvent(
                            SmartspaceTargetEvent.Builder(
                                    SmartspaceTargetEvent.EVENT_TARGET_INTERACTION
                                )
                                .setSmartspaceTarget(target)
                                .setSmartspaceActionId(headerAction.id)
                                .build()
                        )
                        BcSmartSpaceUtil.getIntentStarter(notifier, TAG)
                            .startPendingIntent(v, pendingIntent, false)
                    }
                    true
                }
            )
        }
    }

    override fun setDozeAmount(amount: Float) {}

    override fun setPrimaryTextColor(color: Int) {}

    override fun setScreenOn(screenOn: Boolean) {}

    private companion object {
        const val TAG = "BcSmartspaceRemoteViewsCard"
    }
}
