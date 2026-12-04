/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.android.systemui.res.R

class PagerDots @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {

    private val dotSize = resources.getDimension(R.dimen.page_indicator_dot_size)
    private val dotMargin = resources.getDimension(R.dimen.page_indicator_dot_margin)
    private val activeDotSize = dotSize * 2f
    private val dotRadius = dotSize / 2f
    private val tempRectF = RectF()
    private var primaryColor =
        context.obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary)).let {
            val color = it.getColor(0, 0)
            it.recycle()
            color
        }
    private val paint =
        Paint().apply {
            style = Paint.Style.FILL
            color = primaryColor
        }

    var numPages = -1
        private set

    private var currentPageIndex = -1
    private var currentPositionIndex = -1
    private var currentPositionOffset = 0f

    override fun onDraw(canvas: Canvas) {
        if (numPages < 2) return
        val save = canvas.save()
        try {
            canvas.scale(if (isLayoutRtl) -1f else 1f, 1f, canvas.width * 0.5f, 0f)
            canvas.translate(paddingStart.toFloat(), paddingTop.toFloat())
            val growth = (activeDotSize - dotSize) * currentPositionOffset
            val alpha = (primaryColor ushr 24) and 0xff
            val inactiveAlpha = (alpha * 0.4f).toInt()
            val alphaShift = ((alpha - inactiveAlpha) * currentPositionOffset).toInt()
            tempRectF.top = 0f
            tempRectF.bottom = dotSize
            tempRectF.left = 0f
            for (i in 0 until numPages) {
                val width: Float
                val dotAlpha: Int
                when (i) {
                    currentPositionIndex -> {
                        width = activeDotSize - growth
                        dotAlpha = alpha - alphaShift
                    }
                    currentPositionIndex + 1 -> {
                        width = dotSize + growth
                        dotAlpha = inactiveAlpha + alphaShift
                    }
                    else -> {
                        width = dotSize
                        dotAlpha = inactiveAlpha
                    }
                }
                tempRectF.right = tempRectF.left + width
                paint.alpha = dotAlpha
                canvas.drawRoundRect(tempRectF, dotRadius, dotRadius, paint)
                tempRectF.left = tempRectF.right + dotMargin
            }
        } finally {
            canvas.restoreToCount(save)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width =
            if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) {
                MeasureSpec.getSize(widthMeasureSpec)
            } else {
                ((dotMargin + dotSize) * (numPages - 1) + activeDotSize).toInt()
            }
        val height =
            if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
                MeasureSpec.getSize(heightMeasureSpec)
            } else {
                dotSize.toInt()
            }
        setMeasuredDimension(
            paddingLeft + paddingRight + width,
            paddingTop + paddingBottom + height,
        )
    }

    fun setNumPages(pages: Int, isRtl: Boolean) {
        if (pages == numPages) return
        numPages = if (pages <= 0) 1 else pages
        if (currentPageIndex < 0) {
            updateCurrentPageIndex(if (isRtl) numPages - 1 else 0)
            currentPositionIndex = currentPageIndex
        } else if (currentPageIndex >= numPages) {
            updateCurrentPageIndex(if (isRtl) 0 else numPages - 1)
            currentPositionIndex = currentPageIndex
        }
        if (numPages < 2) {
            BcSmartspaceTemplateDataUtils.updateVisibility(this, GONE)
        } else if (visibility != INVISIBLE) {
            BcSmartspaceTemplateDataUtils.updateVisibility(this, VISIBLE)
        }
        requestLayout()
        invalidate()
    }

    fun setPageOffset(position: Int, offset: Float) {
        if (position < 0 || position >= numPages) return
        currentPositionIndex = position
        currentPositionOffset = offset
        invalidate()
        updateCurrentPageIndex(if (offset >= 0.5f) position + 1 else position)
    }

    fun setPrimaryColor(color: Int) {
        primaryColor = color
        paint.color = color
        invalidate()
    }

    private fun updateCurrentPageIndex(index: Int) {
        if (index == currentPageIndex) return
        currentPageIndex = index
        contentDescription =
            context.getString(
                R.string.accessibility_smartspace_page,
                currentPageIndex + 1,
                numPages,
            )
    }
}
