/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose.zeroone

import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_INACTIVE
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.compose.settings.rememberSecureIntSetting
import com.android.systemui.qs.panels.ui.compose.infinitegrid.QSTileBorder
import com.android.systemui.qs.panels.ui.compose.infinitegrid.TileColors

/** Settings.Secure key selecting the ZeroOne Control Center preset (0..5). */
const val ZEROONE_QS_CC_STYLE_KEY = "zeroone_qs_cc_style"

/**
 * Optional label visibility override for Control Center tile grids:
 * - -1 = follow preset default
 * - 0 = force hide labels
 * - 1 = force show labels
 */
const val ZEROONE_QS_CC_SHOW_LABELS_KEY = "zeroone_qs_cc_show_labels"

/** Available Quick Settings Control Center style presets. */
enum class ZeroOneQsPreset(val id: Int) {
    /** Standard Android 17 / ZeroOne Expressive QS layout. */
    DEFAULT(0),

    /** OxygenOS 15: High-contrast matte pills, tall crisp capsules, labeled circular grid. */
    OXYGEN_OS(1),

    /** ColorOS 16: Luminous frosted glass cards & capsules with glossy top specular rim. */
    COLOR_OS(2),

    /** HyperOS 3: Bold rounded-rect hero cards & sliders with clean icon-only circular grid. */
    HYPER_OS(3),

    /** iOS 26 (Liquid Glass): Floating translucent glass capsules with glowing specular rims. */
    IOS_GLASS(4),

    /** OriginOS 6: Vibrant Monet-tinted bento cards, vertical capsules, and squircle tile grid. */
    ORIGIN_OS(5);

    companion object {
        fun fromId(id: Int): ZeroOneQsPreset = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** Observes the active [ZeroOneQsPreset] from Settings.Secure. */
@Composable
fun rememberZeroOneQsPreset(): ZeroOneQsPreset {
    val id = rememberSecureIntSetting(ZEROONE_QS_CC_STYLE_KEY, ZeroOneQsPreset.DEFAULT.id)
    return ZeroOneQsPreset.fromId(id)
}

/** Observes whether Control Center tiles should display labels underneath. */
@Composable
fun rememberZeroOneCcShowLabels(preset: ZeroOneQsPreset): Boolean {
    val override = rememberSecureIntSetting(ZEROONE_QS_CC_SHOW_LABELS_KEY, -1)
    return when (override) {
        0 -> false
        1 -> true
        else -> when (preset) {
            ZeroOneQsPreset.HYPER_OS, ZeroOneQsPreset.IOS_GLASS -> false
            else -> true
        }
    }
}

@Immutable
data class ZeroOneBorderSpec(
    val width: Dp,
    val brush: Brush,
)

@Immutable
data class ZeroOneCcStyleSpec(
    val preset: ZeroOneQsPreset,
    val heroPillCorner: Dp,
    val mediaCorner: Dp,
    val sliderCorner: Dp,
    val tileShape: Shape,
    val tileSize: Dp,
    val bentoHeight: Dp,
    val gridColumns: Int,
    val gridRowsWithLabels: Int,
    val gridRowsIconOnly: Int,
    // Hero connectivity pills (top 2 tiles)
    val heroUsesIconDisc: Boolean,
    val heroActiveBg: Color,
    val heroActiveBrush: Brush?,
    val heroInactiveBg: Color,
    val heroInactiveBrush: Brush?,
    val heroActiveBorder: ZeroOneBorderSpec?,
    val heroInactiveBorder: ZeroOneBorderSpec?,
    val heroIconDiscActiveBg: Color,
    val heroIconDiscInactiveBg: Color,
    val heroIconActiveTint: Color,
    val heroIconInactiveTint: Color,
    val heroTitleActive: Color,
    val heroTitleInactive: Color,
    val heroSubtitleActive: Color,
    val heroSubtitleInactive: Color,
    // Media card
    val mediaCardBg: Color,
    val mediaCardBrush: Brush?,
    val mediaCardBorder: ZeroOneBorderSpec?,
    val mediaContentPrimary: Color,
    val mediaContentSecondary: Color,
    val mediaAccentTint: Color,
    // Vertical & horizontal sliders
    val sliderTrackBg: Color,
    val sliderTrackBrush: Brush?,
    val sliderFillBg: Color,
    val sliderFillBrush: Brush?,
    val sliderBorder: ZeroOneBorderSpec?,
    val brightnessIconOnFill: Color,
    val brightnessIconOnTrack: Color,
    val volumeIconOnFill: Color,
    val volumeIconOnTrack: Color,
    val sliderIconBadgeBg: Color?,
    // Circular / squircle grid tiles
    val tileActiveBg: Color,
    val tileActiveBrush: Brush?,
    val tileInactiveBg: Color,
    val tileInactiveBrush: Brush?,
    val tileUnavailableBg: Color,
    val tileActiveIcon: Color,
    val tileInactiveIcon: Color,
    val tileUnavailableIcon: Color,
    val tileActiveBorder: ZeroOneBorderSpec?,
    val tileInactiveBorder: ZeroOneBorderSpec?,
    val tileLabelColor: Color,
    // Footer bar (pager dots + edit pill)
    val footerPillBg: Color,
    val footerPillBorder: ZeroOneBorderSpec?,
    val footerDotActive: Color,
    val footerDotInactive: Color,
    val footerIconTint: Color,
)

/** Resolves the complete visual tokens for [preset], adapting cleanly to dark and light themes. */
@Composable
fun rememberZeroOneCcStyleSpec(preset: ZeroOneQsPreset): ZeroOneCcStyleSpec {
    val isDark = isSystemInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    val sunAmber = Color(0xFFF5A623)
    val iOSBlue = Color(0xFF0A84FF)

    return when (preset) {
        ZeroOneQsPreset.OXYGEN_OS -> {
            // OxygenOS 15: Crisp matte charcoal/alabaster surfaces, pure high-contrast active discs,
            // tall 28dp capsule sliders with bright white/silver fill and golden sun icon.
            val surfaceBg = if (isDark) Color(0xFF2B2C2F).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.78f)
            val activePlate = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
            val onActivePlate = if (isDark) Color(0xFF141517) else Color(0xFFF8F9FA)
            val sliderTrack = if (isDark) Color(0xFF26272A).copy(alpha = 0.88f) else Color(0xFFD6DCE2).copy(alpha = 0.78f)
            val sliderFill = if (isDark) Color(0xFFDCDFE4) else Color.White
            val subtleBorder = ZeroOneBorderSpec(
                width = 0.75.dp,
                brush = SolidColor(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)),
            )
            ZeroOneCcStyleSpec(
                preset = preset,
                heroPillCorner = 34.dp,
                mediaCorner = 26.dp,
                sliderCorner = 28.dp,
                tileShape = CircleShape,
                tileSize = 56.dp,
                bentoHeight = 164.dp,
                gridColumns = 4,
                gridRowsWithLabels = 3,
                gridRowsIconOnly = 4,
                heroUsesIconDisc = true,
                heroActiveBg = surfaceBg,
                heroActiveBrush = null,
                heroInactiveBg = surfaceBg,
                heroInactiveBrush = null,
                heroActiveBorder = subtleBorder,
                heroInactiveBorder = subtleBorder,
                heroIconDiscActiveBg = activePlate,
                heroIconDiscInactiveBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                heroIconActiveTint = onActivePlate,
                heroIconInactiveTint = if (isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF1E2022),
                heroTitleActive = if (isDark) Color.White else Color(0xFF141517),
                heroTitleInactive = if (isDark) Color.White.copy(alpha = 0.82f) else Color(0xFF1E2022),
                heroSubtitleActive = if (isDark) Color.White.copy(alpha = 0.65f) else Color(0xFF4A4D52),
                heroSubtitleInactive = if (isDark) Color.White.copy(alpha = 0.50f) else Color(0xFF6B7075),
                mediaCardBg = surfaceBg,
                mediaCardBrush = null,
                mediaCardBorder = subtleBorder,
                mediaContentPrimary = if (isDark) Color.White else Color(0xFF141517),
                mediaContentSecondary = if (isDark) Color.White.copy(alpha = 0.62f) else Color(0xFF55595E),
                mediaAccentTint = if (isDark) Color.White else scheme.primary,
                sliderTrackBg = sliderTrack,
                sliderTrackBrush = null,
                sliderFillBg = sliderFill,
                sliderFillBrush = null,
                sliderBorder = subtleBorder,
                brightnessIconOnFill = sunAmber,
                brightnessIconOnTrack = if (isDark) sunAmber.copy(alpha = 0.90f) else Color(0xFF5A5E63),
                volumeIconOnFill = Color(0xFF1E2024),
                volumeIconOnTrack = if (isDark) Color.White.copy(alpha = 0.78f) else Color(0xFF3A3D42),
                sliderIconBadgeBg = null,
                tileActiveBg = activePlate,
                tileActiveBrush = null,
                tileInactiveBg = surfaceBg,
                tileInactiveBrush = null,
                tileUnavailableBg = surfaceBg.copy(alpha = 0.45f),
                tileActiveIcon = onActivePlate,
                tileInactiveIcon = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF1E2022),
                tileUnavailableIcon = if (isDark) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.30f),
                tileActiveBorder = null,
                tileInactiveBorder = subtleBorder,
                tileLabelColor = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF1E2022),
                footerPillBg = surfaceBg,
                footerPillBorder = subtleBorder,
                footerDotActive = if (isDark) Color.White else Color(0xFF141517),
                footerDotInactive = if (isDark) Color.White.copy(alpha = 0.32f) else Color.Black.copy(alpha = 0.25f),
                footerIconTint = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1A1C1E),
            )
        }

        ZeroOneQsPreset.COLOR_OS -> {
            // ColorOS 16: Soft translucent frosted glass surfaces, top sheen, 1dp specular rim,
            // Monet-accent active highlight, luminous white vertical slider fill.
            val glassBrush = Brush.verticalGradient(
                if (isDark) {
                    listOf(Color.White.copy(alpha = 0.19f), Color.White.copy(alpha = 0.09f))
                } else {
                    listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.54f))
                }
            )
            val activeAccentBrush = Brush.verticalGradient(
                listOf(scheme.primary.copy(alpha = 0.95f), scheme.primary.copy(alpha = 0.76f))
            )
            val glassRim = ZeroOneBorderSpec(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.34f else 0.72f),
                        Color.White.copy(alpha = if (isDark) 0.06f else 0.18f),
                    )
                ),
            )
            val activeRim = ZeroOneBorderSpec(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.10f))
                ),
            )
            val sliderFillBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.84f))
            )
            ZeroOneCcStyleSpec(
                preset = preset,
                heroPillCorner = 26.dp,
                mediaCorner = 24.dp,
                sliderCorner = 26.dp,
                tileShape = CircleShape,
                tileSize = 54.dp,
                bentoHeight = 164.dp,
                gridColumns = 4,
                gridRowsWithLabels = 3,
                gridRowsIconOnly = 4,
                heroUsesIconDisc = false,
                heroActiveBg = scheme.primary.copy(alpha = 0.88f),
                heroActiveBrush = activeAccentBrush,
                heroInactiveBg = if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.64f),
                heroInactiveBrush = glassBrush,
                heroActiveBorder = activeRim,
                heroInactiveBorder = glassRim,
                heroIconDiscActiveBg = Color.White.copy(alpha = 0.22f),
                heroIconDiscInactiveBg = Color.White.copy(alpha = 0.14f),
                heroIconActiveTint = scheme.onPrimary,
                heroIconInactiveTint = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1A1C1E),
                heroTitleActive = scheme.onPrimary,
                heroTitleInactive = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF1A1C1E),
                heroSubtitleActive = scheme.onPrimary.copy(alpha = 0.80f),
                heroSubtitleInactive = if (isDark) Color.White.copy(alpha = 0.62f) else Color(0xFF4F545A),
                mediaCardBg = if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.64f),
                mediaCardBrush = glassBrush,
                mediaCardBorder = glassRim,
                mediaContentPrimary = if (isDark) Color.White else Color(0xFF16181A),
                mediaContentSecondary = if (isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF52575D),
                mediaAccentTint = scheme.primary,
                sliderTrackBg = if (isDark) Color.Black.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.10f),
                sliderTrackBrush = glassBrush,
                sliderFillBg = Color.White.copy(alpha = 0.92f),
                sliderFillBrush = sliderFillBrush,
                sliderBorder = glassRim,
                brightnessIconOnFill = sunAmber,
                brightnessIconOnTrack = if (isDark) Color.White.copy(alpha = 0.86f) else Color(0xFF3E4247),
                volumeIconOnFill = lerp(scheme.primary, iOSBlue, 0.45f),
                volumeIconOnTrack = if (isDark) Color.White.copy(alpha = 0.86f) else Color(0xFF3E4247),
                sliderIconBadgeBg = null,
                tileActiveBg = Color.White.copy(alpha = 0.94f),
                tileActiveBrush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.86f))
                ),
                tileInactiveBg = if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.60f),
                tileInactiveBrush = glassBrush,
                tileUnavailableBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.30f),
                tileActiveIcon = scheme.primary,
                tileInactiveIcon = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1E2024),
                tileUnavailableIcon = if (isDark) Color.White.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.30f),
                tileActiveBorder = activeRim,
                tileInactiveBorder = glassRim,
                tileLabelColor = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1C1E21),
                footerPillBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.64f),
                footerPillBorder = glassRim,
                footerDotActive = if (isDark) Color.White else scheme.primary,
                footerDotInactive = if (isDark) Color.White.copy(alpha = 0.36f) else Color.Black.copy(alpha = 0.24f),
                footerIconTint = if (isDark) Color.White else Color(0xFF1A1C1E),
            )
        }

        ZeroOneQsPreset.HYPER_OS -> {
            // HyperOS 3: Clean Xiaomi rounded-rect (22dp) top cards (crisp white active with vivid
            // accent icon & dark bold text), 22dp vertical pure-white sliders, icon-only circular grid.
            val inactiveCard = if (isDark) Color(0xFF202226).copy(alpha = 0.72f) else Color(0xFFE7EBF0).copy(alpha = 0.82f)
            val activeCard = Color.White.copy(alpha = 0.96f)
            val subtleRim = ZeroOneBorderSpec(
                width = 0.8.dp,
                brush = SolidColor(if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.70f)),
            )
            val hyperAccent = lerp(scheme.primary, iOSBlue, 0.35f)
            ZeroOneCcStyleSpec(
                preset = preset,
                heroPillCorner = 22.dp,
                mediaCorner = 22.dp,
                sliderCorner = 22.dp,
                tileShape = CircleShape,
                tileSize = 56.dp,
                bentoHeight = 164.dp,
                gridColumns = 4,
                gridRowsWithLabels = 3,
                gridRowsIconOnly = 4,
                heroUsesIconDisc = false,
                heroActiveBg = activeCard,
                heroActiveBrush = null,
                heroInactiveBg = inactiveCard,
                heroInactiveBrush = null,
                heroActiveBorder = null,
                heroInactiveBorder = subtleRim,
                heroIconDiscActiveBg = hyperAccent.copy(alpha = 0.14f),
                heroIconDiscInactiveBg = Color.Transparent,
                heroIconActiveTint = hyperAccent,
                heroIconInactiveTint = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF22252A),
                heroTitleActive = Color(0xFF141619),
                heroTitleInactive = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1E2126),
                heroSubtitleActive = Color(0xFF535860),
                heroSubtitleInactive = if (isDark) Color.White.copy(alpha = 0.56f) else Color(0xFF646970),
                mediaCardBg = inactiveCard,
                mediaCardBrush = null,
                mediaCardBorder = subtleRim,
                mediaContentPrimary = if (isDark) Color.White else Color(0xFF16181C),
                mediaContentSecondary = if (isDark) Color.White.copy(alpha = 0.64f) else Color(0xFF5A5F66),
                mediaAccentTint = hyperAccent,
                sliderTrackBg = inactiveCard,
                sliderTrackBrush = null,
                sliderFillBg = Color.White,
                sliderFillBrush = null,
                sliderBorder = subtleRim,
                brightnessIconOnFill = sunAmber,
                brightnessIconOnTrack = if (isDark) Color.White.copy(alpha = 0.82f) else Color(0xFF3E4248),
                volumeIconOnFill = hyperAccent,
                volumeIconOnTrack = if (isDark) Color.White.copy(alpha = 0.82f) else Color(0xFF3E4248),
                sliderIconBadgeBg = null,
                tileActiveBg = activeCard,
                tileActiveBrush = null,
                tileInactiveBg = inactiveCard,
                tileInactiveBrush = null,
                tileUnavailableBg = inactiveCard.copy(alpha = 0.48f),
                tileActiveIcon = hyperAccent,
                tileInactiveIcon = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1E2126),
                tileUnavailableIcon = if (isDark) Color.White.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.30f),
                tileActiveBorder = null,
                tileInactiveBorder = subtleRim,
                tileLabelColor = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF1E2126),
                footerPillBg = inactiveCard,
                footerPillBorder = subtleRim,
                footerDotActive = Color.White,
                footerDotInactive = Color.White.copy(alpha = 0.34f),
                footerIconTint = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF1C1E22),
            )
        }

        ZeroOneQsPreset.IOS_GLASS -> {
            // iOS 26 (Liquid Glass): Floating translucent smoked glass with luminous diagonal
            // specular rim borders, full-pill 32dp vertical sliders, glowing white active discs.
            val liquidTrackBrush = Brush.verticalGradient(
                if (isDark) {
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                } else {
                    listOf(Color.White.copy(alpha = 0.68f), Color.White.copy(alpha = 0.38f))
                }
            )
            val liquidActiveBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.82f))
            )
            val liquidRim = ZeroOneBorderSpec(
                width = 1.25.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.56f else 0.90f),
                        Color.White.copy(alpha = if (isDark) 0.14f else 0.30f),
                        Color.White.copy(alpha = if (isDark) 0.32f else 0.62f),
                    )
                ),
            )
            val liquidActiveRim = ZeroOneBorderSpec(
                width = 1.25.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.38f))
                ),
            )
            ZeroOneCcStyleSpec(
                preset = preset,
                heroPillCorner = 34.dp,
                mediaCorner = 28.dp,
                sliderCorner = 32.dp,
                tileShape = CircleShape,
                tileSize = 58.dp,
                bentoHeight = 166.dp,
                gridColumns = 4,
                gridRowsWithLabels = 3,
                gridRowsIconOnly = 4,
                heroUsesIconDisc = false,
                heroActiveBg = Color.White.copy(alpha = 0.90f),
                heroActiveBrush = liquidActiveBrush,
                heroInactiveBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.48f),
                heroInactiveBrush = liquidTrackBrush,
                heroActiveBorder = liquidActiveRim,
                heroInactiveBorder = liquidRim,
                heroIconDiscActiveBg = iOSBlue.copy(alpha = 0.16f),
                heroIconDiscInactiveBg = Color.White.copy(alpha = 0.14f),
                heroIconActiveTint = iOSBlue,
                heroIconInactiveTint = if (isDark) Color.White.copy(alpha = 0.94f) else Color(0xFF14161A),
                heroTitleActive = Color(0xFF111316),
                heroTitleInactive = if (isDark) Color.White.copy(alpha = 0.95f) else Color(0xFF14161A),
                heroSubtitleActive = Color(0xFF454A52),
                heroSubtitleInactive = if (isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF4A4E56),
                mediaCardBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.48f),
                mediaCardBrush = liquidTrackBrush,
                mediaCardBorder = liquidRim,
                mediaContentPrimary = if (isDark) Color.White else Color(0xFF111316),
                mediaContentSecondary = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF4A4E56),
                mediaAccentTint = iOSBlue,
                sliderTrackBg = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.44f),
                sliderTrackBrush = liquidTrackBrush,
                sliderFillBg = Color.White.copy(alpha = 0.92f),
                sliderFillBrush = liquidActiveBrush,
                sliderBorder = liquidRim,
                brightnessIconOnFill = sunAmber,
                brightnessIconOnTrack = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF282C32),
                volumeIconOnFill = iOSBlue,
                volumeIconOnTrack = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF282C32),
                sliderIconBadgeBg = null,
                tileActiveBg = Color.White.copy(alpha = 0.92f),
                tileActiveBrush = liquidActiveBrush,
                tileInactiveBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.48f),
                tileInactiveBrush = liquidTrackBrush,
                tileUnavailableBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.24f),
                tileActiveIcon = iOSBlue,
                tileInactiveIcon = if (isDark) Color.White.copy(alpha = 0.94f) else Color(0xFF16181C),
                tileUnavailableIcon = if (isDark) Color.White.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.30f),
                tileActiveBorder = liquidActiveRim,
                tileInactiveBorder = liquidRim,
                tileLabelColor = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF16181C),
                footerPillBg = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.50f),
                footerPillBorder = liquidRim,
                footerDotActive = Color.White,
                footerDotInactive = Color.White.copy(alpha = 0.38f),
                footerIconTint = if (isDark) Color.White else Color(0xFF14161A),
            )
        }

        ZeroOneQsPreset.ORIGIN_OS -> {
            // OriginOS 6: Vibrant Monet-tinted bento surfaces, gradient primary->tertiary hero cards,
            // tall capsules with soft circular bottom icon badges, and 18dp rounded-squircle tiles.
            val originTintSurface = lerp(
                if (isDark) Color(0xFF1D2430) else Color(0xFFF0F4FA),
                scheme.primaryContainer,
                if (isDark) 0.28f else 0.36f,
            ).copy(alpha = if (isDark) 0.78f else 0.82f)
            val originActiveGrad = Brush.linearGradient(
                listOf(scheme.primary, lerp(scheme.primary, scheme.tertiary, 0.55f))
            )
            val originRim = ZeroOneBorderSpec(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.28f else 0.80f),
                        Color.White.copy(alpha = 0.05f),
                    )
                ),
            )
            ZeroOneCcStyleSpec(
                preset = preset,
                heroPillCorner = 22.dp,
                mediaCorner = 24.dp,
                sliderCorner = 24.dp,
                tileShape = RoundedCornerShape(18.dp),
                tileSize = 54.dp,
                bentoHeight = 164.dp,
                gridColumns = 4,
                gridRowsWithLabels = 3,
                gridRowsIconOnly = 4,
                heroUsesIconDisc = true,
                heroActiveBg = scheme.primary,
                heroActiveBrush = originActiveGrad,
                heroInactiveBg = originTintSurface,
                heroInactiveBrush = null,
                heroActiveBorder = originRim,
                heroInactiveBorder = originRim,
                heroIconDiscActiveBg = Color.White.copy(alpha = 0.24f),
                heroIconDiscInactiveBg = scheme.primary.copy(alpha = 0.16f),
                heroIconActiveTint = scheme.onPrimary,
                heroIconInactiveTint = if (isDark) Color.White.copy(alpha = 0.90f) else scheme.primary,
                heroTitleActive = scheme.onPrimary,
                heroTitleInactive = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF161A20),
                heroSubtitleActive = scheme.onPrimary.copy(alpha = 0.82f),
                heroSubtitleInactive = if (isDark) Color.White.copy(alpha = 0.62f) else Color(0xFF4D5460),
                mediaCardBg = originTintSurface,
                mediaCardBrush = null,
                mediaCardBorder = originRim,
                mediaContentPrimary = if (isDark) Color.White else Color(0xFF161A20),
                mediaContentSecondary = if (isDark) Color.White.copy(alpha = 0.66f) else Color(0xFF4E5562),
                mediaAccentTint = scheme.primary,
                sliderTrackBg = originTintSurface,
                sliderTrackBrush = null,
                sliderFillBg = Color.White.copy(alpha = 0.95f),
                sliderFillBrush = Brush.verticalGradient(
                    listOf(Color.White, lerp(Color.White, scheme.primaryContainer, 0.22f))
                ),
                sliderBorder = originRim,
                brightnessIconOnFill = sunAmber,
                brightnessIconOnTrack = if (isDark) Color.White.copy(alpha = 0.88f) else scheme.primary,
                volumeIconOnFill = scheme.primary,
                volumeIconOnTrack = if (isDark) Color.White.copy(alpha = 0.88f) else scheme.primary,
                sliderIconBadgeBg = scheme.primary.copy(alpha = 0.12f),
                tileActiveBg = Color.White.copy(alpha = 0.95f),
                tileActiveBrush = null,
                tileInactiveBg = originTintSurface,
                tileInactiveBrush = null,
                tileUnavailableBg = originTintSurface.copy(alpha = 0.45f),
                tileActiveIcon = scheme.primary,
                tileInactiveIcon = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF1B2028),
                tileUnavailableIcon = if (isDark) Color.White.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.30f),
                tileActiveBorder = originRim,
                tileInactiveBorder = originRim,
                tileLabelColor = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF161A20),
                footerPillBg = originTintSurface,
                footerPillBorder = originRim,
                footerDotActive = scheme.primary,
                footerDotInactive = if (isDark) Color.White.copy(alpha = 0.36f) else Color.Black.copy(alpha = 0.24f),
                footerIconTint = if (isDark) Color.White else Color(0xFF161A20),
            )
        }

        ZeroOneQsPreset.DEFAULT -> {
            // Unused by Control Center layout (DEFAULT keeps stock AOSP/ZeroOne path),
            // provided for completeness.
            ZeroOneCcStyleSpec(
                preset = preset,
                heroPillCorner = 24.dp,
                mediaCorner = 24.dp,
                sliderCorner = 20.dp,
                tileShape = CircleShape,
                tileSize = 56.dp,
                bentoHeight = 160.dp,
                gridColumns = 4,
                gridRowsWithLabels = 3,
                gridRowsIconOnly = 4,
                heroUsesIconDisc = false,
                heroActiveBg = scheme.primary,
                heroActiveBrush = null,
                heroInactiveBg = scheme.surfaceContainerHigh,
                heroInactiveBrush = null,
                heroActiveBorder = null,
                heroInactiveBorder = null,
                heroIconDiscActiveBg = scheme.primary,
                heroIconDiscInactiveBg = scheme.surfaceContainerHighest,
                heroIconActiveTint = scheme.onPrimary,
                heroIconInactiveTint = scheme.onSurface,
                heroTitleActive = scheme.onPrimary,
                heroTitleInactive = scheme.onSurface,
                heroSubtitleActive = scheme.onPrimary.copy(alpha = 0.8f),
                heroSubtitleInactive = scheme.onSurfaceVariant,
                mediaCardBg = scheme.surfaceContainerHigh,
                mediaCardBrush = null,
                mediaCardBorder = null,
                mediaContentPrimary = scheme.onSurface,
                mediaContentSecondary = scheme.onSurfaceVariant,
                mediaAccentTint = scheme.primary,
                sliderTrackBg = scheme.surfaceContainerHigh,
                sliderTrackBrush = null,
                sliderFillBg = scheme.primary,
                sliderFillBrush = null,
                sliderBorder = null,
                brightnessIconOnFill = scheme.onPrimary,
                brightnessIconOnTrack = scheme.onSurface,
                volumeIconOnFill = scheme.onPrimary,
                volumeIconOnTrack = scheme.onSurface,
                sliderIconBadgeBg = null,
                tileActiveBg = scheme.primary,
                tileActiveBrush = null,
                tileInactiveBg = scheme.surfaceContainerHigh,
                tileInactiveBrush = null,
                tileUnavailableBg = scheme.surface.copy(alpha = 0.18f),
                tileActiveIcon = scheme.onPrimary,
                tileInactiveIcon = scheme.onSurface,
                tileUnavailableIcon = scheme.onSurfaceVariant.copy(alpha = 0.38f),
                tileActiveBorder = null,
                tileInactiveBorder = null,
                tileLabelColor = scheme.onSurface,
                footerPillBg = scheme.surfaceContainerHigh,
                footerPillBorder = null,
                footerDotActive = scheme.onSurface,
                footerDotInactive = scheme.onSurfaceVariant.copy(alpha = 0.4f),
                footerIconTint = scheme.onSurface,
            )
        }
    }
}

/**
 * Provides matching [TileColors] for QQS / Landscape / standard [Tile] instances whenever a
 * ZeroOne Control Center preset is active, keeping QQS and expanded QS visually unified.
 */
@Composable
fun zeroOnePresetTileColors(
    preset: ZeroOneQsPreset,
    visualState: Int,
    dualTarget: Boolean,
): TileColors? {
    if (preset == ZeroOneQsPreset.DEFAULT) return null
    if (visualState != STATE_ACTIVE && visualState != STATE_INACTIVE) return null
    val spec = rememberZeroOneCcStyleSpec(preset)
    val active = visualState == STATE_ACTIVE
    return if (active) {
        if (dualTarget && spec.heroUsesIconDisc) {
            TileColors(
                background = spec.heroActiveBg,
                iconBackground = spec.heroIconDiscActiveBg,
                label = spec.heroTitleActive,
                secondaryLabel = spec.heroSubtitleActive,
                icon = spec.heroIconActiveTint,
                backgroundBrush = spec.heroActiveBrush,
                outline = spec.heroIconDiscActiveBg,
            )
        } else {
            TileColors(
                background = spec.heroActiveBg,
                iconBackground = spec.heroIconDiscActiveBg,
                label = spec.heroTitleActive,
                secondaryLabel = spec.heroSubtitleActive,
                icon = spec.heroIconActiveTint,
                backgroundBrush = spec.heroActiveBrush,
                outline = spec.heroActiveBg,
            )
        }
    } else {
        TileColors(
            background = spec.heroInactiveBg,
            iconBackground = if (dualTarget) spec.heroIconDiscInactiveBg else Color.Transparent,
            label = spec.heroTitleInactive,
            secondaryLabel = spec.heroSubtitleInactive,
            icon = spec.heroIconInactiveTint,
            backgroundBrush = spec.heroInactiveBrush,
            outline = spec.heroIconInactiveTint,
        )
    }
}

/** Provides matching [QSTileBorder] for QQS / Landscape tiles when a Control Center preset is active. */
@Composable
fun zeroOnePresetTileBorder(
    preset: ZeroOneQsPreset,
    visualState: Int,
): QSTileBorder? {
    if (preset == ZeroOneQsPreset.DEFAULT) return null
    val spec = rememberZeroOneCcStyleSpec(preset)
    val rim = if (visualState == STATE_ACTIVE) spec.heroActiveBorder else spec.heroInactiveBorder
    return rim?.let { QSTileBorder(it.width, it.brush) }
}

/** Corner radius for horizontal fallback sliders (QQS / Landscape) when a preset is active. */
fun zeroOneHorizontalSliderCorner(preset: ZeroOneQsPreset): Dp? =
    when (preset) {
        ZeroOneQsPreset.DEFAULT -> null
        ZeroOneQsPreset.OXYGEN_OS -> 24.dp
        ZeroOneQsPreset.COLOR_OS -> 22.dp
        ZeroOneQsPreset.HYPER_OS -> 18.dp
        ZeroOneQsPreset.IOS_GLASS -> 26.dp
        ZeroOneQsPreset.ORIGIN_OS -> 20.dp
    }
