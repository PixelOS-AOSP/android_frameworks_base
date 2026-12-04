/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.HeadToHeadTemplateData
import android.app.smartspace.uitemplatedata.Icon
import android.app.smartspace.uitemplatedata.Text
import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import co.aospa.systemui.smartspace.BcSmartSpaceUtil
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class HeadToHeadTemplateCard
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var titleView: TextView
    private lateinit var firstText: TextView
    private lateinit var secondText: TextView
    private lateinit var firstIcon: ImageView
    private lateinit var secondIcon: ImageView

    override fun onFinishInflate() {
        super.onFinishInflate()
        titleView = requireViewById(R.id.head_to_head_title)
        firstText = requireViewById(R.id.first_competitor_text)
        secondText = requireViewById(R.id.second_competitor_text)
        firstIcon = requireViewById(R.id.first_competitor_icon)
        secondIcon = requireViewById(R.id.second_competitor_icon)
    }

    override fun resetUi() {
        listOf(titleView, firstText, secondText, firstIcon, secondIcon).forEach {
            BcSmartspaceTemplateDataUtils.updateVisibility(it, GONE)
        }
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val data = target.templateData as? HeadToHeadTemplateData ?: return false
        if (!BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) return false
        var updated = false
        fun text(view: TextView, text: Text?) {
            text ?: return
            BcSmartspaceTemplateDataUtils.setText(view, text)
            BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
            updated = true
        }
        fun icon(view: ImageView, icon: Icon?) {
            icon ?: return
            BcSmartspaceTemplateDataUtils.setIcon(view, icon)
            BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
            updated = true
        }
        text(titleView, data.headToHeadTitle)
        text(firstText, data.headToHeadFirstCompetitorText)
        text(secondText, data.headToHeadSecondCompetitorText)
        icon(firstIcon, data.headToHeadFirstCompetitorIcon)
        icon(secondIcon, data.headToHeadSecondCompetitorIcon)
        val action = data.headToHeadAction
        if (updated && action != null) {
            BcSmartSpaceUtil.setOnClickListener(this, target, action, notifier, TAG)
        }
        return updated
    }

    override fun setTextColor(color: Int) {
        firstText.setTextColor(color)
        secondText.setTextColor(color)
    }

    private companion object {
        const val TAG = "HeadToHeadTemplateCard"
    }
}
