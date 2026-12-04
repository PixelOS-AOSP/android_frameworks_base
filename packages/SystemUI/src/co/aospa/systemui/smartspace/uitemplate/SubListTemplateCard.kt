/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.SubListTemplateData
import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import co.aospa.systemui.smartspace.BcSmartSpaceUtil
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class SubListTemplateCard @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var listIconView: ImageView
    private lateinit var listItems: List<TextView>

    override fun onFinishInflate() {
        super.onFinishInflate()
        listIconView = requireViewById(R.id.list_icon)
        listItems =
            listOf(R.id.list_item_1, R.id.list_item_2, R.id.list_item_3).map {
                requireViewById<TextView>(it)
            }
    }

    override fun resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(listIconView, GONE)
        listItems.forEach { BcSmartspaceTemplateDataUtils.updateVisibility(it, GONE) }
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        reset(target.smartspaceTargetId)
        val data = target.templateData as? SubListTemplateData ?: return false
        if (!BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) return false
        val icon = data.subListIcon
        if (icon != null) {
            BcSmartspaceTemplateDataUtils.setIcon(listIconView, icon)
            BcSmartspaceTemplateDataUtils.updateVisibility(listIconView, VISIBLE)
        } else {
            BcSmartspaceTemplateDataUtils.updateVisibility(listIconView, GONE)
        }
        val texts = data.subListTexts
        if (texts.isEmpty()) return false
        listItems.forEachIndexed { i, view ->
            if (i < texts.size) {
                BcSmartspaceTemplateDataUtils.setText(view, texts[i])
                BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
            } else {
                view.text = ""
                BcSmartspaceTemplateDataUtils.updateVisibility(view, GONE)
            }
        }
        data.subListAction?.let {
            BcSmartSpaceUtil.setOnClickListener(this, target, it, notifier, TAG)
        }
        return true
    }

    override fun setTextColor(color: Int) {
        listItems.forEach { it.setTextColor(color) }
    }

    private companion object {
        const val TAG = "SubListTemplateCard"
    }
}
