/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class BcSmartspaceCardShoppingList
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var cardPromptView: TextView
    private lateinit var cardPromptIconView: ImageView
    private lateinit var emptyListMessageView: TextView
    private lateinit var listIconView: ImageView
    private lateinit var listItems: List<TextView>

    override fun onFinishInflate() {
        super.onFinishInflate()
        cardPromptView = requireViewById(R.id.card_prompt)
        emptyListMessageView = requireViewById(R.id.empty_list_message)
        cardPromptIconView = requireViewById(R.id.card_prompt_icon)
        listIconView = requireViewById(R.id.list_icon)
        listItems =
            listOf(R.id.list_item_1, R.id.list_item_2, R.id.list_item_3).map {
                requireViewById<TextView>(it)
            }
    }

    override fun resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(emptyListMessageView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(listIconView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(cardPromptIconView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(cardPromptView, GONE)
        listItems.forEach { BcSmartspaceTemplateDataUtils.updateVisibility(it, GONE) }
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val extras = target.baseAction?.extras ?: return false
        val bitmap = extras.getBitmap("appIcon") ?: extras.getBitmap("imageBitmap")
        cardPromptIconView.setImageBitmap(bitmap)
        listIconView.setImageBitmap(bitmap)
        when {
            extras.containsKey("cardPrompt") -> {
                cardPromptView.text = extras.getString("cardPrompt")
                BcSmartspaceTemplateDataUtils.updateVisibility(cardPromptView, VISIBLE)
                if (bitmap != null) {
                    BcSmartspaceTemplateDataUtils.updateVisibility(cardPromptIconView, VISIBLE)
                }
            }
            extras.containsKey("emptyListString") -> {
                emptyListMessageView.text = extras.getString("emptyListString")
                BcSmartspaceTemplateDataUtils.updateVisibility(emptyListMessageView, VISIBLE)
                BcSmartspaceTemplateDataUtils.updateVisibility(listIconView, VISIBLE)
            }
            extras.containsKey("listItems") -> {
                val items = extras.getStringArray("listItems") ?: emptyArray()
                if (items.isNotEmpty()) {
                    BcSmartspaceTemplateDataUtils.updateVisibility(listIconView, VISIBLE)
                    listItems.forEachIndexed { i, view ->
                        if (i < items.size) {
                            BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
                            view.text = items[i]
                        } else {
                            BcSmartspaceTemplateDataUtils.updateVisibility(view, GONE)
                            view.text = ""
                        }
                    }
                }
            }
        }
        return true
    }

    override fun setTextColor(color: Int) {
        cardPromptView.setTextColor(color)
        emptyListMessageView.setTextColor(color)
        listItems.forEach { it.setTextColor(color) }
    }
}
