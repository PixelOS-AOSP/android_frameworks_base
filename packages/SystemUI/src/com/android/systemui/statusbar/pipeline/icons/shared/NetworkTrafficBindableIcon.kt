/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.pipeline.icons.shared

import android.content.Context
import android.content.res.Resources
import android.net.TrafficStats
import android.os.SystemClock
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
import android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE
import android.text.style.LineHeightSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.res.R
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import com.android.systemui.statusbar.StatusBarIconView
import com.android.systemui.statusbar.pipeline.icons.shared.model.BindableIcon
import com.android.systemui.statusbar.pipeline.icons.shared.model.ModernStatusBarViewCreator
import com.android.systemui.statusbar.pipeline.shared.data.repository.ConnectivityRepository
import com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewBinding
import com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewVisibilityHelper
import com.android.systemui.statusbar.pipeline.shared.ui.view.ModernStatusBarView
import com.android.systemui.utils.lifecycle.repeatOnLifecycle
import java.text.DecimalFormat
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

@SysUISingleton
class NetworkTrafficBindableIcon
@Inject
constructor(
    settings: SecureSettingsRepository,
    connectivity: ConnectivityRepository,
    power: PowerInteractor,
    @Background backgroundScope: CoroutineScope,
    @Main private val resources: Resources,
) : BindableIcon {
    override val slot = "networktraffic"
    override val shouldBindIcon = true

    // Share one sampler across the status bar, keyguard and shade.
    internal val speed =
        combine(
                settings.intSetting(Settings.Secure.NETWORK_TRAFFIC_MODE),
                settings.boolSetting(Settings.Secure.NETWORK_TRAFFIC_AUTOHIDE),
                power.isInteractive,
                connectivity.defaultNetworkCapabilities,
            ) { mode, autoHide, interactive, network ->
                if (mode != 0 && interactive && network != null) autoHide else null
            }
            .distinctUntilChanged()
            .transformLatest<Boolean?, CharSequence?> { autoHide ->
                emit(if (autoHide == false) formatSpeed(0.0) else null)
                if (autoHide == null) return@transformLatest

                var rx = TrafficStats.getTotalRxBytes()
                var tx = TrafficStats.getTotalTxBytes()
                var time = SystemClock.elapsedRealtime()
                while (true) {
                    delay(1500)
                    val nextRx = TrafficStats.getTotalRxBytes()
                    val nextTx = TrafficStats.getTotalTxBytes()
                    val now = SystemClock.elapsedRealtime()
                    val bytes = maxOf(0L, nextRx - rx, nextTx - tx)
                    val rate = bytes * 1000.0 / (now - time).coerceAtLeast(1)
                    rx = nextRx
                    tx = nextTx
                    time = now
                    emit(if (autoHide && rate < KB) null else formatSpeed(rate))
                }
            }
            .stateIn(backgroundScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

    override val initializer = ModernStatusBarViewCreator { context ->
        val view = ModernStatusBarView(context, null)
        val label = createNetworkTrafficLabel(context)
        val width = context.resources.getDimensionPixelSize(R.dimen.network_traffic_width)
        view.addView(label, FrameLayout.LayoutParams(width, MATCH_PARENT))
        view.visibility = View.GONE
        view.initView(slot) { bind(view, label) }
        view
    }

    private fun bind(view: ModernStatusBarView, label: TextView): ModernStatusBarViewBinding {
        val dot = view.requireViewById<StatusBarIconView>(R.id.status_bar_dot)
        ModernStatusBarViewVisibilityHelper.setVisibilityState(view.visibleState, label, dot)
        var collecting = false
        view.repeatWhenAttached {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                collecting = true
                try {
                    speed.collect {
                        label.text = it
                        view.visibility = if (it == null) View.GONE else View.VISIBLE
                    }
                } finally {
                    collecting = false
                }
            }
        }
        return object : ModernStatusBarViewBinding {
            override fun getShouldIconBeVisible() = view.visibility == View.VISIBLE

            override fun onVisibilityStateChanged(state: Int) {
                ModernStatusBarViewVisibilityHelper.setVisibilityState(state, label, dot)
            }

            override fun onIconTintChanged(newTint: Int, contrastTint: Int) {
                label.setTextColor(newTint)
            }

            override fun onDecorTintChanged(newTint: Int) {
                dot.setDecorColor(newTint)
            }

            override fun isCollecting() = collecting
        }
    }

    private fun formatSpeed(bytesPerSecond: Double): CharSequence {
        val (value, unit) =
            when {
                bytesPerSecond >= 1000 * MB -> bytesPerSecond / GB to "GB/S"
                bytesPerSecond >= 1000 * KB -> bytesPerSecond / MB to "MB/S"
                else -> bytesPerSecond / KB to "KB/S"
            }
        val pattern = when {
            value >= 100 -> "0"
            value >= 10 -> "0.0"
            else -> "0.00"
        }
        val number = DecimalFormat(pattern).format(value)
        // At their natural height the two lines overflow the icon slot and the unit is clipped.
        val lineHeight = resources.getDimensionPixelSize(R.dimen.status_bar_icon_size_sp) / 2
        return SpannableStringBuilder()
            .append(number, RelativeSizeSpan(0.70f), SPAN_EXCLUSIVE_EXCLUSIVE)
            .append('\n')
            .append(unit, RelativeSizeSpan(0.60f), SPAN_EXCLUSIVE_EXCLUSIVE)
            .apply {
                setSpan(LineHeightSpan.Standard(lineHeight), 0, length, SPAN_INCLUSIVE_INCLUSIVE)
            }
    }

    private companion object {
        const val KB = 1024
        const val MB = KB * 1024
        const val GB = MB * 1024
    }
}

internal fun createNetworkTrafficLabel(context: Context) =
    TextView(context).apply {
        setTextAppearance(R.style.TextAppearance_QS_Status)
        gravity = Gravity.CENTER
        includeFontPadding = false
        maxLines = 2
        setPadding(2, 0, 2, 0)
    }
