/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose.zeroone

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.lifecycle.DisposableEffectWithLifecycle
import com.android.compose.modifiers.thenIf
import com.android.compose.settings.rememberSystemIntSetting
import com.android.compose.ui.graphics.drawInOverlay
import com.android.systemui.brightness.domain.model.GammaBrightness
import com.android.systemui.brightness.ui.viewmodel.BrightnessSliderViewModel
import com.android.systemui.brightness.ui.viewmodel.Drag
import com.android.systemui.res.R
import com.android.systemui.shade.ui.composable.dualShadeControlGesture
import com.android.systemui.util.policy.PolicyRestriction
import com.android.systemui.volume.panel.component.volume.slider.ui.viewmodel.AudioStreamSliderViewModel
import com.android.systemui.volume.panel.component.volume.slider.ui.viewmodel.SliderState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Tall vertical capsule Brightness slider styled for the active [ZeroOneCcStyleSpec].
 * Supports vertical drag, tap-to-seek, brightness mirror, policy restrictions, haptics, and
 * tapping the bottom sun icon to toggle Adaptive Brightness.
 */
@Composable
fun ZeroOneVerticalBrightnessSlider(
    viewModel: BrightnessSliderViewModel,
    spec: ZeroOneCcStyleSpec,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val gamma = viewModel.currentBrightness.value
    val minVal = viewModel.minBrightness.value
    val maxVal = viewModel.maxBrightness.value
    val span = (maxVal - minVal).coerceAtLeast(1)
    val autoMode = viewModel.autoMode
    val restriction by
        viewModel.policyRestriction.collectAsStateWithLifecycle(
            initialValue = PolicyRestriction.NoRestriction
        )
    val overriddenByApp by viewModel.brightnessOverriddenByWindow.collectAsStateWithLifecycle()
    val hapticsEnabled =
        rememberSystemIntSetting(Settings.System.QS_BRIGHTNESS_SLIDER_HAPTIC, 1) == 1

    val isRestricted = restriction is PolicyRestriction.Restricted
    val externalFraction =
        if (gamma == BrightnessSliderViewModel.initialValue.value) {
            0.5f
        } else {
            ((gamma - minVal).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(externalFraction) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }

    DisposableEffectWithLifecycle(Unit) {
        onDispose {
            if (isDragging) {
                isDragging = false
                viewModel.setIsDragging(false)
            }
        }
    }

    val targetFraction = if (isDragging) dragFraction else externalFraction
    val animatedFraction by
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "ZeroOneVertBrightnessFill",
        )
    val displayFraction = if (isDragging) dragFraction else animatedFraction

    val iconRes =
        BrightnessSliderViewModel.getIconForPercentage((displayFraction * 100f).coerceIn(0f, 100f))
    val iconColor by
        animateColorAsState(
            targetValue =
                if (displayFraction > 0.22f) spec.brightnessIconOnFill
                else spec.brightnessIconOnTrack,
            label = "ZeroOneVertBrightnessIconTint",
        )

    fun fractionToGamma(f: Float): Int =
        (minVal + (f.coerceIn(0f, 1f) * span).roundToInt()).coerceIn(minVal, maxVal)

    fun maybeTick(f: Float) {
        if (!hapticsEnabled) return
        val bucket = (f.coerceIn(0f, 1f) * 16f).roundToInt()
        if (bucket != lastHapticBucket) {
            lastHapticBucket = bucket
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    val hasAutoBrightness = remember(context) {
        context.resources.getBoolean(com.android.internal.R.bool.config_automatic_brightness_available)
    }

    ZeroOneVerticalCapsuleSlider(
        fraction = displayFraction,
        spec = spec,
        iconRes = iconRes,
        iconTint = iconColor,
        badgeText = if (hasAutoBrightness && autoMode) "A" else null,
        contentDescription = "Brightness",
        modifier =
            modifier.then(if (viewModel.showMirror) Modifier.drawInOverlay() else Modifier),
        onDragStart = { startFrac ->
            if (isRestricted) {
                val r = restriction
                if (r is PolicyRestriction.Restricted) viewModel.showPolicyRestrictionDialog(r)
                return@ZeroOneVerticalCapsuleSlider
            }
            if (overriddenByApp) {
                viewModel.showToast(
                    context,
                    com.android.internal.R.string.brightness_unable_adjust_msg,
                )
                return@ZeroOneVerticalCapsuleSlider
            }
            isDragging = true
            dragFraction = startFrac
            lastHapticBucket = (startFrac * 16f).roundToInt()
            viewModel.setIsDragging(true)
            scope.launch {
                viewModel.onDrag(Drag.Dragging(GammaBrightness(fractionToGamma(startFrac))))
            }
        },
        onDragFraction = { newFrac ->
            if (!isDragging) return@ZeroOneVerticalCapsuleSlider
            dragFraction = newFrac
            maybeTick(newFrac)
            scope.launch {
                viewModel.onDrag(Drag.Dragging(GammaBrightness(fractionToGamma(newFrac))))
            }
        },
        onDragEnd = {
            if (!isDragging) return@ZeroOneVerticalCapsuleSlider
            val finalGamma = fractionToGamma(dragFraction)
            isDragging = false
            viewModel.setIsDragging(false)
            viewModel.emitBrightnessTouchForFalsing()
            scope.launch { viewModel.onDrag(Drag.Stopped(GammaBrightness(finalGamma))) }
        },
        onTapSeek = { tapFrac ->
            if (isRestricted) {
                val r = restriction
                if (r is PolicyRestriction.Restricted) viewModel.showPolicyRestrictionDialog(r)
                return@ZeroOneVerticalCapsuleSlider
            }
            if (overriddenByApp) {
                viewModel.showToast(
                    context,
                    com.android.internal.R.string.brightness_unable_adjust_msg,
                )
                return@ZeroOneVerticalCapsuleSlider
            }
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            val targetGamma = fractionToGamma(tapFrac)
            viewModel.emitBrightnessTouchForFalsing()
            scope.launch { viewModel.onDrag(Drag.Stopped(GammaBrightness(targetGamma))) }
        },
        onBottomIconTap = {
            if (hasAutoBrightness && !isRestricted) {
                if (hapticsEnabled) {
                    view.performHapticFeedback(
                        if (autoMode) HapticFeedbackConstants.TOGGLE_OFF
                        else HapticFeedbackConstants.TOGGLE_ON
                    )
                }
                viewModel.onIconClick()
            }
        },
        onLongPress = null,
    )
}

/**
 * Tall vertical capsule Media Volume slider styled for the active [ZeroOneCcStyleSpec].
 * Uses [AudioStreamSliderViewModel] when available and falls back seamlessly to [AudioManager]
 * so the volume capsule always works regardless of detailed-view flags.
 */
@Composable
fun ZeroOneVerticalVolumeSlider(
    viewModel: AudioStreamSliderViewModel?,
    spec: ZeroOneCcStyleSpec,
    onSettingsClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (viewModel != null) {
        ZeroOneVerticalVolumeSliderVm(
            viewModel = viewModel,
            spec = spec,
            onSettingsClicked = onSettingsClicked,
            modifier = modifier,
        )
    } else {
        ZeroOneVerticalVolumeSliderFallback(
            spec = spec,
            onSettingsClicked = onSettingsClicked,
            modifier = modifier,
        )
    }
}

@Composable
private fun ZeroOneVerticalVolumeSliderVm(
    viewModel: AudioStreamSliderViewModel,
    spec: ZeroOneCcStyleSpec,
    onSettingsClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val sliderState by viewModel.slider.collectAsStateWithLifecycle()
    val hapticsEnabled =
        rememberSystemIntSetting(Settings.System.QS_BRIGHTNESS_SLIDER_HAPTIC, 1) == 1

    val minVal = sliderState.valueRange.start
    val maxVal = sliderState.valueRange.endInclusive
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val externalFraction =
        if (sliderState is SliderState.Empty) 0.5f
        else ((sliderState.value - minVal) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(externalFraction) }
    var lastVolumeStep by remember { mutableIntStateOf(-1) }

    val targetFraction = if (isDragging) dragFraction else externalFraction
    val animatedFraction by
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "ZeroOneVertVolumeFill",
        )
    val displayFraction = if (isDragging) dragFraction else animatedFraction

    val iconRes = volumeIconForFraction(displayFraction)
    val iconColor by
        animateColorAsState(
            targetValue =
                if (displayFraction > 0.22f) spec.volumeIconOnFill else spec.volumeIconOnTrack,
            label = "ZeroOneVertVolumeIconTint",
        )

    fun emitFraction(f: Float) {
        if (!sliderState.isEnabled || sliderState is SliderState.Empty) return
        val newVal = (minVal + f.coerceIn(0f, 1f) * span).coerceIn(minVal, maxVal)
        val rounded = newVal.roundToInt()
        if (rounded != lastVolumeStep) {
            lastVolumeStep = rounded
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            viewModel.onValueChanged(sliderState, rounded.toFloat())
        }
    }

    ZeroOneVerticalCapsuleSlider(
        fraction = displayFraction,
        spec = spec,
        iconRes = iconRes,
        iconTint = iconColor,
        badgeText = null,
        contentDescription = sliderState.a11yContentDescription.ifEmpty { "Media volume" },
        modifier = modifier,
        onDragStart = { startFrac ->
            if (!sliderState.isEnabled) return@ZeroOneVerticalCapsuleSlider
            isDragging = true
            dragFraction = startFrac
            lastVolumeStep = -1
            emitFraction(startFrac)
        },
        onDragFraction = { newFrac ->
            if (!isDragging) return@ZeroOneVerticalCapsuleSlider
            dragFraction = newFrac
            emitFraction(newFrac)
        },
        onDragEnd = {
            if (!isDragging) return@ZeroOneVerticalCapsuleSlider
            isDragging = false
            viewModel.onValueChangeFinished()
        },
        onTapSeek = { tapFrac ->
            if (!sliderState.isEnabled) return@ZeroOneVerticalCapsuleSlider
            lastVolumeStep = -1
            emitFraction(tapFrac)
            viewModel.onValueChangeFinished()
        },
        onBottomIconTap = {
            if (sliderState.isEnabled && sliderState !is SliderState.Empty) {
                if (hapticsEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
                viewModel.toggleMuted(sliderState)
            }
        },
        onLongPress = onSettingsClicked?.let { cb ->
            {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                cb()
            }
        },
    )
}

@Composable
private fun ZeroOneVerticalVolumeSliderFallback(
    spec: ZeroOneCcStyleSpec,
    onSettingsClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val maxVol = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var currentVol by remember {
        mutableIntStateOf(audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 7)
    }
    var lastNonZeroVol by remember { mutableIntStateOf(currentVol.coerceAtLeast(1)) }

    DisposableEffect(context, audioManager) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val v = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: return
                    currentVol = v
                    if (v > 0) lastNonZeroVol = v
                }
            }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(currentVol.toFloat() / maxVol) }
    val targetFraction = if (isDragging) dragFraction else (currentVol.toFloat() / maxVol)
    val animatedFraction by
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "ZeroOneVertVolumeFallbackFill",
        )
    val displayFraction = if (isDragging) dragFraction else animatedFraction
    val iconColor by
        animateColorAsState(
            targetValue =
                if (displayFraction > 0.22f) spec.volumeIconOnFill else spec.volumeIconOnTrack,
            label = "ZeroOneVertVolumeFallbackTint",
        )

    fun setVolumeFromFraction(f: Float) {
        val step = (f.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
        if (step != currentVol) {
            currentVol = step
            if (step > 0) lastNonZeroVol = step
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        }
    }

    ZeroOneVerticalCapsuleSlider(
        fraction = displayFraction,
        spec = spec,
        iconRes = volumeIconForFraction(displayFraction),
        iconTint = iconColor,
        badgeText = null,
        contentDescription = "Media volume",
        modifier = modifier,
        onDragStart = { startFrac ->
            isDragging = true
            dragFraction = startFrac
            setVolumeFromFraction(startFrac)
        },
        onDragFraction = { newFrac ->
            if (!isDragging) return@ZeroOneVerticalCapsuleSlider
            dragFraction = newFrac
            setVolumeFromFraction(newFrac)
        },
        onDragEnd = { isDragging = false },
        onTapSeek = { setVolumeFromFraction(it) },
        onBottomIconTap = {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            val target = if (currentVol > 0) 0 else lastNonZeroVol.coerceIn(1, maxVol)
            currentVol = target
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        },
        onLongPress = onSettingsClicked?.let { cb ->
            {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                cb()
            }
        },
    )
}

@DrawableRes
private fun volumeIconForFraction(fraction: Float): Int =
    when {
        fraction <= 0.01f -> R.drawable.ic_volume_media_mute
        else -> R.drawable.ic_volume_media
    }

/**
 * Shared vertical capsule slider shell used by both Brightness and Volume sliders.
 * Uses pure GPU-friendly gradients and specular borders (zero extra blur passes) for 120 fps smoothness.
 */
@Composable
private fun ZeroOneVerticalCapsuleSlider(
    fraction: Float,
    spec: ZeroOneCcStyleSpec,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    badgeText: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onDragStart: (Float) -> Unit,
    onDragFraction: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onTapSeek: (Float) -> Unit,
    onBottomIconTap: () -> Unit,
    onLongPress: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(spec.sliderCorner)
    val density = LocalDensity.current
    val bottomIconZonePx = remember(density) { with(density) { 46.dp.toPx() } }
    var sizePx by remember { mutableStateOf(IntSize.Zero) }

    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragFraction by rememberUpdatedState(onDragFraction)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnTapSeek by rememberUpdatedState(onTapSeek)
    val latestOnBottomIconTap by rememberUpdatedState(onBottomIconTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestFraction by rememberUpdatedState(fraction)

    fun yToFraction(y: Float): Float {
        val h = sizePx.height.toFloat().coerceAtLeast(1f)
        return (1f - (y / h)).coerceIn(0f, 1f)
    }

    Box(
        modifier =
            modifier
                .dualShadeControlGesture()
                .clip(shape)
                .then(
                    if (spec.sliderTrackBrush != null) {
                        Modifier.background(spec.sliderTrackBrush, shape)
                    } else {
                        Modifier.background(spec.sliderTrackBg, shape)
                    }
                )
                .onSizeChanged { sizePx = it }
                .semantics {
                    this.contentDescription = contentDescription
                    this.progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            val h = sizePx.height.toFloat()
                            if (h > 0f && (h - offset.y) <= bottomIconZonePx) {
                                latestOnBottomIconTap()
                            } else {
                                latestOnTapSeek(yToFraction(offset.y))
                            }
                        },
                        onLongPress = { latestOnLongPress?.invoke() },
                    )
                }
                .pointerInput(Unit) {
                    var currentDragFrac = 0f
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            // Start smoothly from the current fill or finger position.
                            val fingerFrac = yToFraction(startOffset.y)
                            currentDragFrac =
                                if (abs(fingerFrac - latestFraction) > 0.15f) fingerFrac
                                else latestFraction
                            latestOnDragStart(currentDragFrac)
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val h = sizePx.height.toFloat().coerceAtLeast(1f)
                            currentDragFrac = (currentDragFrac - dragAmount / h).coerceIn(0f, 1f)
                            latestOnDragFraction(currentDragFrac)
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragEnd() },
                    )
                }
    ) {
        // Active bottom-up fill clipped smoothly inside the capsule
        Box(
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(fraction.coerceIn(0f, 1f))
                    .then(
                        if (spec.sliderFillBrush != null) {
                            Modifier.background(spec.sliderFillBrush)
                        } else {
                            Modifier.background(spec.sliderFillBg)
                        }
                    )
        )

        // Subtle glass top highlight sheen for iOS Liquid Glass / ColorOS
        if (
            spec.preset == ZeroOneQsPreset.IOS_GLASS ||
                spec.preset == ZeroOneQsPreset.COLOR_OS
        ) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    Color.Transparent,
                                )
                            )
                        )
            )
        }

        // Bottom icon (+ optional OriginOS badge / Auto-Brightness 'A' indicator)
        Box(
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .size(34.dp)
                    .thenIf(spec.sliderIconBadgeBg != null && fraction > 0.22f) {
                        Modifier.clip(CircleShape).background(spec.sliderIconBadgeBg!!)
                    },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
            if (badgeText != null) {
                Box(
                    modifier =
                        Modifier.align(Alignment.TopEnd)
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(iconTint),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = badgeText,
                        style =
                            TextStyle(
                                color =
                                    if (fraction > 0.22f) spec.sliderFillBg else spec.sliderTrackBg,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                    )
                }
            }
        }

        // Specular outer rim drawn over fill + track so edges stay crisp at 100% fill
        spec.sliderBorder?.let { rim ->
            Box(modifier = Modifier.fillMaxSize().border(rim.width, rim.brush, shape))
        }
    }
}
