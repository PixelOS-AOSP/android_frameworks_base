/*
 * Copyright (C) 2026 Paranoid Android
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.systemui.smartspace

import android.app.smartspace.SmartspaceAction
import android.app.smartspace.SmartspaceTarget
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.os.UserHandle
import android.text.TextUtils
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.media.NotificationMediaManager
import com.android.systemui.media.remedia.data.model.MediaDataUtils
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import com.android.systemui.statusbar.lockscreen.LockscreenSmartspaceController
import com.android.systemui.util.concurrency.DelayableExecutor
import javax.inject.Inject

@SysUISingleton
class KeyguardMediaViewController
@Inject
constructor(
    private val context: Context,
    private val smartspaceController: LockscreenSmartspaceController,
    private val mediaManager: NotificationMediaManager,
    private val userTracker: UserTracker,
    @Main private val uiExecutor: DelayableExecutor,
) {
    private val mediaComponent = ComponentName(context, KeyguardMediaViewController::class.java)
    private var title: CharSequence? = null
    private var artist: CharSequence? = null

    private val mediaListener =
        object : NotificationMediaManager.MediaListener {
            override fun onPrimaryMetadataOrStateChanged(metadata: MediaMetadata?, state: Int) {
                uiExecutor.execute { update(metadata, state) }
            }
        }

    fun init() {
        mediaManager.addCallback(mediaListener)
    }

    private fun update(metadata: MediaMetadata?, state: Int) {
        if (!MediaDataUtils.isPlayingState(state)) {
            setTarget(null)
            return
        }
        val newTitle =
            metadata?.let {
                it.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).takeUnless(TextUtils::isEmpty)
                    ?: it.getText(MediaMetadata.METADATA_KEY_TITLE).takeUnless(TextUtils::isEmpty)
                    ?: context.getString(R.string.music_controls_no_title)
            }
        val newArtist = metadata?.getText(MediaMetadata.METADATA_KEY_ARTIST)
        if (TextUtils.equals(title, newTitle) && TextUtils.equals(artist, newArtist)) return
        if (newTitle == null) {
            setTarget(null)
            return
        }
        title = newTitle
        artist = newArtist
        val target =
            SmartspaceTarget.Builder(
                    "deviceMedia",
                    mediaComponent,
                    UserHandle.of(userTracker.userId),
                )
                .setFeatureType(FEATURE_DEVICE_MEDIA)
                .setHeaderAction(
                    SmartspaceAction.Builder("deviceMediaTitle", newTitle.toString())
                        .setSubtitle(newArtist)
                        .setIcon(mediaManager.mediaIcon)
                        .build()
                )
                .build()
        smartspaceController.setMediaTarget(target)
    }

    private fun setTarget(target: SmartspaceTarget?) {
        if (target == null) {
            title = null
            artist = null
        }
        smartspaceController.setMediaTarget(target)
    }

    private companion object {
        const val FEATURE_DEVICE_MEDIA = 41
    }
}
