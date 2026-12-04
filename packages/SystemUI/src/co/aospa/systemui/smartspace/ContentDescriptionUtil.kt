/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.view.View
import com.android.systemui.res.R

object ContentDescriptionUtil {
    @JvmStatic
    fun setFormattedContentDescription(
        view: View,
        text: CharSequence?,
        iconDescription: CharSequence?,
    ) {
        view.contentDescription =
            when {
                text.isNullOrEmpty() -> iconDescription
                iconDescription.isNullOrEmpty() -> text
                else ->
                    view.context.getString(
                        R.string.generic_smartspace_concatenated_desc,
                        iconDescription,
                        text,
                    )
            }
    }
}
