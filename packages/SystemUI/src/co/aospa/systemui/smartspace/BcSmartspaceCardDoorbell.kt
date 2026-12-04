/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.ContentResolver
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

class BcSmartspaceCardDoorbell
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardGenericImage(context, attrs) {

    private lateinit var loadingScreenView: ViewGroup
    private lateinit var progressBar: ProgressBar
    private lateinit var loadingIcon: ImageView
    private val uriToDrawable = LinkedHashMap<Uri, DrawableWithUri>()
    private var previousTargetId: String? = null
    private var frameDurationMs = 200

    override fun onFinishInflate() {
        super.onFinishInflate()
        loadingScreenView = requireViewById(R.id.loading_screen)
        progressBar = requireViewById(R.id.indeterminateBar)
        loadingIcon = requireViewById(R.id.loading_screen_icon)
    }

    override fun resetUi() {
        super.resetUi()
        BcSmartspaceTemplateDataUtils.updateVisibility(imageView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(loadingScreenView, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(progressBar, GONE)
        BcSmartspaceTemplateDataUtils.updateVisibility(loadingIcon, GONE)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        if (context.packageName != "com.android.systemui") return false
        val extras = target.baseAction?.extras
        val uris =
            target.iconGrid.mapNotNull { it.extras?.getString("imageUri") }.map { Uri.parse(it) }
        if (uris.isNotEmpty()) {
            if (extras != null && extras.containsKey("frameDurationMs")) {
                frameDurationMs = extras.getInt("frameDurationMs")
            }
            maybeResetImageView(target)
            BcSmartspaceTemplateDataUtils.updateVisibility(imageView, VISIBLE)
            val resolver = context.applicationContext.contentResolver
            val height = resources.getDimensionPixelSize(R.dimen.enhanced_smartspace_card_height)
            val radius =
                resources.getDimension(R.dimen.enhanced_smartspace_secondary_card_corner_radius)
            val imageRef = WeakReference(imageView)
            val loadingRef = WeakReference<View>(loadingScreenView)
            val animation = AnimationDrawable()
            uris
                .map { uri ->
                    uriToDrawable.getOrPut(uri) {
                        DrawableWithUri(uri, radius).also {
                            load(it, resolver, height, imageRef, loadingRef)
                        }
                    }
                }
                .forEach { animation.addFrame(it, frameDurationMs) }
            imageView.setImageDrawable(animation)
            animation.start()
            return true
        }
        if (extras != null && extras.containsKey("imageBitmap")) {
            maybeResetImageView(target)
            BcSmartspaceTemplateDataUtils.updateVisibility(imageView, VISIBLE)
            var bitmap = extras.getBitmap("imageBitmap")
            if (bitmap != null) {
                if (bitmap.height != 0) {
                    val height =
                        resources.getDimension(R.dimen.enhanced_smartspace_card_height).toInt()
                    bitmap =
                        Bitmap.createScaledBitmap(
                            bitmap,
                            (height * (bitmap.width.toFloat() / bitmap.height)).toInt(),
                            height,
                            true,
                        )
                }
                val drawable = RoundedBitmapDrawableFactory.create(resources, bitmap)
                drawable.cornerRadius =
                    resources.getDimension(R.dimen.enhanced_smartspace_secondary_card_corner_radius)
                imageView.setImageDrawable(drawable)
            }
            return true
        }
        if (extras == null || !extras.containsKey("loadingScreenState")) return false
        val state = extras.getInt("loadingScreenState")
        val ratio = BcSmartSpaceUtil.getDimensionRatio(extras) ?: return false
        maybeResetImageView(target)
        BcSmartspaceTemplateDataUtils.updateVisibility(imageView, GONE)
        (loadingScreenView.layoutParams as LayoutParams).dimensionRatio = ratio
        loadingScreenView.backgroundTintList =
            ColorStateList.valueOf(context.getColor(R.color.smartspace_button_background))
        BcSmartspaceTemplateDataUtils.updateVisibility(loadingScreenView, VISIBLE)
        updateLayoutSize(extras, progressBar, "progressBarWidth", "progressBarHeight")
        progressBar.indeterminateTintList =
            ColorStateList.valueOf(context.getColor(R.color.smartspace_button_text))
        val showProgress =
            state == LOADING_PROGRESS ||
                (state == LOADING_CUSTOM && extras.getBoolean("progressBarVisible", true))
        BcSmartspaceTemplateDataUtils.updateVisibility(
            progressBar,
            if (showProgress) VISIBLE else GONE,
        )
        val showIcon =
            when {
                state == LOADING_VIDEOCAM -> {
                    loadingIcon.setImageDrawable(context.getDrawable(R.drawable.videocam))
                    true
                }
                state == LOADING_VIDEOCAM_OFF -> {
                    loadingIcon.setImageDrawable(context.getDrawable(R.drawable.videocam_off))
                    true
                }
                state == LOADING_CUSTOM && extras.containsKey("loadingScreenIcon") -> {
                    loadingIcon.setImageBitmap(extras.getBitmap("loadingScreenIcon"))
                    if (extras.getBoolean("tintLoadingIcon", false)) {
                        loadingIcon.setColorFilter(context.getColor(R.color.smartspace_button_text))
                    }
                    true
                }
                else -> false
            }
        updateLayoutSize(extras, loadingIcon, "loadingIconWidth", "loadingIconHeight")
        BcSmartspaceTemplateDataUtils.updateVisibility(loadingIcon, if (showIcon) VISIBLE else GONE)
        return true
    }

    private fun maybeResetImageView(target: SmartspaceTarget) {
        val same = target.smartspaceTargetId == previousTargetId
        previousTargetId = target.smartspaceTargetId
        if (same) return
        imageView.layoutParams.width = LayoutParams.WRAP_CONTENT
        imageView.setImageDrawable(null)
        uriToDrawable.clear()
    }

    private fun updateLayoutSize(extras: Bundle, view: View, widthKey: String, heightKey: String) {
        val density = resources.displayMetrics.density
        if (extras.containsKey(widthKey)) {
            view.layoutParams.width = (density * extras.getInt(widthKey)).toInt()
        }
        if (extras.containsKey(heightKey)) {
            view.layoutParams.height = (density * extras.getInt(heightKey)).toInt()
        }
    }

    private class DrawableWithUri(val uri: Uri, private val cornerRadius: Float) :
        DrawableWrapper(ColorDrawable(0)) {
        private val clipPath = Path()
        private val tempRect = RectF()

        override fun draw(canvas: Canvas) {
            val save = canvas.save()
            canvas.clipPath(clipPath)
            super.draw(canvas)
            canvas.restoreToCount(save)
        }

        override fun onBoundsChange(bounds: Rect) {
            tempRect.set(getBounds())
            clipPath.reset()
            clipPath.addRoundRect(tempRect, cornerRadius, cornerRadius, Path.Direction.CCW)
            super.onBoundsChange(bounds)
        }
    }

    private companion object {
        const val TAG = "BcSmartspaceCardBell"
        const val LOADING_PROGRESS = 1
        const val LOADING_VIDEOCAM = 2
        const val LOADING_VIDEOCAM_OFF = 3
        const val LOADING_CUSTOM = 4

        val executor = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        fun load(
            wrapper: DrawableWithUri,
            resolver: ContentResolver,
            height: Int,
            imageRef: WeakReference<ImageView>,
            loadingRef: WeakReference<View>,
        ) {
            executor.execute {
                val drawable: Drawable? =
                    try {
                        ImageDecoder.decodeDrawable(
                            ImageDecoder.createSource(resolver, wrapper.uri)
                        ) { decoder, info, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            val size = info.size
                            val ratio =
                                if (size.height != 0) size.width.toFloat() / size.height else 0f
                            decoder.setTargetSize((height * ratio).toInt(), height)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "open uri: ${wrapper.uri} got exception", e)
                        null
                    }
                mainHandler.post {
                    if (drawable != null) {
                        wrapper.drawable = drawable
                        imageRef.get()?.let { view ->
                            val width = drawable.intrinsicWidth
                            if (view.layoutParams.width != width) {
                                view.layoutParams.width = width
                                view.requestLayout()
                            }
                        }
                    } else {
                        BcSmartspaceTemplateDataUtils.updateVisibility(imageRef.get(), GONE)
                    }
                    BcSmartspaceTemplateDataUtils.updateVisibility(loadingRef.get(), GONE)
                }
            }
        }
    }
}
