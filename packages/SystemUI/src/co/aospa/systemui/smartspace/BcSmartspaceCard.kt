/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceAction
import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.util.AttributeSet
import android.util.Log
import android.view.TouchDelegate
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.android.app.animation.Interpolators
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import java.util.Locale

class BcSmartspaceCard @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    ConstraintLayout(context, attrs), SmartspaceCard {

    private val iconDrawable: DoubleShadowIconDrawable
    private val baseActionIconDrawable: DoubleShadowIconDrawable
    private var iconTintColor =
        BcSmartSpaceUtil.getAttrColor(context, android.R.attr.textColorPrimary)

    var secondaryCard: BcSmartspaceCardSecondary? = null
    var secondaryCardGroup: ViewGroup? = null
        private set

    private var textGroup: ViewGroup? = null
    private var titleTextView: TextView? = null
    private var subtitleTextView: TextView? = null
    private var baseActionIconSubtitleView: DoubleShadowTextView? = null
    private val baseActionIconSubtitleHitRect = Rect()

    private var target: SmartspaceTarget? = null
    private var dozeAmount = 0f
    private var usePageIndicatorUi = false
    private var validSecondaryCard = false
    private var touchDelegateIsDirty = false

    override val view: View
        get() = this

    init {
        context.theme.applyStyle(R.style.Smartspace, false)
        iconDrawable = DoubleShadowIconDrawable(context)
        baseActionIconDrawable = DoubleShadowIconDrawable(context)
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
        secondaryCardGroup = findViewById(R.id.secondary_card_group)
        titleTextView = findViewById(R.id.title_text)
        subtitleTextView = findViewById(R.id.subtitle_text)
        baseActionIconSubtitleView = findViewById(R.id.base_action_icon_subtitle)
    }

    override fun bindData(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
        usePageIndicatorUi: Boolean,
    ) {
        BcSmartspaceTemplateDataUtils.updateVisibility(secondaryCardGroup, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(baseActionIconSubtitleView, GONE)
        iconDrawable.setIcon(null)
        baseActionIconDrawable.setIcon(null)
        setTitle(null, null, false)
        setSubtitle(null, null, false)
        setBaseActionIconSubtitle(null, null, null)
        updateIconTint()
        setOnClickListener(null)
        listOf(titleTextView, subtitleTextView, baseActionIconSubtitleView).forEach {
            it?.setOnClickListener(null)
            it?.isClickable = false
        }

        this.target = target
        this.usePageIndicatorUi = usePageIndicatorUi
        validSecondaryCard = false
        textGroup?.translationX = 0f

        val headerAction = target.headerAction
        val baseAction = target.baseAction
        if (headerAction != null) {
            secondaryCard?.let {
                it.reset(target.smartspaceTargetId)
                validSecondaryCard = it.setSmartspaceActions(target, notifier)
            }
            secondaryCardGroup?.alpha = 1f
            BcSmartspaceTemplateDataUtils.updateVisibility(
                secondaryCardGroup,
                if (dozeAmount != 1f && validSecondaryCard) VISIBLE else GONE,
            )
            val icon =
                BcSmartSpaceUtil.getIconDrawableWithCustomSize(
                    headerAction.icon,
                    context,
                    resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size),
                )
            val hasIcon = icon != null
            iconDrawable.setIcon(icon)
            val hasTitle =
                target.featureType == SmartspaceTarget.FEATURE_WEATHER ||
                    !TextUtils.isEmpty(headerAction.title)
            val hasSubtitle = !TextUtils.isEmpty(headerAction.subtitle)
            setTitle(
                if (hasTitle) headerAction.title else headerAction.subtitle,
                headerAction.contentDescription,
                hasTitle != hasSubtitle && hasIcon,
            )
            setSubtitle(
                if (hasTitle && hasSubtitle) headerAction.subtitle else null,
                headerAction.contentDescription,
                hasIcon,
            )
        }

        if (baseAction != null) {
            baseActionIconDrawable.setIcon(
                baseAction.icon?.let {
                    BcSmartSpaceUtil.getIconDrawableWithCustomSize(
                        it,
                        context,
                        resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size),
                    )
                }
            )
            setBaseActionIconSubtitle(
                baseAction.subtitle,
                baseAction.contentDescription,
                baseActionIconDrawable,
            )
            BcSmartSpaceUtil.setOnClickListener(
                baseActionIconSubtitleView,
                target,
                baseAction,
                notifier,
                TAG,
            )
        }
        updateIconTint()

        val clickAction: SmartspaceAction? =
            when {
                headerAction.hasIntent() -> headerAction
                baseAction.hasIntent() -> baseAction
                else -> headerAction
            }
        if (clickAction != null) {
            BcSmartSpaceUtil.setOnClickListener(this, target, clickAction, notifier, TAG)
        }

        secondaryCardGroup?.let { group ->
            val lp = group.layoutParams as LayoutParams
            lp.matchConstraintMaxWidth =
                if (
                    BcSmartSpaceUtil.getFeatureType(target) ==
                        BcSmartSpaceUtil.FEATURE_COMBINATION_AT_STORE
                ) {
                    width * 3 / 4
                } else {
                    width / 2
                }
            group.layoutParams = lp
        }
        touchDelegateIsDirty = true
    }

    override fun createAccessibilityNodeInfo(): AccessibilityNodeInfo =
        super.createAccessibilityNodeInfo().apply {
            extras.putCharSequence(ROLE_DESCRIPTION_KEY, " ")
        }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!changed && !touchDelegateIsDirty) return
        touchDelegateIsDirty = false
        touchDelegate = null
        val subtitleView = baseActionIconSubtitleView ?: return
        if (subtitleView.visibility != VISIBLE) return
        val inset =
            (resources.getDimensionPixelSize(R.dimen.subtitle_hit_rect_height) -
                subtitleView.height) / 2
        subtitleView.getHitRect(baseActionIconSubtitleHitRect)
        offsetDescendantRectToMyCoords(subtitleView.parent as View, baseActionIconSubtitleHitRect)
        if (inset > 0 || baseActionIconSubtitleHitRect.bottom != height) {
            if (inset > 0) baseActionIconSubtitleHitRect.top -= inset
            baseActionIconSubtitleHitRect.bottom = height
            touchDelegate = TouchDelegate(baseActionIconSubtitleHitRect, subtitleView)
        }
    }

    override fun setDozeAmount(amount: Float) {
        dozeAmount = amount
        target?.baseAction?.extras?.let { extras ->
            if (extras.getBoolean("hide_title_on_aod")) titleTextView?.alpha = 1f - amount
            if (extras.getBoolean("hide_subtitle_on_aod")) subtitleTextView?.alpha = 1f - amount
        }
        val group = textGroup ?: return
        BcSmartspaceTemplateDataUtils.updateVisibility(
            secondaryCardGroup,
            if (dozeAmount == 1f || !validSecondaryCard) GONE else VISIBLE,
        )
        if (target?.featureType == SmartspaceTarget.FEATURE_DOORBELL) return
        val secondary = secondaryCardGroup
        if (secondary == null || secondary.visibility == GONE) {
            group.translationX = 0f
            return
        }
        group.translationX =
            Interpolators.EMPHASIZED.getInterpolation(dozeAmount) *
                secondary.width *
                (if (isLayoutRtl) 1 else -1)
        secondary.alpha = ((1f - dozeAmount) * 9f - 6f).coerceIn(0f, 1f)
    }

    override fun setPrimaryTextColor(color: Int) {
        titleTextView?.setTextColor(color)
        subtitleTextView?.setTextColor(color)
        baseActionIconSubtitleView?.setTextColor(color)
        secondaryCard?.setTextColor(color)
        iconTintColor = color
        updateIconTint()
    }

    override fun setScreenOn(screenOn: Boolean) {}

    private fun setBaseActionIconSubtitle(
        text: CharSequence?,
        contentDescription: CharSequence?,
        icon: Drawable?,
    ) {
        val view = baseActionIconSubtitleView ?: return
        if (TextUtils.isEmpty(text)) {
            BcSmartspaceTemplateDataUtils.updateVisibility(view, GONE)
            return
        }
        BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
        view.text = text
        view.setCompoundDrawablesRelative(icon, null, null, null)
        ContentDescriptionUtil.setFormattedContentDescription(view, text, contentDescription)
    }

    private fun setSubtitle(
        text: CharSequence?,
        contentDescription: CharSequence?,
        hasIcon: Boolean,
    ) {
        val view = subtitleTextView ?: return
        view.text = text
        view.setCompoundDrawablesRelative(
            if (!TextUtils.isEmpty(text) && hasIcon) iconDrawable else null,
            null,
            null,
            null,
        )
        view.maxLines =
            if (target?.featureType == SmartspaceTarget.FEATURE_TIPS && !usePageIndicatorUi) 2
            else 1
        ContentDescriptionUtil.setFormattedContentDescription(view, text, contentDescription)
        BcSmartspaceTemplateDataUtils.offsetTextViewForIcon(
            view,
            if (hasIcon) iconDrawable else null,
            isLayoutRtl,
        )
    }

    private fun setTitle(text: CharSequence?, contentDescription: CharSequence?, hasIcon: Boolean) {
        val view = titleTextView ?: return
        view.text = text
        val extras = target?.headerAction?.extras
        if (extras != null && extras.containsKey("titleEllipsize")) {
            val value = extras.getString("titleEllipsize")
            try {
                view.ellipsize = TextUtils.TruncateAt.valueOf(value!!)
            } catch (e: Exception) {
                Log.w(TAG, "Invalid TruncateAt value: $value")
            }
        } else if (
            target?.featureType == SmartspaceTarget.FEATURE_CALENDAR &&
                Locale.ENGLISH.language == resources.configuration.locales[0].language
        ) {
            view.ellipsize = TextUtils.TruncateAt.MIDDLE
        } else {
            view.ellipsize = TextUtils.TruncateAt.END
        }
        var disableIcon = false
        if (extras != null) {
            val maxLines = extras.getInt("titleMaxLines")
            if (maxLines != 0) view.maxLines = maxLines
            disableIcon = extras.getBoolean("disableTitleIcon")
        }
        val showIcon = hasIcon && !disableIcon
        if (showIcon) {
            ContentDescriptionUtil.setFormattedContentDescription(view, text, contentDescription)
        } else {
            view.contentDescription = null
        }
        view.setCompoundDrawablesRelative(if (showIcon) iconDrawable else null, null, null, null)
        BcSmartspaceTemplateDataUtils.offsetTextViewForIcon(
            view,
            if (showIcon) iconDrawable else null,
            isLayoutRtl,
        )
    }

    private fun updateIconTint() {
        val target = target ?: return
        if (target.featureType != SmartspaceTarget.FEATURE_WEATHER) {
            iconDrawable.setTint(iconTintColor)
        }
        val subcardType = target.baseAction?.extras?.getInt("subcardType", -1) ?: -1
        if (subcardType != 1) {
            baseActionIconDrawable.setTint(iconTintColor)
        }
    }

    private companion object {
        const val TAG = "BcSmartspaceCard"
        const val ROLE_DESCRIPTION_KEY = "AccessibilityNodeInfo.roleDescription"

        fun SmartspaceAction?.hasIntent() =
            this != null && (intent != null || pendingIntent != null)
    }
}
