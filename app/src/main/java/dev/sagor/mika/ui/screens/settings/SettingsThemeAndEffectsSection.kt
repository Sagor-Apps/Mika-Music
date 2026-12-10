package dev.sagor.mika.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AccentPalette
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.ColorAndThemeExtrasCard
import dev.sagor.mika.ui.screens.ListArtworkGesturesCollapsibleCard
import dev.sagor.mika.ui.screens.PlayerArtworkGesturesCollapsibleCard
import dev.sagor.mika.ui.screens.SwipeActionChipSelector
import dev.sagor.mika.ui.screens.VisualAndBackgroundEffectsCard
import dev.sagor.mika.ui.theme.mikaScaledIcon

internal fun LazyListScope.settingsThemeCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    showCustomColorPicker: Boolean,
    onToggleCustomColorPicker: () -> Unit,
    onShowCustomColorPicker: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentColor: (String) -> Unit,
    onSetCustomAccentColor: (Long) -> Unit,
    onSetGradientStyle: (GradientStyle) -> Unit,
    onSetGradientTargets: (Boolean, Boolean, Boolean) -> Unit,
    onSetAutoColoring: (Boolean) -> Unit,
    onSetPickColorsFromWallpaper: (Boolean) -> Unit,
    onSetForceMiniPlayerTrackColors: (Boolean) -> Unit,
    onSetUsePitchBlack: (Boolean) -> Unit,
    onOpenLightColorPicker: () -> Unit,
    onOpenDarkColorPicker: () -> Unit,
    onSetApplyColorOnApp: (Boolean) -> Unit,
    onSetApplyColorOnPlayer: (Boolean) -> Unit
) {
    item {
        SettingsSectionCard(
            title = "Theme & Colors",
            highlighted = activeHighlightKey == "theme_colors"
        ) {
            Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = settings.themeMode == mode
                    val modeIcon = when (mode) {
                        ThemeMode.DARK -> MikaIcons.Moon
                        ThemeMode.LIGHT -> MikaIcons.Sun
                        ThemeMode.SYSTEM -> MikaIcons.SystemTheme
                    }
                    val shortLabel = mode.label
                        .replace(" Mode", "")
                        .replace(" Default", "")
                    Surface(
                        onClick = { onSetThemeMode(mode) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            accent.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_${mode.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) accent else MaterialTheme.colorScheme.surface
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = modeIcon,
                                    contentDescription = mode.label,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                )
                            }
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Accent Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (settings.autoColoring) {
                        Text(
                            text = "Manual fallback when paused or untagged",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onToggleCustomColorPicker,
                    modifier = Modifier.testTag("toggle_custom_color_picker")
                ) {
                    Icon(MikaIcons.Palette, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (showCustomColorPicker) "Hide Picker" else "Color Picker",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accent_color_row")
            ) {
                items(AccentPalette.options, key = { it.id }) { option ->
                    val selected = settings.accentColorId == option.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(66.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSetAccentColor(option.id) }
                            .padding(vertical = 4.dp)
                            .testTag("accent_${option.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(option.color)
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    } else Modifier
                                )
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = MikaIcons.Check,
                                    contentDescription = option.name,
                                    tint = if (option.color.luminance() > 0.56f) Color(0xFF0A0F1A) else Color.White,
                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = option.name.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                item(key = "custom_color_chip") {
                    val isCustomSelected = settings.accentColorId == "custom"
                    val customPreview = if (settings.customAccentArgb != 0L) {
                        Color(settings.customAccentArgb.toInt())
                    } else {
                        accent
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(66.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onShowCustomColorPicker()
                                if (settings.customAccentArgb != 0L) {
                                    onSetCustomAccentColor(settings.customAccentArgb)
                                }
                            }
                            .padding(vertical = 4.dp)
                            .testTag("accent_custom")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (settings.customAccentArgb != 0L) {
                                        Brush.linearGradient(listOf(customPreview, customPreview))
                                    } else {
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFFEF4444),
                                                Color(0xFFF59E0B),
                                                Color(0xFF10B981),
                                                Color(0xFF1E88FF),
                                                Color(0xFF8B5CF6),
                                                Color(0xFFEF4444)
                                            )
                                        )
                                    }
                                )
                                .then(
                                    if (isCustomSelected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    } else Modifier
                                )
                        ) {
                            Icon(
                                imageVector = if (isCustomSelected) MikaIcons.Check else MikaIcons.Palette,
                                contentDescription = "Custom Color Picker",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCustomSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isCustomSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showCustomColorPicker) {
                val initialColorInt = if (settings.customAccentArgb != 0L) {
                    settings.customAccentArgb.toInt()
                } else {
                    accent.toArgb()
                }
                AccentColorPickerCard(
                    initialColorInt = initialColorInt,
                    onApplyColor = { argbLong ->
                        onSetCustomAccentColor(argbLong)
                    }
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Gradients",
            highlighted = activeHighlightKey == "gradients"
        ) {
            Text("Gradient Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GradientStyle.entries) { style ->
                    FilterChip(
                        selected = settings.gradientStyle == style,
                        onClick = { onSetGradientStyle(style) },
                        label = { Text(style.label, fontWeight = FontWeight.Bold) }
                    )
                }
            }
            Text(
                text = when (settings.gradientStyle) {
                    GradientStyle.NONE -> "Flat crisp M3 surfaces without gradient overlays."
                    GradientStyle.SUBTLE_LINEAR -> "Smooth diagonal sheen tuned from your accent hue."
                    GradientStyle.AURORA_DUAL -> "Rich multi-point ambient blend reacting to artwork & theme."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SettingsSwitchRow(
                title = "Gradient on Mini-Player",
                checked = settings.applyGradientToMiniPlayer,
                onCheckedChange = {
                    onSetGradientTargets(
                        it,
                        settings.applyGradientToFullPlayer,
                        settings.applyGradientToSurfaces
                    )
                }
            )
            SettingsSwitchRow(
                title = "Gradient on Full-Screen Player",
                checked = settings.applyGradientToFullPlayer,
                onCheckedChange = {
                    onSetGradientTargets(
                        settings.applyGradientToMiniPlayer,
                        it,
                        settings.applyGradientToSurfaces
                    )
                }
            )
            SettingsSwitchRow(
                title = "Gradient on Library Cards",
                checked = settings.applyGradientToSurfaces,
                onCheckedChange = {
                    onSetGradientTargets(
                        settings.applyGradientToMiniPlayer,
                        settings.applyGradientToFullPlayer,
                        it
                    )
                }
            )
        }
    }

    item {
        HighlightableSectionWrapper(highlighted = activeHighlightKey == "color_extras") {
            ColorAndThemeExtrasCard(
                settings = settings,
                onToggleAutoColoring = onSetAutoColoring,
                onTogglePickColorsFromWallpaper = onSetPickColorsFromWallpaper,
                onToggleForceMiniPlayerTrackColors = onSetForceMiniPlayerTrackColors,
                onToggleUsePitchBlack = onSetUsePitchBlack,
                onOpenLightColorPicker = onOpenLightColorPicker,
                onOpenDarkColorPicker = onOpenDarkColorPicker,
                onToggleApplyColorOnApp = onSetApplyColorOnApp,
                onToggleApplyColorOnPlayer = onSetApplyColorOnPlayer
            )
        }
    }
}

internal fun LazyListScope.settingsPlayerEffectsCategoryItems(
    settings: AppSettings,
    activeHighlightKey: String?,
    onOpenPlayerBackground: () -> Unit,
    onOpenWidgetSettings: () -> Unit,
    onSetVisualEffects: (Boolean?, Boolean?, Boolean?, BackgroundEffect?) -> Unit,
    onSetHideStatusBar: (Boolean) -> Unit
) {
    item {
        SettingsSectionCard(
            title = "Studios & Visual Polish",
            highlighted = activeHighlightKey == "studios"
        ) {
            SettingsActionRow(
                icon = MikaIcons.Palette,
                title = "Player Background",
                subtitle = "${settings.playerBackgroundMode.label} · ${if (settings.playerBackgroundAnimated) "Animated" else "Static"}",
                trailing = {
                    Icon(
                        imageVector = MikaIcons.ArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                    )
                },
                onClick = onOpenPlayerBackground
            )
            SettingsActionRow(
                icon = MikaIcons.HomeLinear,
                title = "Home Screen Widget",
                subtitle = "Customize widget layout, theme & tap actions",
                trailing = {
                    Icon(
                        imageVector = MikaIcons.ArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                    )
                },
                onClick = onOpenWidgetSettings
            )
        }
    }

    item {
        HighlightableSectionWrapper(highlighted = activeHighlightKey == "visual_effects") {
            VisualAndBackgroundEffectsCard(
                settings = settings,
                onToggleBlur = { onSetVisualEffects(it, null, null, null) },
                onToggleGlow = { onSetVisualEffects(null, it, null, null) },
                onToggleParallax = { onSetVisualEffects(null, null, it, null) },
                onSelectBackgroundEffect = { onSetVisualEffects(null, null, null, it) },
                onOpenPlayerBackground = onOpenPlayerBackground,
                onOpenWidgetSettings = onOpenWidgetSettings,
                showStudioLinks = false,
                onToggleHideStatusBar = onSetHideStatusBar
            )
        }
    }
}

internal fun LazyListScope.settingsGesturesCategoryItems(
    settings: AppSettings,
    activeHighlightKey: String?,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    onSetPlayerArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit,
    onResetPlayerArtworkGestures: () -> Unit,
    onSetListArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit,
    onResetListArtworkGestures: () -> Unit,
    onSetSwipeToOpenDrawer: (Boolean) -> Unit,
    onSetTrackSwipeEnabled: (Boolean) -> Unit,
    onSetTrackSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit,
    onSetQueueSwipeEnabled: (Boolean) -> Unit,
    onSetQueueSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit
) {
    item {
        HighlightableSectionWrapper(highlighted = activeHighlightKey == "player_artwork_gestures") {
            PlayerArtworkGesturesCollapsibleCard(
                settings = settings,
                pendingExpandGroupKey = pendingExpandGroupKey,
                onConsumedExpandKey = onConsumedExpandKey,
                onSelectTapAction = { onSetPlayerArtworkGestures(it, null, null, null) },
                onSelectDoubleTapAction = { onSetPlayerArtworkGestures(null, it, null, null) },
                onSelectLongPressAction = { onSetPlayerArtworkGestures(null, null, it, null) },
                onSelectSwipeAction = { onSetPlayerArtworkGestures(null, null, null, it) },
                onReset = onResetPlayerArtworkGestures
            )
        }
    }

    item {
        HighlightableSectionWrapper(highlighted = activeHighlightKey == "list_artwork_gestures") {
            ListArtworkGesturesCollapsibleCard(
                settings = settings,
                pendingExpandGroupKey = pendingExpandGroupKey,
                onConsumedExpandKey = onConsumedExpandKey,
                onSelectTapAction = { onSetListArtworkGestures(it, null, null, null) },
                onSelectDoubleTapAction = { onSetListArtworkGestures(null, it, null, null) },
                onSelectLongPressAction = { onSetListArtworkGestures(null, null, it, null) },
                onSelectSwipeAction = { onSetListArtworkGestures(null, null, null, it) },
                onReset = onResetListArtworkGestures
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Track & Drawer Swipe Gestures",
            highlighted = activeHighlightKey == "track_swipe"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Swipe Screen Edge to Open Drawer",
                subtitle = "Disable if edge swipes conflict with song row swipe gestures",
                checked = settings.swipeToOpenDrawer,
                onCheckedChange = onSetSwipeToOpenDrawer,
                modifier = Modifier.testTag("swipe_open_drawer_switch")
            )
            SettingsSwitchRowWithSubtitle(
                title = "Enable Track Swipe Gestures",
                subtitle = "Swipe song rows left or right to queue, favorite, tag, or share",
                checked = settings.trackSwipeEnabled,
                onCheckedChange = onSetTrackSwipeEnabled,
                modifier = Modifier.testTag("track_swipe_enabled_switch")
            )
            AnimatedVisibility(visible = settings.trackSwipeEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwipeActionChipSelector(
                        title = "Swipe Track Right Action",
                        selectedAction = settings.swipeRightAction,
                        onSelectAction = { onSetTrackSwipeActions(null, it) },
                        isQueueContext = false,
                        tagPrefix = "track_swipe_right"
                    )
                    SwipeActionChipSelector(
                        title = "Swipe Track Left Action",
                        selectedAction = settings.swipeLeftAction,
                        onSelectAction = { onSetTrackSwipeActions(it, null) },
                        isQueueContext = false,
                        tagPrefix = "track_swipe_left"
                    )
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Queue Swipe Gestures",
            highlighted = activeHighlightKey == "queue_swipe"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Queue Swipe Gestures",
                subtitle = "Configure separate left and right swipe actions for tracks in the Play Queue",
                checked = settings.queueSwipeEnabled,
                onCheckedChange = onSetQueueSwipeEnabled,
                modifier = Modifier.testTag("queue_swipe_enabled_switch")
            )
            AnimatedVisibility(visible = settings.queueSwipeEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwipeActionChipSelector(
                        title = "Swipe Queue Right Action",
                        selectedAction = settings.queueSwipeRightAction,
                        onSelectAction = { onSetQueueSwipeActions(null, it) },
                        isQueueContext = true,
                        tagPrefix = "queue_swipe_right"
                    )
                    SwipeActionChipSelector(
                        title = "Swipe Queue Left Action",
                        selectedAction = settings.queueSwipeLeftAction,
                        onSelectAction = { onSetQueueSwipeActions(it, null) },
                        isQueueContext = true,
                        tagPrefix = "queue_swipe_left"
                    )
                }
            }
        }
    }
}
