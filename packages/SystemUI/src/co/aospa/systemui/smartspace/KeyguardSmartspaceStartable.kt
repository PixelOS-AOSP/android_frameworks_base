/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.util.InitializationChecker
import javax.inject.Inject

@SysUISingleton
class KeyguardSmartspaceStartable
@Inject
constructor(
    private val zenController: KeyguardZenAlarmViewController,
    private val mediaController: KeyguardMediaViewController,
    private val initializationChecker: InitializationChecker,
) : CoreStartable {

    override fun start() {
        if (!initializationChecker.initializeComponents()) return
        zenController.init()
        mediaController.init()
    }
}
