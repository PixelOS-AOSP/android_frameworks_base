/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.icu.text.DateFormat
import android.icu.text.DisplayContext
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import android.util.AttributeSet
import android.util.Log
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import java.util.Locale

class IcuDateTextView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    DoubleShadowTextView(context, attrs) {

    var bgHandler: Handler? = null
    var timeChangedDelegate: BcSmartspaceDataPlugin.TimeChangedDelegate? = null
    var updatesOnAod = false
        set(value) {
            check(!isAttachedToWindow) { "Must call before attaching view to window." }
            field = value
        }

    private var handler: Handler? = null
    private var formatter: DateFormat? = null
    private var currentText: String? = null
    private var isAodEnabled = false
    private var isInteractive: Boolean? = null

    private val timeChangedCallback = Runnable { onTimeChanged(false) }

    private val aodSettingsObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                val enabled = readAodEnabled()
                if (isAodEnabled == enabled) return
                isAodEnabled = enabled
                rescheduleTicker()
            }
        }

    private val intentReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                onTimeChanged(
                    intent.action == Intent.ACTION_TIMEZONE_CHANGED ||
                        intent.action == Intent.ACTION_TIME_CHANGED
                )
            }
        }

    private fun readAodEnabled() =
        Settings.Secure.getIntForUser(
            context.contentResolver,
            Settings.Secure.DOZE_ALWAYS_ON,
            0,
            context.userId,
        ) == 1

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (updatesOnAod) {
            runInBackground {
                context.contentResolver.registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.DOZE_ALWAYS_ON),
                    false,
                    aodSettingsObserver,
                    UserHandle.USER_ALL,
                )
            }
            isAodEnabled = readAodEnabled()
        }
        val mainHandler = Handler(Looper.getMainLooper())
        handler = mainHandler
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        runInBackground { context.registerReceiver(intentReceiver, filter) }
        if (timeChangedDelegate == null) {
            timeChangedDelegate = DefaultTimeChangedDelegate(mainHandler)
        }
        onTimeChanged(true)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (handler != null) {
            runInBackground {
                try {
                    context.unregisterReceiver(intentReceiver)
                } catch (e: IllegalArgumentException) {}
            }
            timeChangedDelegate?.unregister()
            handler = null
        }
        if (updatesOnAod) {
            runInBackground {
                context.contentResolver.unregisterContentObserver(aodSettingsObserver)
            }
        }
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        rescheduleTicker()
    }

    fun setScreenOn(screenOn: Boolean) {
        isInteractive = screenOn
        rescheduleTicker()
    }

    private fun runInBackground(block: () -> Unit) {
        val bg = bgHandler
        if (bg == null) {
            Log.w(TAG, "bgHandler is not set, making binder calls on main thread")
            block()
        } else {
            bg.post(block)
        }
    }

    private fun onTimeChanged(timeZoneChanged: Boolean) {
        val fmt =
            formatter?.takeUnless { timeZoneChanged }
                ?: DateFormat.getInstanceForSkeleton(
                        context.getString(R.string.smartspace_icu_date_pattern),
                        Locale.getDefault(),
                    )
                    .apply { setContext(DisplayContext.CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE) }
                    .also { formatter = it }
        val text = fmt.format(System.currentTimeMillis())
        if (text == currentText) return
        currentText = text
        setText(text)
        contentDescription = text
    }

    private fun rescheduleTicker() {
        if (handler == null) return
        val delegate = timeChangedDelegate ?: return
        delegate.unregister()
        val interactive = isInteractive
        if (
            (interactive == null || interactive || (updatesOnAod && isAodEnabled)) &&
                isAggregatedVisible
        ) {
            delegate.register(timeChangedCallback)
        }
    }

    private class DefaultTimeChangedDelegate(private val handler: Handler) :
        BcSmartspaceDataPlugin.TimeChangedDelegate, Runnable {
        private var callback: Runnable? = null

        override fun register(callback: Runnable) {
            if (this.callback != null) unregister()
            this.callback = callback
            run()
        }

        override fun unregister() {
            handler.removeCallbacks(this)
            callback = null
        }

        override fun run() {
            val cb = callback ?: return
            cb.run()
            val now = SystemClock.uptimeMillis()
            handler.postAtTime(this, now + (60000 - now % 60000))
        }
    }

    private companion object {
        const val TAG = "IcuDateTextView"
    }
}
