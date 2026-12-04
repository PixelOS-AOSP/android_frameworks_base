/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.ActivityManager
import android.app.AlarmManager
import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Handler
import android.text.format.DateFormat
import android.view.View
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.plugins.BcSmartspaceDataPlugin.SmartspaceView
import com.android.systemui.res.R
import com.android.systemui.smartspace.dagger.SmartspaceModule.Companion.DATE_SMARTSPACE_DATA_PLUGIN
import com.android.systemui.statusbar.policy.NextAlarmController
import com.android.systemui.statusbar.policy.ZenModeController
import com.android.systemui.statusbar.policy.domain.interactor.ZenModeInteractor
import com.android.systemui.statusbar.policy.domain.model.ZenModeInfo
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Named
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SysUISingleton
class KeyguardZenAlarmViewController
@Inject
constructor(
    private val context: Context,
    @Named(DATE_SMARTSPACE_DATA_PLUGIN) private val datePlugin: BcSmartspaceDataPlugin,
    private val zenModeController: ZenModeController,
    private val zenModeInteractor: ZenModeInteractor,
    private val alarmManager: AlarmManager,
    private val nextAlarmController: NextAlarmController,
    @Main private val handler: Handler,
    @Application private val applicationScope: CoroutineScope,
    @Background private val bgContext: CoroutineContext,
) {
    private val smartspaceViews = mutableMapOf<SmartspaceView, DisposableHandle>()
    private val alarmImage: Drawable? = context.getDrawable(R.drawable.ic_access_alarms_big)

    private val nextAlarmCallback =
        NextAlarmController.NextAlarmChangeCallback { updateNextAlarm() }

    private val showNextAlarm = AlarmManager.OnAlarmListener { showAlarm(null) }

    fun init() {
        datePlugin.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    val view = v as SmartspaceView
                    if (view !in smartspaceViews) {
                        smartspaceViews[view] =
                            v.repeatWhenAttached {
                                zenModeInteractor.mainActiveMode.collect {
                                    updateModeIcon(view, it)
                                }
                            }
                    }
                    if (smartspaceViews.size == 1) {
                        nextAlarmController.addCallback(nextAlarmCallback)
                    }
                    updateNextAlarm()
                }

                override fun onViewDetachedFromWindow(v: View) {
                    smartspaceViews.remove(v as SmartspaceView)?.dispose()
                    if (smartspaceViews.isEmpty()) {
                        nextAlarmController.removeCallback(nextAlarmCallback)
                    }
                }
            }
        )
        updateNextAlarm()
    }

    private fun updateModeIcon(view: SmartspaceView, mode: ZenModeInfo?) {
        if (mode != null) {
            view.setDnd(
                mode.icon.drawable,
                context.getString(R.string.active_mode_content_description, mode.name),
            )
        } else {
            view.setDnd(null, null)
        }
    }

    private fun updateNextAlarm() {
        applicationScope.launch {
            alarmManager.cancel(showNextAlarm)
            val alarm = getNextAlarm()
            if (alarm > 0) {
                val showAt = alarm - TimeUnit.HOURS.toMillis(12)
                if (showAt > 0) {
                    alarmManager.setExact(
                        AlarmManager.RTC,
                        showAt,
                        "lock_screen_next_alarm",
                        showNextAlarm,
                        handler,
                    )
                }
            }
            showAlarm(alarm)
        }
    }

    private fun showAlarm(alarm: Long?) {
        applicationScope.launch {
            val time = alarm ?: getNextAlarm()
            if (time <= 0 || time > System.currentTimeMillis() + TimeUnit.HOURS.toMillis(12)) {
                smartspaceViews.keys.forEach { it.setNextAlarm(null, null) }
                zenModeInteractor.setHasNextAlarm(false)
            } else {
                val pattern =
                    if (DateFormat.is24HourFormat(context, ActivityManager.getCurrentUser()))
                        "HH:mm"
                    else "h:mm"
                val text = DateFormat.format(pattern, time).toString()
                smartspaceViews.keys.forEach { it.setNextAlarm(alarmImage, text) }
                zenModeInteractor.setHasNextAlarm(true)
            }
        }
    }

    private suspend fun getNextAlarm(): Long =
        withContext(bgContext) { zenModeController.nextAlarm }
}
