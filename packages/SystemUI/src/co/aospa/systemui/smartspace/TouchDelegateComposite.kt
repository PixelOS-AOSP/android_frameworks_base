/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.graphics.Rect
import android.view.MotionEvent
import android.view.TouchDelegate
import android.view.View

class TouchDelegateComposite(view: View) : TouchDelegate(Rect(), view) {
    val delegates = ArrayList<TouchDelegate>()

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        for (delegate in delegates) {
            event.setLocation(x, y)
            if (delegate.onTouchEvent(event)) return true
        }
        return false
    }
}
