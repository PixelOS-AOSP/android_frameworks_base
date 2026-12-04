/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class DateSmartspaceDataProvider : BcSmartspaceDataPlugin {

    private val attachTracker = AttachStateTracker()
    private val notifier = EventNotifierProxy()

    override fun getEventNotifier(): BcSmartspaceDataPlugin.SmartspaceEventNotifier = notifier

    override fun setEventDispatcher(dispatcher: BcSmartspaceDataPlugin.SmartspaceEventDispatcher?) {
        notifier.eventDispatcher = dispatcher
    }

    override fun setIntentStarter(intentStarter: BcSmartspaceDataPlugin.IntentStarter?) {
        notifier.intentStarterRef = intentStarter
    }

    override fun getView(context: Context): BcSmartspaceDataPlugin.SmartspaceView {
        val view = LayoutInflater.from(context).inflate(R.layout.date_plus_extras, null, false)
        view.addOnAttachStateChangeListener(attachTracker)
        return view as BcSmartspaceDataPlugin.SmartspaceView
    }

    override fun getLargeClockView(context: Context): BcSmartspaceDataPlugin.SmartspaceView {
        val view =
            LayoutInflater.from(context).inflate(R.layout.date_plus_extras_large, null, false)
        view.id = R.id.date_smartspace_view_large
        view.addOnAttachStateChangeListener(attachTracker)
        return view as BcSmartspaceDataPlugin.SmartspaceView
    }

    override fun addOnAttachStateChangeListener(listener: View.OnAttachStateChangeListener) {
        attachTracker.addListener(listener)
    }
}
