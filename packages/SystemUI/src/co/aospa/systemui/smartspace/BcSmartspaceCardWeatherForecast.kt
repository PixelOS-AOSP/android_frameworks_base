/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class BcSmartspaceCardWeatherForecast
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    override fun onFinishInflate() {
        super.onFinishInflate()
        addChainedColumns(R.layout.smartspace_card_weather_forecast_column)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val extras = target.baseAction?.extras ?: return false
        var updated = false
        if (extras.containsKey("temperatureValues")) {
            extras.getStringArray("temperatureValues")?.let { values ->
                updateFields(values.size, R.id.temperature_value) { v, i ->
                    (v as TextView).text = values[i]
                }
            }
            updated = true
        }
        if (extras.containsKey("weatherIcons")) {
            @Suppress("DEPRECATION")
            (extras.get("weatherIcons") as? Array<*>)?.let { icons ->
                updateFields(icons.size, R.id.weather_icon) { v, i ->
                    (v as ImageView).setImageBitmap(icons[i] as? Bitmap)
                }
            }
            updated = true
        }
        if (extras.containsKey("timestamps")) {
            extras.getStringArray("timestamps")?.let { values ->
                updateFields(values.size, R.id.timestamp) { v, i ->
                    (v as TextView).text = values[i]
                }
            }
            updated = true
        }
        return updated
    }

    override fun setTextColor(color: Int) {
        for (i in 0 until childCount) {
            val column = getChildAt(i)
            column.findViewById<TextView>(R.id.temperature_value)?.setTextColor(color)
            column.findViewById<TextView>(R.id.timestamp)?.setTextColor(color)
        }
    }

    private fun updateFields(count: Int, viewId: Int, update: (View, Int) -> Unit) {
        if (!showColumns(count)) return
        for (i in 0 until minOf(COLUMNS, count)) {
            val view = getChildAt(i).findViewById<View>(viewId) ?: return
            update(view, i)
        }
    }
}
