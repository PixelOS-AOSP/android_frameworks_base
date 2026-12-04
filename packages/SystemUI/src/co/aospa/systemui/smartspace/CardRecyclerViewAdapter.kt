/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.BaseTemplateData
import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Parcelable
import android.util.Log
import android.util.SparseArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.doOnNextLayout
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import co.aospa.systemui.smartspace.uitemplate.BaseTemplateCard
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class CardRecyclerViewAdapter(private val root: BcSmartspaceView) :
    RecyclerView.Adapter<CardRecyclerViewAdapter.ViewHolder>() {

    enum class TransitionType {
        NOT_IN_TRANSITION,
        TO_LOCKSCREEN,
        TO_AOD,
    }

    class ViewHolder(itemView: View, val card: SmartspaceCard) : RecyclerView.ViewHolder(itemView) {
        fun setBackground(drawable: Drawable?) {
            if (itemView is BcSmartspaceRemoteViewsCard) return
            (itemView as? ViewGroup)?.getChildAt(0)?.background = drawable
        }
    }

    private val differ =
        AsyncListDiffer(
            this,
            object : DiffUtil.ItemCallback<SmartspaceTarget>() {
                override fun areItemsTheSame(a: SmartspaceTarget, b: SmartspaceTarget) =
                    a.smartspaceTargetId == b.smartspaceTargetId

                override fun areContentsTheSame(a: SmartspaceTarget, b: SmartspaceTarget) = false
            },
        )
    private val viewPager2: ViewPager2? = root.findViewById(R.id.smartspace_card_pager)
    private val viewHolders = SparseArray<ViewHolder>()
    private val backgroundDrawable = root.context.getDrawable(R.drawable.bg_non_remoteviews_card)
    private val backgroundOutlineDrawable =
        root.context.getDrawable(R.drawable.bg_non_remoteviews_card_outline)
    private val bgNonRemoteViewsHorizontalPadding =
        root.resources.getDimensionPixelSize(R.dimen.bg_non_remoteviews_card_padding_horizontal)
    private val defaultNonRemoteViewsPaddingStart =
        root.resources.getDimensionPixelSize(R.dimen.non_remoteviews_card_padding_start)

    private val aodTargets = ArrayList<SmartspaceTarget>()
    private val lockscreenTargets = ArrayList<SmartspaceTarget>()
    private val mediaTargets = ArrayList<SmartspaceTarget>()

    var smartspaceTargets: List<SmartspaceTarget> = ArrayList()
        private set

    var dataProvider: BcSmartspaceDataPlugin? = null
    var bgHandler: Handler? = null
    var timeChangedDelegate: BcSmartspaceDataPlugin.TimeChangedDelegate? = null
    var uiSurface: String? = null
    var nonRemoteViewsHorizontalPadding: Int? = null
    var primaryTextColor =
        BcSmartSpaceUtil.getAttrColor(root.context, android.R.attr.textColorPrimary)
    var keyguardBypassEnabled = false
    var isBackgroundEnabled = false
    var hasDifferentTargets = false
        private set

    var hasAodLockscreenTransition = false
        private set

    private var currentBackgroundDrawable: Drawable? = backgroundDrawable
    private var currentTextColor = primaryTextColor
    private var dozeAmount = 0f
    private var previousDozeAmount = 0f
    private var transitioningTo = TransitionType.NOT_IN_TRANSITION

    private val nonRemoteViewsPaddingStart: Int
        get() =
            if (isBackgroundEnabled) bgNonRemoteViewsHorizontalPadding
            else nonRemoteViewsHorizontalPadding ?: defaultNonRemoteViewsPaddingStart

    private val nonRemoteViewsPaddingEnd: Int
        get() =
            if (isBackgroundEnabled) bgNonRemoteViewsHorizontalPadding
            else nonRemoteViewsHorizontalPadding ?: 0

    override fun getItemCount() = differ.currentList.size

    fun getTargetAtPosition(position: Int): SmartspaceTarget? =
        differ.currentList.getOrNull(position)

    fun getCardAtPosition(position: Int): SmartspaceCard? = viewHolders.get(position)?.card

    override fun getItemViewType(position: Int): Int {
        val target = differ.currentList[position]
        target.remoteViews?.let {
            return it.layoutId
        }
        if (!isTemplateCard(target)) {
            return BcSmartSpaceUtil.FEATURE_TYPE_TO_SECONDARY_CARD_RESOURCE_MAP[
                    BcSmartSpaceUtil.getFeatureType(target)] ?: R.layout.smartspace_card
        }
        val data = target.templateData!!
        val primary = data.primaryItem
        if (
            primary == null ||
                (BcSmartspaceTemplateDataUtils.isEmpty(primary.text) && primary.icon == null) ||
                primary.loggingInfo?.featureType == SmartspaceTarget.FEATURE_WEATHER
        ) {
            return R.layout.smartspace_base_template_card_with_date
        }
        return BcSmartspaceTemplateDataUtils.TEMPLATE_TYPE_TO_SECONDARY_CARD_RES[data.templateType]
            ?: R.layout.smartspace_base_template_card
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val card: SmartspaceCard =
            when {
                viewType in TEMPLATE_SECONDARY_LAYOUTS ||
                    viewType == R.layout.smartspace_base_template_card_with_date ||
                    viewType == R.layout.smartspace_base_template_card -> {
                    val secondaryLayout = viewType.takeIf { it in TEMPLATE_SECONDARY_LAYOUTS }
                    val layout =
                        if (secondaryLayout != null) R.layout.smartspace_base_template_card
                        else viewType
                    val card = inflater.inflate(layout, parent, false) as BaseTemplateCard
                    card.dateView?.let {
                        if (uiSurface == BcSmartspaceDataPlugin.UI_SURFACE_LOCK_SCREEN_AOD) {
                            it.updatesOnAod = true
                        }
                        it.timeChangedDelegate = timeChangedDelegate
                    }
                    card.layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                    if (secondaryLayout != null) {
                        card.secondaryCard =
                            attachSecondaryCard(
                                inflater,
                                card,
                                card.secondaryCardPane,
                                secondaryLayout,
                            )
                    }
                    card
                }
                viewType in LEGACY_SECONDARY_LAYOUTS || viewType == R.layout.smartspace_card -> {
                    val secondaryLayout = viewType.takeIf { it in LEGACY_SECONDARY_LAYOUTS }
                    val card =
                        inflater.inflate(R.layout.smartspace_card, parent, false)
                            as BcSmartspaceCard
                    card.layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                    if (secondaryLayout != null) {
                        card.secondaryCard =
                            attachSecondaryCard(
                                inflater,
                                card,
                                card.secondaryCardGroup,
                                secondaryLayout,
                            )
                    }
                    card
                }
                else ->
                    BcSmartspaceRemoteViewsCard(parent.context).apply {
                        uiSurface = this@CardRecyclerViewAdapter.uiSurface
                        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                    }
            }
        val itemView =
            if (card is BcSmartspaceRemoteViewsCard) {
                card
            } else {
                FrameLayout(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                    val background = View(parent.context)
                    background.layoutParams =
                        ViewGroup.MarginLayoutParams(MATCH_PARENT, MATCH_PARENT).apply {
                            topMargin =
                                resources.getDimensionPixelSize(R.dimen.background_top_padding)
                            bottomMargin =
                                resources.getDimensionPixelSize(R.dimen.background_bottom_padding)
                        }
                    addView(background)
                    addView(card.view)
                }
            }
        return ViewHolder(itemView, card)
    }

    private fun attachSecondaryCard(
        inflater: LayoutInflater,
        card: ViewGroup,
        pane: ViewGroup?,
        layout: Int,
    ): BcSmartspaceCardSecondary? {
        pane ?: return null
        val secondary = inflater.inflate(layout, card, false) as BcSmartspaceCardSecondary
        BcSmartspaceTemplateDataUtils.updateVisibility(pane, View.GONE)
        pane.removeAllViews()
        val res = card.resources
        val lp =
            ConstraintLayout.LayoutParams(
                    ConstraintLayout.LayoutParams.WRAP_CONTENT,
                    res.getDimensionPixelSize(R.dimen.enhanced_smartspace_card_height),
                )
                .apply {
                    marginStart =
                        res.getDimensionPixelSize(
                            R.dimen.enhanced_smartspace_secondary_card_start_margin
                        )
                    startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                    topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                }
        pane.addView(secondary, lp)
        return secondary
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val target = differ.currentList[position]
        val card = holder.card
        when {
            target.remoteViews != null ->
                if (card !is BcSmartspaceRemoteViewsCard) {
                    Log.w(TAG, "No RemoteViews card view can be bound")
                    return
                }
            isTemplateCard(target) -> {
                if (card !is BaseTemplateCard) {
                    Log.w(TAG, "No ui-template card view can be bound")
                    return
                }
                card.bgHandler = bgHandler
                card.setPaddingRelative(
                    nonRemoteViewsPaddingStart,
                    card.paddingTop,
                    nonRemoteViewsPaddingEnd,
                    card.paddingBottom,
                )
            }
            else -> {
                if (card !is BcSmartspaceCard) {
                    Log.w(TAG, "No legacy card view can be bound")
                    return
                }
                card.setPaddingRelative(
                    nonRemoteViewsPaddingStart,
                    card.paddingTop,
                    nonRemoteViewsPaddingEnd,
                    card.paddingBottom,
                )
            }
        }
        card.bindData(target, dataProvider?.eventNotifier, smartspaceTargets.size > 1)
        holder.setBackground(if (isBackgroundEnabled) currentBackgroundDrawable else null)
        card.setPrimaryTextColor(currentTextColor)
        card.setDozeAmount(dozeAmount)
        val previous = viewHolders.indexOfValue(holder)
        if (previous >= 0) viewHolders.removeAt(previous)
        viewHolders.put(position, holder)
    }

    fun setTargets(targets: List<Parcelable>, callback: Runnable?) {
        aodTargets.clear()
        lockscreenTargets.clear()
        hasDifferentTargets = false
        for (parcelable in targets) {
            val target = parcelable as SmartspaceTarget
            if (
                target.featureType == FEATURE_TYPE_HIDDEN ||
                    (target.remoteViews == null &&
                        !isTemplateCard(target) &&
                        target.featureType == SmartspaceTarget.FEATURE_WEATHER)
            ) {
                continue
            }
            val screen = target.baseAction?.extras?.getInt("SCREEN_EXTRA", 3) ?: 3
            if (screen and 2 != 0) aodTargets.add(target)
            if (screen and 1 != 0) lockscreenTargets.add(target)
            if (screen != 3) hasDifferentTargets = true
        }
        if (uiSurface == BcSmartspaceDataPlugin.UI_SURFACE_HOME_SCREEN) {
            addDefaultDateCardIfEmpty(aodTargets)
            addDefaultDateCardIfEmpty(lockscreenTargets)
        }
        updateTargetVisibility(callback, true)
    }

    fun setMediaTarget(target: SmartspaceTarget?) {
        mediaTargets.clear()
        if (target != null) mediaTargets.add(target)
        updateTargetVisibility(null, true)
    }

    fun setDozeAmount(amount: Float) {
        dozeAmount = amount
        transitioningTo =
            when {
                previousDozeAmount > amount -> TransitionType.TO_LOCKSCREEN
                previousDozeAmount < amount -> TransitionType.TO_AOD
                else -> TransitionType.NOT_IN_TRANSITION
            }
        previousDozeAmount = amount
        updateTargetVisibility(null, false)
        val current = currentBackgroundDrawable
        if (current != backgroundOutlineDrawable && needToSetToAodTargets()) {
            currentBackgroundDrawable = backgroundOutlineDrawable
            refreshCardBackground()
        } else if (current != backgroundDrawable && needToSetToLockscreenTargets()) {
            currentBackgroundDrawable = backgroundDrawable
            refreshCardBackground()
        }
        updateCurrentTextColor()
    }

    fun updateKeyguardBypassEnabled(enabled: Boolean) {
        keyguardBypassEnabled = enabled
        updateTargetVisibility(null, false)
    }

    fun setScreenOn(screenOn: Boolean) {
        forEachHolder { it.card.setScreenOn(screenOn) }
    }

    fun onBackgroundToggled(enabled: Boolean) {
        isBackgroundEnabled = enabled
        refreshCardBackground()
        refreshCardPaddings()
        updateCurrentTextColor()
    }

    fun updatePrimaryTextColor(color: Int) {
        primaryTextColor = color
        updateCurrentTextColor()
    }

    fun updateHorizontalPadding(padding: Int) {
        nonRemoteViewsHorizontalPadding = padding
        if (!isBackgroundEnabled) refreshCardPaddings()
    }

    val currentLockscreenTargets: List<SmartspaceTarget>
        get() =
            if (mediaTargets.isNotEmpty() && keyguardBypassEnabled) mediaTargets
            else lockscreenTargets

    private fun needToSetToAodTargets() =
        dozeAmount == 1f || (dozeAmount >= 0.36f && transitioningTo == TransitionType.TO_AOD)

    private fun needToSetToLockscreenTargets() =
        dozeAmount == 0f ||
            (1f - dozeAmount >= 0.36f && transitioningTo == TransitionType.TO_LOCKSCREEN)

    private fun updateTargetVisibility(callback: Runnable?, forceUpdate: Boolean) {
        val aodList =
            when {
                mediaTargets.isNotEmpty() -> mediaTargets
                hasDifferentTargets -> aodTargets
                else -> lockscreenTargets
            }
        val lockscreenList = currentLockscreenTargets
        val switchToAod = smartspaceTargets !== aodList && needToSetToAodTargets()
        val switchToLockscreen =
            smartspaceTargets !== lockscreenList && needToSetToLockscreenTargets()
        if (switchToAod) {
            smartspaceTargets = aodList
        } else if (switchToLockscreen) {
            smartspaceTargets = lockscreenList
        }
        if (forceUpdate || switchToAod || switchToLockscreen) {
            viewHolders.clear()
            resetSelectedPageIfNeeded()
            differ.submitList(smartspaceTargets.toList(), callback)
        }
        hasAodLockscreenTransition = aodList !== lockscreenList
        if (uiSurface != null && uiSurface != BcSmartspaceDataPlugin.UI_SURFACE_HOME_SCREEN) {
            BcSmartspaceTemplateDataUtils.updateVisibility(
                root,
                if (smartspaceTargets.isEmpty()) View.GONE else View.VISIBLE,
            )
        }
    }

    private fun resetSelectedPageIfNeeded() {
        val oldList = differ.currentList
        if (oldList.isEmpty() || smartspaceTargets.isEmpty()) return
        if (oldList.size <= 1 && smartspaceTargets.size <= 1) return
        if (root.scrollState != ViewPager2.SCROLL_STATE_IDLE) return
        if (root.selectedPage != 0) return
        if (oldList.first().smartspaceTargetId == smartspaceTargets.first().smartspaceTargetId) {
            return
        }
        viewPager2?.doOnNextLayout { (it as ViewPager2).setCurrentItem(0, false) }
    }

    private fun updateCurrentTextColor() {
        currentTextColor =
            ColorUtils.blendARGB(
                if (isBackgroundEnabled) Color.WHITE else primaryTextColor,
                Color.WHITE,
                dozeAmount,
            )
        forEachHolder {
            it.card.setPrimaryTextColor(currentTextColor)
            it.card.setDozeAmount(dozeAmount)
        }
    }

    private fun refreshCardBackground() {
        forEachHolder {
            it.setBackground(if (isBackgroundEnabled) currentBackgroundDrawable else null)
        }
    }

    private fun refreshCardPaddings() {
        val start = nonRemoteViewsPaddingStart
        val end = nonRemoteViewsPaddingEnd
        forEachHolder {
            val card = it.card
            if (card is BcSmartspaceCard || card is BaseTemplateCard) {
                card.view.setPaddingRelative(
                    start,
                    card.view.paddingTop,
                    end,
                    card.view.paddingBottom,
                )
            }
        }
    }

    private inline fun forEachHolder(action: (ViewHolder) -> Unit) {
        for (i in 0 until viewHolders.size()) {
            viewHolders.valueAt(i)?.let(action)
        }
    }

    private fun addDefaultDateCardIfEmpty(list: MutableList<SmartspaceTarget>) {
        if (list.isNotEmpty()) return
        val context = root.context
        list.add(
            SmartspaceTarget.Builder(
                    DateSmartspaceView.DATE_TARGET_ID,
                    ComponentName(context, CardRecyclerViewAdapter::class.java),
                    context.user,
                )
                .setFeatureType(SmartspaceTarget.FEATURE_WEATHER)
                .setTemplateData(BaseTemplateData.Builder(1).build())
                .build()
        )
    }

    companion object {
        private const val TAG = "SsCardRecyclerViewAdapter"
        private const val MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT
        private const val FEATURE_TYPE_HIDDEN = 34

        private val LEGACY_SECONDARY_LAYOUTS =
            BcSmartSpaceUtil.FEATURE_TYPE_TO_SECONDARY_CARD_RESOURCE_MAP.values.toSet()
        private val TEMPLATE_SECONDARY_LAYOUTS =
            BcSmartspaceTemplateDataUtils.TEMPLATE_TYPE_TO_SECONDARY_CARD_RES.values.toSet()

        fun isTemplateCard(target: SmartspaceTarget) =
            BcSmartspaceTemplateDataUtils.containsValidTemplateType(target.templateData)
    }
}
