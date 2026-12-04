/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.SmartspaceTargetEvent
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.Parcelable
import android.provider.Settings
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.viewpager2.widget.ViewPager2
import com.android.systemui.res.R
import com.android.systemui.customization.clocks.R as clocksR
import com.android.systemui.plugins.BcSmartspaceConfigPlugin
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.plugins.FalsingManager
import kotlin.math.hypot
import kotlin.math.roundToInt

class BcSmartspaceView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs),
    BcSmartspaceDataPlugin.SmartspaceTargetListener,
    BcSmartspaceDataPlugin.SmartspaceView {

    private lateinit var viewPager2: ViewPager2
    private lateinit var adapter: CardRecyclerViewAdapter
    private var pagerDots: PagerDots? = null

    private var dataProvider: BcSmartspaceDataPlugin? = null
    private var bgHandler: Handler? = null
    private val lastReceivedTargets = HashSet<String>()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var hasPostedLongPress = false
    private var hasPerformedLongPress = false
    private var cardPosition = 0
    private var previousDozeAmount = 0f
    private var splitShadeEnabled = false
    private var isBackgroundEnabled = false

    var scrollState = ViewPager2.SCROLL_STATE_IDLE
        private set

    private val backgroundToggleObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onBackgroundToggled()
            }
        }

    private val longPressCallback = Runnable {
        hasPerformedLongPress = true
        if (viewPager2.performLongClick()) {
            viewPager2.isPressed = false
            parent.requestDisallowInterceptTouchEvent(true)
        }
    }

    private val pageChangeCallback =
        object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrollStateChanged(state: Int) {
                scrollState = state
            }

            override fun onPageScrolled(position: Int, offset: Float, offsetPixels: Int) {
                pagerDots?.setPageOffset(position, offset)
            }

            override fun onPageSelected(position: Int) {
                pagerDots?.setPageOffset(position, 0f)
                val previous = adapter.getTargetAtPosition(cardPosition)
                cardPosition = position
                val current = adapter.getTargetAtPosition(position)
                val notifier = dataProvider?.eventNotifier ?: return
                previous?.let {
                    notifier.notifySmartspaceEvent(
                        buildEvent(SmartspaceTargetEvent.EVENT_TARGET_HIDDEN, it)
                    )
                }
                current?.let {
                    notifier.notifySmartspaceEvent(
                        buildEvent(SmartspaceTargetEvent.EVENT_TARGET_SHOWN, it)
                    )
                }
            }
        }

    init {
        context.theme.applyStyle(R.style.DefaultSmartspaceView, false)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        viewPager2 = requireViewById(R.id.smartspace_card_pager)
        viewPager2.setPageTransformer { _, _ -> }
        adapter = CardRecyclerViewAdapter(this)
        pagerDots = findViewById<View>(R.id.smartspace_page_indicator) as? PagerDots
        pagerDots?.let {
            it.setPaddingRelative(
                resources.getDimensionPixelSize(R.dimen.non_remoteviews_card_padding_start),
                it.paddingTop,
                it.paddingEnd,
                it.paddingBottom,
            )
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewPager2.adapter = adapter
        viewPager2.registerOnPageChangeCallback(pageChangeCallback)
        pagerDots?.setNumPages(adapter.smartspaceTargets.size, isLayoutRtl)
        runInBackground {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(SMARTSPACE_BACKGROUND_SETTING),
                false,
                backgroundToggleObserver,
            )
        }
        onBackgroundToggled()
        dataProvider?.let { registerDataProvider(it) }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        runInBackground {
            context.contentResolver.unregisterContentObserver(backgroundToggleObserver)
        }
        viewPager2.unregisterOnPageChangeCallback(pageChangeCallback)
        dataProvider?.unregisterListener(this)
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

    private fun onBackgroundToggled() {
        val enabled =
            Settings.Secure.getIntForUser(
                context.contentResolver,
                SMARTSPACE_BACKGROUND_SETTING,
                0,
                context.userId,
            ) == 1
        if (isBackgroundEnabled == enabled) return
        isBackgroundEnabled = enabled
        adapter.onBackgroundToggled(enabled)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val fullHeight = resources.getDimensionPixelSize(clocksR.dimen.enhanced_smartspace_height)
        if (height <= 0 || height >= fullHeight) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            scaleX = 1f
            scaleY = 1f
            resetPivot()
            return
        }
        val scale = height.toFloat() / fullHeight
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(
                (MeasureSpec.getSize(widthMeasureSpec) / scale).roundToInt(),
                MeasureSpec.EXACTLY,
            ),
            MeasureSpec.makeMeasureSpec(fullHeight, MeasureSpec.EXACTLY),
        )
        scaleX = scale
        scaleY = scale
        pivotX = 0f
        pivotY = fullHeight / 2f
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        handleTouchOverride(ev) { viewPager2.onInterceptTouchEvent(it) }
        return super.onInterceptTouchEvent(ev) || hasPerformedLongPress
    }

    override fun onTouchEvent(event: MotionEvent): Boolean =
        handleTouchOverride(event) { viewPager2.onTouchEvent(it) }

    private inline fun handleTouchOverride(
        ev: MotionEvent,
        handler: (MotionEvent) -> Boolean,
    ): Boolean {
        when (ev.action) {
            MotionEvent.ACTION_DOWN -> {
                initialTouchX = ev.x
                initialTouchY = ev.y
                hasPerformedLongPress = false
                if (viewPager2.isLongClickable) {
                    cancelScheduledLongPress()
                    hasPostedLongPress = true
                    viewPager2.postDelayed(
                        longPressCallback,
                        ViewConfiguration.getLongPressTimeout().toLong(),
                    )
                }
            }
            MotionEvent.ACTION_MOVE ->
                if (hypot(ev.x - initialTouchX, ev.y - initialTouchY) > touchSlop) {
                    cancelScheduledLongPress()
                }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> cancelScheduledLongPress()
        }
        if (hasPerformedLongPress) {
            cancelScheduledLongPress()
            return true
        }
        if (!handler(ev)) return false
        cancelScheduledLongPress()
        return true
    }

    private fun cancelScheduledLongPress() {
        if (hasPostedLongPress) {
            hasPostedLongPress = false
            viewPager2.removeCallbacks(longPressCallback)
        }
    }

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (disallowIntercept) cancelScheduledLongPress()
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun setOnLongClickListener(l: OnLongClickListener?) {
        viewPager2.setOnLongClickListener(l)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        dataProvider
            ?.eventNotifier
            ?.notifySmartspaceEvent(
                SmartspaceTargetEvent.Builder(
                        if (isVisible) SmartspaceTargetEvent.EVENT_UI_SURFACE_SHOWN
                        else SmartspaceTargetEvent.EVENT_UI_SURFACE_HIDDEN
                    )
                    .build()
            )
    }

    override fun onSmartspaceTargetsUpdated(targets: List<Parcelable>) {
        val isRtl = isLayoutRtl
        adapter.setTargets(targets) {
            val size = adapter.smartspaceTargets.size
            pagerDots?.setNumPages(size, isRtl)
            val notifier = dataProvider?.eventNotifier
            for (i in 0 until size) {
                val target = adapter.getTargetAtPosition(i) ?: continue
                if (target.smartspaceTargetId !in lastReceivedTargets) {
                    notifier?.notifySmartspaceEvent(buildEvent(EVENT_TARGET_RECEIVED, target))
                }
            }
            lastReceivedTargets.clear()
            adapter.smartspaceTargets.mapTo(lastReceivedTargets) { it.smartspaceTargetId }
        }
    }

    override fun registerDataProvider(plugin: BcSmartspaceDataPlugin) {
        dataProvider?.unregisterListener(this)
        dataProvider = plugin
        plugin.registerListener(this)
        adapter.dataProvider = plugin
    }

    override fun registerConfigProvider(configProvider: BcSmartspaceConfigPlugin) {}

    override fun setUiSurface(uiSurface: String) {
        check(!isAttachedToWindow) { "Must call before attaching view to window." }
        if (uiSurface == BcSmartspaceDataPlugin.UI_SURFACE_HOME_SCREEN) {
            context.theme.applyStyle(R.style.LauncherSmartspaceView, true)
        }
        adapter.uiSurface = uiSurface
    }

    override fun setBgHandler(bgHandler: Handler) {
        this.bgHandler = bgHandler
        adapter.bgHandler = bgHandler
    }

    override fun setTimeChangedDelegate(delegate: BcSmartspaceDataPlugin.TimeChangedDelegate) {
        adapter.timeChangedDelegate = delegate
    }

    override fun setFalsingManager(falsingManager: FalsingManager) {
        BcSmartSpaceUtil.falsingManager = falsingManager
    }

    override fun setPrimaryTextColor(color: Int) {
        adapter.updatePrimaryTextColor(color)
        pagerDots?.setPrimaryColor(color)
    }

    override fun setDozeAmount(amount: Float) {
        val previousTargets = adapter.smartspaceTargets
        adapter.setDozeAmount(amount)
        if (adapter.smartspaceTargets.isNotEmpty()) {
            BcSmartspaceTemplateDataUtils.updateVisibility(this, VISIBLE)
        }
        val alpha =
            when {
                !adapter.hasAodLockscreenTransition -> 1f
                amount == previousDozeAmount -> this.alpha
                else -> {
                    val progress = if (previousDozeAmount > amount) 1f - amount else amount
                    if (progress < 0.36f) (0.36f - progress) / 0.36f else (progress - 0.36f) / 0.64f
                }
            }
        this.alpha = alpha
        pagerDots?.let {
            it.setNumPages(adapter.smartspaceTargets.size, isLayoutRtl)
            it.alpha = alpha
            if (it.visibility != GONE) {
                BcSmartspaceTemplateDataUtils.updateVisibility(
                    it,
                    if (amount == 1f) INVISIBLE else VISIBLE,
                )
            }
        }
        previousDozeAmount = amount
        if (
            adapter.hasDifferentTargets &&
                adapter.smartspaceTargets !== previousTargets &&
                adapter.smartspaceTargets.isNotEmpty()
        ) {
            viewPager2.setCurrentItem(0, false)
        }
    }

    override fun setDozing(dozing: Boolean) {
        if (dozing || !splitShadeEnabled) return
        if (adapter.hasAodLockscreenTransition && adapter.currentLockscreenTargets.isEmpty()) {
            BcSmartspaceTemplateDataUtils.updateVisibility(this, GONE)
        }
    }

    override fun setSplitShadeEnabled(enabled: Boolean) {
        splitShadeEnabled = enabled
    }

    override fun setKeyguardBypassEnabled(enabled: Boolean) {
        adapter.updateKeyguardBypassEnabled(enabled)
    }

    override fun setMediaTarget(target: SmartspaceTarget?) {
        adapter.setMediaTarget(target)
    }

    override fun setScreenOn(screenOn: Boolean) {
        adapter.setScreenOn(screenOn)
    }

    override fun setHorizontalPaddings(horizontalPadding: Int) {
        pagerDots?.let {
            it.setPaddingRelative(
                horizontalPadding,
                it.paddingTop,
                horizontalPadding,
                it.paddingBottom,
            )
        }
        adapter.updateHorizontalPadding(horizontalPadding)
    }

    override fun getSelectedPage(): Int = viewPager2.currentItem

    override fun getCurrentCardTopPadding(): Int =
        adapter.getCardAtPosition(viewPager2.currentItem)?.view?.paddingTop ?: 0

    private fun buildEvent(type: Int, target: SmartspaceTarget): SmartspaceTargetEvent =
        SmartspaceTargetEvent.Builder(type)
            .setSmartspaceTarget(target)
            .apply { target.baseAction?.let { setSmartspaceActionId(it.id) } }
            .build()

    private companion object {
        const val TAG = "BcSmartspaceView"
        const val SMARTSPACE_BACKGROUND_SETTING = "smartspace_settings_background"
        const val EVENT_TARGET_RECEIVED = 8
    }
}
