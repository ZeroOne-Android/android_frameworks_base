/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalFoundationApi::class)

package com.android.systemui.qs.panels.ui.compose.zeroone

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_INACTIVE
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.compose.animation.Expandable
import com.android.compose.animation.rememberExpandableController
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.thenIf
import com.android.systemui.animation.Expandable as SysUiExpandable
import com.android.systemui.animation.TransitionAnimator.Companion.dynamicTargetResolutionEnabled
import com.android.systemui.common.shared.model.Icon as SysUiIcon
import com.android.systemui.qs.composefragment.ui.GridAnchor
import com.android.systemui.qs.flags.QsDetailedView
import com.android.systemui.qs.panels.ui.compose.TileListener
import com.android.systemui.qs.panels.ui.compose.infinitegrid.SmallTileContent
import com.android.systemui.qs.panels.ui.viewmodel.DetailsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.IconProvider
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toIconProvider
import com.android.systemui.qs.panels.ui.viewmodel.toUiState
import com.android.systemui.qs.shared.ui.QuickSettings.Elements
import com.android.systemui.qs.shared.ui.QuickSettings.Elements.toElementKey
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.ui.compose.rememberQsSystemBoolSetting
import com.android.systemui.qs.ui.viewmodel.QuickSettingsContainerViewModel
import com.android.systemui.res.R
import com.android.systemui.shade.ui.composable.LocalDualShadeMotion
import com.android.systemui.shade.ui.composable.dualShadeControlGesture
import com.android.systemui.shade.ui.composable.dualShadePart
import com.android.systemui.shade.ui.composable.dualShadePress
import com.android.systemui.volume.panel.component.volume.slider.ui.viewmodel.AudioStreamSliderViewModel
import kotlinx.coroutines.launch

/**
 * Flagship multi-variant Quick Settings Control Center layout for ZeroOne OS.
 *
 * Structure:
 * 1. Top Hero Connectivity Row: first 2 live QS tiles rendered as wide interactive pills.
 * 2. Bento Row: 2x2 Media Card on the left + tall vertical Brightness & Volume capsule sliders on the right.
 * 3. Paginated 4-column tile grid for all remaining QS tiles (circular or OriginOS squircle).
 * 4. Compact preset-styled footer bar with animated pill page dots and Edit Mode shortcut.
 */
@Composable
fun ContentScope.ZeroOneControlCenterLayout(
    preset: ZeroOneQsPreset,
    containerViewModel: QuickSettingsContainerViewModel,
    volumeSliderViewModel: AudioStreamSliderViewModel?,
    showMedia: Boolean,
    media: @Composable () -> Unit,
    onVolumeSettingsClicked: () -> Unit,
    modifier: Modifier = Modifier,
    listening: () -> Boolean = { true },
    useSharedElements: Boolean = false,
) {
    val spec = rememberZeroOneCcStyleSpec(preset)
    val showLabels = rememberZeroOneCcShowLabels(preset)
    val allTiles = containerViewModel.tileGridViewModel.tileViewModels
    val heroTiles = remember(allTiles) { allTiles.take(2) }
    val gridTiles = remember(allTiles) { if (allTiles.size > 2) allTiles.drop(2) else emptyList() }
    val detailsViewModel = containerViewModel.detailsViewModel
    val showEditButton = rememberQsSystemBoolSetting(Settings.System.QS_SHOW_EDIT_BUTTON, true)

    // Keep all tiles subscribed to live QSTile callbacks while QS is visible.
    TileListener(allTiles, listening)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GridAnchor()

        // 1. Top Row: 2 Hero Connectivity Pills
        if (heroTiles.isNotEmpty()) {
            Row(
                modifier =
                    Modifier.fillMaxWidth().dualShadePart(rank = 0.5f, key = "zo_cc_hero_row"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                heroTiles.forEachIndexed { idx, tile ->
                    val cellMod = Modifier.weight(1f)
                    if (useSharedElements) {
                        Element(tile.spec.toElementKey(), cellMod) {
                            ZeroOneHeroConnectivityPill(
                                tile = tile,
                                spec = spec,
                                detailsViewModel = detailsViewModel,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        ZeroOneHeroConnectivityPill(
                            tile = tile,
                            spec = spec,
                            detailsViewModel = detailsViewModel,
                            modifier = cellMod,
                        )
                    }
                }
                if (heroTiles.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // 2. Signature Bento Row: 2x2 Media Card + 2 Tall Vertical Sliders
        val showBrightness = containerViewModel.isBrightnessSliderVisible
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(spec.bentoHeight)
                    .dualShadePart(rank = 1.2f, key = "zo_cc_bento_row"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left: 2x2 Media Card
            ZeroOneBentoMediaCard(
                spec = spec,
                showMedia = showMedia,
                media = media,
                modifier = Modifier.weight(1.06f).fillMaxHeight(),
            )

            // Right: Tall Vertical Brightness + Volume Capsule Sliders
            Row(
                modifier = Modifier.weight(0.94f).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showBrightness) {
                    val brightMod = Modifier.weight(1f).fillMaxHeight()
                    if (useSharedElements) {
                        Element(Elements.BrightnessSlider, brightMod) {
                            ZeroOneVerticalBrightnessSlider(
                                viewModel = containerViewModel.brightnessSliderViewModel,
                                spec = spec,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        ZeroOneVerticalBrightnessSlider(
                            viewModel = containerViewModel.brightnessSliderViewModel,
                            spec = spec,
                            modifier = brightMod,
                        )
                    }
                }

                val volMod = Modifier.weight(1f).fillMaxHeight()
                if (useSharedElements) {
                    Element(Elements.VolumeSlider, volMod) {
                        ZeroOneVerticalVolumeSlider(
                            viewModel = volumeSliderViewModel,
                            spec = spec,
                            onSettingsClicked = onVolumeSettingsClicked,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    ZeroOneVerticalVolumeSlider(
                        viewModel = volumeSliderViewModel,
                        spec = spec,
                        onSettingsClicked = onVolumeSettingsClicked,
                        modifier = volMod,
                    )
                }
            }
        }

        // 3. Paginated 4-Column Control Center Tile Grid
        if (gridTiles.isNotEmpty()) {
            val rowsPerPage =
                if (showLabels) spec.gridRowsWithLabels else spec.gridRowsIconOnly
            val pageSize = (spec.gridColumns * rowsPerPage).coerceAtLeast(4)
            val pages = remember(gridTiles, pageSize) { gridTiles.chunked(pageSize) }
            val pagerState = rememberPagerState(initialPage = 0) { pages.size.coerceAtLeast(1) }
            val dualShadeMotion = LocalDualShadeMotion.current

            LaunchedEffect(listening, pagerState) {
                snapshotFlow { listening() }
                    .collect { active ->
                        if (active && dualShadeMotion == null && pagerState.currentPage != 0) {
                            pagerState.scrollToPage(0)
                        }
                    }
            }

            HorizontalPager(
                state = pagerState,
                modifier =
                    Modifier.fillMaxWidth().dualShadePart(rank = 2.4f, key = "zo_cc_tile_pager"),
                pageSpacing = 12.dp,
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
            ) { pageIndex ->
                val pageTiles = pages.getOrElse(pageIndex) { emptyList() }
                val tileRows = remember(pageTiles, spec.gridColumns) {
                    pageTiles.chunked(spec.gridColumns)
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (showLabels) 12.dp else 14.dp),
                ) {
                    tileRows.forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowTiles.forEach { tile ->
                                val itemMod = Modifier.weight(1f)
                                if (useSharedElements) {
                                    Element(tile.spec.toElementKey(), itemMod) {
                                        ZeroOneControlCenterTile(
                                            tile = tile,
                                            spec = spec,
                                            showLabel = showLabels,
                                            detailsViewModel = detailsViewModel,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                } else {
                                    ZeroOneControlCenterTile(
                                        tile = tile,
                                        spec = spec,
                                        showLabel = showLabels,
                                        detailsViewModel = detailsViewModel,
                                        modifier = itemMod,
                                    )
                                }
                            }
                            repeat(spec.gridColumns - rowTiles.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. Preset-Styled Pager Footer (Page Dots Pill + Edit Shortcut)
            if (pages.size > 1 || showEditButton) {
                ZeroOneControlCenterFooter(
                    spec = spec,
                    pagerState = pagerState,
                    pageCount = pages.size,
                    showEditButton = showEditButton,
                    onEditClick = { containerViewModel.editModeViewModel.startEditing() },
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(top = 2.dp)
                            .dualShadePart(rank = 6f, key = "zo_cc_footer"),
                )
            }
        }
    }
}

@Composable
private fun ZeroOneHeroConnectivityPill(
    tile: TileViewModel,
    spec: ZeroOneCcStyleSpec,
    detailsViewModel: DetailsViewModel?,
    modifier: Modifier = Modifier,
) {
    LocalConfiguration.current
    val resources = LocalResources.current
    val view = LocalView.current
    val uiState by
        produceState(tile.currentState.toUiState(resources), tile, resources) {
            tile.state.collect { value = it.toUiState(resources) }
        }
    val icon by
        produceState(tile.currentState.toIconProvider(), tile) {
            tile.state.collect { value = it.toIconProvider() }
        }

    val isActive = uiState.visualState == STATE_ACTIVE
    val isDualTarget = uiState.handlesToggleClick
    val isClickable = uiState.handlesMainClick
    val shape = RoundedCornerShape(spec.heroPillCorner)
    val interactionSource = remember { MutableInteractionSource() }

    val targetBg = if (isActive) spec.heroActiveBg else spec.heroInactiveBg
    val animatedBg by animateColorAsState(targetBg, tween(180), label = "HeroPillBg")
    val bgBrush = if (isActive) spec.heroActiveBrush else spec.heroInactiveBrush
    val borderSpec = if (isActive) spec.heroActiveBorder else spec.heroInactiveBorder
    val discBg by
        animateColorAsState(
            if (isActive) spec.heroIconDiscActiveBg else spec.heroIconDiscInactiveBg,
            tween(180),
            label = "HeroPillDiscBg",
        )
    val iconTint by
        animateColorAsState(
            if (isActive) spec.heroIconActiveTint else spec.heroIconInactiveTint,
            tween(180),
            label = "HeroPillIconTint",
        )
    val titleColor = if (isActive) spec.heroTitleActive else spec.heroTitleInactive
    val subtitleColor = if (isActive) spec.heroSubtitleActive else spec.heroSubtitleInactive
    val subtitle =
        uiState.secondaryLabel?.takeIf { it.isNotBlank() }
            ?: if (isActive) "On" else "Off"

    val expandable =
        if (dynamicTargetResolutionEnabled()) tile.expandable
        else remember { SysUiExpandable(mutableSetOf()) }

    Expandable(
        expandable = expandable,
        controller = rememberExpandableController(color = { Color.Transparent }, shape = shape),
        modifier =
            modifier
                .height(68.dp)
                .dualShadePress(interactionSource)
                .dualShadeControlGesture()
                .clip(shape)
                .then(
                    if (bgBrush != null) Modifier.background(bgBrush, shape)
                    else Modifier.background(animatedBg, shape)
                )
                .thenIf(borderSpec != null) {
                    Modifier.border(borderSpec!!.width, borderSpec.brush, shape)
                },
        useModifierBasedImplementation = true,
    ) { exp ->
        val openDetailsOrClick = {
            if (isClickable) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                val openedDetails =
                    QsDetailedView.isEnabled && detailsViewModel?.onTileClicked(tile.spec) == true
                if (!openedDetails) {
                    tile.mainClick(exp)
                }
            }
        }
        val onLongClick: (() -> Unit)? =
            if (uiState.handlesSettingsClick) {
                {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    tile.settingsClick(exp)
                }
            } else {
                null
            }

        Row(
            modifier =
                Modifier.fillMaxSize()
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = openDetailsOrClick,
                        onLongClick = onLongClick,
                    )
                    .semantics {
                        contentDescription = uiState.accessibilityUiState.contentDescription
                        stateDescription = uiState.accessibilityUiState.stateDescription
                        role = Role.Button
                    }
                    .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left icon / toggle disc
            val iconModifier =
                if (spec.heroUsesIconDisc || isDualTarget) {
                    Modifier.size(44.dp)
                        .clip(CircleShape)
                        .background(discBg)
                        .thenIf(isDualTarget) {
                            Modifier.combinedClickable(
                                onClick = {
                                    view.performHapticFeedback(
                                        if (isActive) HapticFeedbackConstants.TOGGLE_OFF
                                        else HapticFeedbackConstants.TOGGLE_ON
                                    )
                                    tile.toggleClick()
                                },
                                onLongClick = onLongClick,
                            )
                        }
                } else {
                    Modifier.size(34.dp)
                }

            Box(modifier = iconModifier, contentAlignment = Alignment.Center) {
                SmallTileContent(
                    iconProvider = { resolveTileIcon(icon) },
                    color = iconTint,
                    size = { 21.dp },
                )
            }

            // Title + status subtitle
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                BasicText(
                    text = uiState.label,
                    style =
                        TextStyle(
                            color = titleColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 16.sp,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BasicText(
                    text = subtitle,
                    style =
                        TextStyle(
                            color = subtitleColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 14.sp,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ZeroOneBentoMediaCard(
    spec: ZeroOneCcStyleSpec,
    showMedia: Boolean,
    media: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(spec.mediaCorner)
    Box(
        modifier =
            modifier
                .clip(shape)
                .then(
                    if (spec.mediaCardBrush != null) Modifier.background(spec.mediaCardBrush, shape)
                    else Modifier.background(spec.mediaCardBg, shape)
                )
    ) {
        if (showMedia) {
            Box(modifier = Modifier.fillMaxSize()) { media() }
        } else {
            ZeroOneIdleMediaCardContent(spec = spec, modifier = Modifier.fillMaxSize())
        }

        // Specular rim overlaid cleanly over both active & idle media cards
        spec.mediaCardBorder?.let { rim ->
            Box(modifier = Modifier.fillMaxSize().border(rim.width, rim.brush, shape))
        }
    }
}

@Composable
private fun ZeroOneIdleMediaCardContent(
    spec: ZeroOneCcStyleSpec,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }

    fun sendMediaKey(keyCode: Int) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    Column(
        modifier = modifier.padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top row: album art placeholder + audio output icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier =
                    Modifier.size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(spec.mediaContentPrimary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = spec.mediaContentSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier =
                    Modifier.size(28.dp)
                        .clip(CircleShape)
                        .background(spec.mediaContentPrimary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_media_home_devices),
                    contentDescription = null,
                    tint = spec.mediaContentPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Middle: idle label
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                text = "Not playing",
                style =
                    TextStyle(
                        color = spec.mediaContentPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                text = "Tap play to resume",
                style =
                    TextStyle(
                        color = spec.mediaContentSecondary,
                        fontSize = 10.5.sp,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Bottom: prev / play / next controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaTransportIconButton(
                iconRes = R.drawable.ic_media_prev,
                tint = spec.mediaContentSecondary,
                onClick = { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            )
            MediaTransportIconButton(
                iconRes = R.drawable.ic_qs_media_play,
                tint = spec.mediaContentPrimary,
                onClick = { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
            )
            MediaTransportIconButton(
                iconRes = R.drawable.ic_media_next,
                tint = spec.mediaContentSecondary,
                onClick = { sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
            )
        }
    }
}

@Composable
private fun MediaTransportIconButton(
    iconRes: Int,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ZeroOneControlCenterTile(
    tile: TileViewModel,
    spec: ZeroOneCcStyleSpec,
    showLabel: Boolean,
    detailsViewModel: DetailsViewModel?,
    modifier: Modifier = Modifier,
) {
    LocalConfiguration.current
    val resources = LocalResources.current
    val view = LocalView.current
    val uiState by
        produceState(tile.currentState.toUiState(resources), tile, resources) {
            tile.state.collect { value = it.toUiState(resources) }
        }
    val icon by
        produceState(tile.currentState.toIconProvider(), tile) {
            tile.state.collect { value = it.toIconProvider() }
        }

    val isActive = uiState.visualState == STATE_ACTIVE
    val isInactive = uiState.visualState == STATE_INACTIVE
    val isDualTarget = uiState.handlesToggleClick
    val isClickable = uiState.handlesMainClick
    val interactionSource = remember { MutableInteractionSource() }

    val targetBg =
        when {
            isActive -> spec.tileActiveBg
            isInactive -> spec.tileInactiveBg
            else -> spec.tileUnavailableBg
        }
    val animatedBg by animateColorAsState(targetBg, tween(180), label = "CcTileBg")
    val bgBrush =
        when {
            isActive -> spec.tileActiveBrush
            isInactive -> spec.tileInactiveBrush
            else -> null
        }
    val borderSpec =
        when {
            isActive -> spec.tileActiveBorder
            isInactive -> spec.tileInactiveBorder
            else -> null
        }
    val iconTint by
        animateColorAsState(
            when {
                isActive -> spec.tileActiveIcon
                isInactive -> spec.tileInactiveIcon
                else -> spec.tileUnavailableIcon
            },
            tween(180),
            label = "CcTileIconTint",
        )

    val expandable =
        if (dynamicTargetResolutionEnabled()) tile.expandable
        else remember { SysUiExpandable(mutableSetOf()) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Expandable(
            expandable = expandable,
            controller =
                rememberExpandableController(color = { Color.Transparent }, shape = spec.tileShape),
            modifier =
                Modifier.size(spec.tileSize)
                    .dualShadePress(interactionSource)
                    .dualShadeControlGesture()
                    .clip(spec.tileShape)
                    .then(
                        if (bgBrush != null) Modifier.background(bgBrush, spec.tileShape)
                        else Modifier.background(animatedBg, spec.tileShape)
                    )
                    .thenIf(borderSpec != null) {
                        Modifier.border(borderSpec!!.width, borderSpec.brush, spec.tileShape)
                    },
            useModifierBasedImplementation = true,
        ) { exp ->
            val onClick = {
                if (isClickable) {
                    view.performHapticFeedback(
                        if (isActive) HapticFeedbackConstants.TOGGLE_OFF
                        else HapticFeedbackConstants.TOGGLE_ON
                    )
                    if (isDualTarget) {
                        tile.toggleClick()
                    } else {
                        val hasDetails =
                            QsDetailedView.isEnabled &&
                                detailsViewModel?.onTileClicked(tile.spec) == true
                        if (!hasDetails) {
                            tile.mainClick(exp)
                        }
                    }
                }
            }
            val onLongClick: (() -> Unit)? =
                when {
                    isDualTarget && isClickable -> {
                        {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            val hasDetails =
                                QsDetailedView.isEnabled &&
                                    detailsViewModel?.onTileClicked(tile.spec) == true
                            if (!hasDetails) {
                                tile.mainClick(exp)
                            }
                        }
                    }
                    uiState.handlesSettingsClick -> {
                        {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            tile.settingsClick(exp)
                        }
                    }
                    else -> null
                }

            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                            onLongClick = onLongClick,
                        )
                        .semantics {
                            contentDescription = uiState.accessibilityUiState.contentDescription
                            stateDescription = uiState.accessibilityUiState.stateDescription
                            role = Role.Switch
                        },
                contentAlignment = Alignment.Center,
            ) {
                SmallTileContent(
                    iconProvider = { resolveTileIcon(icon) },
                    color = iconTint,
                    size = { 23.dp },
                )
            }
        }

        if (showLabel) {
            BasicText(
                text = uiState.label,
                style =
                    TextStyle(
                        color = spec.tileLabelColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        lineHeight = 13.sp,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun ZeroOneControlCenterFooter(
    spec: ZeroOneCcStyleSpec,
    pagerState: PagerState,
    pageCount: Int,
    showEditButton: Boolean,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    Row(
        modifier = modifier.height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Edit pill button (matches OxygenOS / HyperOS control center bottom bar)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (showEditButton) {
                Box(
                    modifier =
                        Modifier.size(36.dp)
                            .clip(CircleShape)
                            .background(spec.footerPillBg)
                            .thenIf(spec.footerPillBorder != null) {
                                Modifier.border(
                                    spec.footerPillBorder!!.width,
                                    spec.footerPillBorder.brush,
                                    CircleShape,
                                )
                            }
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                onEditClick()
                            }
                            .semantics {
                                contentDescription = "Edit quick settings"
                                role = Role.Button
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = null,
                        tint = spec.footerIconTint,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        // Center: Animated capsule page dots pill
        if (pageCount > 1) {
            Row(
                modifier =
                    Modifier.clip(CircleShape)
                        .background(spec.footerPillBg)
                        .thenIf(spec.footerPillBorder != null) {
                            Modifier.border(
                                spec.footerPillBorder!!.width,
                                spec.footerPillBorder.brush,
                                CircleShape,
                            )
                        }
                        .clickable {
                            val next = (pagerState.currentPage + 1) % pageCount
                            scope.launch { pagerState.animateScrollToPage(next) }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until pageCount) {
                    val selected = pagerState.currentPage == i
                    val dotWidth by
                        animateDpAsState(
                            targetValue = if (selected) 14.dp else 6.dp,
                            label = "CcPagerDotWidth",
                        )
                    val dotColor by
                        animateColorAsState(
                            targetValue =
                                if (selected) spec.footerDotActive else spec.footerDotInactive,
                            label = "CcPagerDotColor",
                        )
                    Box(
                        modifier =
                            Modifier.height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                    )
                }
            }
        }

        // Right spacer balances the centered dots
        Spacer(Modifier.weight(1f))
    }
}

private fun Context.resolveTileIcon(icon: IconProvider): SysUiIcon {
    return icon.icon?.let {
        if (it is QSTileImpl.ResourceIcon) {
            SysUiIcon.Resource(it.resId, null)
        } else {
            SysUiIcon.Loaded(it.getDrawable(this), null)
        }
    } ?: SysUiIcon.Resource(R.drawable.ic_error_outline, null)
}
