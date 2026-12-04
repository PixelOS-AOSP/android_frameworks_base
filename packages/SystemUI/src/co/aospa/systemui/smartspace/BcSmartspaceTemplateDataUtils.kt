/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.uitemplatedata.BaseTemplateData
import android.app.smartspace.uitemplatedata.Icon
import android.app.smartspace.uitemplatedata.Text
import android.text.TextUtils
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.res.R

object BcSmartspaceTemplateDataUtils {

    @JvmField
    val TEMPLATE_TYPE_TO_SECONDARY_CARD_RES: Map<Int, Int> =
        mapOf(
            2 to R.layout.smartspace_sub_image_template_card,
            3 to R.layout.smartspace_sub_list_template_card,
            7 to R.layout.smartspace_sub_card_template_card,
            5 to R.layout.smartspace_head_to_head_template_card,
            6 to R.layout.smartspace_combined_cards_template_card,
            4 to R.layout.smartspace_carousel_template_card,
        )

    @JvmStatic fun isEmpty(text: Text?): Boolean = text == null || TextUtils.isEmpty(text.text)

    @JvmStatic
    fun containsValidTemplateType(data: BaseTemplateData?): Boolean =
        data != null && data.templateType != 0 && data.templateType != 8

    @JvmStatic
    fun offsetTextViewForIcon(view: TextView, icon: DoubleShadowIconDrawable?, isRtl: Boolean) {
        view.translationX =
            if (icon == null) 0f else (if (isRtl) 1 else -1) * icon.iconInsetSize.toFloat()
    }

    @JvmStatic
    fun setIcon(view: ImageView?, icon: Icon?) {
        if (view == null) return
        if (icon == null) {
            updateVisibility(view, View.GONE)
            return
        }
        view.setImageIcon(icon.icon)
        icon.contentDescription?.let { view.contentDescription = it }
    }

    @JvmStatic
    fun setText(view: TextView?, text: Text?) {
        if (view == null) return
        if (text == null || isEmpty(text)) {
            updateVisibility(view, View.GONE)
            return
        }
        view.text = text.text
        view.ellipsize = text.truncateAtType
        view.maxLines = text.maxLines
    }

    @JvmStatic
    fun updateVisibility(view: View?, visibility: Int) {
        if (view != null && view.visibility != visibility) view.visibility = visibility
    }
}
