/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.BaseTemplateData
import android.app.smartspace.uitemplatedata.CombinedCardsTemplateData
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class CombinedCardsTemplateCard
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var firstSubCard: ViewGroup
    private lateinit var secondSubCard: ViewGroup

    override fun onFinishInflate() {
        super.onFinishInflate()
        firstSubCard = requireViewById(R.id.first_sub_card_container)
        secondSubCard = requireViewById(R.id.second_sub_card_container)
    }

    override fun resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(firstSubCard, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(secondSubCard, GONE)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val data = target.templateData as? CombinedCardsTemplateData ?: return false
        if (!BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) return false
        val list = data.combinedCardDataList
        if (list.isEmpty()) return false
        val second = list.getOrNull(1)
        return setupSubCard(firstSubCard, list[0], target, notifier) &&
            (second == null || setupSubCard(secondSubCard, second, target, notifier))
    }

    private fun setupSubCard(
        container: ViewGroup,
        data: BaseTemplateData,
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val layout =
            BcSmartspaceTemplateDataUtils.TEMPLATE_TYPE_TO_SECONDARY_CARD_RES[data.templateType]
        if (layout == null) {
            BcSmartspaceTemplateDataUtils.updateVisibility(container, GONE)
            return false
        }
        val card =
            LayoutInflater.from(container.context).inflate(layout, container, false)
                as BcSmartspaceCardSecondary
        val filled =
            card.setSmartspaceActions(
                SmartspaceTarget.Builder(
                        target.smartspaceTargetId,
                        target.componentName,
                        target.userHandle,
                    )
                    .setTemplateData(data)
                    .build(),
                notifier,
            )
        container.removeAllViews()
        if (!filled) {
            BcSmartspaceTemplateDataUtils.updateVisibility(container, GONE)
            return false
        }
        val lp =
            LayoutParams(
                    LayoutParams.WRAP_CONTENT,
                    resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_card_height),
                )
                .apply {
                    startToStart = LayoutParams.PARENT_ID
                    endToEnd = LayoutParams.PARENT_ID
                    topToTop = LayoutParams.PARENT_ID
                    bottomToBottom = LayoutParams.PARENT_ID
                }
        BcSmartspaceTemplateDataUtils.updateVisibility(card, VISIBLE)
        container.addView(card, lp)
        BcSmartspaceTemplateDataUtils.updateVisibility(container, VISIBLE)
        return true
    }

    override fun setTextColor(color: Int) {
        (firstSubCard.getChildAt(0) as? BcSmartspaceCardSecondary)?.setTextColor(color)
        (secondSubCard.getChildAt(0) as? BcSmartspaceCardSecondary)?.setTextColor(color)
    }
}
