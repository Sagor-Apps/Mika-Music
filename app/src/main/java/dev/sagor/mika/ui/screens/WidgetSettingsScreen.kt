package dev.sagor.mika.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.WidgetArtworkEffect
import dev.sagor.mika.model.WidgetBackgroundStyle
import dev.sagor.mika.model.WidgetConfig
import dev.sagor.mika.model.WidgetPreviewSize
import dev.sagor.mika.model.WidgetTapAction
import dev.sagor.mika.model.WidgetThemeMode
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSlimSlider
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import kotlin.math.roundToInt

private data class WidgetQuickPreset(
    val name: String,
    val subtitle: String,
    val previewBrushColors: List<Color>,
    val apply: (WidgetConfig) -> WidgetConfig
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetSettingsScreen(
    initialConfig: WidgetConfig,
    currentSong: Song?,
    isPlaying: Boolean,
    artworkAccentPair: Pair<Color, Color>?,
    onSave: (WidgetConfig) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var useWallpaperBackdrop by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val quickPresets = remember {
        listOf(
            WidgetQuickPreset(
                name = "Aurora Glass",
                subtitle = "Vibrant art blend",
                previewBrushColors = listOf(Color(0xFF152542), Color(0xFF1D4E7A))
            ) { c ->
                c.copy(
                    theme = WidgetThemeMode.DARK,
                    backgroundStyle = WidgetBackgroundStyle.GRADIENT,
                    colorsFromArtwork = true,
                    backgroundOpacity = 0.88f,
                    cornerRadiusDp = 12,
                    artworkEffect = WidgetArtworkEffect.GLOW,
                    showBorder = false,
                    pillButtons = true
                )
            },
            WidgetQuickPreset(
                name = "Midnight Minimal",
                subtitle = "Crisp dark & ring",
                previewBrushColors = listOf(Color(0xFF0F1420), Color(0xFF192234))
            ) { c ->
                c.copy(
                    theme = WidgetThemeMode.DARK,
                    backgroundStyle = WidgetBackgroundStyle.SOLID,
                    colorsFromArtwork = false,
                    backgroundOpacity = 0.96f,
                    cornerRadiusDp = 12,
                    artworkEffect = WidgetArtworkEffect.SHADOW,
                    showBorder = true,
                    pillButtons = true
                )
            },
            WidgetQuickPreset(
                name = "Soft Light",
                subtitle = "Clean frost card",
                previewBrushColors = listOf(Color(0xFFF3F6FB), Color(0xFFE3EAF6))
            ) { c ->
                c.copy(
                    theme = WidgetThemeMode.LIGHT,
                    backgroundStyle = WidgetBackgroundStyle.GRADIENT,
                    colorsFromArtwork = false,
                    backgroundOpacity = 0.94f,
                    cornerRadiusDp = 12,
                    artworkEffect = WidgetArtworkEffect.SHADOW,
                    showBorder = true,
                    pillButtons = true
                )
            },
            WidgetQuickPreset(
                name = "Album Bloom",
                subtitle = "Blurred cover",
                previewBrushColors = listOf(Color(0xFF3E2A5C), Color(0xFF1F385C))
            ) { c ->
                c.copy(
                    theme = WidgetThemeMode.SYSTEM,
                    backgroundStyle = WidgetBackgroundStyle.BLURRED_ART,
                    colorsFromArtwork = true,
                    backgroundOpacity = 0.86f,
                    cornerRadiusDp = 12,
                    artworkEffect = WidgetArtworkEffect.GLOW,
                    showBorder = false,
                    pillButtons = true
                )
            }
        )
    }

    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Widget Settings?", fontWeight = FontWeight.Bold) },
            text = { Text("All widget layout and appearance settings will be restored to defaults.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        draft = WidgetConfig()
                        onReset()
                    },
                    modifier = Modifier.testTag("widget_reset_confirm")
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Widget Settings",
                onNavigationClick = onBack,
                actions = {
                    MikaTooltipIconButton(
                        description = "Reset Widget Settings",
                        onClick = { showResetConfirm = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("widget_top_reset_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Reset Widget Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        },
        bottomBar = {
            val miniInset = LocalMikaMiniPlayerBottomInset.current
            Surface(
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = if (miniInset > 0.dp) {
                    Modifier
                        .padding(bottom = miniInset)
                        .navigationBarsPadding()
                } else {
                    Modifier
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (miniInset == 0.dp) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.testTag("widget_reset_button")
                    ) {
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onBack) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            onSave(draft)
                            onBack()
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("widget_save_button")
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("widget_settings_screen")
        ) {
            // Sticky Live Preview Panel
            val previewBackdropBrush = if (useWallpaperBackdrop) {
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1D2671),
                        Color(0xFF6B2D5C),
                        Color(0xFF0F2027)
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(previewBackdropBrush)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiveWidgetPreviewCard(
                        config = draft,
                        song = currentSong,
                        isPlaying = isPlaying,
                        artworkAccentPair = artworkAccentPair
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                WidgetPreviewSize.entries.forEach { sizeOption ->
                                    val selected = draft.previewSize == sizeOption
                                    Surface(
                                        onClick = { draft = draft.copy(previewSize = sizeOption) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent
                                    ) {
                                        Text(
                                            text = sizeOption.label,
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = { useWallpaperBackdrop = !useWallpaperBackdrop },
                            shape = RoundedCornerShape(12.dp),
                            color = if (useWallpaperBackdrop) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (useWallpaperBackdrop) accent.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.testTag("widget_preview_wallpaper_toggle")
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp, 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArtworkImage,
                                    contentDescription = "Toggle wallpaper backdrop",
                                    tint = if (useWallpaperBackdrop) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable Customization List
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 5.dp, end = 5.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    WidgetSectionHeader("QUICK PRESETS", accent)
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(quickPresets, key = { it.name }) { preset ->
                            Surface(
                                onClick = { draft = preset.apply(draft) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                modifier = Modifier.width(136.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Brush.linearGradient(preset.previewBrushColors))
                                    )
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(2.dp))
                    WidgetSectionHeader("APPEARANCE", accent)
                }
                item {
                    WidgetEnumSelectorCard(
                        title = "Theme",
                        options = WidgetThemeMode.entries,
                        selected = draft.theme,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(theme = it) }
                    )
                }
                item {
                    WidgetSwitchGroupCard(
                        items = listOf(
                            Triple("Colors from artwork", draft.colorsFromArtwork) { v: Boolean -> draft = draft.copy(colorsFromArtwork = v) },
                            Triple("Subtle border ring", draft.showBorder) { v: Boolean -> draft = draft.copy(showBorder = v) },
                            Triple("Pill play button", draft.pillButtons) { v: Boolean -> draft = draft.copy(pillButtons = v) }
                        )
                    )
                }
                item {
                    WidgetEnumSelectorCard(
                        title = "Background",
                        options = WidgetBackgroundStyle.entries,
                        selected = draft.backgroundStyle,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(backgroundStyle = it) }
                    )
                }
                item {
                    WidgetEnumSelectorCard(
                        title = "Artwork effect",
                        options = WidgetArtworkEffect.entries,
                        selected = draft.artworkEffect,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(artworkEffect = it) }
                    )
                }
                item {
                    WidgetSliderCard(
                        title = "Background opacity",
                        valueLabel = "${(draft.backgroundOpacity * 100).roundToInt()}%",
                        value = draft.backgroundOpacity,
                        valueRange = 0f..1f,
                        onValueChange = { draft = draft.copy(backgroundOpacity = it) }
                    )
                }
                item {
                    WidgetSliderCard(
                        title = "Corner radius",
                        valueLabel = "${draft.cornerRadiusDp}dp",
                        value = draft.cornerRadiusDp.toFloat(),
                        valueRange = 0f..32f,
                        onValueChange = { draft = draft.copy(cornerRadiusDp = it.roundToInt()) }
                    )
                }
                item {
                    WidgetSliderCard(
                        title = "Artwork rounding",
                        valueLabel = "${draft.artworkRoundingPct}%",
                        value = draft.artworkRoundingPct.toFloat(),
                        valueRange = 0f..50f,
                        onValueChange = { draft = draft.copy(artworkRoundingPct = it.roundToInt()) }
                    )
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    WidgetSectionHeader("LAYOUT", accent)
                }
                item {
                    WidgetSliderCard(
                        title = "Content size",
                        valueLabel = "${draft.contentSizePct}%",
                        value = draft.contentSizePct.toFloat(),
                        valueRange = 70f..130f,
                        onValueChange = { draft = draft.copy(contentSizePct = it.roundToInt()) }
                    )
                }
                item {
                    WidgetSliderCard(
                        title = "Artwork size",
                        valueLabel = "${draft.artworkSizePct}%",
                        value = draft.artworkSizePct.toFloat(),
                        valueRange = 60f..130f,
                        onValueChange = { draft = draft.copy(artworkSizePct = it.roundToInt()) }
                    )
                }
                item {
                    WidgetSwitchGroupCard(
                        items = listOf(
                            Triple("Artwork", draft.showArtwork) { v: Boolean -> draft = draft.copy(showArtwork = v) },
                            Triple("Title", draft.showTitle) { v: Boolean -> draft = draft.copy(showTitle = v) },
                            Triple("Subtitle", draft.showSubtitle) { v: Boolean -> draft = draft.copy(showSubtitle = v) }
                        )
                    )
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    WidgetSectionHeader("CONTROLS", accent)
                }
                item {
                    WidgetSwitchGroupCard(
                        items = listOf(
                            Triple("Favourite", draft.showFavourite) { v: Boolean -> draft = draft.copy(showFavourite = v) },
                            Triple("Previous", draft.showPrevious) { v: Boolean -> draft = draft.copy(showPrevious = v) },
                            Triple("Play / Pause", draft.showPlayPause) { v: Boolean -> draft = draft.copy(showPlayPause = v) },
                            Triple("Next", draft.showNext) { v: Boolean -> draft = draft.copy(showNext = v) },
                            Triple("Repeat mode", draft.showRepeat) { v: Boolean -> draft = draft.copy(showRepeat = v) },
                            Triple("Shuffle", draft.showShuffle) { v: Boolean -> draft = draft.copy(showShuffle = v) },
                            Triple("Stop", draft.showStop) { v: Boolean -> draft = draft.copy(showStop = v) }
                        )
                    )
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    WidgetSectionHeader("TAP ACTIONS", accent)
                }
                item {
                    WidgetEnumSelectorCard(
                        title = "Widget",
                        options = WidgetTapAction.entries,
                        selected = draft.widgetTapAction,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(widgetTapAction = it) }
                    )
                }
                item {
                    WidgetEnumSelectorCard(
                        title = "Artwork",
                        options = WidgetTapAction.entries,
                        selected = draft.artworkTapAction,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(artworkTapAction = it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWidgetPreviewCard(
    config: WidgetConfig,
    song: Song?,
    isPlaying: Boolean,
    artworkAccentPair: Pair<Color, Color>?
) {
    val sysDark = isSystemInDarkTheme()
    val isDark = when (config.theme) {
        WidgetThemeMode.DARK -> true
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.SYSTEM -> sysDark
    }
    val previewScheme = if (isDark) darkColorScheme() else lightColorScheme()
    val startCol = when {
        config.colorsFromArtwork && artworkAccentPair != null -> artworkAccentPair.first
        else -> previewScheme.surfaceContainerHigh
    }.copy(alpha = config.backgroundOpacity)
    val endCol = when {
        config.colorsFromArtwork && artworkAccentPair != null -> artworkAccentPair.second
        else -> previewScheme.surfaceContainerHighest
    }.copy(alpha = config.backgroundOpacity)

    val fgColor = if (config.colorsFromArtwork && artworkAccentPair != null) {
        if (artworkAccentPair.first.luminance() > 0.55f) lightColorScheme().onSurface else darkColorScheme().onSurface
    } else {
        previewScheme.onSurface
    }

    val isSquarePreview = config.previewSize == WidgetPreviewSize.SQUARE_2X2
    val widthMod = when (config.previewSize) {
        WidgetPreviewSize.WIDE -> Modifier.fillMaxWidth()
        WidgetPreviewSize.LARGE -> Modifier.fillMaxWidth(0.92f)
        WidgetPreviewSize.SQUARE_2X2 -> Modifier.size(148.dp)
        WidgetPreviewSize.SMALL -> Modifier.width(216.dp)
    }
    val isCardLayout = isSquarePreview
    val baseArtDp = if (isSquarePreview) 60f else 58f
    val artSize = (baseArtDp * (config.artworkSizePct / 100f)).dp
    val artCorner = artSize * (config.artworkRoundingPct / 100f)
    val borderMod = if (config.showBorder) {
        Modifier.border(
            1.2.dp,
            if (isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.16f),
            RoundedCornerShape(config.cornerRadiusDp.dp)
        )
    } else {
        Modifier
    }

    Box(
        modifier = widthMod
            .clip(RoundedCornerShape(config.cornerRadiusDp.dp))
            .background(
                when (config.backgroundStyle) {
                    WidgetBackgroundStyle.SOLID -> Brush.linearGradient(listOf(startCol, startCol))
                    else -> Brush.linearGradient(listOf(startCol, endCol))
                }
            )
            .then(borderMod)
    ) {
        if (config.backgroundStyle == WidgetBackgroundStyle.BLURRED_ART && song != null) {
            TrackArtwork(
                song = song,
                cornerRadius = config.cornerRadiusDp.dp,
                bitmapSizePx = 180,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.38f * config.backgroundOpacity)
                    .then(
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            Modifier.blur(18.dp)
                        } else Modifier
                    )
            )
        }

        val contentScale = config.contentSizePct / 100f
        if (isCardLayout) {
            Column(
                modifier = if (isSquarePreview) {
                    Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 14.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (isSquarePreview) {
                    Arrangement.SpaceBetween
                } else {
                    Arrangement.spacedBy(8.dp)
                }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isSquarePreview) 3.dp else 6.dp)
                ) {
                    if (config.showArtwork) {
                        PreviewArtworkBox(song, artSize, artCorner, config.artworkEffect, config.showBorder, endCol, fgColor)
                    }
                    if (config.showTitle) {
                        Text(
                            text = song?.title ?: "Mika Player",
                            color = fgColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = ((if (isSquarePreview) 12.2f else 15f) * contentScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (config.showSubtitle) {
                        Text(
                            text = song?.artist ?: "Ready to play",
                            color = fgColor.copy(alpha = 0.78f),
                            fontSize = ((if (isSquarePreview) 10f else 12f) * contentScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                PreviewControlsRow(
                    config = config,
                    isPlaying = isPlaying,
                    isFavorite = song?.isFavorite == true,
                    fgColor = fgColor,
                    threeButtonOnly = isSquarePreview
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (config.showArtwork) {
                    PreviewArtworkBox(song, artSize, artCorner, config.artworkEffect, config.showBorder, endCol, fgColor)
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (config.showTitle) {
                        Text(
                            text = song?.title ?: "Mika Player",
                            color = fgColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = (15f * contentScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (config.showSubtitle) {
                        Text(
                            text = song?.artist ?: "Ready to play",
                            color = fgColor.copy(alpha = 0.78f),
                            fontSize = (12f * contentScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    PreviewControlsRow(config, isPlaying, song?.isFavorite == true, fgColor)
                }
            }
        }
    }
}

@Composable
private fun PreviewArtworkBox(
    song: Song?,
    size: androidx.compose.ui.unit.Dp,
    cornerRadius: androidx.compose.ui.unit.Dp,
    effect: WidgetArtworkEffect,
    showBorder: Boolean,
    glowColor: Color,
    fgColor: Color
) {
    val effectMod = when (effect) {
        WidgetArtworkEffect.NONE -> Modifier
        WidgetArtworkEffect.GLOW -> Modifier.shadow(10.dp, RoundedCornerShape(cornerRadius), ambientColor = glowColor, spotColor = glowColor)
        WidgetArtworkEffect.SHADOW -> Modifier.shadow(10.dp, RoundedCornerShape(cornerRadius))
    }
    val ringMod = if (showBorder) {
        Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(cornerRadius))
    } else {
        Modifier
    }
    if (song != null) {
        TrackArtwork(
            song = song,
            cornerRadius = cornerRadius,
            bitmapSizePx = 160,
            modifier = Modifier
                .size(size)
                .then(effectMod)
                .then(ringMod)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .then(effectMod)
                .clip(RoundedCornerShape(cornerRadius))
                .background(fgColor.copy(alpha = 0.14f))
                .then(ringMod),
            contentAlignment = Alignment.Center
        ) {
            Icon(MikaIcons.MusicNote, null, tint = fgColor, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun PreviewControlsRow(
    config: WidgetConfig,
    isPlaying: Boolean,
    isFavorite: Boolean,
    fgColor: Color,
    threeButtonOnly: Boolean = false
) {
    if (threeButtonOnly) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_square_preview_controls"),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = MikaIcons.PreviousBold,
                contentDescription = "Previous",
                tint = fgColor,
                modifier = Modifier
                    .size(20.dp)
                    .testTag("widget_square_preview_btn_prev")
            )
            if (config.pillButtons) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(fgColor.copy(alpha = 0.18f))
                        .border(0.75.dp, fgColor.copy(alpha = 0.25f), CircleShape)
                        .testTag("widget_square_preview_btn_play"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                        contentDescription = "Play/Pause",
                        tint = fgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = if (isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                    contentDescription = "Play/Pause",
                    tint = fgColor,
                    modifier = Modifier
                        .size(24.dp)
                        .testTag("widget_square_preview_btn_play")
                )
            }
            Icon(
                imageVector = MikaIcons.NextBold,
                contentDescription = "Next",
                tint = fgColor,
                modifier = Modifier
                    .size(20.dp)
                    .testTag("widget_square_preview_btn_next")
            )
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (config.showFavourite) {
            Icon(
                imageVector = if (isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(18.dp)
            )
        }
        if (config.showShuffle) {
            Icon(MikaIcons.Shuffle, null, tint = fgColor, modifier = Modifier.size(18.dp))
        }
        if (config.showPrevious) {
            Icon(MikaIcons.PreviousBold, null, tint = fgColor, modifier = Modifier.size(20.dp))
        }
        if (config.showPlayPause) {
            if (config.pillButtons) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(fgColor.copy(alpha = 0.18f))
                        .border(0.75.dp, fgColor.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = if (isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        if (config.showNext) {
            Icon(MikaIcons.NextBold, null, tint = fgColor, modifier = Modifier.size(20.dp))
        }
        if (config.showRepeat) {
            Icon(MikaIcons.Repeat, null, tint = fgColor, modifier = Modifier.size(18.dp))
        }
        if (config.showStop) {
            Icon(
                imageVector = MikaIcons.Stop,
                contentDescription = "Stop",
                tint = fgColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun WidgetSectionHeader(title: String, accent: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = accent,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun WidgetSwitchCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            MikaSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun WidgetSwitchGroupCard(
    items: List<Triple<String, Boolean, (Boolean) -> Unit>>
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            items.forEach { (title, checked, onChange) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChange(!checked) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    MikaSwitch(checked = checked, onCheckedChange = onChange)
                }
            }
        }
    }
}

@Composable
private fun WidgetSliderCard(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Surface(
        shape = dev.sagor.mika.ui.theme.mikaRoundedShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        dev.sagor.mika.ui.components.MikaSliderSettingRow(
            title = title,
            valueText = valueLabel,
            onClick = { showDialog = true },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
    if (showDialog) {
        dev.sagor.mika.ui.components.MikaSliderSettingDialog(
            title = title,
            value = value,
            valueRange = valueRange,
            defaultValue = (valueRange.start + valueRange.endInclusive) / 2f,
            formatValue = { v ->
                if (valueRange.endInclusive <= 1.05f) "${(v * 100).toInt()}%"
                else "${v.toInt()}"
            },
            onConfirm = onValueChange,
            onDismiss = { showDialog = false },
            testTagPrefix = "widget_slider_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
        )
    }
}

@Composable
private fun <T> WidgetEnumSelectorCard(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val dropdownOptions = remember(options) {
        options.map { item ->
            SettingsDropdownOption(
                value = item,
                label = labelOf(item)
            )
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        SettingsDropdownRow(
            title = title,
            selectedValue = selected,
            options = dropdownOptions,
            onSelect = onSelect,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            rowTestTag = "widget_dropdown_${title.lowercase().replace(' ', '_')}",
            popupTestTag = "widget_dropdown_popup_${title.lowercase().replace(' ', '_')}"
        )
    }
}
