package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.CompactSlimSlider
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRow
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.formatSizeFilterLabel
import dev.sagor.mika.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.settingsLibraryCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    isScanning: Boolean,
    songCount: Int,
    duplicateGroups: List<MusicRepository.DuplicateTrackGroup>,
    isScanningDuplicates: Boolean,
    onSetAutoScanOnStartup: (Boolean) -> Unit,
    onSetAutoScan: (Boolean?, Boolean?) -> Unit,
    onSetObeyNoMedia: (Boolean) -> Unit,
    onSetGroupArtworkByAlbum: (Boolean) -> Unit,
    onSetFoldersHierarchy: (Boolean, Boolean) -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenExcludedFolders: () -> Unit,
    onUpdateExtensionBlacklist: (Set<String>) -> Unit,
    onSetMinDurationSec: (Int) -> Unit,
    onSetMinFileSizeKb: (Int) -> Unit,
    onSetShowLyricsBadges: (Boolean) -> Unit,
    onScanDuplicates: () -> Unit,
    onDeleteDuplicateSong: (Song, Boolean) -> Unit,
    hiddenCount: Int = 0,
    onOpenHiddenSongs: () -> Unit = {}
) {
    item {
        SettingsSectionCard(
            title = "Auto-Scan & Folders",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_scan_startup") {
                SettingsSwitchRowWithSubtitle(
                    title = "Auto-Scan on Startup",
                    subtitle = "Automatically refresh library when app launches",
                    checked = settings.autoScanOnStartup,
                    onCheckedChange = onSetAutoScanOnStartup,
                    modifier = Modifier.testTag("auto_scan_startup_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_scan_audio") {
                SettingsSwitchRowWithSubtitle(
                    title = "Auto-Scan Device Audio",
                    subtitle = "Automatically scan and update music from storage",
                    checked = settings.autoScanAudio,
                    onCheckedChange = { onSetAutoScan(it, null) },
                    modifier = Modifier.testTag("auto_scan_audio_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "obey_nomedia") {
                SettingsSwitchRowWithSubtitle(
                    title = "Obey .nomedia Files",
                    subtitle = "Skip directories containing a .nomedia marker",
                    checked = settings.obeyNoMedia,
                    onCheckedChange = onSetObeyNoMedia,
                    modifier = Modifier.testTag("obey_nomedia_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "group_artwork_album") {
                SettingsSwitchRowWithSubtitle(
                    title = "Group Artwork by Album",
                    subtitle = "Reuse album cover when individual track art is missing",
                    checked = settings.groupArtworkByAlbum,
                    onCheckedChange = onSetGroupArtworkByAlbum,
                    modifier = Modifier.testTag("group_artwork_album_switch")
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "enable_folders_hierarchy") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSwitchRowWithSubtitle(
                        title = "Enable Folders Hierarchy",
                        subtitle = "Browse audio folders nested by directory tree instead of flat folders",
                        checked = settings.enableFoldersHierarchy,
                        onCheckedChange = { enabled ->
                            onSetFoldersHierarchy(enabled, settings.skipSingleSubfolder)
                        },
                        modifier = Modifier.testTag("enable_folders_hierarchy_switch")
                    )
                    AnimatedVisibility(visible = settings.enableFoldersHierarchy) {
                        SettingsSwitchRowWithSubtitle(
                            title = "Skip folders with a single subfolder",
                            subtitle = "Automatically flatten intermediate folders containing only one subfolder",
                            checked = settings.skipSingleSubfolder,
                            onCheckedChange = { skip ->
                                onSetFoldersHierarchy(settings.enableFoldersHierarchy, skip)
                            },
                            modifier = Modifier.testTag("skip_single_subfolder_switch")
                        )
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Library Indexing & Filters",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "rescan_local_music") {
                SettingsActionRow(
                    icon = MikaIcons.Refresh,
                    title = "Rescan Local Music",
                    subtitle = if (isScanning) "Scanning device audio..." else "$songCount audio files indexed",
                    onClick = { if (!isScanning) onRescanLibrary() }
                )
            }

            SettingsHighlightableRow(highlighted = activeHighlightKey == "excluded_folders") {
                SettingsActionRow(
                    icon = MikaIcons.FolderExclude,
                    title = "Excluded Folders",
                    subtitle = when (settings.excludedFolders.size) {
                        0 -> "All audio folders included · Tap to filter"
                        1 -> "1 folder excluded from indexing"
                        else -> "${settings.excludedFolders.size} folders excluded from indexing"
                    },
                    trailing = {
                        Icon(
                            imageVector = MikaIcons.ArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = onOpenExcludedFolders
                )
            }

            SettingsHighlightableRow(highlighted = activeHighlightKey == "hidden_songs") {
                SettingsActionRow(
                    icon = MikaIcons.EyeSlash,
                    title = "Hidden Songs",
                    subtitle = when (hiddenCount) {
                        0 -> "No hidden items · Tap to manage"
                        1 -> "1 hidden item · Tap to manage"
                        else -> "$hiddenCount hidden items · Tap to manage"
                    },
                    trailing = {
                        Icon(
                            imageVector = MikaIcons.ArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = onOpenHiddenSongs,
                    modifier = Modifier.testTag("library_hidden_songs_row")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            var blacklistInput by remember { mutableStateOf("") }
            var blacklistEnabled by remember { mutableStateOf(settings.extensionBlacklist.isNotEmpty()) }
            val isBlacklistExpanded = blacklistEnabled || settings.extensionBlacklist.isNotEmpty() || activeHighlightKey == "extension_blacklist"
            val suggestedExts = remember { listOf("amr", "3gp", "mid", "wma", "ogg") }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "extension_blacklist") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsSwitchRowWithSubtitle(
                        title = "Extension Blacklist",
                        subtitle = if (settings.extensionBlacklist.isEmpty()) {
                            "Off · Exclude specific audio extensions"
                        } else {
                            "${settings.extensionBlacklist.size} blocked"
                        },
                        checked = isBlacklistExpanded,
                        onCheckedChange = { enabled ->
                            blacklistEnabled = enabled
                            if (!enabled) {
                                blacklistInput = ""
                                if (settings.extensionBlacklist.isNotEmpty()) {
                                    onUpdateExtensionBlacklist(emptySet())
                                }
                            }
                        },
                        modifier = Modifier.testTag("extension_blacklist_toggle")
                    )
                    AnimatedVisibility(visible = isBlacklistExpanded) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (blacklistInput.isEmpty()) {
                                                Text(
                                                    text = "Add ext (e.g. amr, 3gp, mid)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            BasicTextField(
                                                value = blacklistInput,
                                                onValueChange = { blacklistInput = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                cursorBrush = SolidColor(accent),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("extension_blacklist_input")
                                            )
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val clean = blacklistInput.trim().lowercase().removePrefix(".")
                                            if (clean.isNotEmpty()) {
                                                onUpdateExtensionBlacklist(settings.extensionBlacklist + clean)
                                                blacklistInput = ""
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Add", fontWeight = FontWeight.Bold)
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (settings.extensionBlacklist + suggestedExts).distinct().forEach { ext ->
                                        val isBlocked = ext in settings.extensionBlacklist
                                        Surface(
                                            onClick = {
                                                val updated = if (isBlocked) {
                                                    settings.extensionBlacklist - ext
                                                } else {
                                                    settings.extensionBlacklist + ext
                                                }
                                                onUpdateExtensionBlacklist(updated)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isBlocked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isBlocked) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                            )
                                        ) {
                                            Text(
                                                text = if (isBlocked) ".$ext ×" else "+ .$ext",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (isBlocked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            val isMinDurationExpanded = settings.minDurationSec > 0 || activeHighlightKey == "min_track_duration"
            SettingsHighlightableRow(highlighted = activeHighlightKey == "min_track_duration") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSwitchRowWithSubtitle(
                        title = "Minimum Track Duration",
                        subtitle = if (settings.minDurationSec == 0) "Off · Skip short clips and alerts" else "Skip tracks shorter than ${settings.minDurationSec}s",
                        checked = settings.minDurationSec > 0,
                        onCheckedChange = { enabled ->
                            onSetMinDurationSec(if (enabled) 30 else 0)
                        },
                        modifier = Modifier.testTag("min_duration_toggle")
                    )
                    AnimatedVisibility(visible = isMinDurationExpanded) {
                        val showMinDurDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                        dev.sagor.mika.ui.components.MikaSliderSettingRow(
                            title = "Duration threshold",
                            valueText = if (settings.minDurationSec == 0) "Off" else "${settings.minDurationSec}s",
                            accentColor = accent,
                            onClick = { showMinDurDialog.value = true },
                            modifier = Modifier.testTag("min_duration_row")
                        )
                        if (showMinDurDialog.value) {
                            dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                title = "Minimum Track Duration",
                                subtitle = "Skip short clips and alerts below threshold",
                                value = settings.minDurationSec.toFloat(),
                                valueRange = 0f..180f,
                                defaultValue = 0f,
                                formatValue = { v -> if (v.toInt() == 0) "Off" else "${v.toInt()}s" },
                                presets = listOf(10, 30, 60, 120, 180).map { sec ->
                                    val lbl = when (sec) { 120 -> "2m"; 180 -> "3m"; else -> "${sec}s" }
                                    dev.sagor.mika.ui.components.SliderPresetOption(lbl, sec.toFloat())
                                },
                                accentColor = accent,
                                onConfirm = { onSetMinDurationSec(it.toInt()) },
                                onDismiss = { showMinDurDialog.value = false },
                                testTagPrefix = "min_duration_dialog"
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            val isMinFileSizeExpanded = settings.minFileSizeKb > 0 || activeHighlightKey == "min_file_size"
            SettingsHighlightableRow(highlighted = activeHighlightKey == "min_file_size") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSwitchRowWithSubtitle(
                        title = "Minimum File Size",
                        subtitle = if (settings.minFileSizeKb == 0) "Off · Skip tiny audio files" else "Skip files smaller than ${formatSizeFilterLabel(settings.minFileSizeKb)}",
                        checked = settings.minFileSizeKb > 0,
                        onCheckedChange = { enabled ->
                            onSetMinFileSizeKb(if (enabled) 500 else 0)
                        },
                        modifier = Modifier.testTag("min_filesize_toggle")
                    )
                    AnimatedVisibility(visible = isMinFileSizeExpanded) {
                        val showMinSizeDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                        dev.sagor.mika.ui.components.MikaSliderSettingRow(
                            title = "File size threshold",
                            valueText = if (settings.minFileSizeKb == 0) "Off" else formatSizeFilterLabel(settings.minFileSizeKb),
                            accentColor = accent,
                            onClick = { showMinSizeDialog.value = true },
                            modifier = Modifier.testTag("min_filesize_row")
                        )
                        if (showMinSizeDialog.value) {
                            dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                title = "Minimum File Size",
                                subtitle = "Skip tiny audio files below threshold",
                                value = settings.minFileSizeKb.toFloat(),
                                valueRange = 0f..5120f,
                                defaultValue = 0f,
                                formatValue = { v -> if (v.toInt() == 0) "Off" else formatSizeFilterLabel(v.toInt()) },
                                presets = listOf(100, 500, 1024, 2048, 5120).map { kb ->
                                    dev.sagor.mika.ui.components.SliderPresetOption(formatSizeFilterLabel(kb), kb.toFloat())
                                },
                                accentColor = accent,
                                onConfirm = { onSetMinFileSizeKb((it / 50f).toInt() * 50) },
                                onDismiss = { showMinSizeDialog.value = false },
                                testTagPrefix = "min_filesize_dialog"
                            )
                        }
                    }
                }
            }

            SettingsHighlightableRow(highlighted = activeHighlightKey == "show_lyrics_badges") {
                SettingsSwitchRow(
                    title = "Show Lyrics Badges in Lists",
                    checked = settings.showLyricsBadges,
                    onCheckedChange = onSetShowLyricsBadges
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Duplicate File Detector",
            highlighted = activeHighlightKey == "duplicate_detector"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (duplicateGroups.isEmpty()) "Find identical files" else "${duplicateGroups.size} duplicate groups",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (duplicateGroups.isNotEmpty()) {
                        val reclaimTotal = duplicateGroups.sumOf { it.reclaimableBytes }
                        Text(
                            text = "${Formatters.formatFileSize(reclaimTotal)} reclaimable",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onScanDuplicates,
                    enabled = !isScanningDuplicates,
                    modifier = Modifier.testTag("scan_duplicates_button")
                ) {
                    Text(if (isScanningDuplicates) "Scanning..." else "Scan", fontWeight = FontWeight.Bold)
                }
            }
            if (duplicateGroups.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    duplicateGroups.take(6).forEach { group ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = group.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                group.songs.forEachIndexed { idx, dupSong ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = dupSong.filePath.ifBlank { dupSong.folderName },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (idx == 0) {
                                            Text(
                                                text = "Keep",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = accent
                                            )
                                        } else {
                                            TextButton(
                                                onClick = { onDeleteDuplicateSong(dupSong, false) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Trash", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
