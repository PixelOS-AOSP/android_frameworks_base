/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceAction
import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.text.TextUtils
import android.util.AttributeSet
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

open class BcSmartspaceCardCombination
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    protected var firstSubCard: ViewGroup? = null
    protected var secondSubCard: ViewGroup? = null

    override fun onFinishInflate() {
        super.onFinishInflate()
        firstSubCard = findViewById(R.id.first_sub_card)
        secondSubCard = findViewById(R.id.second_sub_card)
    }

    override fun resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(firstSubCard, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(secondSubCard, GONE)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val chips = target.actionChips
        val first = chips?.firstOrNull() ?: return false
        val firstFilled = firstSubCard?.let { fillSubCard(it, target, first, notifier) } == true
        val second = chips.getOrNull(1)
        val secondFilled =
            if (second != null)
                secondSubCard?.let { fillSubCard(it, target, second, notifier) } == true
            else true
        return firstFilled && secondFilled
    }

    protected fun fillSubCard(
        subCard: ViewGroup,
        target: SmartspaceTarget,
        action: SmartspaceAction,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val textView = subCard.findViewById<TextView>(R.id.sub_card_text) ?: return false
        val imageView = subCard.findViewById<ImageView>(R.id.sub_card_icon) ?: return false
        BcSmartSpaceUtil.setOnClickListener(subCard, target, action, notifier, TAG)
        val icon =
            BcSmartSpaceUtil.getIconDrawableWithCustomSize(
                action.icon,
                context,
                resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size),
            )
        var filled = false
        if (icon == null) {
            BcSmartspaceTemplateDataUtils.updateVisibility(imageView, GONE)
        } else {
            imageView.setImageDrawable(icon)
            BcSmartspaceTemplateDataUtils.updateVisibility(imageView, VISIBLE)
            filled = true
        }
        if (TextUtils.isEmpty(action.title)) {
            BcSmartspaceTemplateDataUtils.updateVisibility(textView, GONE)
        } else {
            textView.text = action.title
            BcSmartspaceTemplateDataUtils.updateVisibility(textView, VISIBLE)
            filled = true
        }
        subCard.contentDescription = if (filled) action.contentDescription else null
        BcSmartspaceTemplateDataUtils.updateVisibility(subCard, if (filled) VISIBLE else GONE)
        return filled
    }

    override fun setTextColor(color: Int) {}

    private companion object {
        const val TAG = "BcSmartspaceCardCombination"
    }
}
