package dev.sagor.mika.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.ui.icons.MikaIcons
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
    onRescanVideos: () -> Unit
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
            title = "Video Playback & Gestures",
            highlighted = activeHighlightKey == "video_playback"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Remember Video Position",
                subtitle = "Resume videos from where you stopped playing",
                checked = settings.rememberVideoPosition,
                onCheckedChange = onSetRememberVideoPosition,
                modifier = Modifier.testTag("remember_video_position_switch")
            )
            SettingsSwitchRowWithSubtitle(
                title = "Auto-Rotate Fullscreen Video",
                subtitle = "Automatically adjust screen orientation to match landscape videos",
                checked = settings.autoRotateVideo,
                onCheckedChange = onSetAutoRotateVideo,
                modifier = Modifier.testTag("auto_rotate_video_switch")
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
                        text = "${String.format(java.util.Locale.US, "%.2f", settings.defaultVideoSpeed).trimEnd('0').trimEnd('.')}x",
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Double-Tap Seek Step",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${settings.videoSeekStepSec}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(5, 10, 15, 30)) { sec ->
                        FilterChip(
                            selected = settings.videoSeekStepSec == sec,
                            onClick = { onSetVideoSeekStepSec(sec) },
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
    }
}
