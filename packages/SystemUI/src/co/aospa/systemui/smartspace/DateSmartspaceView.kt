/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceAction
import android.app.smartspace.SmartspaceTarget
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Handler
import android.provider.AlarmClock
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.LinearLayout
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.plugins.FalsingManager

class DateSmartspaceView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    LinearLayout(context, attrs, defStyleAttr), BcSmartspaceDataPlugin.SmartspaceView {

    private val dateTarget =
        SmartspaceTarget.Builder(DATE_TARGET_ID, ComponentName(context, javaClass), context.user)
            .setFeatureType(SmartspaceTarget.FEATURE_WEATHER)
            .build()
    private val dateAction =
        SmartspaceAction.Builder("dateId", "Date")
            .setIntent(BcSmartSpaceUtil.getOpenCalendarIntent())
            .build()
    private val alarmTarget =
        SmartspaceTarget.Builder(ALARM_TARGET_ID, ComponentName(context, javaClass), context.user)
            .setFeatureType(SmartspaceTarget.FEATURE_UPCOMING_ALARM)
            .build()
    private val nextAlarmIconDrawable: DoubleShadowIconDrawable
    private val dndIconDrawable: DoubleShadowIconDrawable

    private lateinit var dateView: IcuDateTextView
    private lateinit var nextAlarmTextView: DoubleShadowTextView
    private lateinit var dndImageView: ImageView

    private var dataProvider: BcSmartspaceDataPlugin? = null
    private var primaryTextColor = 0
    private var currentTextColor = 0
    private var dozeAmount = 0f

    init {
        context.theme.applyStyle(R.style.Smartspace, false)
        nextAlarmIconDrawable = DoubleShadowIconDrawable(context)
        dndIconDrawable = DoubleShadowIconDrawable(context)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        dateView = requireViewById(R.id.date)
        nextAlarmTextView = requireViewById(R.id.alarm_text_view)
        dndImageView = requireViewById(R.id.dnd_icon)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        BcSmartSpaceUtil.setOnClickListener(
            dateView,
            dateTarget,
            dateAction,
            dataProvider?.eventNotifier,
            TAG,
        )
    }

    override fun registerDataProvider(plugin: BcSmartspaceDataPlugin) {
        dataProvider = plugin
    }

    override fun setUiSurface(uiSurface: String) {
        check(!isAttachedToWindow) { "Must call before attaching view to window." }
        if (uiSurface == BcSmartspaceDataPlugin.UI_SURFACE_LOCK_SCREEN_AOD) {
            dateView.updatesOnAod = true
        }
    }

    override fun setBgHandler(bgHandler: Handler) {
        dateView.bgHandler = bgHandler
    }

    override fun setTimeChangedDelegate(delegate: BcSmartspaceDataPlugin.TimeChangedDelegate) {
        dateView.timeChangedDelegate = delegate
    }

    override fun setScreenOn(screenOn: Boolean) {
        dateView.setScreenOn(screenOn)
    }

    override fun setFalsingManager(falsingManager: FalsingManager) {
        BcSmartSpaceUtil.falsingManager = falsingManager
    }

    override fun setPrimaryTextColor(color: Int) {
        primaryTextColor = color
        updateTextColor()
    }

    override fun setDozeAmount(amount: Float) {
        dozeAmount = amount
        updateTextColor()
    }

    override fun setDnd(image: Drawable?, description: String?) {
        if (image == null) {
            BcSmartspaceTemplateDataUtils.updateVisibility(dndImageView, GONE)
        } else {
            dndIconDrawable.setIcon(image.mutate())
            dndImageView.setImageDrawable(dndIconDrawable)
            dndImageView.contentDescription = description
            BcSmartspaceTemplateDataUtils.updateVisibility(dndImageView, VISIBLE)
        }
        updateColorForExtras()
    }

    override fun setNextAlarm(image: Drawable?, description: String?) {
        if (image == null) {
            BcSmartspaceTemplateDataUtils.updateVisibility(nextAlarmTextView, GONE)
        } else {
            val icon = image.mutate()
            nextAlarmTextView.contentDescription =
                context.getString(R.string.accessibility_next_alarm, description)
            nextAlarmTextView.text = description
            val size = resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size)
            icon.setBounds(0, 0, size, size)
            nextAlarmIconDrawable.setIcon(icon)
            nextAlarmTextView.setCompoundDrawablesRelative(nextAlarmIconDrawable, null, null, null)
            BcSmartspaceTemplateDataUtils.updateVisibility(nextAlarmTextView, VISIBLE)
            BcSmartSpaceUtil.setOnClickListener(
                nextAlarmTextView,
                alarmTarget,
                SHOW_ALARMS_ACTION,
                dataProvider?.eventNotifier,
                TAG,
            )
        }
        updateColorForExtras()
    }

    override fun setOrientation(orientation: Int) {
        super.setOrientation(orientation)
        if (!::dateView.isInitialized) return
        val weatherView = findViewById<WeatherSmartspaceView>(R.id.weather_smartspace_view)
        if (orientation == VERTICAL && weatherView != null) {
            dateView.setOnClickListener(null)
            dateView.isClickable = false
            isClickable = true
            isFocusable = true
            setOnClickListener(weatherView.onClickListener)
            return
        }
        BcSmartSpaceUtil.setOnClickListener(
            dateView,
            dateTarget,
            dateAction,
            dataProvider?.eventNotifier,
            TAG,
        )
        isClickable = false
        isFocusable = false
        setOnClickListener(null)
    }

    private fun updateTextColor() {
        currentTextColor = ColorUtils.blendARGB(primaryTextColor, Color.WHITE, dozeAmount)
        dateView.setTextColor(currentTextColor)
        updateColorForExtras()
    }

    private fun updateColorForExtras() {
        if (::nextAlarmTextView.isInitialized) {
            nextAlarmTextView.setTextColor(currentTextColor)
            nextAlarmIconDrawable.setTint(currentTextColor)
        }
        if (::dndImageView.isInitialized) {
            dndImageView.drawable?.let {
                it.setTint(currentTextColor)
                dndImageView.invalidate()
            }
        }
    }

    companion object {
        private const val TAG = "DateSmartspaceView"
        const val DATE_TARGET_ID = "date_card_794317_92634"
        private const val ALARM_TARGET_ID = "upcoming_alarm_card_94510_12684"

        private val SHOW_ALARMS_ACTION =
            SmartspaceAction.Builder("nextAlarmId", "Next alarm")
                .setIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                .build()
    }
}
