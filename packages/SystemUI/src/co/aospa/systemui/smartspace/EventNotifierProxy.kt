/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTargetEvent
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class EventNotifierProxy : BcSmartspaceDataPlugin.SmartspaceEventNotifier {
    var eventDispatcher: BcSmartspaceDataPlugin.SmartspaceEventDispatcher? = null
    var intentStarterRef: BcSmartspaceDataPlugin.IntentStarter? = null

    override fun getIntentStarter(): BcSmartspaceDataPlugin.IntentStarter? = intentStarterRef

    override fun notifySmartspaceEvent(event: SmartspaceTargetEvent) {
        eventDispatcher?.notifySmartspaceEvent(event)
    }
}
