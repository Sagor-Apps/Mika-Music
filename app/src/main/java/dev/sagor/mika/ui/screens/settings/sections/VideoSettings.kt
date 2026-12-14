package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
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
    onSetVideoOrientationMode: (VideoOrientationMode) -> Unit = {}
) {
    item {
        SettingsSectionCard(
            title = "Video Scanning & Library",
            highlighted = activeHighlightKey == "video_scanning"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Auto-Scan Device Videos",
                subtitle = "Automatically detect videos stored on device",
                checked = settings.autoScanVideo,
                onCheckedChange = onSetAutoScanVideo,
                modifier = Modifier.testTag("auto_scan_video_switch")
            )
            SettingsSwitchRowWithSubtitle(
                title = "Include Videos in Library",
                subtitle = "Show supported device videos inside the Library songs list",
                checked = settings.includeVideosInLibrary,
                onCheckedChange = onSetIncludeVideosInLibrary,
                modifier = Modifier.testTag("include_videos_in_library_switch")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsActionRow(
                icon = MikaIcons.VideoLinear,
                title = "Rescan Device Videos",
                subtitle = "$videoCount video${if (videoCount == 1) "" else "s"} indexed",
                onClick = onRescanVideos
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Video Display & Layout",
            highlighted = activeHighlightKey == "video_display"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Video Grid Layout",
                subtitle = "Show device videos in a 2-column visual grid instead of a list",
                checked = settings.videoGridView,
                onCheckedChange = onSetVideoGridView,
                modifier = Modifier.testTag("video_grid_view_switch")
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Video Playback",
            highlighted = activeHighlightKey == "video_playback"
        ) {
            VideoSettingSwitchRow(
                icon = MikaIcons.Restore,
                title = "Remember playback position",
                checked = settings.rememberVideoPosition,
                onCheckedChange = onSetRememberVideoPosition,
                testTag = "remember_video_position_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            VideoSettingSwitchRow(
                icon = MikaIcons.NextBold,
                title = "Auto-play next video",
                checked = settings.autoPlayNextVideo,
                onCheckedChange = onSetAutoPlayNextVideo,
                testTag = "auto_play_next_video_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Default Playback Speed",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.2f", settings.defaultVideoSpeed).trimEnd('0').trimEnd('.')}x",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) { speed ->
                        val selected = abs(settings.defaultVideoSpeed - speed) < 0.03f
                        FilterChip(
                            selected = selected,
                            onClick = { onSetDefaultVideoSpeed(speed) },
                            label = {
                                Text(
                                    text = "${speed}x",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier.testTag("video_speed_chip_${speed}")
                        )
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Touch Gestures",
            highlighted = activeHighlightKey == "video_touch_gestures"
        ) {
            VideoSettingSwitchRow(
                icon = MikaIcons.TouchTap,
                title = "Double tap to seek",
                checked = settings.videoDoubleTapToSeek,
                onCheckedChange = onSetVideoDoubleTapToSeek,
                testTag = "video_double_tap_seek_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            VideoSkipDurationSelectorRow(
                selectedSec = settings.videoSeekStepSec,
                accent = accent,
                onSelectSec = onSetVideoSeekStepSec
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            VideoSettingSwitchRow(
                icon = MikaIcons.Speedometer,
                title = "Long press for 2x speed",
                checked = settings.videoLongPress2xSpeed,
                onCheckedChange = onSetVideoLongPress2xSpeed,
                testTag = "video_long_press_2x_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            VideoSettingSwitchRow(
                icon = MikaIcons.PauseBold,
                title = "Double tap to pause",
                checked = settings.videoDoubleTapToPause,
                onCheckedChange = onSetVideoDoubleTapToPause,
                testTag = "video_double_tap_pause_switch"
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Swipe Gestures",
            highlighted = activeHighlightKey == "video_swipe_gestures"
        ) {
            VideoSettingSwitchRow(
                icon = MikaIcons.SwapHorizontal,
                title = "Horizontal swipe to seek",
                checked = settings.videoHorizontalSwipeSeek,
                onCheckedChange = onSetVideoHorizontalSwipeSeek,
                testTag = "video_horizontal_swipe_seek_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            VideoSettingSwitchRow(
                icon = MikaIcons.VolumeHigh,
                title = "Right side swipe for volume",
                checked = settings.videoRightSwipeVolume,
                onCheckedChange = onSetVideoRightSwipeVolume,
                testTag = "video_right_swipe_volume_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            VideoSettingSwitchRow(
                icon = MikaIcons.Sun,
                title = "Left side swipe for brightness",
                checked = settings.videoLeftSwipeBrightness,
                onCheckedChange = onSetVideoLeftSwipeBrightness,
                testTag = "video_left_swipe_brightness_switch"
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Other",
            highlighted = activeHighlightKey == "video_other"
        ) {
            VideoSettingSwitchRow(
                icon = MikaIcons.PictureInPicture,
                title = "Enable pip after minimizing",
                checked = settings.enablePipOnMinimize,
                onCheckedChange = onSetEnablePipOnMinimize,
                testTag = "video_pip_on_minimize_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.RotateScreen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(mikaScaledIcon(22.dp))
                    )
                    Text(
                        text = "Force screen orientation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                VideoOrientationSegmentedBar(
                    selectedMode = settings.videoOrientationMode,
                    accent = accent,
                    onSelectMode = onSetVideoOrientationMode
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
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
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(22.dp))
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun VideoSkipDurationSelectorRow(
    selectedSec: Int,
    accent: Color,
    onSelectSec: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val options = remember { listOf(5, 10, 15, 30) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = true }
                    .padding(vertical = 4.dp)
                    .testTag("video_skip_duration_dropdown"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = MikaIcons.Forward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Skip duration",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$selectedSec sec",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = MikaIcons.ArrowDown,
                    contentDescription = "Select skip duration",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { sec ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "$sec sec",
                                fontWeight = if (sec == selectedSec) FontWeight.Bold else FontWeight.Medium,
                                color = if (sec == selectedSec) accent else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectSec(sec)
                        },
                        modifier = Modifier.testTag("video_skip_duration_option_${sec}")
                    )
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options) { sec ->
                FilterChip(
                    selected = selectedSec == sec,
                    onClick = { onSelectSec(sec) },
                    label = {
                        Text(
                            text = "${sec}s",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.testTag("video_seek_step_chip_${sec}")
                )
            }
        }
    }
}

@Composable
private fun VideoOrientationSegmentedBar(
    selectedMode: VideoOrientationMode,
    accent: Color,
    onSelectMode: (VideoOrientationMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        VideoOrientationMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val shape = if (selected) RoundedCornerShape(50) else RoundedCornerShape(12.dp)
            Surface(
                onClick = { onSelectMode(mode) },
                shape = shape,
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                border = if (selected) {
                    BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                } else {
                    null
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("video_orientation_mode_${mode.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
