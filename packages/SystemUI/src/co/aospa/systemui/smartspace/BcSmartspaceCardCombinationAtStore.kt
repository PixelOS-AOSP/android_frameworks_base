/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.util.AttributeSet
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class BcSmartspaceCardCombinationAtStore
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardCombination(context, attrs) {

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val action = target.actionChips?.firstOrNull() ?: return false
        val shoppingList = firstSubCard as? BcSmartspaceCardShoppingList
        val firstFilled = shoppingList?.setSmartspaceActions(target, notifier) == true
        val secondFilled = secondSubCard?.let { fillSubCard(it, target, action, notifier) } == true
        if (firstFilled) {
            firstSubCard?.setBackgroundResource(R.drawable.bg_smartspace_combination_sub_card)
        }
        return firstFilled && secondFilled
    }
}
