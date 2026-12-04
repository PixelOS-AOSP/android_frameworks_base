/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.BaseTemplateData
import android.app.smartspace.uitemplatedata.TapAction
import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.util.AttributeSet
import android.view.TouchDelegate
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.constraintlayout.widget.ConstraintLayout
import co.aospa.systemui.smartspace.BcSmartSpaceUtil
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import co.aospa.systemui.smartspace.ContentDescriptionUtil
import co.aospa.systemui.smartspace.DoubleShadowIconDrawable
import co.aospa.systemui.smartspace.DoubleShadowTextView
import co.aospa.systemui.smartspace.IcuDateTextView
import co.aospa.systemui.smartspace.SmartspaceCard
import co.aospa.systemui.smartspace.TouchDelegateComposite
import com.android.app.animation.Interpolators
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import java.util.UUID

class BaseTemplateCard @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    ConstraintLayout(context, attrs), SmartspaceCard {

    var secondaryCard: BcSmartspaceCardSecondary? = null
    var secondaryCardPane: ViewGroup? = null
        private set

    var dateView: IcuDateTextView? = null
        private set

    var bgHandler: Handler? = null
        set(value) {
            field = value
            if (value != null) dateView?.bgHandler = value
        }

    private var textGroup: ViewGroup? = null
    private var titleTextView: DoubleShadowTextView? = null
    private var subtitleGroup: ViewGroup? = null
    private var subtitleTextView: DoubleShadowTextView? = null
    private var subtitleSupplementalView: DoubleShadowTextView? = null
    private var extrasGroup: ViewGroup? = null
    private var supplementalLineTextView: DoubleShadowTextView? = null
    private val subtitleHitRect = Rect()
    private val subtitleSupplementalHitRect = Rect()
    private val touchDelegateComposite = TouchDelegateComposite(this)

    private var target: SmartspaceTarget? = null
    private var templateData: BaseTemplateData? = null
    private var iconTintColor =
        BcSmartSpaceUtil.getAttrColor(context, android.R.attr.textColorPrimary)
    private var dozeAmount = 0f
    private var shouldShowPageIndicator = false
    private var validSecondaryCard = false
    private var touchDelegateIsDirty = false

    override val view: View
        get() = this

    init {
        context.theme.applyStyle(R.style.Smartspace, false)
        defaultFocusHighlightEnabled = false
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        setPaddingRelative(
            resources.getDimensionPixelSize(R.dimen.non_remoteviews_card_padding_start),
            paddingTop,
            paddingEnd,
            paddingBottom,
        )
        textGroup = findViewById(R.id.text_group)
        secondaryCardPane = findViewById(R.id.secondary_card_group)
        dateView = findViewById(R.id.date)
        titleTextView = findViewById(R.id.title_text)
        subtitleGroup = findViewById(R.id.smartspace_subtitle_group)
        subtitleTextView = findViewById(R.id.subtitle_text)
        subtitleSupplementalView = findViewById(R.id.base_action_icon_subtitle)
        extrasGroup = findViewById(R.id.smartspace_extras_group)
        if (subtitleTextView != null || subtitleSupplementalView != null) {
            touchDelegate = touchDelegateComposite
        }
        supplementalLineTextView = extrasGroup?.findViewById(R.id.supplemental_line_text)
    }

    override fun bindData(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        usePageIndicatorUi: Boolean,
    ) {
        setOnClickListener(null)
        isClickable = false
        dateView?.let {
            it.setOnClickListener(null)
            it.isClickable = false
        }
        resetTextView(titleTextView)
        resetTextView(subtitleTextView)
        resetTextView(subtitleSupplementalView)
        resetTextView(supplementalLineTextView)

        this.target = target
        val data = target.templateData
        templateData = data
        shouldShowPageIndicator = usePageIndicatorUi
        validSecondaryCard = false
        textGroup?.translationX = 0f
        if (data == null) return

        secondaryCard?.let {
            it.reset(target.smartspaceTargetId)
            validSecondaryCard = it.setSmartspaceActions(target, notifier)
        }
        BcSmartspaceTemplateDataUtils.updateVisibility(
            secondaryCardPane,
            if (dozeAmount == 1f || !validSecondaryCard) GONE else VISIBLE,
        )

        val primaryItem = data.primaryItem
        val date = dateView
        if (date != null) {
            val tapAction =
                TapAction.Builder(
                        primaryItem?.tapAction?.id?.toString() ?: UUID.randomUUID().toString()
                    )
                    .setIntent(BcSmartSpaceUtil.getOpenCalendarIntent())
                    .build()
            BcSmartSpaceUtil.setOnClickListener(this, target, tapAction, notifier, TAG)
            BcSmartSpaceUtil.setOnClickListener(date, target, tapAction, notifier, TAG)
        }

        setUpTextView(titleTextView, primaryItem, notifier, date == null)
        setUpTextView(subtitleTextView, data.subtitleItem, notifier, true)
        setUpTextView(subtitleSupplementalView, data.subtitleSupplementalItem, notifier, true)
        setUpTextView(supplementalLineTextView, data.supplementalLineItem, notifier, true)

        if (extrasGroup != null) {
            val line = supplementalLineTextView
            if (
                line == null ||
                    line.visibility != VISIBLE ||
                    (shouldShowPageIndicator && date == null)
            ) {
                BcSmartspaceTemplateDataUtils.updateVisibility(extrasGroup, GONE)
            } else {
                BcSmartspaceTemplateDataUtils.updateVisibility(extrasGroup, VISIBLE)
                updateZenColors()
            }
        }
        BcSmartspaceTemplateDataUtils.updateVisibility(
            subtitleGroup,
            if (subtitleTextView.isNotGone() || subtitleSupplementalView.isNotGone()) VISIBLE
            else GONE,
        )
        if (
            target.featureType == SmartspaceTarget.FEATURE_WEATHER &&
                subtitleSupplementalView?.visibility == VISIBLE
        ) {
            subtitleTextView?.ellipsize = null
        }

        val primaryTap = primaryItem?.tapAction
        if (date == null && primaryTap != null) {
            BcSmartSpaceUtil.setOnClickListener(this, target, primaryTap, notifier, TAG)
            val subtitleTap = data.subtitleItem?.tapAction
            if (
                titleTextView?.visibility == VISIBLE &&
                    subtitleTextView?.visibility == VISIBLE &&
                    subtitleTap != null &&
                    sameTarget(primaryTap, subtitleTap)
            ) {
                titleTextView?.let {
                    it.setOnClickListener(null)
                    it.isClickable = false
                }
                subtitleTextView?.let {
                    it.setOnClickListener(null)
                    it.isClickable = false
                }
            }
        }

        val pane = secondaryCardPane ?: return
        val lp = pane.layoutParams as LayoutParams
        lp.matchConstraintMaxWidth = width / 2
        pane.layoutParams = lp
        touchDelegateIsDirty = true
    }

    override fun createAccessibilityNodeInfo(): AccessibilityNodeInfo =
        super.createAccessibilityNodeInfo().apply {
            extras.putCharSequence("AccessibilityNodeInfo.roleDescription", " ")
        }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!changed && !touchDelegateIsDirty) return
        touchDelegateIsDirty = false
        val composite = touchDelegate as? TouchDelegateComposite ?: return
        composite.delegates.clear()
        val group = subtitleGroup ?: return
        if (group.visibility != VISIBLE) return
        val subtitle = subtitleTextView
        val supplemental = subtitleSupplementalView
        val subtitleClickable =
            subtitle != null && subtitle.visibility == VISIBLE && subtitle.hasOnClickListeners()
        val supplementalClickable =
            supplemental != null &&
                supplemental.visibility == VISIBLE &&
                supplemental.hasOnClickListeners()
        if (!subtitleClickable && !supplementalClickable) return
        val inset =
            (resources.getDimensionPixelSize(R.dimen.subtitle_hit_rect_height) - group.height) / 2
        if (inset <= 0 && group.bottom == height) return
        if (subtitleClickable) {
            composite.delegates.add(expandedDelegate(group, subtitle!!, subtitleHitRect, inset))
        }
        if (supplementalClickable) {
            composite.delegates.add(
                expandedDelegate(group, supplemental!!, subtitleSupplementalHitRect, inset)
            )
        }
    }

    private fun expandedDelegate(
        group: ViewGroup,
        view: View,
        rect: Rect,
        inset: Int,
    ): TouchDelegate {
        view.getHitRect(rect)
        offsetDescendantRectToMyCoords(group, rect)
        if (inset > 0) rect.top -= inset
        rect.bottom = bottom
        return TouchDelegate(rect, view)
    }

    override fun setDozeAmount(amount: Float) {
        dozeAmount = amount
        target?.baseAction?.extras?.let { extras ->
            if (extras.getBoolean("hide_title_on_aod")) titleTextView?.alpha = 1f - amount
            if (extras.getBoolean("hide_subtitle_on_aod")) subtitleTextView?.alpha = 1f - amount
        }
        val group = textGroup ?: return
        BcSmartspaceTemplateDataUtils.updateVisibility(
            secondaryCardPane,
            if (dozeAmount == 1f || !validSecondaryCard) GONE else VISIBLE,
        )
        val pane = secondaryCardPane
        if (pane == null || pane.visibility == GONE) {
            group.translationX = 0f
            return
        }
        group.translationX =
            Interpolators.EMPHASIZED.getInterpolation(dozeAmount) *
                pane.width *
                (if (isLayoutRtl) 1 else -1)
        pane.alpha = ((1f - dozeAmount) * 9f - 6f).coerceIn(0f, 1f)
    }

    override fun setPrimaryTextColor(color: Int) {
        iconTintColor = color
        val data = templateData
        titleTextView?.let {
            it.setTextColor(color)
            if (data != null) updateTextViewIconTint(it, shouldTint(data.primaryItem))
        }
        dateView?.setTextColor(color)
        subtitleTextView?.let {
            it.setTextColor(color)
            if (data != null) updateTextViewIconTint(it, shouldTint(data.subtitleItem))
        }
        subtitleSupplementalView?.let {
            it.setTextColor(color)
            if (data != null) updateTextViewIconTint(it, shouldTint(data.subtitleSupplementalItem))
        }
        updateZenColors()
    }

    override fun setScreenOn(screenOn: Boolean) {
        dateView?.setScreenOn(screenOn)
    }

    private fun resetTextView(view: DoubleShadowTextView?) {
        view ?: return
        view.setCompoundDrawablesRelative(null, null, null, null)
        view.setOnClickListener(null)
        view.isClickable = false
        view.contentDescription = null
        view.text = null
        view.translationX = 0f
    }

    private fun setUpTextView(
        view: DoubleShadowTextView?,
        item: BaseTemplateData.SubItemInfo?,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        offsetForIcon: Boolean,
    ) {
        view ?: return
        resetTextView(view)
        if (item == null) {
            BcSmartspaceTemplateDataUtils.updateVisibility(view, GONE)
            return
        }
        val text = item.text
        BcSmartspaceTemplateDataUtils.setText(view, text)
        if (!BcSmartspaceTemplateDataUtils.isEmpty(text)) view.setTextColor(iconTintColor)
        val icon = item.icon
        if (icon != null) {
            val drawable = DoubleShadowIconDrawable(context)
            drawable.setIcon(
                BcSmartSpaceUtil.getIconDrawableWithCustomSize(
                    icon.icon,
                    context,
                    resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size),
                )
            )
            view.setCompoundDrawablesRelative(drawable, null, null, null)
            ContentDescriptionUtil.setFormattedContentDescription(
                view,
                if (BcSmartspaceTemplateDataUtils.isEmpty(text)) "" else text?.text,
                icon.contentDescription,
            )
            updateTextViewIconTint(view, icon.shouldTint())
            if (offsetForIcon) {
                BcSmartspaceTemplateDataUtils.offsetTextViewForIcon(view, drawable, isLayoutRtl)
            }
        }
        BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
        val tapAction = item.tapAction
        if (tapAction != null) {
            BcSmartSpaceUtil.setOnClickListener(view, target!!, tapAction, notifier, TAG)
        }
    }

    private fun updateTextViewIconTint(view: DoubleShadowTextView, tint: Boolean) {
        for (drawable in view.compoundDrawablesRelative) {
            if (drawable == null) continue
            if (tint) drawable.setTint(iconTintColor) else drawable.setTintList(null)
        }
    }

    private fun updateZenColors() {
        val line = supplementalLineTextView ?: return
        line.setTextColor(iconTintColor)
        val data = templateData
        if (BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) {
            updateTextViewIconTint(line, shouldTint(data!!.supplementalLineItem))
        }
    }

    private companion object {
        const val TAG = "SsBaseTemplateCard"

        fun shouldTint(item: BaseTemplateData.SubItemInfo?) = item?.icon?.shouldTint() == true

        fun View?.isNotGone() = this != null && visibility != GONE

        fun sameTarget(a: TapAction, b: TapAction): Boolean {
            val intent = a.intent
            if (intent != null && !intent.filterEquals(b.intent)) return false
            val pendingIntent = a.pendingIntent
            return pendingIntent == null || pendingIntent == b.pendingIntent
        }
    }
}
