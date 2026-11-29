/*
 * Copyright (C) 2026 ZeroOne OS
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

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_INACTIVE
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.compose.settings.rememberSecureIntSetting
import com.android.compose.theme.LocalAndroidColorScheme

/**
 * ZeroOne quick settings tile styles, picked in ZeroOne Customizations > Quick settings and stored
 * in Settings.Secure [QS_TILE_STYLE]. A style only recolors the tiles and adds a border: shapes,
 * layout, animations and the classic circular panel stay as they are configured.
 */
object QSTileStyle {
    /** Material 3 Expressive tiles, with the user's gradient settings. */
    const val DEFAULT = 0

    /**
     * Frosted glass, after ColorOS: translucent tiles that let the shade blur through, a glossy
     * top highlight and a hairline rim; active tiles are translucent accent glass.
     */
    const val GLASS = 1

    /** Line art: no fill, an outline that turns accent (with a faint accent wash) when active. */
    const val OUTLINE = 2

    /** Aurora: active tiles carry a diagonal primary to tertiary gradient and a light rim. */
    const val AURORA = 3

    /** Monochrome: neutral tiles, active ones inverted to a solid on-surface plate. */
    const val MONO = 4

    /** Pastel: soft Monet container tones for both states. */
    const val PASTEL = 5

    internal fun isKnown(style: Int) = style in DEFAULT..PASTEL
}

/** Settings.Secure key holding the [QSTileStyle]. */
internal const val QS_TILE_STYLE = "zeroone_qs_tile_style"

/** Reads and observes the [QSTileStyle]. Unknown values fall back to [QSTileStyle.DEFAULT]. */
@Composable
fun rememberQSTileStyle(): Int {
    val style = rememberSecureIntSetting(QS_TILE_STYLE, QSTileStyle.DEFAULT)
    return if (QSTileStyle.isKnown(style)) style else QSTileStyle.DEFAULT
}

/** A tile border drawn on top of the tile's background, following its shape. */
data class QSTileBorder(val width: Dp, val brush: Brush)

internal object QSTileStyles {
    /**
     * The colors of [style] for a tile in [visualState], or null to use the default colors.
     * Unavailable tiles keep the default dimmed colors in every style.
     *
     * @param dualTarget Whether this is a large tile with a separate toggle on its icon
     */
    @Composable
    fun colors(style: Int, visualState: Int, dualTarget: Boolean): TileColors? {
        if (visualState != STATE_ACTIVE && visualState != STATE_INACTIVE) return null
        val active = visualState == STATE_ACTIVE
        return when (style) {
            QSTileStyle.GLASS -> glass(active, dualTarget)
            QSTileStyle.OUTLINE -> outline(active, dualTarget)
            QSTileStyle.AURORA -> aurora(active, dualTarget)
            QSTileStyle.MONO -> mono(active, dualTarget)
            QSTileStyle.PASTEL -> pastel(active, dualTarget)
            else -> null
        }
    }

    /** The border [style] draws around a tile in [visualState], or null for none. */
    @Composable
    fun border(style: Int, visualState: Int): QSTileBorder? {
        val scheme = MaterialTheme.colorScheme
        val active = visualState == STATE_ACTIVE
        val unavailable = !active && visualState != STATE_INACTIVE
        return when (style) {
            QSTileStyle.GLASS ->
                // Specular rim: bright along the top edge, fading out towards the bottom.
                QSTileBorder(
                    width = 1.dp,
                    brush =
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (active) 0.42f else 0.30f),
                                Color.White.copy(alpha = 0.06f),
                            )
                        ),
                )
            QSTileStyle.OUTLINE ->
                QSTileBorder(
                    width = if (active) 1.5.dp else 1.dp,
                    brush =
                        SolidColor(
                            when {
                                active -> scheme.primary
                                unavailable -> scheme.outlineVariant.copy(alpha = 0.5f)
                                else -> scheme.outline.copy(alpha = 0.7f)
                            }
                        ),
                )
            QSTileStyle.AURORA ->
                if (unavailable) {
                    null
                } else {
                    QSTileBorder(
                        width = 1.dp,
                        brush =
                            SolidColor(
                                if (active) Color.White.copy(alpha = 0.30f)
                                else scheme.primary.copy(alpha = 0.24f)
                            ),
                    )
                }
            else -> null
        }
    }

    @Composable
    private fun glass(active: Boolean, dualTarget: Boolean): TileColors {
        val scheme = MaterialTheme.colorScheme
        // White glass reads on the blurred shade in light and dark themes alike, as on ColorOS.
        val glassBase = Color.White.copy(alpha = 0.12f)
        val glassBrush =
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.07f))
            )
        val accentBrush =
            Brush.verticalGradient(
                listOf(scheme.primary.copy(alpha = 0.96f), scheme.primary.copy(alpha = 0.72f))
            )
        return when {
            active && !dualTarget ->
                TileColors(
                    background = scheme.primary.copy(alpha = 0.84f),
                    iconBackground = scheme.primary,
                    label = scheme.onPrimary,
                    secondaryLabel = scheme.onPrimary.copy(alpha = 0.8f),
                    icon = scheme.onPrimary,
                    backgroundBrush = accentBrush,
                    iconBackgroundBrush = accentBrush,
                    outline = scheme.primary,
                )
            active ->
                TileColors(
                    background = glassBase,
                    iconBackground = scheme.primary,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurface.copy(alpha = 0.8f),
                    icon = scheme.onPrimary,
                    backgroundBrush = glassBrush,
                    iconBackgroundBrush = accentBrush,
                    outline = scheme.primary,
                )
            else ->
                TileColors(
                    background = glassBase,
                    iconBackground =
                        if (dualTarget) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurface.copy(alpha = 0.75f),
                    icon = scheme.onSurface,
                    backgroundBrush = glassBrush,
                    outline = scheme.onSurface,
                )
        }
    }

    @Composable
    private fun outline(active: Boolean, dualTarget: Boolean): TileColors {
        val scheme = MaterialTheme.colorScheme
        return when {
            active && !dualTarget ->
                TileColors(
                    background = scheme.primary.copy(alpha = 0.16f),
                    iconBackground = scheme.primary.copy(alpha = 0.16f),
                    label = scheme.primary,
                    secondaryLabel = scheme.primary.copy(alpha = 0.8f),
                    icon = scheme.primary,
                    outline = scheme.primary,
                )
            active ->
                TileColors(
                    background = Color.Transparent,
                    iconBackground = scheme.primary,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurfaceVariant,
                    icon = scheme.onPrimary,
                    outline = scheme.primary,
                )
            else ->
                TileColors(
                    background = Color.Transparent,
                    iconBackground =
                        if (dualTarget) scheme.onSurface.copy(alpha = 0.08f) else Color.Transparent,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurfaceVariant,
                    icon = scheme.onSurface,
                    outline = scheme.outline,
                )
        }
    }

    @Composable
    private fun aurora(active: Boolean, dualTarget: Boolean): TileColors {
        val scheme = MaterialTheme.colorScheme
        val surface = LocalAndroidColorScheme.current.surfaceEffect1
        // Diagonal: top-start primary to bottom-end tertiary.
        val aurora = Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))
        return when {
            active && !dualTarget ->
                TileColors(
                    background = scheme.primary,
                    iconBackground = scheme.primary,
                    label = scheme.onPrimary,
                    secondaryLabel = scheme.onPrimary.copy(alpha = 0.85f),
                    icon = scheme.onPrimary,
                    backgroundBrush = aurora,
                    iconBackgroundBrush = aurora,
                    outline = scheme.primary,
                )
            active ->
                TileColors(
                    background = surface,
                    iconBackground = scheme.primary,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurface,
                    icon = scheme.onPrimary,
                    iconBackgroundBrush = aurora,
                    outline = scheme.primary,
                )
            else ->
                TileColors(
                    background = surface,
                    iconBackground =
                        if (dualTarget) scheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurface,
                    icon = scheme.onSurface,
                    outline = scheme.onSurface,
                )
        }
    }

    @Composable
    private fun mono(active: Boolean, dualTarget: Boolean): TileColors {
        val scheme = MaterialTheme.colorScheme
        val plate = scheme.onSurface
        val onPlate = scheme.surface
        return when {
            active && !dualTarget ->
                TileColors(
                    background = plate,
                    iconBackground = plate,
                    label = onPlate,
                    secondaryLabel = onPlate.copy(alpha = 0.75f),
                    icon = onPlate,
                    outline = plate,
                )
            active ->
                TileColors(
                    background = scheme.onSurface.copy(alpha = 0.08f),
                    iconBackground = plate,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurfaceVariant,
                    icon = onPlate,
                    outline = plate,
                )
            else ->
                TileColors(
                    background = scheme.onSurface.copy(alpha = 0.08f),
                    iconBackground =
                        if (dualTarget) scheme.onSurface.copy(alpha = 0.10f) else Color.Transparent,
                    label = scheme.onSurface,
                    secondaryLabel = scheme.onSurfaceVariant,
                    icon = scheme.onSurface,
                    outline = scheme.onSurface,
                )
        }
    }

    @Composable
    private fun pastel(active: Boolean, dualTarget: Boolean): TileColors {
        val scheme = MaterialTheme.colorScheme
        val soft = scheme.secondaryContainer.copy(alpha = 0.55f)
        return when {
            active && !dualTarget ->
                TileColors(
                    background = scheme.primaryContainer,
                    iconBackground = scheme.primaryContainer,
                    label = scheme.onPrimaryContainer,
                    secondaryLabel = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                    icon = scheme.onPrimaryContainer,
                    outline = scheme.primaryContainer,
                )
            active ->
                TileColors(
                    background = soft,
                    iconBackground = scheme.primaryContainer,
                    label = scheme.onSecondaryContainer,
                    secondaryLabel = scheme.onSecondaryContainer.copy(alpha = 0.8f),
                    icon = scheme.onPrimaryContainer,
                    outline = scheme.primaryContainer,
                )
            else ->
                TileColors(
                    background = soft,
                    iconBackground =
                        if (dualTarget) scheme.secondaryContainer else Color.Transparent,
                    label = scheme.onSecondaryContainer,
                    secondaryLabel = scheme.onSecondaryContainer.copy(alpha = 0.75f),
                    icon = scheme.onSecondaryContainer,
                    outline = scheme.onSecondaryContainer,
                )
        }
    }
}
