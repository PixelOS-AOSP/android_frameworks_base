/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.view.LayoutInflater
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class WeatherSmartspaceDataProvider : BcSmartspaceDataPlugin {

    private val listeners = HashSet<BcSmartspaceDataPlugin.SmartspaceTargetListener>()
    private val notifier = EventNotifierProxy()
    private var targets: List<SmartspaceTarget> = emptyList()

    override fun getEventNotifier(): BcSmartspaceDataPlugin.SmartspaceEventNotifier = notifier

    override fun setEventDispatcher(dispatcher: BcSmartspaceDataPlugin.SmartspaceEventDispatcher?) {
        notifier.eventDispatcher = dispatcher
    }

    override fun setIntentStarter(intentStarter: BcSmartspaceDataPlugin.IntentStarter?) {
        notifier.intentStarterRef = intentStarter
    }

    override fun getView(context: Context): BcSmartspaceDataPlugin.SmartspaceView =
        LayoutInflater.from(context).inflate(R.layout.weather, null, false)
            as BcSmartspaceDataPlugin.SmartspaceView

    override fun getLargeClockView(context: Context): BcSmartspaceDataPlugin.SmartspaceView {
        val view = LayoutInflater.from(context).inflate(R.layout.weather_large, null, false)
        view.id = R.id.weather_smartspace_view_large
        return view as BcSmartspaceDataPlugin.SmartspaceView
    }

    override fun onTargetsAvailable(targets: List<SmartspaceTarget>) {
        this.targets = targets.filter { it.featureType == SmartspaceTarget.FEATURE_WEATHER }
        listeners.toList().forEach { it.onSmartspaceTargetsUpdated(this.targets) }
    }

    override fun registerListener(listener: BcSmartspaceDataPlugin.SmartspaceTargetListener) {
        listeners.add(listener)
        listener.onSmartspaceTargetsUpdated(targets)
    }

    override fun unregisterListener(listener: BcSmartspaceDataPlugin.SmartspaceTargetListener) {
        listeners.remove(listener)
    }
}
