/*
 * Copyright (C) 2025 The AxionAOSP Project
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
package com.android.systemui.edgelight

import android.app.Notification
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import android.view.WindowManager
import android.widget.FrameLayout

import com.android.settingslib.Utils

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.NotificationListener
import com.android.systemui.util.ScrimUtils
import com.android.internal.util.ContrastColorUtil

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@SysUISingleton
class EdgeLightViewController 
@Inject 
constructor(
    private val context: Context,
    private val listener: NotificationListener,
) : NotificationListener.NotificationHandler,
    ScrimUtils.ScrimEventListener {

    private val edgeLightView = EdgeLightView(context)
    private val settingsRepo = EdgeLightSettingsRepository(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val wallpaperManager = context.getSystemService(WallpaperManager::class.java)!!
    private val windowManager = context.getSystemService(WindowManager::class.java)

    private var currentSettings = settingsRepo.currentSettings()
    private var inGameOverlayView: EdgeLightView? = null
    private var inGameOverlayAttached = false

    private var job: Job? = null

    private var isDozing = false

    private var lastNotificationKey: String? = null
    private var lastNotificationText: CharSequence? = null
    private var lastNotificationTime: Long = 0L
    private val deduplicationWindowMs = 3000L
    private var lastNotifColor: Int = Color.TRANSPARENT

    init {
        INSTANCE = this

        ScrimUtils.get().addListener(this)
        observeSettings()
    }

    fun getEdgeLightView(): FrameLayout = edgeLightView

    private fun resolveNotificationColor(sbn: StatusBarNotification?): Int {
        val notifColor = sbn?.notification?.color ?: Color.TRANSPARENT
        val accent = Utils.getColorAccentDefaultColor(context)
        return when {
            notifColor == Color.TRANSPARENT || notifColor == 0 -> accent
            ContrastColorUtil.isColorDark(notifColor) -> accent
            else -> notifColor
        }
    }

    private fun getColor(sbn: StatusBarNotification? = null): Int =
        when (currentSettings.colorMode) {
            COLOR_MODE_ACCENT -> Utils.getColorAccentDefaultColor(context)
            COLOR_MODE_CUSTOM -> currentSettings.customColor
            COLOR_MODE_WALLPAPER -> wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                    ?.primaryColor?.toArgb() ?: Utils.getColorAccentDefaultColor(context)
            COLOR_MODE_NOTIFICATION -> if (sbn != null) resolveNotificationColor(sbn) else lastNotifColor
            COLOR_MODE_RAINBOW -> EdgeLightView.COLOR_RAINBOW
            else -> Utils.getColorAccentDefaultColor(context)
        }

    private fun observeSettings() {
        job?.cancel()
        job = scope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                currentSettings = settings
                if (!settings.isEnabled) {
                    edgeLightView.pulseRunning = false
                    edgeLightView.visible = false
                } else {
                    applySettingsToView(edgeLightView, settings)
                }
                if (!settings.inGameEnabled) {
                    stopInGameOverlay()
                }
            }
        }
    }

    private fun applySettingsToView(
        view: EdgeLightView,
        settings: EdgeLightSettings,
        sbn: StatusBarNotification? = null,
    ) {
        view.paintColor = getColor(sbn)
        view.userPulseCount = settings.pulseCount
        view.userStrokeWidth = settings.strokeWidth
        view.edgeStyle = settings.edgeStyle
        view.animationEffect = settings.animationEffect
    }

    private fun updateView() {
        if (!currentSettings.isEnabled) {
            edgeLightView.pulseRunning = false
            edgeLightView.visible = false
        } else {
            applySettingsToView(edgeLightView, currentSettings)
        }
    }

    private fun isDuplicate(sbn: StatusBarNotification): Boolean {
        val currentKey = sbn.key
        val currentText = sbn.notification.extras.getCharSequence(Notification.EXTRA_TEXT)
        val now = System.currentTimeMillis()
        if (currentKey == lastNotificationKey &&
            currentText == lastNotificationText &&
            (now - lastNotificationTime <= deduplicationWindowMs)
        ) {
            return true
        }
        lastNotificationKey = currentKey
        lastNotificationText = currentText
        lastNotificationTime = now
        return false
    }

    private fun triggerInGamePulseInternal(sbn: StatusBarNotification) {
        scope.launch {
            if (!currentSettings.inGameEnabled || isDozing) return@launch
            if (isDuplicate(sbn)) return@launch

            val wm = windowManager ?: return@launch
            val view = inGameOverlayView ?: EdgeLightView(context).also { created ->
                created.onPulseFinished = { detachInGameOverlay() }
                inGameOverlayView = created
            }

            if (currentSettings.colorMode == COLOR_MODE_NOTIFICATION) {
                lastNotifColor = resolveNotificationColor(sbn)
            }
            applySettingsToView(view, currentSettings, sbn)

            val finishCallback: () -> Unit = { detachInGameOverlay() }
            if (view.pulseRunning) {
                view.onPulseFinished = null
                view.pulseRunning = false
            }
            view.onPulseFinished = finishCallback

            if (!inGameOverlayAttached) {
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_NAVIGATION_BAR_PANEL,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    privateFlags = privateFlags or
                        WindowManager.LayoutParams.PRIVATE_FLAG_TRUSTED_OVERLAY or
                        WindowManager.LayoutParams.PRIVATE_FLAG_NO_MOVE_ANIMATION
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    setFitInsetsTypes(0)
                    title = "EdgeLightInGame"
                }
                try {
                    wm.addView(view, lp)
                    inGameOverlayAttached = true
                } catch (_: Throwable) {
                    return@launch
                }
            }

            view.visible = true
            view.pulseRunning = true
        }
    }

    private fun stopInGameOverlay() {
        inGameOverlayView?.let { view ->
            view.pulseRunning = false
            view.visible = false
        }
        detachInGameOverlay()
    }

    private fun detachInGameOverlay() {
        val view = inGameOverlayView ?: return
        if (!inGameOverlayAttached) return
        inGameOverlayAttached = false
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Throwable) {}
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        if (!currentSettings.isEnabled || !isDozing
                || currentSettings.colorMode != COLOR_MODE_NOTIFICATION) return

        if (isDuplicate(sbn)) return

        lastNotifColor = resolveNotificationColor(sbn)
        edgeLightView.paintColor = lastNotifColor
    }

    override fun onDozingChanged(dozing: Boolean) {
        isDozing = dozing
        if (dozing) {
            stopInGameOverlay()
        }
        if (!currentSettings.isEnabled) return
        if (!isDozing) {
            edgeLightView.pulseRunning = false
            edgeLightView.visible = false
        }
    }

    override fun onKeyguardShowingChanged(showing: Boolean) {
        if (!currentSettings.isEnabled) return
        if (!showing) {
            edgeLightView.pulseRunning = false
            edgeLightView.visible = false
            listener.removeNotificationHandler(this)
        } else {
            listener.addNotificationHandler(this)
            updateView()
        }
    }

    override fun onKeyguardFadingAwayChanged(fadingAway: Boolean) {
        if (!currentSettings.isEnabled) return
        if (fadingAway) {
            edgeLightView.pulseRunning = false
            edgeLightView.visible = false
        }
    }

    override fun onKeyguardGoingAwayChanged(goingAway: Boolean) {
        if (!currentSettings.isEnabled) return
        if (goingAway) {
            edgeLightView.pulseRunning = false
            edgeLightView.visible = false
        }
    }

    override fun setPulsing(pulsing: Boolean) {
        if (!currentSettings.isEnabled || !pulsing || !isDozing) return
        edgeLightView.apply {
            visible = true
            pulseRunning = true
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap) {}
    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {}
    override fun onNotificationsInitialized() {}
    override fun onNotificationRankingUpdate(rankingMap: RankingMap) {}

    companion object {
        private const val COLOR_MODE_ACCENT = "accent"
        private const val COLOR_MODE_NOTIFICATION = "notification"
        private const val COLOR_MODE_WALLPAPER = "wallpaper"
        private const val COLOR_MODE_CUSTOM = "custom"
        private const val COLOR_MODE_RAINBOW = "rainbow"

        @Volatile
        private var INSTANCE: EdgeLightViewController? = null

        @JvmStatic
        fun get(context: Context): EdgeLightViewController {
            return INSTANCE ?: throw IllegalStateException(
                "EdgeLightViewController not initialized"
            )
        }

        @JvmStatic
        fun triggerInGamePulse(sbn: StatusBarNotification) {
            INSTANCE?.triggerInGamePulseInternal(sbn)
        }
    }
}
