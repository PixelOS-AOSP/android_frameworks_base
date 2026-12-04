/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.content.Context
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import com.android.internal.graphics.ColorUtils
import com.android.systemui.res.R

class DoubleShadowIconDrawable(iconSize: Int, val iconInsetSize: Int, context: Context) :
    Drawable() {

    constructor(
        context: Context
    ) : this(
        context.resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_size),
        context.resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_icon_inset),
        context,
    )

    private val canvasSize = iconSize + iconInsetSize * 2
    private val ambientShadowRadius =
        context.resources.getDimensionPixelSize(R.dimen.ambient_text_shadow_radius).toFloat()
    private val keyShadowRadius =
        context.resources.getDimensionPixelSize(R.dimen.key_text_shadow_radius).toFloat()
    private val keyShadowOffsetX =
        context.resources.getDimensionPixelSize(R.dimen.key_text_shadow_dx).toFloat()
    private val keyShadowOffsetY =
        context.resources.getDimensionPixelSize(R.dimen.key_text_shadow_dy).toFloat()
    private var iconDrawable: InsetDrawable? = null
    private var shadowNode: RenderNode? = null
    private var showShadow = true

    init {
        setBounds(0, 0, canvasSize, canvasSize)
    }

    fun setIcon(drawable: Drawable?) {
        if (drawable == null) {
            iconDrawable = null
            shadowNode = null
            return
        }
        iconDrawable =
            InsetDrawable(drawable, iconInsetSize).apply { setBounds(0, 0, canvasSize, canvasSize) }
        val ambient =
            RenderEffect.createColorFilterEffect(
                PorterDuffColorFilter(Color.argb(48, 0, 0, 0), PorterDuff.Mode.MULTIPLY),
                RenderEffect.createOffsetEffect(
                    0f,
                    0f,
                    RenderEffect.createBlurEffect(
                        ambientShadowRadius,
                        ambientShadowRadius,
                        Shader.TileMode.CLAMP,
                    ),
                ),
            )
        val key =
            RenderEffect.createColorFilterEffect(
                PorterDuffColorFilter(Color.argb(72, 0, 0, 0), PorterDuff.Mode.MULTIPLY),
                RenderEffect.createOffsetEffect(
                    keyShadowOffsetX,
                    keyShadowOffsetY,
                    RenderEffect.createBlurEffect(
                        keyShadowRadius,
                        keyShadowRadius,
                        Shader.TileMode.CLAMP,
                    ),
                ),
            )
        shadowNode =
            RenderNode("DoubleShadowNode").apply {
                setPosition(0, 0, canvasSize, canvasSize)
                setRenderEffect(RenderEffect.createBlendModeEffect(ambient, key, BlendMode.DARKEN))
            }
    }

    override fun draw(canvas: Canvas) {
        val node = shadowNode
        if (canvas.isHardwareAccelerated && node != null && showShadow) {
            if (!node.hasDisplayList()) {
                val recordingCanvas = node.beginRecording()
                iconDrawable?.draw(recordingCanvas)
                node.endRecording()
            }
            canvas.drawRenderNode(node)
        }
        iconDrawable?.draw(canvas)
    }

    override fun getIntrinsicWidth() = canvasSize

    override fun getIntrinsicHeight() = canvasSize

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT

    override fun setAlpha(alpha: Int) {
        iconDrawable?.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        iconDrawable?.colorFilter = colorFilter
    }

    override fun setTint(tintColor: Int) {
        iconDrawable?.setTint(tintColor)
        showShadow = ColorUtils.calculateLuminance(tintColor) > 0.5
    }
}
