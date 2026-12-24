package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpOffset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.mikaScaledIcon
import java.util.Locale
import kotlin.math.abs

internal fun LazyListScope.settingsVideoCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    videoCount: Int,
    onSetAutoScanVideo: (Boolean) -> Unit,
    onSetIncludeVideosInLibrary: (Boolean) -> Unit,
    onSetVideoGridView: (Boolean) -> Unit,
    onSetRememberVideoPosition: (Boolean) -> Unit,
    onSetAutoRotateVideo: (Boolean) -> Unit,
    onSetDefaultVideoSpeed: (Float) -> Unit,
    onSetVideoSeekStepSec: (Int) -> Unit,
    onRescanVideos: () -> Unit,
    onSetAutoPlayNextVideo: (Boolean) -> Unit = {},
    onSetVideoDoubleTapToSeek: (Boolean) -> Unit = {},
    onSetVideoLongPress2xSpeed: (Boolean) -> Unit = {},
    onSetVideoDoubleTapToPause: (Boolean) -> Unit = {},
    onSetVideoHorizontalSwipeSeek: (Boolean) -> Unit = {},
    onSetVideoRightSwipeVolume: (Boolean) -> Unit = {},
    onSetVideoLeftSwipeBrightness: (Boolean) -> Unit = {},
    onSetEnablePipOnMinimize: (Boolean) -> Unit = {},
    onTogglePipContentMode: (PipContentMode) -> Unit = {},
    onSetVideoOrientationMode: (VideoOrientationMode) -> Unit = {}
) {
    item {
        SettingsSectionCard(
            title = "Video Scanning & Library",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_scanning") {
                SettingsSwitchRowWithSubtitle(
                    title = "Auto-Scan Device Videos",
                    subtitle = "Automatically detect videos stored on device",
                    checked = settings.autoScanVideo,
                    onCheckedChange = onSetAutoScanVideo,
                    modifier = Modifier.testTag("auto_scan_video_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "include_videos_library") {
                SettingsSwitchRowWithSubtitle(
                    title = "Include Videos in Library",
                    subtitle = "Show supported device videos inside the Library songs list",
                    checked = settings.includeVideosInLibrary,
                    onCheckedChange = onSetIncludeVideosInLibrary,
                    modifier = Modifier.testTag("include_videos_in_library_switch")
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "rescan_videos") {
                SettingsActionRow(
                    icon = MikaIcons.VideoLinear,
                    title = "Rescan Device Videos",
                    subtitle = "$videoCount video${if (videoCount == 1) "" else "s"} indexed",
                    onClick = onRescanVideos
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Video Display & Layout",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_display") {
                SettingsSwitchRowWithSubtitle(
                    title = "Video Grid Layout",
                    subtitle = "Show device videos in a 2-column visual grid instead of a list",
                    checked = settings.videoGridView,
                    onCheckedChange = onSetVideoGridView,
                    modifier = Modifier.testTag("video_grid_view_switch")
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Video Playback",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_remember_position") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.Restore,
                    title = "Remember playback position",
                    checked = settings.rememberVideoPosition,
                    onCheckedChange = onSetRememberVideoPosition,
                    testTag = "remember_video_position_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_playback") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.NextBold,
                    title = "Auto-play next video",
                    checked = settings.autoPlayNextVideo,
                    onCheckedChange = onSetAutoPlayNextVideo,
                    testTag = "auto_play_next_video_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            val speedOptions = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
            val matchedSpeed = speedOptions.minByOrNull { abs(it - settings.defaultVideoSpeed) } ?: 1.0f
            val speedLabel = "${String.format(Locale.US, "%.2f", settings.defaultVideoSpeed).trimEnd('0').trimEnd('.')}x"
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_default_speed") {
                SettingsDropdownRow(
                    title = "Default Playback Speed",
                    selectedValue = matchedSpeed,
                    options = speedOptions.map { speed ->
                        SettingsDropdownOption(
                            value = speed,
                            label = "${speed}x",
                            testTag = "video_speed_chip_${speed}"
                        )
                    },
                    onSelect = onSetDefaultVideoSpeed,
                    leadingIcon = MikaIcons.Speedometer,
                    selectedLabelOverride = speedLabel,
                    rowTestTag = "video_default_speed_dropdown",
                    popupTestTag = "video_default_speed_popup"
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Touch Gestures",
            highlighted = activeHighlightKey == "video_touch_gestures"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_double_tap_seek") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.TouchTap,
                    title = "Double tap to seek",
                    checked = settings.videoDoubleTapToSeek,
                    onCheckedChange = onSetVideoDoubleTapToSeek,
                    testTag = "video_double_tap_seek_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_skip_duration") {
                VideoSkipDurationSelectorRow(
                    selectedSec = settings.videoSeekStepSec,
                    onSelectSec = onSetVideoSeekStepSec
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_long_press_2x") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.Speedometer,
                    title = "Long press for 2x speed",
                    checked = settings.videoLongPress2xSpeed,
                    onCheckedChange = onSetVideoLongPress2xSpeed,
                    testTag = "video_long_press_2x_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_double_tap_pause") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.PauseBold,
                    title = "Double tap to pause",
                    checked = settings.videoDoubleTapToPause,
                    onCheckedChange = onSetVideoDoubleTapToPause,
                    testTag = "video_double_tap_pause_switch"
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Swipe Gestures",
            highlighted = activeHighlightKey == "video_swipe_gestures"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_horizontal_swipe_seek") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.SwapHorizontal,
                    title = "Horizontal swipe to seek",
                    checked = settings.videoHorizontalSwipeSeek,
                    onCheckedChange = onSetVideoHorizontalSwipeSeek,
                    testTag = "video_horizontal_swipe_seek_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_right_swipe_volume") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.VolumeHigh,
                    title = "Right side swipe for volume",
                    checked = settings.videoRightSwipeVolume,
                    onCheckedChange = onSetVideoRightSwipeVolume,
                    testTag = "video_right_swipe_volume_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_left_swipe_brightness") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.Sun,
                    title = "Left side swipe for brightness",
                    checked = settings.videoLeftSwipeBrightness,
                    onCheckedChange = onSetVideoLeftSwipeBrightness,
                    testTag = "video_left_swipe_brightness_switch"
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Other",
            highlighted = activeHighlightKey == "video_other"
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_pip_minimize") {
                VideoSettingSwitchRow(
                    icon = MikaIcons.PictureInPicture,
                    title = "Enable pip after minimizing",
                    checked = settings.enablePipOnMinimize,
                    onCheckedChange = onSetEnablePipOnMinimize,
                    testTag = "video_pip_on_minimize_switch"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            var pipExpanded by remember { mutableStateOf(false) }
            SettingsHighlightableRow(
                highlighted = activeHighlightKey == "enable_pip_modes" || activeHighlightKey == "pip_modes"
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { pipExpanded = !pipExpanded }
                            .padding(horizontal = 2.dp, vertical = 8.dp)
                            .testTag("pip_modes_dropdown"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.PictureInPicture,
                            contentDescription = null,
                            tint = if (settings.enabledPipModes.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(mikaScaledIcon(21.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Enable Picture-in-Picture",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (settings.enabledPipModes.isNotEmpty()) {
                                Text(
                                    text = settings.enabledPipModes.joinToString(", ") { it.label },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "${settings.enabledPipModes.size}/${PipContentMode.entries.size}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (settings.enabledPipModes.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    MikaDropdownMenu(
                        expanded = pipExpanded,
                        onDismissRequest = { pipExpanded = false },
                        offset = DpOffset(0.dp, 4.dp),
                        minWidth = 176.dp,
                        maxWidth = 260.dp,
                        contentPadding = PaddingValues(8.dp),
                        modifier = Modifier.testTag("pip_modes_popup")
                    ) {
                        PipContentMode.entries.forEach { mode ->
                            val isEnabled = mode in settings.enabledPipModes
                            val modeIcon = when (mode) {
                                PipContentMode.VIDEO -> MikaIcons.VideoLinear
                                PipContentMode.LYRICS -> MikaIcons.Lyrics
                                PipContentMode.ARTWORK -> MikaIcons.ArtworkImage
                            }
                            MikaDropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = if (isEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(mikaScaledIcon(19.dp))
                                    )
                                },
                                text = { Text(mode.label, maxLines = 1) },
                                trailingIcon = if (isEnabled) {
                                    {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = "Enabled",
                                            tint = accent,
                                            modifier = Modifier.size(mikaScaledIcon(17.dp))
                                        )
                                    }
                                } else null,
                                selected = isEnabled,
                                onClick = { onTogglePipContentMode(mode) },
                                modifier = Modifier.testTag("pip_mode_option_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "video_force_orientation") {
                SettingsDropdownRow(
                    title = "Force screen orientation",
                    selectedValue = settings.videoOrientationMode,
                    options = VideoOrientationMode.entries.map { mode ->
                        SettingsDropdownOption(
                            value = mode,
                            label = mode.label,
                            testTag = "video_orientation_mode_${mode.name.lowercase()}"
                        )
                    },
                    onSelect = onSetVideoOrientationMode,
                    leadingIcon = MikaIcons.RotateScreen,
                    rowTestTag = "video_orientation_mode_dropdown",
                    popupTestTag = "video_orientation_mode_popup",
                    contentPadding = PaddingValues(vertical = 4.dp)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_rotate_video") {
                SettingsSwitchRowWithSubtitle(
                    title = "Auto-Rotate Fullscreen Video",
                    subtitle = if (settings.videoOrientationMode == VideoOrientationMode.VIDEO) {
                        "Automatically match video aspect ratio"
                    } else {
                        "Active when orientation is set to Video"
                    },
                    checked = settings.autoRotateVideo,
                    onCheckedChange = onSetAutoRotateVideo,
                    modifier = Modifier.testTag("auto_rotate_video_switch")
                )
            }
        }
    }
}

@Composable
private fun VideoSettingSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(mikaScaledIcon(20.dp))
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        MikaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun VideoSkipDurationSelectorRow(
    selectedSec: Int,
    onSelectSec: (Int) -> Unit
) {
    val options = remember { listOf(5, 10, 15, 30) }
    SettingsDropdownRow(
        title = "Skip duration",
        selectedValue = selectedSec,
        options = options.map { sec ->
            SettingsDropdownOption(
                value = sec,
                label = "$sec sec",
                testTag = "video_skip_duration_option_${sec}"
            )
        },
        onSelect = onSelectSec,
        leadingIcon = MikaIcons.Forward,
        selectedLabelOverride = "$selectedSec sec",
        rowTestTag = "video_skip_duration_dropdown",
        popupTestTag = "video_skip_duration_popup",
        contentPadding = PaddingValues(vertical = 4.dp)
    )
}
