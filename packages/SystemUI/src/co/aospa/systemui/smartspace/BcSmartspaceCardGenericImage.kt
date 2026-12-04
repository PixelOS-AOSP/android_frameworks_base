/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.util.AttributeSet
import android.widget.ImageView
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

open class BcSmartspaceCardGenericImage
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    protected lateinit var imageView: ImageView

    override fun onFinishInflate() {
        super.onFinishInflate()
        imageView = requireViewById(R.id.image_view)
    }

    override fun resetUi() {
        imageView.setImageBitmap(null)
    }

    protected open fun setImageBitmap(bitmap: Bitmap?) {
        imageView.setImageBitmap(bitmap)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val extras = target.baseAction?.extras ?: return false
        if (!extras.containsKey("imageBitmap")) return false
        extras.getString("imageScaleType")?.let {
            try {
                imageView.scaleType = ImageView.ScaleType.valueOf(it)
            } catch (e: IllegalArgumentException) {}
        }
        val lp = imageView.layoutParams as LayoutParams
        BcSmartSpaceUtil.getDimensionRatio(extras)?.let { lp.dimensionRatio = it }
        if (extras.containsKey("imageLayoutWidth")) lp.width = extras.getInt("imageLayoutWidth")
        if (extras.containsKey("imageLayoutHeight")) lp.height = extras.getInt("imageLayoutHeight")
        setImageBitmap(extras.getBitmap("imageBitmap"))
        return true
    }

    override fun setTextColor(color: Int) {}
}

@Suppress("DEPRECATION") internal fun Bundle.getBitmap(key: String): Bitmap? = get(key) as? Bitmap
