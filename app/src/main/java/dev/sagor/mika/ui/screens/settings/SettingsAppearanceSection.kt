package dev.sagor.mika.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.components.MikaSeekBar
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.CompactSlimSlider
import dev.sagor.mika.ui.screens.SettingsCollapsibleGroupCard
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.theme.resolveMikaFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    onPickCustomAppIcon: () -> Unit,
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
    onSetSeekBarStyle: (SeekBarStyle) -> Unit,
    onSetShowActualArtworkInLists: (Boolean) -> Unit,
    onSetShowLikeButtonInList: (Boolean) -> Unit,
    onSetShowActualArtworkRatio: (Boolean) -> Unit,
    onSetShowHomeGreeting: (Boolean) -> Unit,
    onResetHomeSectionLayout: () -> Unit,
    onToggleHomeSectionHidden: (HomeSectionId) -> Unit,
    onMoveHomeSection: (HomeSectionId, Int) -> Unit,
    onSetShowStatisticsFeature: (Boolean) -> Unit,
    onOpenListeningAnalytics: () -> Unit,
    onResetStatsSectionLayout: () -> Unit,
    onToggleStatsSectionHidden: (StatsSectionId) -> Unit,
    onMoveStatsSection: (StatsSectionId, Int) -> Unit
) {
    item {
        SettingsSectionCard(
            title = "Launcher App Icon",
            highlighted = activeHighlightKey == "launcher_icon"
        ) {
            Text(
                text = "Choose an app icon preset or import a custom image from storage.",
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
                        AppIconPreset.BOY -> R.drawable.ic_app_preset_boy
                        AppIconPreset.GIRL -> R.drawable.ic_app_preset_girl
                        AppIconPreset.BLACK -> R.drawable.ic_app_preset_black
                        AppIconPreset.BLUE -> R.drawable.ic_app_preset_blue
                        AppIconPreset.MI -> R.drawable.ic_app_preset_mi
                        AppIconPreset.HEADPHONE_M -> R.drawable.ic_app_preset_headphone
                        AppIconPreset.CUSTOM -> R.drawable.ic_app_preset_boy
                    }
                    Surface(
                        onClick = {
                            if (preset == AppIconPreset.CUSTOM) {
                                onPickCustomAppIcon()
                            } else {
                                onSetAppIconPreset(preset)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                val customBitmap by produceState<ImageBitmap?>(
                                    initialValue = null,
                                    key1 = preset,
                                    key2 = settings.customAppIconPath
                                ) {
                                    value = if (preset == AppIconPreset.CUSTOM && settings.customAppIconPath.isNotBlank()) {
                                        withContext(Dispatchers.IO) {
                                            decodeSampledIconBitmap(settings.customAppIconPath, 192)
                                        }
                                    } else {
                                        null
                                    }
                                }
                                val loadedCustomBitmap = customBitmap
                                if (preset == AppIconPreset.CUSTOM && loadedCustomBitmap == null) {
                                    Icon(
                                        imageVector = MikaIcons.AddCircle,
                                        contentDescription = "Pick custom app icon",
                                        tint = accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                } else if (loadedCustomBitmap != null) {
                                    Image(
                                        bitmap = loadedCustomBitmap,
                                        contentDescription = preset.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = previewRes),
                                        contentDescription = preset.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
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
            if (settings.customAppIconPath.isNotBlank()) {
                Text(
                    text = "Custom icon ready · Tap 'From Storage' to change",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Typography, Sizing & Corners",
            highlighted = activeHighlightKey == "typography_sizing"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "General App Font",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = settings.generalFont.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(MikaFontOption.entries, key = { "gen_${it.name}" }) { fontOpt ->
                    val selected = settings.generalFont == fontOpt
                    val fontFam = remember(fontOpt) { resolveMikaFontFamily(fontOpt) }
                    Surface(
                        onClick = { onSetGeneralFont(fontOpt) },
                        shape = RoundedCornerShape(14.dp),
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App Heading Font",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = settings.headingFont.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(MikaFontOption.entries, key = { "head_${it.name}" }) { fontOpt ->
                    val selected = settings.headingFont == fontOpt
                    val fontFam = remember(fontOpt) { resolveMikaFontFamily(fontOpt) }
                    Surface(
                        onClick = { onSetHeadingFont(fontOpt) },
                        shape = RoundedCornerShape(14.dp),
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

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
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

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
                    Icon(
                        MikaIcons.MagicPen,
                        null,
                        tint = accent,
                        modifier = Modifier.size(mikaScaledIcon(20.dp))
                    )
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
            val iconPresets = listOf(
                "Compact" to 0.85f,
                "Default" to 0.95f,
                "Normal" to 1.00f,
                "Large" to 1.15f,
                "XL" to 1.25f
            )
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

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

    item {
        SettingsSectionCard(
            title = "Library Tab Style",
            highlighted = activeHighlightKey == "library_tab_style"
        ) {
            Text(
                text = "Pick how top Library tabs look and feel across the main screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryTabStyle.entries.forEach { style ->
                    val selected = settings.libraryTabStyle == style
                    Surface(
                        onClick = { onSetLibraryTabStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_tab_style_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LibraryTabStyleMiniPreview(style = style, accent = accent)
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Now Playing Highlight Style",
            highlighted = activeHighlightKey == "playing_highlight_style"
        ) {
            Text(
                text = "Customize how the active song stands out in song lists and queue.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayingTrackHighlightStyle.entries.forEach { style ->
                    val selected = settings.playingTrackHighlightStyle == style
                    Surface(
                        onClick = { onSetPlayingTrackHighlightStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playing_highlight_style_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            PlayingHighlightMiniPreview(style = style, accent = accent)
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Song Tile Style",
            highlighted = activeHighlightKey == "song_tile_style"
        ) {
            Text(
                text = "Choose how track tiles look across Library, Albums, Artists, Playlists & Folders.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SongTileStyle.entries.forEach { style ->
                    val selected = settings.songTileStyle == style
                    Surface(
                        onClick = { onSetSongTileStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("song_tile_style_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SongTileMiniPreview(style = style, accent = accent)
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Playback Control Icons",
            highlighted = activeHighlightKey == "playback_icons"
        ) {
            Text(
                text = "Pick the previous, play & next button icon style used across the player.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaybackIconStyle.entries.forEach { style ->
                    val selected = settings.playbackIconStyle == style
                    val preview = MikaIcons.transportIcons(style)
                    Surface(
                        onClick = { onSetPlaybackIconStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playback_icon_style_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(preview.previous, "Previous icon", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                            Icon(preview.play, "Play icon", tint = if (selected) accent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
                            Icon(preview.next, "Next icon", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Seek Bar Styles",
            highlighted = activeHighlightKey == "seek_bar_style"
        ) {
            Text(
                text = "Choose how the playback progress seek bar looks and animates in Full Player.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SeekBarStyle.entries.forEach { style ->
                    val selected = settings.seekBarStyle == style
                    Surface(
                        onClick = { onSetSeekBarStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            accent.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seek_bar_style_${style.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = MikaIcons.Check,
                                        contentDescription = "Selected",
                                        tint = accent,
                                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                                    )
                                }
                            }
                            MikaSeekBar(
                                value = previewProgress,
                                onValueChange = {
                                    previewProgress = it
                                    onSetSeekBarStyle(style)
                                },
                                seekBarStyle = style,
                                isPlaying = selected,
                                accentColor = accent,
                                secondaryColor = mikaColors.accentSecondary,
                                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                                thumbCenterColor = MaterialTheme.colorScheme.surface,
                                trackHeight = 6.dp,
                                thumbRadius = 7.dp,
                                touchHeight = 32.dp,
                                trackWaveform = previewWaveform,
                                liveWaveformHistory = previewWaveform
                            )
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Track List Display Options",
            highlighted = activeHighlightKey == "list_display"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Display Actual Artwork in Lists",
                subtitle = "Show embedded track covers instead of album-grouped artwork",
                checked = settings.showActualArtworkInLists,
                onCheckedChange = onSetShowActualArtworkInLists,
                modifier = Modifier.testTag("show_actual_artwork_lists_switch")
            )
            SettingsSwitchRowWithSubtitle(
                title = "Show Like Button in Music Lists",
                subtitle = "Quickly favorite tracks directly from song rows",
                checked = settings.showLikeButtonInList,
                onCheckedChange = onSetShowLikeButtonInList,
                modifier = Modifier.testTag("show_like_button_switch")
            )
            SettingsSwitchRowWithSubtitle(
                title = "Show Actual Artwork Proportions",
                subtitle = "Preserve natural cover aspect ratio instead of forcing square",
                checked = settings.showActualArtworkRatio,
                onCheckedChange = onSetShowActualArtworkRatio,
                modifier = Modifier.testTag("actual_artwork_ratio_switch")
            )
        }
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
            SettingsSwitchRowWithSubtitle(
                title = "Show Time-Based Greeting",
                subtitle = "Display Morning, Afternoon, Evening & Night greeting on Home",
                checked = settings.showHomeGreeting,
                onCheckedChange = onSetShowHomeGreeting,
                modifier = Modifier.testTag("setting_home_greeting_switch")
            )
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
                    ) {
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }
            ) {
                orderedHome.forEachIndexed { idx, section ->
                    val isVisible = section !in settings.hiddenHomeSections
                    val isLastVisible = isVisible && visibleHomeCount <= 1
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = if (isVisible) 0.50f else 0.24f
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_home_section_${section.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLastVisible) {
                                    onToggleHomeSectionHidden(section)
                                }
                                .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isVisible,
                                enabled = !isLastVisible,
                                onCheckedChange = {
                                    if (!isLastVisible) onToggleHomeSectionHidden(section)
                                }
                            )
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onMoveHomeSection(section, -1) },
                                enabled = idx > 0,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowUp,
                                    contentDescription = "Move ${section.label} up",
                                    tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveHomeSection(section, 1) },
                                enabled = idx < orderedHome.lastIndex,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowDown,
                                    contentDescription = "Move ${section.label} down",
                                    tint = if (idx < orderedHome.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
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
            highlighted = activeHighlightKey == "statistics_layout"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Show Statistics in App Header",
                subtitle = "Add a Statistics shortcut button to the Home and Library top bars",
                checked = settings.showStatisticsFeature,
                onCheckedChange = onSetShowStatisticsFeature,
                modifier = Modifier.testTag("setting_show_statistics_switch")
            )
            SettingsActionRow(
                icon = MikaIcons.PresentionChart,
                title = "Open Listening Analytics",
                subtitle = "Dedicated 7-day insights, codec breakdown & leaderboards",
                onClick = onOpenListeningAnalytics
            )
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
                    ) {
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }
            ) {
                orderedStats.forEachIndexed { idx, section ->
                    val isVisible = section !in settings.hiddenStatsSections
                    val isLastVisible = isVisible && visibleStatsCount <= 1
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = if (isVisible) 0.50f else 0.24f
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_stats_section_${section.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLastVisible) {
                                    onToggleStatsSectionHidden(section)
                                }
                                .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isVisible,
                                enabled = !isLastVisible,
                                onCheckedChange = {
                                    if (!isLastVisible) onToggleStatsSectionHidden(section)
                                }
                            )
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onMoveStatsSection(section, -1) },
                                enabled = idx > 0,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowUp,
                                    contentDescription = "Move ${section.label} up",
                                    tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveStatsSection(section, 1) },
                                enabled = idx < orderedStats.lastIndex,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowDown,
                                    contentDescription = "Move ${section.label} down",
                                    tint = if (idx < orderedStats.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
