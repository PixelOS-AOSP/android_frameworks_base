/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class BcSmartspaceCardLoyalty
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardGenericImage(context, attrs) {

    private lateinit var cardPromptView: TextView
    private lateinit var programLogoView: ImageView
    private lateinit var programNameView: TextView

    override fun onFinishInflate() {
        super.onFinishInflate()
        programLogoView = requireViewById(R.id.loyalty_program_logo)
        programNameView = requireViewById(R.id.loyalty_program_name)
        cardPromptView = requireViewById(R.id.card_prompt)
    }

    override fun resetUi() {
        super.resetUi()
        BcSmartspaceTemplateDataUtils.updateVisibility(imageView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(programLogoView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(programNameView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(cardPromptView, GONE)
    }

    override fun setImageBitmap(bitmap: Bitmap?) {
        super.setImageBitmap(bitmap)
        programLogoView.setImageBitmap(bitmap)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        super.setSmartspaceActions(target, notifier)
        val extras = target.baseAction?.extras ?: return false
        val hasImage = extras.containsKey("imageBitmap")
        if (extras.containsKey("cardPrompt")) {
            cardPromptView.text = extras.getString("cardPrompt")
            BcSmartspaceTemplateDataUtils.updateVisibility(cardPromptView, VISIBLE)
            if (hasImage) BcSmartspaceTemplateDataUtils.updateVisibility(imageView, VISIBLE)
            return true
        }
        if (extras.containsKey("loyaltyProgramName")) {
            programNameView.text = extras.getString("loyaltyProgramName")
            BcSmartspaceTemplateDataUtils.updateVisibility(programNameView, VISIBLE)
            if (hasImage) BcSmartspaceTemplateDataUtils.updateVisibility(programLogoView, VISIBLE)
            return true
        }
        if (hasImage) BcSmartspaceTemplateDataUtils.updateVisibility(programLogoView, VISIBLE)
        return hasImage
    }

    override fun setTextColor(color: Int) {
        programNameView.setTextColor(color)
        cardPromptView.setTextColor(color)
    }
}
