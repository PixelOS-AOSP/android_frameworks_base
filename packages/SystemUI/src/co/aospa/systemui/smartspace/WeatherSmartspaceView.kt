/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Parcelable
import android.util.AttributeSet
import android.widget.LinearLayout
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import com.android.systemui.plugins.FalsingManager
import kotlin.math.floor

class WeatherSmartspaceView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    LinearLayout(context, attrs, defStyleAttr),
    BcSmartspaceDataPlugin.SmartspaceTargetListener,
    BcSmartspaceDataPlugin.SmartspaceView {

    private val iconSize: Int
    private val iconDrawable: DoubleShadowIconDrawable
    private val removeTextDescent: Boolean
    private val textDescentExtraPadding: Int

    private lateinit var textView: DoubleShadowTextView
    private var dataProvider: BcSmartspaceDataPlugin? = null
    private var uiSurface: String? = null
    private var primaryTextColor = 0
    private var dozeAmount = 0f

    var onClickListener: OnClickListener? = null
        private set

    init {
        context.theme.applyStyle(R.style.Smartspace, false)
        val a = context.theme.obtainStyledAttributes(attrs, R.styleable.WeatherSmartspaceView, 0, 0)
        try {
            iconSize =
                a.getDimensionPixelSize(
                    R.styleable.WeatherSmartspaceView_drawableIconSize,
                    resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size),
                )
            val iconInset =
                a.getDimensionPixelSize(
                    R.styleable.WeatherSmartspaceView_drawableIconInsetSize,
                    resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_inset),
                )
            removeTextDescent =
                a.getBoolean(R.styleable.WeatherSmartspaceView_removeTextDescent, false)
            textDescentExtraPadding =
                a.getDimensionPixelSize(
                    R.styleable.WeatherSmartspaceView_textDescentExtraPadding,
                    0,
                )
            iconDrawable = DoubleShadowIconDrawable(iconSize, iconInset, context)
        } finally {
            a.recycle()
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        textView = requireViewById(R.id.weather_text_view)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        dataProvider?.registerListener(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        dataProvider?.unregisterListener(this)
    }

    override fun onSmartspaceTargetsUpdated(targets: List<Parcelable>) {
        if (targets.size > 1) return
        val isDream = uiSurface == BcSmartspaceDataPlugin.UI_SURFACE_DREAM
        if (targets.isEmpty()) {
            if (!isDream) BcSmartspaceTemplateDataUtils.updateVisibility(textView, GONE)
            return
        }
        BcSmartspaceTemplateDataUtils.updateVisibility(textView, VISIBLE)
        val target = targets[0] as SmartspaceTarget
        if (target.featureType != SmartspaceTarget.FEATURE_WEATHER) return
        val notifier = dataProvider?.eventNotifier
        val templateData = target.templateData
        if (BcSmartspaceTemplateDataUtils.containsValidTemplateType(templateData)) {
            val item = templateData?.subtitleItem ?: return
            val text = item.text
            BcSmartspaceTemplateDataUtils.setText(textView, text)
            textView.setCompoundDrawablesRelative(null, null, null, null)
            val icon = item.icon
            if (icon != null) {
                iconDrawable.setIcon(
                    BcSmartSpaceUtil.getIconDrawableWithCustomSize(icon.icon, context, iconSize)
                )
                textView.setCompoundDrawablesRelative(iconDrawable, null, null, null)
            }
            ContentDescriptionUtil.setFormattedContentDescription(
                textView,
                if (BcSmartspaceTemplateDataUtils.isEmpty(text)) "" else text?.text,
                icon?.contentDescription ?: "",
            )
            val tapAction = item.tapAction
            if (tapAction != null && !isDream) {
                BcSmartSpaceUtil.setOnClickListener(this, target, tapAction, notifier, TAG)
            }
        } else {
            val headerAction = target.headerAction ?: return
            val title = headerAction.title
            textView.text = title.toString()
            iconDrawable.setIcon(
                BcSmartSpaceUtil.getIconDrawableWithCustomSize(headerAction.icon, context, iconSize)
            )
            textView.setCompoundDrawablesRelative(iconDrawable, null, null, null)
            ContentDescriptionUtil.setFormattedContentDescription(
                textView,
                title,
                headerAction.contentDescription,
            )
            if (!isDream) {
                BcSmartSpaceUtil.setOnClickListener(this, target, headerAction, notifier, TAG)
            }
        }
        if (removeTextDescent) {
            textView.setPaddingRelative(
                0,
                0,
                0,
                textDescentExtraPadding - floor(textView.paint.fontMetrics.descent).toInt(),
            )
        }
    }

    override fun registerDataProvider(plugin: BcSmartspaceDataPlugin) {
        dataProvider?.unregisterListener(this)
        dataProvider = plugin
        if (isAttachedToWindow) plugin.registerListener(this)
    }

    override fun setUiSurface(uiSurface: String) {
        check(!isAttachedToWindow) { "Must call before attaching view to window." }
        this.uiSurface = uiSurface
    }

    override fun setBgHandler(bgHandler: Handler) {}

    override fun setFalsingManager(falsingManager: FalsingManager) {
        BcSmartSpaceUtil.falsingManager = falsingManager
    }

    override fun setPrimaryTextColor(color: Int) {
        primaryTextColor = color
        textView.setTextColor(ColorUtils.blendARGB(color, Color.WHITE, dozeAmount))
    }

    override fun setDozeAmount(amount: Float) {
        dozeAmount = amount
        textView.setTextColor(ColorUtils.blendARGB(primaryTextColor, Color.WHITE, amount))
    }

    override fun setOnClickListener(l: OnClickListener?) {
        super.setOnClickListener(l)
        onClickListener = l
    }

    private companion object {
        const val TAG = "WeatherSmartspaceView"
    }
}
