/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.volume.dialog.domain.interactor

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.qs.flags.ExpandedAudioDetailedView
import com.android.systemui.qs.flags.QsDetailedView
import javax.inject.Inject

@SysUISingleton
class ExpandedAudioTileDetailsFeatureInteractor
@Inject
constructor(@Application context: Context) {
    private val isEnabled = QsDetailedView.isEnabled && ExpandedAudioDetailedView.isEnabled
    private val resolver = context.contentResolver

    @Volatile private var volumePanelStyle: Int = readStyle()

    init {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    volumePanelStyle = readStyle()
                }
            }
        try {
            resolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.VOLUME_PANEL_STYLE),
                false,
                observer,
                UserHandle.USER_ALL,
            )
        } catch (_: Throwable) {}
    }

    private fun readStyle(): Int =
        try {
            Settings.System.getIntForUser(
                resolver,
                Settings.System.VOLUME_PANEL_STYLE,
                STYLE_VERTICAL,
                UserHandle.USER_CURRENT,
            )
        } catch (_: Throwable) {
            STYLE_VERTICAL
        }

    fun isEnabled(): Boolean {
        return isEnabled
    }

    /**
     * Whether the hardware volume dialog uses the side vertical layout (0) or the top horizontal
     * floating bar (1), controlled by [Settings.System.VOLUME_PANEL_STYLE].
     */
    fun isVolumeDialogVertical(): Boolean = volumePanelStyle != STYLE_HORIZONTAL

    companion object {
        const val STYLE_VERTICAL = 0
        const val STYLE_HORIZONTAL = 1
    }
}
