package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.LibraryFabAction
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaReorderableColumn
import dev.sagor.mika.ui.components.MikaSwitch
import dev.sagor.mika.ui.components.SubpageHeaderStyleDialog
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.CompactSlimSlider
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsCollapsibleGroupCard
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.theme.resolveMikaFontFamily
import kotlin.math.abs

private data class FontScalePreset(
    val label: String,
    val scale: Float
)

private val fontScalePresets = listOf(
    FontScalePreset("Compact", 0.90f),
    FontScalePreset("Default", 0.95f),
    FontScalePreset("Normal", 1.00f),
    FontScalePreset("Large", 1.12f),
    FontScalePreset("Extra Large", 1.22f)
)

internal fun LazyListScope.settingsAppearanceCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    onSetAppIconPreset: (AppIconPreset) -> Unit,
    onSetGeneralFont: (MikaFontOption) -> Unit,
    onSetHeadingFont: (MikaFontOption) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onSetAppIconScale: (Float) -> Unit,
    onSetCornerRadiusDp: (Int) -> Unit,
    onSetLibraryTabStyle: (LibraryTabStyle) -> Unit,
    onSetPlayingTrackHighlightStyle: (PlayingTrackHighlightStyle) -> Unit,
    onSetSongTileStyle: (SongTileStyle) -> Unit,
    onSetPlaybackIconStyle: (PlaybackIconStyle) -> Unit,
    onSetShowActualArtworkInLists: (Boolean) -> Unit,
    onSetShowLikeButtonInList: (Boolean) -> Unit,
    onSetShowActualArtworkRatio: (Boolean) -> Unit,
    onSetShowHomeGreeting: (Boolean) -> Unit,
    onResetHomeSectionLayout: () -> Unit,
    onToggleHomeSectionHidden: (HomeSectionId) -> Unit,
    onMoveHomeSection: (HomeSectionId, Int) -> Unit,
    onReorderHomeSections: (List<HomeSectionId>) -> Unit = {},
    onSetShowStatisticsFeature: (Boolean) -> Unit,
    onResetStatsSectionLayout: () -> Unit,
    onToggleStatsSectionHidden: (StatsSectionId) -> Unit,
    onMoveStatsSection: (StatsSectionId, Int) -> Unit,
    onReorderStatsSections: (List<StatsSectionId>) -> Unit = {},
    onSetSubpageHeaderStyles: (
        SubpageHeaderStyle?,
        SubpageHeaderStyle?,
        SubpageHeaderStyle?,
        SubpageHeaderStyle?
    ) -> Unit = { _, _, _, _ -> },
    onSetForceSquaredTrackThumbnail: (Boolean) -> Unit = {},
    onSetTrackThumbnailSizeDp: (Int) -> Unit = {},
    onSetTrackTileHeightDp: (Int) -> Unit = {},
    onSetTrackSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit = { _, _ -> },
    onSetListArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit = { _, _, _, _ -> },
    onSetPartyModeEnabled: (Boolean) -> Unit = {},
    onSetPartyModeEdgeColorsSwitching: (Boolean) -> Unit = {},
    onSetPartyModePulseEnabled: (Boolean) -> Unit = {},
    onSetPartyModeColorPreset: (dev.sagor.mika.model.PartyModeColorPreset) -> Unit = {},
    onSetPartyModeThicknessDp: (Float) -> Unit = {},
    onSetPartyModeRotationEnabled: (Boolean) -> Unit = {},
    onSetPartyModeRotationSpeed: (Float) -> Unit = {},
    onSetFloatingMiniPlayerEnabled: (Boolean) -> Unit = {},
    onSetResumeUiEnabled: (Boolean) -> Unit = {},
    onSetLibraryFabAction: (LibraryFabAction) -> Unit = {}
) {
    item {
        SettingsSectionCard(
            title = "Launcher App Icon",
            highlighted = activeHighlightKey == "launcher_icon"
        ) {
            Text(
                text = "Choose a built-in app icon preset for your home screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AppIconPreset.entries, key = { it.name }) { preset ->
                    val selected = settings.appIconPreset == preset
                    val previewRes = when (preset) {
                        AppIconPreset.DEFAULT -> R.drawable.ic_app_preset_default
                        AppIconPreset.BOY -> R.drawable.ic_app_preset_boy
                        AppIconPreset.GIRL -> R.drawable.ic_app_preset_girl
                        AppIconPreset.BLACK -> R.drawable.ic_app_preset_black
                        AppIconPreset.MI -> R.drawable.ic_app_preset_mi
                        AppIconPreset.HEADPHONE_M -> R.drawable.ic_app_preset_headphone
                    }
                    Surface(
                        onClick = { onSetAppIconPreset(preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .width(102.dp)
                            .testTag("app_icon_preset_${preset.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = previewRes),
                                    contentDescription = preset.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Typography, Sizing & Corners",
            highlighted = activeHighlightKey == "typography_sizing"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "general_font") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("General App Font", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = settings.generalFont.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(MikaFontOption.entries, key = { "gen_${it.name}" }) { fontOpt ->
                            val selected = settings.generalFont == fontOpt
                            val fontFam = remember(fontOpt) { resolveMikaFontFamily(fontOpt) }
                            Surface(
                                onClick = { onSetGeneralFont(fontOpt) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .width(126.dp)
                                    .testTag("general_font_${fontOpt.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Aa Bb · Mika",
                                        fontFamily = fontFam,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = fontOpt.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "heading_font") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("App Heading Font", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = settings.headingFont.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(MikaFontOption.entries, key = { "head_${it.name}" }) { fontOpt ->
                            val selected = settings.headingFont == fontOpt
                            val fontFam = remember(fontOpt) { resolveMikaFontFamily(fontOpt) }
                            Surface(
                                onClick = { onSetHeadingFont(fontOpt) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .width(126.dp)
                                    .testTag("heading_font_${fontOpt.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Mika Player",
                                        fontFamily = fontFam,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = fontOpt.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "font_scale") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(MikaIcons.Lyrics, null, tint = accent, modifier = Modifier.size(mikaScaledIcon(20.dp)))
                            Text("Font Size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${(settings.fontScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        items(fontScalePresets, key = { it.label }) { preset ->
                            val selected = abs(settings.fontScale - preset.scale) < 0.03f
                            FilterChip(
                                selected = selected,
                                onClick = { onSetFontScale(preset.scale) },
                                label = { Text(preset.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("font_scale_${preset.label.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                    CompactSlimSlider(
                        value = settings.fontScale,
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw * 20f) / 20f
                            onSetFontScale(snapped.coerceIn(0.85f, 1.30f))
                        },
                        valueRange = 0.85f..1.30f,
                        accentColor = accent,
                        modifier = Modifier.testTag("font_scale_slider")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "app_icon_scale") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(MikaIcons.MagicPen, null, tint = accent, modifier = Modifier.size(mikaScaledIcon(20.dp)))
                            Text(
                                text = "App Icon Size",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${(settings.appIconScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val iconPresets = listOf("Compact" to 0.85f, "Default" to 0.95f, "Normal" to 1.00f, "Large" to 1.15f, "XL" to 1.25f)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(iconPresets, key = { it.first }) { (label, scaleVal) ->
                            val selected = abs(settings.appIconScale - scaleVal) < 0.03f
                            FilterChip(
                                selected = selected,
                                onClick = { onSetAppIconScale(scaleVal) },
                                label = { Text(label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("icon_scale_${label.lowercase()}")
                            )
                        }
                    }
                    CompactSlimSlider(
                        value = settings.appIconScale,
                        onValueChange = { raw ->
                            val snapped = kotlin.math.round(raw * 20f) / 20f
                            onSetAppIconScale(snapped.coerceIn(0.80f, 1.30f))
                        },
                        valueRange = 0.80f..1.30f,
                        accentColor = accent,
                        modifier = Modifier.testTag("app_icon_scale_slider")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "corner_radius") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Corner Border Radius", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${settings.cornerRadiusDp}dp",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                    val radiusPresets = listOf("Sharp" to 6, "Soft" to 12, "Rounded" to 16, "Pill" to 24)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(radiusPresets, key = { it.first }) { (label, dpVal) ->
                            FilterChip(
                                selected = abs(settings.cornerRadiusDp - dpVal) <= 1,
                                onClick = { onSetCornerRadiusDp(dpVal) },
                                label = { Text("$label (${dpVal}dp)", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("corner_radius_${label.lowercase()}")
                            )
                        }
                    }
                    CompactSlimSlider(
                        value = settings.cornerRadiusDp.toFloat(),
                        onValueChange = { onSetCornerRadiusDp(it.toInt().coerceIn(4, 28)) },
                        valueRange = 4f..28f,
                        accentColor = accent,
                        modifier = Modifier.testTag("corner_radius_slider")
                    )
                }
            }
        }
    }

    appearanceStyleCardItems(
        settings = settings,
        accent = accent,
        activeHighlightKey = activeHighlightKey,
        onSetLibraryTabStyle = onSetLibraryTabStyle,
        onSetPlayingTrackHighlightStyle = onSetPlayingTrackHighlightStyle,
        onSetSongTileStyle = onSetSongTileStyle,
        onSetPlaybackIconStyle = onSetPlaybackIconStyle
    )

    item {
        SettingsSectionCard(
            title = "Track List Display Options",
            highlighted = activeHighlightKey == "list_display"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "show_actual_artwork_lists") {
                SettingsSwitchRowWithSubtitle(
                    title = "Display Actual Artwork in Lists",
                    subtitle = "Show embedded track covers instead of album-grouped artwork",
                    checked = settings.showActualArtworkInLists,
                    onCheckedChange = onSetShowActualArtworkInLists,
                    modifier = Modifier.testTag("show_actual_artwork_lists_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "show_like_button_list") {
                SettingsSwitchRowWithSubtitle(
                    title = "Show Like Button in Music Lists",
                    subtitle = "Quickly favorite tracks directly from song rows",
                    checked = settings.showLikeButtonInList,
                    onCheckedChange = onSetShowLikeButtonInList,
                    modifier = Modifier.testTag("show_like_button_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "actual_artwork_ratio") {
                SettingsSwitchRowWithSubtitle(
                    title = "Show Actual Artwork Proportions",
                    subtitle = "Preserve natural cover aspect ratio instead of forcing square",
                    checked = settings.showActualArtworkRatio,
                    onCheckedChange = onSetShowActualArtworkRatio,
                    modifier = Modifier.testTag("actual_artwork_ratio_switch")
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            var showHeaderStyleDialog by remember { mutableStateOf(false) }
            if (showHeaderStyleDialog) {
                SubpageHeaderStyleDialog(
                    albumStyle = settings.albumHeaderStyle,
                    artistStyle = settings.artistHeaderStyle,
                    genreStyle = settings.genreHeaderStyle,
                    playlistStyle = settings.playlistHeaderStyle,
                    onSelect = onSetSubpageHeaderStyles,
                    onDismiss = { showHeaderStyleDialog = false }
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "app_subpage_header_style") {
                SettingsActionRow(
                    icon = MikaIcons.ArtworkImage,
                    title = "Subpage Header Style",
                    subtitle = "${settings.albumHeaderStyle.label} · ${settings.artistHeaderStyle.label} · ${settings.genreHeaderStyle.label} · ${settings.playlistHeaderStyle.label}",
                    onClick = { showHeaderStyleDialog = true },
                    modifier = Modifier.testTag("subpage_header_style_row")
                )
            }
        }
    }

    item(key = "track_tile_customization") {
        TrackTileCustomizationCard(
            settings = settings,
            accent = accent,
            highlighted = activeHighlightKey == "track_tile_customization" ||
                activeHighlightKey == "app_track_tile_customization",
            activeHighlightKey = activeHighlightKey,
            pendingExpandGroupKey = pendingExpandGroupKey,
            onConsumedExpandKey = onConsumedExpandKey,
            onSetForceSquaredTrackThumbnail = onSetForceSquaredTrackThumbnail,
            onSetTrackThumbnailSizeDp = onSetTrackThumbnailSizeDp,
            onSetTrackTileHeightDp = onSetTrackTileHeightDp,
            onSetTrackSwipeActions = onSetTrackSwipeActions,
            onSetListArtworkGestures = onSetListArtworkGestures
        )
    }

    item {
        val orderedHome = remember(settings.homeSectionOrder) {
            (settings.homeSectionOrder + HomeSectionId.entries).distinct()
        }
        val visibleHomeCount = orderedHome.count { it !in settings.hiddenHomeSections }
        SettingsSectionCard(
            title = "Home Screen Layout",
            highlighted = activeHighlightKey == "home_customization"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "show_home_greeting") {
                SettingsSwitchRowWithSubtitle(
                    title = "Show Time-Based Greeting",
                    subtitle = "Display Morning, Afternoon, Evening & Night greeting on Home",
                    checked = settings.showHomeGreeting,
                    onCheckedChange = onSetShowHomeGreeting,
                    modifier = Modifier.testTag("setting_home_greeting_switch")
                )
            }
            SettingsHighlightableRow(
                highlighted = activeHighlightKey == "home_sections_reorder" || activeHighlightKey == "home_sections"
            ) {
                SettingsCollapsibleGroupCard(
                    title = "Home Sections",
                    subtitle = "Show, hide, or reorder Home sections",
                    badgeText = "$visibleHomeCount / ${orderedHome.size}",
                    groupKey = "home_sections",
                    pendingExpandGroupKey = pendingExpandGroupKey,
                    onConsumedExpandKey = onConsumedExpandKey,
                    defaultExpanded = false,
                    testTag = "home_sections_collapsible_header",
                    headerAction = {
                        TextButton(
                            onClick = onResetHomeSectionLayout,
                            modifier = Modifier.testTag("reset_home_layout_button")
                        ) { Text("Reset", fontWeight = FontWeight.Bold) }
                    }
                ) {
                    MikaReorderableColumn(
                        items = orderedHome,
                        keySelector = { it.name },
                        accent = accent,
                        spacing = 6.dp,
                        allowLongPressDrag = true,
                        rowShape = RoundedCornerShape(12.dp),
                        onReorder = { ordered ->
                            onReorderHomeSections(ordered)
                        },
                        rowContainerColor = { section, isDragging ->
                            val isVisible = section !in settings.hiddenHomeSections
                            when {
                                isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                isVisible -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
                            }
                        },
                        rowModifier = { section, _ ->
                            Modifier.testTag("setting_home_section_${section.name.lowercase()}")
                        }
                    ) { section, _, isDragging, handleModifier ->
                        val isVisible = section !in settings.hiddenHomeSections
                        val isLastVisible = isVisible && visibleHomeCount <= 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLastVisible) { onToggleHomeSectionHidden(section) }
                                .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isVisible,
                                enabled = !isLastVisible,
                                onCheckedChange = { if (!isLastVisible) onToggleHomeSectionHidden(section) }
                            )
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .then(handleModifier)
                                    .testTag("home_section_drag_${section.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.DragHandle,
                                    contentDescription = "Drag to reorder ${section.label}",
                                    tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    item {
        val orderedStats = remember(settings.statsSectionOrder) {
            (settings.statsSectionOrder + StatsSectionId.entries).distinct()
        }
        val visibleStatsCount = orderedStats.count { it !in settings.hiddenStatsSections }
        SettingsSectionCard(
            title = "Statistics Layout",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "show_statistics_header") {
                SettingsSwitchRowWithSubtitle(
                    title = "Show Statistics in App Header",
                    subtitle = "Add a Statistics shortcut button to the Home and Library top bars",
                    checked = settings.showStatisticsFeature,
                    onCheckedChange = onSetShowStatisticsFeature,
                    modifier = Modifier.testTag("setting_show_statistics_switch")
                )
            }
            SettingsHighlightableRow(
                highlighted = activeHighlightKey == "statistics_layout" || activeHighlightKey == "stats_sections"
            ) {
                SettingsCollapsibleGroupCard(
                    title = "Statistics Cards",
                    subtitle = "Show, hide, or reorder Statistics cards",
                    badgeText = "$visibleStatsCount / ${orderedStats.size}",
                    groupKey = "stats_sections",
                    pendingExpandGroupKey = pendingExpandGroupKey,
                    onConsumedExpandKey = onConsumedExpandKey,
                    defaultExpanded = false,
                    testTag = "stats_sections_collapsible_header",
                    headerAction = {
                        TextButton(
                            onClick = onResetStatsSectionLayout,
                            modifier = Modifier.testTag("reset_stats_layout_button")
                        ) { Text("Reset", fontWeight = FontWeight.Bold) }
                    }
                ) {
                    dev.sagor.mika.ui.components.StatsSectionReorderList(
                        orderedSections = orderedStats,
                        hiddenSections = settings.hiddenStatsSections,
                        accent = accent,
                        useCheckboxVisibilityToggle = true,
                        rowTestTagPrefix = "setting_stats_section_",
                        onToggleSectionHidden = onToggleStatsSectionHidden,
                        onReorderSections = onReorderStatsSections
                    )
                }
            }
        }
    }

    item(key = "party_mode_and_resume_ui") {
        SettingsSectionCard(
            title = "Party Mode & Resume button",
            highlighted = activeHighlightKey == "party_mode" ||
                activeHighlightKey == "party_mode_edge_colors" ||
                activeHighlightKey == "resume_ui"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "party_mode") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetPartyModeEnabled(!settings.partyModeEnabled) }
                        .padding(vertical = 4.dp)
                        .testTag("setting_party_mode_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PartyModeEdgeIcon(
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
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
            }

            // Nested child rows properly stacked inside a Column (fixes Box overlap bug)
            val edgeSwitchingEnabled = settings.partyModeEnabled
            SettingsHighlightableRow(highlighted = activeHighlightKey == "party_mode_edge_colors") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 13.dp)
                        .alpha(if (edgeSwitchingEnabled) 1f else 0.45f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = edgeSwitchingEnabled) {
                                onSetPartyModeEdgeColorsSwitching(!settings.partyModeEdgeColorsSwitching)
                            }
                            .padding(vertical = 4.dp)
                            .testTag("setting_party_edge_colors_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
                        )
                        Box(modifier = Modifier.width(18.dp))
                        EdgeColorTriadIcon(
                            tint = if (edgeSwitchingEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Box(modifier = Modifier.width(14.dp))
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
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = edgeSwitchingEnabled) {
                                onSetPartyModePulseEnabled(!settings.partyModePulseEnabled)
                            }
                            .padding(start = 18.dp, top = 4.dp, bottom = 4.dp)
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

                    var partyColorMenuOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = edgeSwitchingEnabled) { partyColorMenuOpen = true }
                            .padding(start = 18.dp, top = 4.dp, bottom = 4.dp)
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
                        androidx.compose.foundation.layout.Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val swatchColors = dev.sagor.mika.ui.components.resolvePartyPresetColors(
                                    preset = settings.partyModeColorPreset,
                                    primary = accent,
                                    secondary = MaterialTheme.colorScheme.secondary
                                )
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(swatchColors.first())
                                )
                                Text(
                                    text = settings.partyModeColorPreset.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent
                                )
                            }
                            androidx.compose.material3.DropdownMenu(
                                expanded = partyColorMenuOpen,
                                onDismissRequest = { partyColorMenuOpen = false }
                            ) {
                                dev.sagor.mika.model.PartyModeColorPreset.entries.forEach { preset ->
                                    val presetSwatch = dev.sagor.mika.ui.components.resolvePartyPresetColors(
                                        preset = preset,
                                        primary = accent,
                                        secondary = MaterialTheme.colorScheme.secondary
                                    ).first()
                                    androidx.compose.material3.DropdownMenuItem(
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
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

                    // Color Thickness slider
                    var localThickness by androidx.compose.runtime.remember(settings.partyModeThicknessDp) {
                        androidx.compose.runtime.mutableFloatStateOf(settings.partyModeThicknessDp)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("setting_party_thickness_row"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Edge Glow Thickness",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format(java.util.Locale.US, "%.1f dp", localThickness),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        CompactSlimSlider(
                            value = localThickness,
                            valueRange = 1.5f..10.0f,
                            accentColor = accent,
                            onValueChange = { next ->
                                if (edgeSwitchingEnabled) {
                                    localThickness = next
                                    onSetPartyModeThicknessDp(next)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setting_party_thickness_slider")
                        )
                    }

                    // Rotation On/Off toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = edgeSwitchingEnabled) {
                                onSetPartyModeRotationEnabled(!settings.partyModeRotationEnabled)
                            }
                            .padding(start = 18.dp, top = 4.dp, bottom = 4.dp)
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

                    // Rotation Speed slider (always adjustable independent of toggle)
                    var localRotSpeed by androidx.compose.runtime.remember(settings.partyModeRotationSpeed) {
                        androidx.compose.runtime.mutableFloatStateOf(settings.partyModeRotationSpeed)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, top = 2.dp, bottom = 4.dp)
                            .testTag("setting_party_rotation_speed_row"),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rotation Speed",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format(java.util.Locale.US, "%.2fx", localRotSpeed),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                        CompactSlimSlider(
                            value = localRotSpeed,
                            valueRange = 0.25f..3.0f,
                            accentColor = accent,
                            onValueChange = { next ->
                                if (edgeSwitchingEnabled) {
                                    localRotSpeed = next
                                    onSetPartyModeRotationSpeed(next)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setting_party_rotation_speed_slider")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "floating_mini_player") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetFloatingMiniPlayerEnabled(!settings.floatingMiniPlayerEnabled) }
                        .padding(vertical = 4.dp)
                        .testTag("setting_floating_mini_player_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.MusicPlay,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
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
                            text = "Draggable chat-head pill that auto-docks to screen edge after 3s",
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "resume_ui") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetResumeUiEnabled(!settings.resumeUiEnabled) }
                        .padding(vertical = 4.dp)
                        .testTag("setting_resume_ui_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ResumeBrokenPlayIcon(
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Resume button",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "shows the resume button & highlights the last played item in pages like albums & playlists",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MikaSwitch(
                        checked = settings.resumeUiEnabled,
                        onCheckedChange = onSetResumeUiEnabled,
                        modifier = Modifier.testTag("setting_resume_ui_switch")
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(
                highlighted = activeHighlightKey == "library_fab_action" || activeHighlightKey == "floating_action_button"
            ) {
                SettingsDropdownRow(
                    title = "Floating Action Button",
                    leadingIcon = MikaIcons.AddCircle,
                    selectedValue = settings.libraryFabAction,
                    options = LibraryFabAction.entries.map { action ->
                        val icon = when (action) {
                            LibraryFabAction.NONE -> MikaIcons.Remove
                            LibraryFabAction.PLAY -> MikaIcons.PlayLinear
                            LibraryFabAction.SHUFFLE -> MikaIcons.Shuffle
                            LibraryFabAction.PLAY_NEXT -> MikaIcons.PlayNext
                            LibraryFabAction.PLAY_LAST -> MikaIcons.PlayLast
                            LibraryFabAction.SEARCH -> MikaIcons.Search
                        }
                        SettingsDropdownOption(
                            value = action,
                            label = action.label,
                            icon = icon,
                            testTag = "library_fab_option_${action.name.lowercase()}"
                        )
                    },
                    onSelect = onSetLibraryFabAction,
                    rowTestTag = "library_fab_action_dropdown",
                    popupTestTag = "library_fab_action_popup"
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun PartyModeEdgeIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = 2.5.dp.toPx()
        val rectW = size.width - inset * 2
        val rectH = size.height - inset * 2
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = stroke
        )
        drawCircle(
            color = tint.copy(alpha = 0.85f),
            radius = 2.6.dp.toPx(),
            center = Offset(size.width * 0.5f, size.height * 0.5f)
        )
        drawLine(
            color = tint,
            start = Offset(inset + 3.dp.toPx(), inset + 4.dp.toPx()),
            end = Offset(inset + 7.dp.toPx(), inset + 4.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(size.width - inset - 7.dp.toPx(), size.height - inset - 4.dp.toPx()),
            end = Offset(size.width - inset - 3.dp.toPx(), size.height - inset - 4.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@androidx.compose.runtime.Composable
private fun EdgeColorTriadIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = 4.2.dp.toPx()
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(color = tint, radius = r, center = Offset(size.width * 0.5f, size.height * 0.30f), style = stroke)
        drawCircle(color = tint, radius = r, center = Offset(size.width * 0.31f, size.height * 0.67f), style = stroke)
        drawCircle(color = tint, radius = r, center = Offset(size.width * 0.69f, size.height * 0.67f), style = stroke)
    }
}

@androidx.compose.runtime.Composable
private fun ResumeBrokenPlayIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val radius = (minOf(size.width, size.height) / 2f) - 2.5.dp.toPx()
        val topLeft = Offset((size.width - radius * 2f) / 2f, (size.height - radius * 2f) / 2f)
        val arcSize = Size(radius * 2f, radius * 2f)
        // Outer dashed / broken circle inspired by screenshot
        drawArc(color = tint, startAngle = -75f, sweepAngle = 210f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        drawArc(color = tint, startAngle = 155f, sweepAngle = 36f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        drawArc(color = tint, startAngle = 212f, sweepAngle = 36f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        // Play triangle
        val cx = size.width * 0.52f
        val cy = size.height * 0.50f
        val path = Path().apply {
            moveTo(cx - 3.6.dp.toPx(), cy - 5.dp.toPx())
            lineTo(cx + 5.dp.toPx(), cy)
            lineTo(cx - 3.6.dp.toPx(), cy + 5.dp.toPx())
            close()
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

