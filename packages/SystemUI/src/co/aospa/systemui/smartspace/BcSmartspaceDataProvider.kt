/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import java.util.concurrent.CopyOnWriteArraySet

class BcSmartspaceDataProvider : BcSmartspaceDataPlugin {

    private val listeners = CopyOnWriteArraySet<BcSmartspaceDataPlugin.SmartspaceTargetListener>()
    private val attachTracker = AttachStateTracker()
    private val notifier = EventNotifierProxy()
    private var targets: List<SmartspaceTarget> = emptyList()

    override fun getEventNotifier(): BcSmartspaceDataPlugin.SmartspaceEventNotifier = notifier

    override fun setEventDispatcher(dispatcher: BcSmartspaceDataPlugin.SmartspaceEventDispatcher?) {
        notifier.eventDispatcher = dispatcher
    }

    override fun setIntentStarter(intentStarter: BcSmartspaceDataPlugin.IntentStarter?) {
        notifier.intentStarterRef = intentStarter
    }

    override fun getView(context: Context): BcSmartspaceDataPlugin.SmartspaceView {
        val view = LayoutInflater.from(context).inflate(R.layout.smartspace_enhanced2, null, false)
        view.addOnAttachStateChangeListener(attachTracker)
        return view as BcSmartspaceDataPlugin.SmartspaceView
    }

    override fun addOnAttachStateChangeListener(listener: View.OnAttachStateChangeListener) {
        attachTracker.addListener(listener)
    }

    override fun onTargetsAvailable(targets: List<SmartspaceTarget>) {
        this.targets = targets.filter { it.featureType != SmartspaceTarget.FEATURE_MEDIA }
        listeners.forEach { it.onSmartspaceTargetsUpdated(this.targets) }
    }

    override fun registerListener(listener: BcSmartspaceDataPlugin.SmartspaceTargetListener) {
        listeners.add(listener)
        listener.onSmartspaceTargetsUpdated(targets)
    }

    override fun unregisterListener(listener: BcSmartspaceDataPlugin.SmartspaceTargetListener) {
        listeners.remove(listener)
    }
}
