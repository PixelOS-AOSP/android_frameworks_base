/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.view.View

class AttachStateTracker : View.OnAttachStateChangeListener {
    private val views = HashSet<View>()
    private val listeners = HashSet<View.OnAttachStateChangeListener>()

    fun addListener(listener: View.OnAttachStateChangeListener) {
        listeners.add(listener)
        views.forEach { listener.onViewAttachedToWindow(it) }
    }

    override fun onViewAttachedToWindow(v: View) {
        views.add(v)
        listeners.forEach { it.onViewAttachedToWindow(v) }
    }

    override fun onViewDetachedFromWindow(v: View) {
        views.remove(v)
        listeners.forEach { it.onViewDetachedFromWindow(v) }
    }
}
