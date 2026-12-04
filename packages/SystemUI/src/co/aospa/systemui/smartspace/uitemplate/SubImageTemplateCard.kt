/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace.uitemplate

import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.uitemplatedata.SubImageTemplateData
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.AttributeSet
import android.util.Log
import android.widget.ImageView
import co.aospa.systemui.smartspace.BcSmartSpaceUtil
import co.aospa.systemui.smartspace.BcSmartspaceCardSecondary
import co.aospa.systemui.smartspace.BcSmartspaceTemplateDataUtils
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin
import java.lang.ref.WeakReference
import java.util.TreeMap
import java.util.concurrent.Executors

class SubImageTemplateCard
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private val handler = Handler(Looper.getMainLooper())
    private val iconDrawableCache = HashMap<String, Drawable?>()
    private val imageHeight =
        resources.getDimensionPixelOffset(R.dimen.enhanced_smartspace_card_height)
    private var imageView: ImageView? = null

    override fun onFinishInflate() {
        super.onFinishInflate()
        imageView = findViewById(R.id.image_view)
    }

    override fun resetUi() {
        iconDrawableCache.clear()
        resetImageView()
    }

    private fun resetImageView() {
        val view = imageView ?: return
        view.layoutParams.width = LayoutParams.WRAP_CONTENT
        view.setImageDrawable(null)
        view.backgroundTintList = null
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val data = target.templateData as? SubImageTemplateData ?: return false
        if (!BcSmartspaceTemplateDataUtils.containsValidTemplateType(data)) return false
        val icons = data.subImages.mapNotNull { it?.icon }
        if (icons.isEmpty()) return false
        val action = data.subImageAction
        val extras = action?.extras
        imageView?.let { view ->
            if (extras == null) return@let
            val ratio = extras.getString("imageDimensionRatio", "")
            if (!TextUtils.isEmpty(ratio)) {
                view.layoutParams.width = 0
                (view.layoutParams as LayoutParams).dimensionRatio = ratio
            }
            if (extras.getBoolean("shouldShowBackground", false)) {
                view.backgroundTintList =
                    ColorStateList.valueOf(context.getColor(R.color.smartspace_button_background))
            }
        }
        val frameDuration = extras?.getInt("GifFrameDurationMillis", 200) ?: 200
        val loaded = TreeMap<Int, Drawable?>()
        val viewRef = WeakReference(imageView)
        val targetId = prevTargetId
        icons.forEachIndexed { index, icon ->
            val key = cacheKey(icon)
            val listener =
                Icon.OnDrawableLoadedListener { drawable ->
                    if (targetId != prevTargetId) return@OnDrawableLoadedListener
                    iconDrawableCache[key] = drawable
                    loaded[index] = drawable
                    if (loaded.size == icons.size) {
                        showFrames(loaded.values.filterNotNull(), frameDuration, viewRef)
                    }
                }
            val cached = iconDrawableCache[key]
            when {
                cached != null -> listener.onDrawableLoaded(cached)
                icon.type == Icon.TYPE_URI -> loadUri(icon, listener)
                else -> icon.loadDrawableAsync(context, listener, handler)
            }
        }
        if (action != null) {
            BcSmartSpaceUtil.setOnClickListener(this, target, action, notifier, TAG)
        }
        return true
    }

    private fun showFrames(
        frames: List<Drawable>,
        frameDuration: Int,
        viewRef: WeakReference<ImageView?>,
    ) {
        if (frames.isEmpty()) {
            Log.w(TAG, "All images failed to load")
            resetImageView()
            return
        }
        val view = viewRef.get() ?: return
        val animation = AnimationDrawable()
        frames.forEach { animation.addFrame(it, frameDuration) }
        view.setImageDrawable(animation)
        val width = animation.intrinsicWidth
        if (view.layoutParams.width != width) {
            view.layoutParams.width = width
            view.requestLayout()
        }
        animation.start()
    }

    private fun loadUri(icon: Icon, listener: Icon.OnDrawableLoadedListener) {
        val resolver = context.applicationContext.contentResolver
        val uri = icon.uri
        val height = imageHeight
        executor.execute {
            val drawable =
                try {
                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(resolver, uri)) {
                        decoder,
                        info,
                        _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val size = info.size
                        val ratio = if (size.height != 0) size.width.toFloat() / size.height else 0f
                        decoder.setTargetSize((height * ratio).toInt(), height)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to load $uri", e)
                    null
                }
            handler.post { listener.onDrawableLoaded(drawable) }
        }
    }

    override fun setTextColor(color: Int) {}

    private companion object {
        const val TAG = "SubImageTemplateCard"
        val executor = Executors.newSingleThreadExecutor()

        fun cacheKey(icon: Icon): String =
            icon.type.toString() +
                when (icon.type) {
                    Icon.TYPE_BITMAP,
                    Icon.TYPE_ADAPTIVE_BITMAP -> icon.bitmap.hashCode().toString()
                    Icon.TYPE_RESOURCE -> icon.resPackage + String.format("0x%08x", icon.resId)
                    Icon.TYPE_DATA -> icon.dataBytes.contentHashCode().toString()
                    Icon.TYPE_URI,
                    Icon.TYPE_URI_ADAPTIVE_BITMAP -> icon.uriString
                    else -> ""
                }
    }
}
