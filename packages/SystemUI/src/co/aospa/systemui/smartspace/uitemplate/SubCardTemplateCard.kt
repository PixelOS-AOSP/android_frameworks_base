/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.SubCardTemplateData
import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import co.aospa.systemui.smartspace.BcSmartSpaceUtil
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class SubCardTemplateCard @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var imageView: ImageView
    private lateinit var textView: TextView

    override fun onFinishInflate() {
        super.onFinishInflate()
        imageView = requireViewById(R.id.image_view)
        textView = requireViewById(R.id.card_prompt)
    }

    override fun resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(imageView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(textView, GONE)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val data = target.templateData as? SubCardTemplateData ?: return false
        if (!BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) return false
        var updated = false
        data.subCardIcon?.let {
            BcSmartspaceTemplateDataUtils.setIcon(imageView, it)
            BcSmartspaceTemplateDataUtils.updateVisibility(imageView, VISIBLE)
            updated = true
        }
        if (!BcSmartspaceTemplateDataUtils.isEmpty(data.subCardText)) {
            BcSmartspaceTemplateDataUtils.setText(textView, data.subCardText)
            BcSmartspaceTemplateDataUtils.updateVisibility(textView, VISIBLE)
            updated = true
        }
        val action = data.subCardAction
        if (updated && action != null) {
            BcSmartSpaceUtil.setOnClickListener(this, target, action, notifier, TAG)
        }
        return updated
    }

    override fun setTextColor(color: Int) {
        textView.setTextColor(color)
    }

    private companion object {
        const val TAG = "SubCardTemplateCard"
    }
}
