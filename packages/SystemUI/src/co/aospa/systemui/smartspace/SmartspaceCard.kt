/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.view.View
import com.android.systemui.plugins.BcSmartspaceDataPlugin

interface SmartspaceCard {
    val view: View

    fun bindData(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        usePageIndicatorUi: Boolean,
    )

    fun setDozeAmount(amount: Float)

    fun setPrimaryTextColor(color: Int)

    fun setScreenOn(screenOn: Boolean)
}
