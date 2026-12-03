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

package com.android.systemui.statusbar.systemstatusicons.bluetooth.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.getValue
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.BluetoothController
import com.android.systemui.statusbar.policy.bluetooth.domain.interactor.BluetoothConnectionStatusInteractor
import com.android.systemui.statusbar.systemstatusicons.SystemStatusIconsInCompose
import com.android.systemui.statusbar.systemstatusicons.ui.viewmodel.SystemStatusIconViewModel
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * View model for the bluetooth connected system status icon. Emits a bluetooth connected icon when
 * a bluetooth device is connected. Null icon otherwise.
 */
@SysUISingleton
class BluetoothIconViewModel
@Inject
constructor(
    @Application context: Context,
    interactor: BluetoothConnectionStatusInteractor,
    bluetoothController: BluetoothController,
) : SystemStatusIconViewModel.Default, HydratedActivatable() {
    init {
        SystemStatusIconsInCompose.expectInNewMode()
    }

    override val slotName = context.getString(com.android.internal.R.string.status_bar_bluetooth)

    private val isBluetoothIconVisible: Flow<Boolean> =
        combine(
            interactor.isBluetoothConnected,
            interactor.isBluetoothEnabled,
            interactor.isBluetoothAudioActive,
            interactor.isBluetoothAudioProfileOnly,
        ) { connected, enabled, audioActive, audioProfileOnly ->
            connected && enabled && (audioActive || !audioProfileOnly)
        }

    override val visible: Boolean by
        isBluetoothIconVisible.hydratedStateOf(traceName = null, initialValue = false)

    private val batteryLevel: Int by
        conflatedCallbackFlow {
                val callback =
                    object : BluetoothController.Callback {
                        override fun onBluetoothStateChange(enabled: Boolean) {
                            trySend(bluetoothController.batteryLevel)
                        }

                        override fun onBluetoothDevicesChanged() {
                            trySend(bluetoothController.batteryLevel)
                        }
                    }
                bluetoothController.addCallback(callback)
                trySend(bluetoothController.batteryLevel)
                awaitClose { bluetoothController.removeCallback(callback) }
            }
            .hydratedStateOf(traceName = null, initialValue = -1)

    override val icon: Icon?
        get() = visible.toUiState()

    private fun Boolean.toUiState(): Icon? =
        if (this) {
            Icon.Resource(
                resId = batteryLevel.toIconRes(),
                contentDescription =
                    ContentDescription.Resource(R.string.accessibility_bluetooth_connected),
            )
        } else {
            null
        }

    private fun Int.toIconRes(): Int =
        when {
            this == 100 -> R.drawable.stat_sys_data_bluetooth_connected_battery_9
            this >= 90 -> R.drawable.stat_sys_data_bluetooth_connected_battery_8
            this >= 80 -> R.drawable.stat_sys_data_bluetooth_connected_battery_7
            this >= 70 -> R.drawable.stat_sys_data_bluetooth_connected_battery_6
            this >= 60 -> R.drawable.stat_sys_data_bluetooth_connected_battery_5
            this >= 50 -> R.drawable.stat_sys_data_bluetooth_connected_battery_4
            this >= 40 -> R.drawable.stat_sys_data_bluetooth_connected_battery_3
            this >= 30 -> R.drawable.stat_sys_data_bluetooth_connected_battery_2
            this >= 20 -> R.drawable.stat_sys_data_bluetooth_connected_battery_1
            this >= 10 -> R.drawable.stat_sys_data_bluetooth_connected_battery_0
            else -> R.drawable.stat_sys_data_bluetooth_connected
        }
}
