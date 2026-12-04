/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceTarget
import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import com.android.systemui.res.R
import com.android.systemui.plugins.BcSmartspaceDataPlugin

class BcSmartspaceCardFlight
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) :
    BcSmartspaceCardSecondary(context, attrs) {

    private lateinit var qrCodeView: ImageView

    override fun onFinishInflate() {
        super.onFinishInflate()
        qrCodeView = requireViewById(R.id.flight_qr_code)
    }

    override fun resetUi() {
        BcSmartspaceTemplateDataUtils.updateVisibility(qrCodeView, GONE)
    }

    override fun setSmartspaceActions(
        target: SmartspaceTarget,
        notifier: BcSmartspaceDataPlugin.SmartspaceEventNotifier?,
    ): Boolean {
        val extras = target.baseAction?.extras ?: return false
        if (!extras.containsKey("qrCodeBitmap")) return false
        qrCodeView.setImageBitmap(extras.getBitmap("qrCodeBitmap"))
        BcSmartspaceTemplateDataUtils.updateVisibility(qrCodeView, VISIBLE)
        return true
    }

    override fun setTextColor(color: Int) {}
}
