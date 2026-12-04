/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.CarouselTemplateData
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import co.aospa.systemui.smartspace.BcSmartSpaceUtil
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class CarouselTemplateCard
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    override fun onFinishInflate() {
        super.onFinishInflate()
        addChainedColumns(R.layout.smartspace_carousel_column_template_card)
    }

    override fun resetUi() {
        for (i in 0 until childCount) {
            val column = getChildAt(i)
            BcSmartspaceTemplateDataUtils.updateVisibility(
                column.findViewById(R.id.upper_text),
                GONE,
            )
            BcSmartspaceTemplateDataUtils.updateVisibility(column.findViewById(R.id.icon), GONE)
            BcSmartspaceTemplateDataUtils.updateVisibility(
                column.findViewById(R.id.lower_text),
                GONE,
            )
        }
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val data = target.templateData as? CarouselTemplateData ?: return false
        if (!BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) return false
        val items =
            data.carouselItems.filter {
                it.image != null && it.lowerText != null && it.upperText != null
            }
        if (items.isEmpty() || !showColumns(items.size)) return false
        for (i in 0 until minOf(COLUMNS, items.size)) {
            val column: View = getChildAt(i)
            val upper = column.findViewById<TextView>(R.id.upper_text)
            val icon = column.findViewById<ImageView>(R.id.icon)
            val lower = column.findViewById<TextView>(R.id.lower_text)
            BcSmartspaceTemplateDataUtils.setText(upper, items[i].upperText)
            BcSmartspaceTemplateDataUtils.updateVisibility(upper, VISIBLE)
            BcSmartspaceTemplateDataUtils.setIcon(icon, items[i].image)
            BcSmartspaceTemplateDataUtils.updateVisibility(icon, VISIBLE)
            BcSmartspaceTemplateDataUtils.setText(lower, items[i].lowerText)
            BcSmartspaceTemplateDataUtils.updateVisibility(lower, VISIBLE)
        }
        data.carouselAction?.let {
            BcSmartSpaceUtil.setOnClickListener(this, target, it, notifier, TAG)
        }
        data.carouselItems.forEach { item ->
            item.tapAction?.let {
                BcSmartSpaceUtil.setOnClickListener(this, target, it, notifier, TAG)
            }
        }
        return true
    }

    override fun setTextColor(color: Int) {
        for (i in 0 until childCount) {
            val column = getChildAt(i)
            column.findViewById<TextView>(R.id.upper_text)?.setTextColor(color)
            column.findViewById<TextView>(R.id.lower_text)?.setTextColor(color)
        }
    }

    private companion object {
        const val TAG = "CarouselTemplateCard"
    }
}
