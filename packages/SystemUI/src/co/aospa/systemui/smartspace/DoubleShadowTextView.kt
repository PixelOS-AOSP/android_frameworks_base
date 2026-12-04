/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.widget.TextView
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R

open class DoubleShadowTextView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    TextView(context, attrs, defStyleAttr) {

    private val keyShadowBlur =
        resources.getDimensionPixelSize(R.dimen.key_text_shadow_radius).toFloat()
    private val keyShadowOffsetX =
        resources.getDimensionPixelSize(R.dimen.key_text_shadow_dx).toFloat()
    private val keyShadowOffsetY =
        resources.getDimensionPixelSize(R.dimen.key_text_shadow_dy).toFloat()
    private val keyShadowColor = context.getColor(R.color.key_text_shadow_color)
    private val ambientShadowBlur =
        resources.getDimensionPixelSize(R.dimen.ambient_text_shadow_radius).toFloat()
    private val ambientShadowColor = context.getColor(R.color.ambient_text_shadow_color)
    private var drawShadow = ColorUtils.calculateLuminance(currentTextColor) > 0.5

    override fun onDraw(canvas: Canvas) {
        if (!drawShadow) {
            paint.clearShadowLayer()
            super.onDraw(canvas)
            return
        }
        paint.setShadowLayer(ambientShadowBlur, 0f, 0f, ambientShadowColor)
        super.onDraw(canvas)
        canvas.save()
        canvas.clipRect(scrollX, extendedPaddingTop + scrollY, width + scrollX, height + scrollY)
        paint.setShadowLayer(keyShadowBlur, keyShadowOffsetX, keyShadowOffsetY, keyShadowColor)
        super.onDraw(canvas)
        canvas.restore()
    }

    override fun setTextColor(color: Int) {
        super.setTextColor(color)
        drawShadow = ColorUtils.calculateLuminance(color) > 0.5
    }
}
