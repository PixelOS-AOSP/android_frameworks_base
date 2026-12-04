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

class BcSmartspaceCardSports
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var summaryView: TextView
    private lateinit var firstScore: TextView
    private lateinit var secondScore: TextView
    private lateinit var firstLogo: ImageView
    private lateinit var secondLogo: ImageView

    override fun onFinishInflate() {
        super.onFinishInflate()
        summaryView = requireViewById(R.id.match_time_summary)
        firstScore = requireViewById(R.id.first_competitor_score)
        secondScore = requireViewById(R.id.second_competitor_score)
        firstLogo = requireViewById(R.id.first_competitor_logo)
        secondLogo = requireViewById(R.id.second_competitor_logo)
    }

    override fun resetUi() {
        listOf(summaryView, firstScore, secondScore, firstLogo, secondLogo).forEach {
            BcSmartspaceTemplateDataUtils.updateVisibility(it, INVISIBLE)
        }
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val extras = target.baseAction?.extras ?: return false
        var updated = false
        fun text(key: String, view: TextView) {
            if (!extras.containsKey(key)) return
            BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
            view.text = extras.getString(key)
            updated = true
        }
        fun image(key: String, view: ImageView) {
            if (!extras.containsKey(key)) return
            BcSmartspaceTemplateDataUtils.updateVisibility(view, VISIBLE)
            view.setImageBitmap(extras.getBitmap(key))
            updated = true
        }
        text("matchTimeSummary", summaryView)
        text("firstCompetitorScore", firstScore)
        text("secondCompetitorScore", secondScore)
        image("firstCompetitorLogo", firstLogo)
        image("secondCompetitorLogo", secondLogo)
        return updated
    }

    override fun setTextColor(color: Int) {
        summaryView.setTextColor(color)
        firstScore.setTextColor(color)
        secondScore.setTextColor(color)
    }
}
