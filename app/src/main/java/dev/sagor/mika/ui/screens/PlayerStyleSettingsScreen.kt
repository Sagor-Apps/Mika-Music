package dev.sagor.mika.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.ui.components.resolvePartyPresetColors
import dev.sagor.mika.ui.components.MikaSwitch
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.MicroMiniPlayerPosition
import dev.sagor.mika.model.MicroMiniPlayerStyle
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.MiniPlayerStyle
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VisualizerStyle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSeekBar
import dev.sagor.mika.ui.components.MikaSlimSlider
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniPlayerSettingsScreen(
    settings: AppSettings,
    currentSong: Song? = null,
    isPlaying: Boolean = false,
    artworkAccentPair: Pair<Color, Color>? = null,
    onBack: () -> Unit,
    onUpdateMiniPlayerConfig: (MiniPlayerConfig) -> Unit,
    onResetMiniPlayerConfig: () -> Unit,
    onSetSeekBarStyle: (SeekBarStyle) -> Unit = {},
    onSetFloatingMiniPlayerEnabled: (Boolean) -> Unit = {}
) {
    var draftMini by remember(settings.miniPlayerConfig) { mutableStateOf(settings.miniPlayerConfig) }
    val accent = MaterialTheme.colorScheme.primary
    @Suppress("UNUSED_VARIABLE")
    val unusedSong = currentSong
    @Suppress("UNUSED_VARIABLE")
    val unusedPlaying = isPlaying
    @Suppress("UNUSED_VARIABLE")
    val unusedPair = artworkAccentPair

    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Mini Player?", fontWeight = FontWeight.Bold) },
            text = { Text("All Mini Player settings will be restored to their default values.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        draftMini = MiniPlayerConfig()
                        onResetMiniPlayerConfig()
                    },
                    modifier = Modifier.testTag("mini_player_reset_confirm")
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
                title = "Mini Player",
                onNavigationClick = onBack,
                actions = {
                    MikaTooltipIconButton(
                        description = "Reset Mini Player",
                        onClick = { showResetConfirm = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_reset_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Reset Mini Player",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                        )
                    }
                }
            )
        }
    ) { padding ->
        val miniInset = LocalMikaMiniPlayerBottomInset.current
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("mini_player_settings_screen"),
            contentPadding = PaddingValues(
                start = 5.dp,
                end = 5.dp,
                top = 14.dp,
                bottom = 28.dp + miniInset
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioSectionHeader("FLOATING MINI PLAYER", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = if (settings.floatingMiniPlayerEnabled) {
                        BorderStroke(1.2.dp, accent.copy(alpha = 0.5f))
                    } else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clickable { onSetFloatingMiniPlayerEnabled(!settings.floatingMiniPlayerEnabled) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("setting_floating_mini_player_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.MusicPlay,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Floating Mini Player",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Draggable pill that auto-docks to the screen edge after 3s",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MikaSwitch(
                            checked = settings.floatingMiniPlayerEnabled,
                            onCheckedChange = onSetFloatingMiniPlayerEnabled,
                            modifier = Modifier.testTag("setting_floating_mini_player_switch")
                        )
                    }
                }
            }
            item {
                StudioSectionHeader("MICRO MINI PLAYER", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = if (draftMini.enableMicroMiniPlayer) {
                        BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
                    } else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !draftMini.enableMicroMiniPlayer
                                    draftMini = draftMini.copy(enableMicroMiniPlayer = next)
                                    onUpdateMiniPlayerConfig(draftMini)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Micro Mini Player",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Ultra-compact dock with only artwork & play/pause",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MikaSwitch(
                                checked = draftMini.enableMicroMiniPlayer,
                                onCheckedChange = { checked ->
                                    draftMini = draftMini.copy(enableMicroMiniPlayer = checked)
                                    onUpdateMiniPlayerConfig(draftMini)
                                },
                                modifier = Modifier.testTag("micro_mini_player_switch")
                            )
                        }

                        AnimatedVisibility(visible = draftMini.enableMicroMiniPlayer) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SettingsDropdownRow(
                                    title = "Micro Dock Style",
                                    selectedValue = draftMini.microStyle,
                                    options = MicroMiniPlayerStyle.entries.map { style ->
                                        SettingsDropdownOption(
                                            value = style,
                                            label = style.label,
                                            testTag = "micro_style_${style.name.lowercase()}"
                                        )
                                    },
                                    onSelect = { style ->
                                        draftMini = draftMini.copy(
                                            enableMicroMiniPlayer = true,
                                            microStyle = style
                                        )
                                        onUpdateMiniPlayerConfig(draftMini)
                                    },
                                    subtitle = draftMini.microStyle.description,
                                    rowTestTag = "micro_style_dropdown"
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Micro Dock Position",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        MicroMiniPlayerPosition.entries.forEach { pos ->
                                            FilterChip(
                                                selected = draftMini.microPosition == pos,
                                                onClick = {
                                                    draftMini = draftMini.copy(microPosition = pos)
                                                    onUpdateMiniPlayerConfig(draftMini)
                                                },
                                                label = {
                                                    Text(
                                                        text = pos.label,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("micro_position_${pos.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                StudioSectionHeader("MINI PLAYER LAYOUT STYLE", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    SettingsDropdownRow(
                        title = "Layout Style",
                        selectedValue = draftMini.style,
                        options = MiniPlayerStyle.entries.map { style ->
                            SettingsDropdownOption(
                                value = style,
                                label = style.label,
                                testTag = "mini_player_style_${style.name.lowercase()}"
                            )
                        },
                        onSelect = { style ->
                            draftMini = draftMini.copy(
                                enableMicroMiniPlayer = false,
                                style = style
                            )
                            onUpdateMiniPlayerConfig(draftMini)
                        },
                        subtitle = if (draftMini.enableMicroMiniPlayer) {
                            "Micro dock active · Tap to switch back to ${draftMini.style.label}"
                        } else {
                            draftMini.style.description
                        },
                        rowTestTag = "mini_player_style_dropdown",
                        contentPadding = PaddingValues(14.dp)
                    )
                }
            }

            item {
                StudioSliderCard(
                    title = "Corner Radius",
                    valueLabel = "${draftMini.cornerRadiusDp}dp",
                    value = draftMini.cornerRadiusDp.toFloat(),
                    valueRange = 0f..32f,
                    onValueChange = {
                        draftMini = draftMini.copy(cornerRadiusDp = it.roundToInt())
                        onUpdateMiniPlayerConfig(draftMini)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Mini Player Height",
                    valueLabel = "${draftMini.heightDp}dp",
                    value = draftMini.heightDp.toFloat(),
                    valueRange = 56f..112f,
                    onValueChange = {
                        draftMini = draftMini.copy(heightDp = it.roundToInt())
                        onUpdateMiniPlayerConfig(draftMini)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Artwork Size",
                    valueLabel = "${draftMini.artworkSizeDp}dp",
                    value = draftMini.artworkSizeDp.toFloat(),
                    valueRange = 42f..72f,
                    onValueChange = {
                        draftMini = draftMini.copy(artworkSizeDp = it.roundToInt())
                        onUpdateMiniPlayerConfig(draftMini)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Artwork Corner Radius",
                    valueLabel = "${draftMini.artworkCornerDp}dp",
                    value = draftMini.artworkCornerDp.toFloat(),
                    valueRange = 4f..36f,
                    onValueChange = {
                        draftMini = draftMini.copy(artworkCornerDp = it.roundToInt())
                        onUpdateMiniPlayerConfig(draftMini)
                    }
                )
            }

            item {
                StudioSectionHeader("MINI PLAYER ELEMENTS", accent)
                StudioSwitchGroup(
                    rows = listOf(
                        Triple("Show Previous / Next", draftMini.showPrevNext) { v ->
                            draftMini = draftMini.copy(showPrevNext = v)
                            onUpdateMiniPlayerConfig(draftMini)
                        },
                        Triple("Show Favorite Heart", draftMini.showFavorite) { v ->
                            draftMini = draftMini.copy(showFavorite = v)
                            onUpdateMiniPlayerConfig(draftMini)
                        },
                        Triple("Show Progress Indicator", draftMini.showProgressIndicator) { v ->
                            draftMini = draftMini.copy(showProgressIndicator = v)
                            onUpdateMiniPlayerConfig(draftMini)
                        },
                        Triple("Show Artist Name", draftMini.showArtist) { v ->
                            draftMini = draftMini.copy(showArtist = v)
                            onUpdateMiniPlayerConfig(draftMini)
                        },
                        Triple("Compact Height", draftMini.compactHeight) { v ->
                            draftMini = draftMini.copy(compactHeight = v)
                            onUpdateMiniPlayerConfig(draftMini)
                        },
                        Triple("Swipe Horizontally to Skip", draftMini.swipeToChangeTrack) { v ->
                            draftMini = draftMini.copy(swipeToChangeTrack = v)
                            onUpdateMiniPlayerConfig(draftMini)
                        }
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettingsScreen(
    settings: AppSettings,
    currentSong: Song? = null,
    artworkAccentPair: Pair<Color, Color>? = null,
    onBack: () -> Unit,
    onUpdateFullPlayerConfig: (FullPlayerConfig) -> Unit,
    onResetFullPlayerConfig: () -> Unit,
    onSetSeekBarStyle: (SeekBarStyle) -> Unit = {},
    onOpenPlayerBackground: () -> Unit = {},
    onOpenWidgetSettings: () -> Unit = {},
    onOpenMiniPlayerSettings: () -> Unit = {},
    onSetVisualEffects: (Boolean?, Boolean?, Boolean?, BackgroundEffect?) -> Unit = { _, _, _, _ -> },
    onSetHideStatusBar: (Boolean) -> Unit = {},
    onSetPartyModeEnabled: (Boolean) -> Unit = {},
    onSetPartyModeEdgeColorsSwitching: (Boolean) -> Unit = {},
    onSetPartyModePulseEnabled: (Boolean) -> Unit = {},
    onSetPartyModeColorPreset: (PartyModeColorPreset) -> Unit = {},
    onSetPartyModeThicknessDp: (Float) -> Unit = {},
    onSetPartyModeRotationEnabled: (Boolean) -> Unit = {},
    onSetPartyModeRotationSpeed: (Float) -> Unit = {}
) {
    var draftFull by remember(settings.fullPlayerConfig) { mutableStateOf(settings.fullPlayerConfig) }
    val accent = MaterialTheme.colorScheme.primary
    @Suppress("UNUSED_VARIABLE")
    val unusedSong = currentSong
    @Suppress("UNUSED_VARIABLE")
    val unusedPair = artworkAccentPair

    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Player Settings?", fontWeight = FontWeight.Bold) },
            text = { Text("All Player style settings will be restored to their default values.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        draftFull = FullPlayerConfig()
                        onResetFullPlayerConfig()
                    },
                    modifier = Modifier.testTag("player_settings_reset_confirm")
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
                title = "Player",
                onNavigationClick = onBack,
                actions = {
                    MikaTooltipIconButton(
                        description = "Reset Player Settings",
                        onClick = { showResetConfirm = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_settings_reset_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Reset Player Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                        )
                    }
                }
            )
        }
    ) { padding ->
        val miniInset = LocalMikaMiniPlayerBottomInset.current
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("player_settings_screen"),
            contentPadding = PaddingValues(
                start = 5.dp,
                end = 5.dp,
                top = 14.dp,
                bottom = 28.dp + miniInset
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            item {
                StudioSectionHeader("SEEK BAR STYLES", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("seek_bar_style_section")
                ) {
                    val mikaColors = LocalMikaColors.current
                    var previewProgress by remember { mutableFloatStateOf(0.58f) }
                    val previewWaveform = remember {
                        floatArrayOf(
                            0.28f, 0.55f, 0.82f, 0.44f, 0.91f, 0.65f, 0.36f, 0.76f,
                            0.95f, 0.52f, 0.40f, 0.84f, 0.68f, 0.31f, 0.74f, 0.88f,
                            0.59f, 0.43f, 0.79f, 0.61f, 0.33f, 0.70f, 0.90f, 0.48f,
                            0.37f, 0.66f, 0.85f, 0.50f, 0.38f, 0.72f, 0.54f, 0.29f
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Tap any style below to update the live preview above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seek_bar_style_live_preview")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "LIVE PREVIEW",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = accent
                                    )
                                    Text(
                                        text = settings.seekBarStyle.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                MikaSeekBar(
                                    value = previewProgress,
                                    onValueChange = { previewProgress = it },
                                    seekBarStyle = settings.seekBarStyle,
                                    isPlaying = true,
                                    accentColor = accent,
                                    secondaryColor = mikaColors.accentSecondary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                                    thumbCenterColor = MaterialTheme.colorScheme.surface,
                                    trackHeight = 6.dp,
                                    thumbRadius = 7.dp,
                                    touchHeight = 36.dp,
                                    trackWaveform = previewWaveform,
                                    liveWaveformHistory = previewWaveform
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SeekBarStyle.entries.chunked(2).forEach { rowStyles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowStyles.forEach { style ->
                                        val selected = settings.seekBarStyle == style
                                        Surface(
                                            onClick = { onSetSeekBarStyle(style) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                accent.copy(alpha = 0.15f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                            },
                                            border = BorderStroke(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 52.dp)
                                                .testTag("seek_bar_style_${style.name.lowercase()}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = style.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (selected) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = MikaIcons.Check,
                                                        contentDescription = "Selected",
                                                        tint = accent,
                                                        modifier = Modifier.size(mikaScaledIcon(16.dp))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowStyles.size < 2) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                StudioSectionHeader("AUDIO VISUALIZER STYLE", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingsDropdownRow(
                            title = "Visualizer Style",
                            selectedValue = draftFull.visualizerStyle,
                            options = VisualizerStyle.entries.map { vis ->
                                SettingsDropdownOption(
                                    value = vis,
                                    label = vis.label,
                                    testTag = "visualizer_style_${vis.name.lowercase()}"
                                )
                            },
                            onSelect = { vis ->
                                draftFull = draftFull.copy(visualizerStyle = vis)
                                onUpdateFullPlayerConfig(draftFull)
                            },
                            rowTestTag = "visualizer_style_dropdown"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !draftFull.showSimpleLyricsInVisualizer
                                    draftFull = draftFull.copy(showSimpleLyricsInVisualizer = next)
                                    onUpdateFullPlayerConfig(draftFull)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Show Live Lyrics Line inside Visualizer",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            MikaSwitch(
                                checked = draftFull.showSimpleLyricsInVisualizer,
                                onCheckedChange = { v ->
                                    draftFull = draftFull.copy(showSimpleLyricsInVisualizer = v)
                                    onUpdateFullPlayerConfig(draftFull)
                                }
                            )
                        }
                    }
                }
            }

            item {
                StudioSliderCard(
                    title = "Artwork Size",
                    valueLabel = "${(draftFull.artworkScale * 100).roundToInt()}%",
                    value = draftFull.artworkScale.coerceIn(0.60f, 1.25f),
                    valueRange = 0.60f..1.25f,
                    onValueChange = {
                        draftFull = draftFull.copy(artworkScale = (it * 20f).roundToInt() / 20f)
                        onUpdateFullPlayerConfig(draftFull)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Waveform Seekbar Bar Count",
                    valueLabel = "${draftFull.waveformBarCount.coerceIn(40, 120)} bars",
                    value = draftFull.waveformBarCount.coerceIn(40, 120).toFloat(),
                    valueRange = 40f..120f,
                    onValueChange = {
                        draftFull = draftFull.copy(waveformBarCount = it.roundToInt().coerceIn(40, 120))
                        onUpdateFullPlayerConfig(draftFull)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Artwork Corner Radius",
                    valueLabel = "${draftFull.artworkCornerDp}dp",
                    value = draftFull.artworkCornerDp.toFloat(),
                    valueRange = 0f..48f,
                    onValueChange = {
                        draftFull = draftFull.copy(artworkCornerDp = it.roundToInt())
                        onUpdateFullPlayerConfig(draftFull)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Artwork Border Width",
                    valueLabel = "${draftFull.artworkBorderDp}dp",
                    value = draftFull.artworkBorderDp.toFloat(),
                    valueRange = 0f..14f,
                    onValueChange = {
                        draftFull = draftFull.copy(artworkBorderDp = it.roundToInt())
                        onUpdateFullPlayerConfig(draftFull)
                    }
                )
            }
            item {
                StudioSliderCard(
                    title = "Transport Controls Scale",
                    valueLabel = "${(draftFull.controlsScale * 100).roundToInt()}%",
                    value = draftFull.controlsScale,
                    valueRange = 0.80f..1.25f,
                    onValueChange = {
                        draftFull = draftFull.copy(controlsScale = (it * 20f).roundToInt() / 20f)
                        onUpdateFullPlayerConfig(draftFull)
                    }
                )
            }

            item {
                StudioSectionHeader("FULL PLAYER ELEMENTS", accent)
                StudioSwitchGroup(
                    rows = listOf(
                        Triple("Show Queue Position in Top Bar", draftFull.showQueuePosition) { v ->
                            draftFull = draftFull.copy(showQueuePosition = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Show Artist in Top Bar", draftFull.showArtistInTopBar) { v ->
                            draftFull = draftFull.copy(showArtistInTopBar = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Show Quick Actions Row", draftFull.showQuickActionsRow) { v ->
                            draftFull = draftFull.copy(showQuickActionsRow = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Show Skip Backward / Forward Chips", draftFull.showSkipChips) { v ->
                            draftFull = draftFull.copy(showSkipChips = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Show Bottom Utility Bar", draftFull.showBottomUtilityBar) { v ->
                            draftFull = draftFull.copy(showBottomUtilityBar = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Show Visualizer Pill", draftFull.showVisualizerPill) { v ->
                            draftFull = draftFull.copy(showVisualizerPill = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Center Song Title & Artist", draftFull.centerMetadata) { v ->
                            draftFull = draftFull.copy(centerMetadata = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Show Play Mode Button", draftFull.showShuffleRepeat) { v ->
                            draftFull = draftFull.copy(showShuffleRepeat = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Vinyl Turntable Artwork", draftFull.vinylTurntableArtwork) { v ->
                            draftFull = draftFull.copy(vinylTurntableArtwork = v)
                            onUpdateFullPlayerConfig(draftFull)
                        },
                        Triple("Immersive Poster Backdrop", draftFull.immersiveArtworkBackdrop) { v ->
                            draftFull = draftFull.copy(immersiveArtworkBackdrop = v)
                            onUpdateFullPlayerConfig(draftFull)
                        }
                    )
                )
            }

            item {
                StudioSectionHeader("STUDIOS & VISUAL POLISH", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        SettingsActionRow(
                            icon = MikaIcons.MiniplayerDismiss,
                            title = "Mini Player",
                            subtitle = "Style, micro dock, corner radius & elements",
                            trailing = {
                                Icon(
                                    imageVector = MikaIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                )
                            },
                            onClick = onOpenMiniPlayerSettings,
                            modifier = Modifier.testTag("player_settings_mini_player_row")
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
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
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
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
            }

            item {
                StudioSectionHeader("PARTY MODE", accent)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    val edgeSwitchingEnabled = settings.partyModeEnabled
                    var partyColorMenuOpen by remember { mutableStateOf(false) }
                    var localThickness by remember(settings.partyModeThicknessDp) {
                        mutableFloatStateOf(settings.partyModeThicknessDp)
                    }
                    var localRotSpeed by remember(settings.partyModeRotationSpeed) {
                        mutableFloatStateOf(settings.partyModeRotationSpeed)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetPartyModeEnabled(!settings.partyModeEnabled) }
                                .testTag("setting_party_mode_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.MagicPen,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(mikaScaledIcon(22.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Party Mode",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Apply fancy edge breathing effect",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MikaSwitch(
                                checked = settings.partyModeEnabled,
                                onCheckedChange = onSetPartyModeEnabled,
                                modifier = Modifier.testTag("setting_party_mode_switch")
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp)
                                .alpha(if (edgeSwitchingEnabled) 1f else 0.45f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = edgeSwitchingEnabled) {
                                        onSetPartyModeEdgeColorsSwitching(!settings.partyModeEdgeColorsSwitching)
                                    }
                                    .testTag("setting_party_edge_colors_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Edge Colors Switching",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                MikaSwitch(
                                    checked = settings.partyModeEdgeColorsSwitching,
                                    onCheckedChange = onSetPartyModeEdgeColorsSwitching,
                                    enabled = edgeSwitchingEnabled,
                                    modifier = Modifier.testTag("setting_party_edge_colors_switch")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = edgeSwitchingEnabled) {
                                        onSetPartyModePulseEnabled(!settings.partyModePulseEnabled)
                                    }
                                    .testTag("setting_party_pulse_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Beat Pulsing",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Pulse edge glow in sync with the track's beat",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MikaSwitch(
                                    checked = settings.partyModePulseEnabled,
                                    onCheckedChange = onSetPartyModePulseEnabled,
                                    enabled = edgeSwitchingEnabled,
                                    modifier = Modifier.testTag("setting_party_pulse_switch")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = edgeSwitchingEnabled) { partyColorMenuOpen = true }
                                    .testTag("setting_party_color_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Party Edge Color",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Box {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val swatchColors = resolvePartyPresetColors(
                                            preset = settings.partyModeColorPreset,
                                            primary = accent,
                                            secondary = MaterialTheme.colorScheme.secondary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(swatchColors.first())
                                        )
                                        Text(
                                            text = settings.partyModeColorPreset.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = accent
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = partyColorMenuOpen,
                                        onDismissRequest = { partyColorMenuOpen = false }
                                    ) {
                                        PartyModeColorPreset.entries.forEach { preset ->
                                            val presetSwatch = resolvePartyPresetColors(
                                                preset = preset,
                                                primary = accent,
                                                secondary = MaterialTheme.colorScheme.secondary
                                            ).first()
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(presetSwatch)
                                                    )
                                                },
                                                text = { Text(preset.label) },
                                                onClick = {
                                                    onSetPartyModeColorPreset(preset)
                                                    partyColorMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setting_party_thickness_row"),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                            val showThicknessDialog = remember { mutableStateOf(false) }
                            dev.sagor.mika.ui.components.MikaSliderSettingRow(
                                title = "Edge Glow Thickness",
                                valueText = String.format(java.util.Locale.US, "%.1f dp", localThickness),
                                accentColor = accent,
                                onClick = { if (edgeSwitchingEnabled) showThicknessDialog.value = true },
                                modifier = Modifier.testTag("setting_party_thickness_row")
                            )
                            if (showThicknessDialog.value) {
                                dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                    title = "Edge Glow Thickness",
                                    value = localThickness,
                                    valueRange = 1.5f..10.0f,
                                    defaultValue = 4.0f,
                                    formatValue = { String.format(java.util.Locale.US, "%.1f dp", it) },
                                    presets = listOf(2f, 4f, 6.5f, 9f).map {
                                        dev.sagor.mika.ui.components.SliderPresetOption("${it}dp", it)
                                    },
                                    accentColor = accent,
                                    onConfirm = { next ->
                                        localThickness = next
                                        onSetPartyModeThicknessDp(next)
                                    },
                                    onDismiss = { showThicknessDialog.value = false },
                                    testTagPrefix = "setting_party_thickness_dialog"
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = edgeSwitchingEnabled) {
                                        onSetPartyModeRotationEnabled(!settings.partyModeRotationEnabled)
                                    }
                                    .testTag("setting_party_rotation_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Rotate Glow Color",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Smoothly sweep edge colors around screen corners",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MikaSwitch(
                                    checked = settings.partyModeRotationEnabled,
                                    onCheckedChange = onSetPartyModeRotationEnabled,
                                    enabled = edgeSwitchingEnabled,
                                    modifier = Modifier.testTag("setting_party_rotation_switch")
                                )
                            }

                            val showRotSpeedDialog = remember { mutableStateOf(false) }
                            dev.sagor.mika.ui.components.MikaSliderSettingRow(
                                title = "Rotation Speed",
                                valueText = String.format(java.util.Locale.US, "%.2fx", localRotSpeed),
                                accentColor = accent,
                                onClick = { if (edgeSwitchingEnabled) showRotSpeedDialog.value = true },
                                modifier = Modifier.testTag("setting_party_rotation_speed_row")
                            )
                            if (showRotSpeedDialog.value) {
                                dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                    title = "Rotation Speed",
                                    value = localRotSpeed,
                                    valueRange = 0.25f..3.0f,
                                    defaultValue = 1.0f,
                                    formatValue = { String.format(java.util.Locale.US, "%.2fx", it) },
                                    presets = listOf(0.5f, 1.0f, 1.5f, 2.5f).map {
                                        dev.sagor.mika.ui.components.SliderPresetOption("${it}x", it)
                                    },
                                    accentColor = accent,
                                    onConfirm = { next ->
                                        localRotSpeed = next
                                        onSetPartyModeRotationSpeed(next)
                                    },
                                    onDismiss = { showRotSpeedDialog.value = false },
                                    testTagPrefix = "setting_party_rotation_speed_dialog"
                                )
                            }
                            }
                        }
                    }
                }
            }

            item {
                StudioSectionHeader("VISUAL EFFECTS & STATUS BAR", accent)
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
}

@Composable
private fun StudioSectionHeader(title: String, accent: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = accent,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun StudioSliderCard(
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
                if (valueRange.endInclusive - valueRange.start <= 2.5f) {
                    String.format(java.util.Locale.US, "%.2f", v)
                } else {
                    v.toInt().toString()
                }
            },
            onConfirm = onValueChange,
            onDismiss = { showDialog = false },
            testTagPrefix = "studio_slider_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
        )
    }
}

@Composable
private fun StudioSwitchGroup(
    rows: List<Triple<String, Boolean, (Boolean) -> Unit>>
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            rows.forEachIndexed { idx, (label, checked, onChanged) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChanged(!checked) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    MikaSwitch(checked = checked, onCheckedChange = onChanged)
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VisualAndBackgroundEffectsCard(
    settings: AppSettings,
    onToggleBlur: (Boolean) -> Unit,
    onToggleGlow: (Boolean) -> Unit,
    onToggleParallax: (Boolean) -> Unit,
    onSelectBackgroundEffect: (BackgroundEffect) -> Unit,
    onOpenPlayerBackground: () -> Unit,
    onOpenWidgetSettings: () -> Unit,
    showStudioLinks: Boolean = false,
    onToggleHideStatusBar: (Boolean) -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            PlayerEffectsSwitchRow(
                icon = MikaIcons.Cleaning,
                title = "Blur Effect",
                subtitle = "Softly blurs album artwork and player backgrounds",
                checked = settings.enableBlurEffect,
                onCheckedChange = onToggleBlur,
                testTag = "enable_blur_switch"
            )
            PlayerEffectsSwitchRow(
                icon = MikaIcons.Sun,
                title = "Glow Effect",
                subtitle = "Adds a subtle ambient glow behind artwork and controls",
                checked = settings.enableGlowEffect,
                onCheckedChange = onToggleGlow,
                testTag = "enable_glow_switch"
            )
            PlayerEffectsSwitchRow(
                icon = MikaIcons.Fullscreen,
                title = "Parallax Effect",
                subtitle = "Shifts player artwork gently with screen tilt",
                checked = settings.enableParallaxEffect,
                onCheckedChange = onToggleParallax,
                testTag = "enable_parallax_switch"
            )
            PlayerEffectsSwitchRow(
                icon = MikaIcons.EyeSlash,
                title = "Hide Status Bar",
                subtitle = "Fullscreen immersive mode; swipe down from top to peek",
                checked = settings.hideStatusBar,
                onCheckedChange = onToggleHideStatusBar,
                testTag = "hide_status_bar_switch"
            )
            SettingsDropdownRow(
                title = "Background effect",
                selectedValue = settings.backgroundEffect,
                options = BackgroundEffect.entries.map { effect ->
                    SettingsDropdownOption(
                        value = effect,
                        label = effect.label,
                        testTag = "background_effect_${effect.name.lowercase()}"
                    )
                },
                onSelect = onSelectBackgroundEffect,
                subtitle = "Adds ambient seasonal motion behind the player",
                leadingIcon = MikaIcons.Star,
                rowTestTag = "background_effect_row",
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            )
            if (showStudioLinks) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPlayerBackground)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("settings_player_bg_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(MikaIcons.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Player background", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${settings.playerBackgroundMode.label} · ${if (settings.playerBackgroundAnimated) "Animated" else "Static"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(MikaIcons.ArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenWidgetSettings)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("settings_widget_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(MikaIcons.HomeLinear, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Home Screen Widget", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Customize theme, layout, buttons & live preview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(MikaIcons.ArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun PlayerEffectsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MikaSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
