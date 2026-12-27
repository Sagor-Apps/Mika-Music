package dev.sagor.mika.ui.screens.settings.sections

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
import androidx.compose.runtime.Composable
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
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.ui.components.AppWallpaperBackground
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.CompactSlimSlider
import dev.sagor.mika.ui.screens.settings.AccentColorPickerCard
import dev.sagor.mika.ui.screens.settings.ColorSwatchSettingRow
import dev.sagor.mika.ui.screens.settings.ExtrasSwitchRow
import dev.sagor.mika.ui.screens.settings.HighlightableSectionWrapper
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRow
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaColors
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
    onSetApplyColorOnPlayer: (Boolean) -> Unit,
    onSetAppBackgroundWallpaper: (AppBackgroundWallpaper) -> Unit,
    onSetAppBackgroundApplyTarget: (dev.sagor.mika.model.BackgroundApplyTarget) -> Unit,
    onSetAppBackgroundBlurEnabled: (Boolean) -> Unit,
    onSetAppBackgroundBlurIntensity: (Float) -> Unit
) {
    item(key = "theme_live_preview") {
        val cornerDp = LocalMikaColors.current.cornerRadiusDp.coerceIn(4, 28).dp
        val mikaColors = LocalMikaColors.current
        Surface(
            shape = RoundedCornerShape(cornerDp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_live_preview_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = if (mikaColors.isDark) 0.28f else 0.16f),
                                mikaColors.accentSecondary.copy(alpha = if (mikaColors.isDark) 0.20f else 0.10f),
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Live Theme Preview",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${settings.themeMode.label} · ${settings.gradientStyle.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accent,
                        ) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape((cornerDp - 2.dp).coerceAtLeast(6.dp)),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (mikaColors.isDark) 0.72f else 0.88f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape((cornerDp - 4.dp).coerceAtLeast(6.dp)))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(accent, mikaColors.accentSecondary)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Midnight Echoes",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Studio Acoustic · ${settings.cornerRadiusDp}dp radius",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.PlayLinear,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(accent, mikaColors.accentSecondary))
                                )
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.5f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
                        )
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Theme & Colors",
            highlighted = activeHighlightKey == "theme_colors"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "theme_mode") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                shape = dev.sagor.mika.ui.theme.mikaRoundedShape(),
                                color = if (selected) {
                                    accent.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.6.dp else 1.dp,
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
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) accent else MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = mode.label,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(mikaScaledIcon(19.dp))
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
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "accent_color") {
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
                            .clip(RoundedCornerShape(12.dp))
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
                                    tint = if (option.color.luminance() > 0.56f) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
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
                            .clip(RoundedCornerShape(12.dp))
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
                                tint = MaterialTheme.colorScheme.onPrimary,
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
                    onApplyColor = { argbLong -> onSetCustomAccentColor(argbLong) }
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Gradients",
            highlighted = activeHighlightKey == "gradients"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "gradient_style") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsDropdownRow(
                        title = "Gradient Style",
                        selectedValue = settings.gradientStyle,
                        options = GradientStyle.entries.map { style ->
                            SettingsDropdownOption(
                                value = style,
                                label = style.label,
                                testTag = "gradient_style_${style.name.lowercase()}"
                            )
                        },
                        onSelect = onSetGradientStyle,
                        leadingIcon = MikaIcons.Brush,
                        rowTestTag = "gradient_style_dropdown",
                        popupTestTag = "gradient_style_popup"
                    )
                    Text(
                        text = when (settings.gradientStyle) {
                            GradientStyle.NONE -> "Flat crisp M3 surfaces without gradient overlays."
                            GradientStyle.SUBTLE_LINEAR -> "Smooth diagonal sheen tuned from your accent hue."
                            GradientStyle.AURORA_DUAL -> "Rich multi-point ambient blend reacting to artwork & theme."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingsHighlightableRow(highlighted = activeHighlightKey == "gradient_mini_player") {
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
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "gradient_full_player") {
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
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "gradient_library_cards") {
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
    }

    item {
        HighlightableSectionWrapper(highlighted = activeHighlightKey == "color_extras") {
            ColorAndThemeExtrasCard(
                settings = settings,
                activeHighlightKey = activeHighlightKey,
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

    item {
        SettingsSectionCard(
            title = "App Background & Wallpaper",
            highlighted = activeHighlightKey == "app_wallpaper"
        ) {
            Text(
                text = "One shared code-drawn background in your theme colors — apply it to the app, full player, or both.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_wallpaper_row")
            ) {
                items(AppBackgroundWallpaper.entries, key = { it.name }) { option ->
                    val selected = settings.appBackgroundWallpaper == option
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSetAppBackgroundWallpaper(option) }
                            .padding(2.dp)
                            .testTag("app_wallpaper_${option.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 76.dp, height = 104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (option == AppBackgroundWallpaper.NONE) {
                                Text(
                                    text = "Off",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                AppWallpaperBackground(
                                    wallpaper = option,
                                    blurEnabled = settings.appBackgroundBlurEnabled,
                                    blurIntensity = settings.appBackgroundBlurIntensity,
                                    isPreview = true,
                                    modifier = Modifier.fillMaxWidth().height(104.dp)
                                )
                            }
                        }
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (settings.appBackgroundWallpaper != AppBackgroundWallpaper.NONE) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Text(
                    text = "Apply background to",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_wallpaper_target_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dev.sagor.mika.model.BackgroundApplyTarget.entries.forEach { target ->
                        val isSelected = settings.appBackgroundApplyTarget == target
                        Surface(
                            onClick = { onSetAppBackgroundApplyTarget(target) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("app_wallpaper_target_${target.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = target.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                SettingsSwitchRow(
                    title = "Blur background",
                    checked = settings.appBackgroundBlurEnabled,
                    onCheckedChange = onSetAppBackgroundBlurEnabled
                )
                AnimatedVisibility(visible = settings.appBackgroundBlurEnabled) {
                    val showBlurDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    dev.sagor.mika.ui.components.MikaSliderSettingRow(
                        title = "Blur intensity",
                        valueText = "${(settings.appBackgroundBlurIntensity * 100).toInt()}%",
                        icon = MikaIcons.Brush,
                        accentColor = accent,
                        onClick = { showBlurDialog.value = true },
                        modifier = Modifier.testTag("app_wallpaper_blur_row")
                    )
                    if (showBlurDialog.value) {
                        dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                            title = "Blur intensity",
                            subtitle = "Softness applied to wallpaper background",
                            value = settings.appBackgroundBlurIntensity,
                            valueRange = 0f..1f,
                            defaultValue = 0.35f,
                            formatValue = { "${(it * 100).toInt()}%" },
                            presets = listOf(
                                dev.sagor.mika.ui.components.SliderPresetOption("Subtle", 0.2f),
                                dev.sagor.mika.ui.components.SliderPresetOption("Medium", 0.5f),
                                dev.sagor.mika.ui.components.SliderPresetOption("Heavy", 0.85f)
                            ),
                            icon = MikaIcons.Brush,
                            accentColor = accent,
                            onConfirm = onSetAppBackgroundBlurIntensity,
                            onDismiss = { showBlurDialog.value = false },
                            testTagPrefix = "app_wallpaper_blur_dialog"
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ColorAndThemeExtrasCard(
    settings: AppSettings,
    activeHighlightKey: String? = null,
    onToggleAutoColoring: (Boolean) -> Unit,
    onTogglePickColorsFromWallpaper: (Boolean) -> Unit,
    onToggleForceMiniPlayerTrackColors: (Boolean) -> Unit,
    onToggleUsePitchBlack: (Boolean) -> Unit,
    onOpenLightColorPicker: () -> Unit,
    onOpenDarkColorPicker: () -> Unit,
    onToggleApplyColorOnApp: (Boolean) -> Unit = {},
    onToggleApplyColorOnPlayer: (Boolean) -> Unit = {}
) {
    val lightColor = if (settings.customAccentArgb != 0L) Color(settings.customAccentArgb.toInt()) else MaterialTheme.colorScheme.primary
    val darkColor = if (settings.customDarkAccentArgb != 0L) Color(settings.customDarkAccentArgb.toInt()) else LocalMikaColors.current.accentSecondary

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_coloring") {
                ExtrasSwitchRow(
                    icon = MikaIcons.Palette,
                    title = "Auto Coloring",
                    subtitle = "Derive harmonic player shades from track artwork",
                    checked = settings.autoColoring,
                    onCheckedChange = onToggleAutoColoring,
                    testTag = "auto_coloring_switch"
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "apply_color_app") {
                ExtrasSwitchRow(
                    icon = MikaIcons.Brush,
                    title = "Apply Theme Color to App",
                    subtitle = "Tint navigation bars, buttons, and cards across screens",
                    checked = settings.applyColorOnApp,
                    onCheckedChange = onToggleApplyColorOnApp,
                    testTag = "apply_color_app_switch"
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "apply_color_player") {
                ExtrasSwitchRow(
                    icon = MikaIcons.Disc,
                    title = "Apply Theme Color to Player",
                    subtitle = "Tint Full Player, Mini-Player, and artwork glow",
                    checked = settings.applyColorOnPlayer,
                    onCheckedChange = onToggleApplyColorOnPlayer,
                    testTag = "apply_color_player_switch"
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "wallpaper_colors") {
                ExtrasSwitchRow(
                    icon = MikaIcons.SystemTheme,
                    title = "Pick Colors from Device Wallpaper",
                    subtitle = null,
                    checked = settings.pickColorsFromWallpaper,
                    onCheckedChange = onTogglePickColorsFromWallpaper,
                    testTag = "wallpaper_colors_switch"
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "force_miniplayer_colors") {
                ExtrasSwitchRow(
                    icon = MikaIcons.Disc,
                    title = "Force miniplayer to follow track colors",
                    subtitle = "Overrides Auto Coloring, Wallpaper & Default Color",
                    checked = settings.forceMiniPlayerTrackColors,
                    onCheckedChange = onToggleForceMiniPlayerTrackColors,
                    testTag = "force_miniplayer_colors_switch"
                )
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "pitch_black") {
                ExtrasSwitchRow(
                    icon = MikaIcons.Moon,
                    title = "Use Pitch Black",
                    subtitle = "Pure AMOLED black background in Dark Mode",
                    checked = settings.usePitchBlack,
                    onCheckedChange = onToggleUsePitchBlack,
                    testTag = "pitch_black_switch"
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "default_light_color") {
                ColorSwatchSettingRow(
                    icon = MikaIcons.Sun,
                    title = "Default Color",
                    subtitle = "Base color used in Light Mode",
                    swatchColor = lightColor,
                    onClick = onOpenLightColorPicker,
                    testTag = "default_light_color_row"
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "default_dark_color") {
                ColorSwatchSettingRow(
                    icon = MikaIcons.Moon,
                    title = "Default Color (Dark)",
                    subtitle = "Base color used in Dark Mode",
                    swatchColor = darkColor,
                    onClick = onOpenDarkColorPicker,
                    testTag = "default_dark_color_row"
                )
            }
        }
    }
}
