/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import com.android.systemui.plugins.BcSmartspaceDataPlugin

abstract class BcSmartspaceCardSecondary
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : ConstraintLayout(context, attrs) {

    protected var prevTargetId = ""
        private set

    fun reset(targetId: String) {
        if (prevTargetId == targetId) return
        prevTargetId = targetId
        resetUi()
    }

    open fun resetUi() {}

    abstract fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean

    abstract fun setTextColor(color: Int)

    protected fun addChainedColumns(layout: Int) {
        val columns =
            List(COLUMNS) {
                (View.inflate(context, layout, null) as ConstraintLayout).apply {
                    id = View.generateViewId()
                }
            }
        columns.forEachIndexed { i, column ->
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, 0)
            if (i == 0) {
                lp.startToStart = LayoutParams.PARENT_ID
                lp.horizontalChainStyle = LayoutParams.CHAIN_SPREAD_INSIDE
            } else {
                lp.startToEnd = columns[i - 1].id
            }
            if (i == COLUMNS - 1) {
                lp.endToEnd = LayoutParams.PARENT_ID
            } else {
                lp.endToStart = columns[i + 1].id
            }
            lp.topToTop = LayoutParams.PARENT_ID
            lp.bottomToBottom = LayoutParams.PARENT_ID
            addView(column, lp)
        }
    }

    protected fun showColumns(count: Int): Boolean {
        if (childCount < COLUMNS) return false
        for (i in 0 until COLUMNS) {
            BcSmartspaceTemplateDataUtils.updateVisibility(
                getChildAt(i),
                if (i < count) VISIBLE else GONE,
            )
        }
        (getChildAt(0).layoutParams as LayoutParams).horizontalChainStyle =
            if (count < COLUMNS) LayoutParams.CHAIN_SPREAD else LayoutParams.CHAIN_SPREAD_INSIDE
        return true
    }

    protected companion object {
        const val COLUMNS = 4
    }
}
