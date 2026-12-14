package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.ExtrasSwitchRow
import dev.sagor.mika.ui.screens.settings.HighlightableSectionWrapper
import dev.sagor.mika.ui.screens.settings.PlaybackValueBadge
import dev.sagor.mika.ui.screens.settings.SettingsBackgroundPlaybackCard
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRow
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import kotlin.math.roundToInt

internal fun LazyListScope.settingsAudioCategoryItems(
    settings: AppSettings,
    activeHighlightKey: String?,
    onSetSkipSilence: (Boolean) -> Unit,
    onSetGapless: (Boolean) -> Unit,
    onSetCrossfadeEnabled: (Boolean) -> Unit,
    onSetCrossfadeDurationMs: (Int) -> Unit,
    onSetCrossfadeTriggerLastSec: (Int) -> Unit,
    onSetCrossfadeStyle: (CrossfadeStyle) -> Unit,
    onSetPlayPauseFadeEnabled: (Boolean) -> Unit,
    onSetPlayFadeDurationMs: (Int) -> Unit,
    onSetPauseFadeDurationMs: (Int) -> Unit,
    onSetJumpToFirstAfterQueue: (Boolean) -> Unit,
    onSetPreviousButtonReplays: (Boolean) -> Unit,
    onSetSkipInterval: (Int) -> Unit,
    onSetRestorePositionMinDurationMin: (Int) -> Unit,
    onSetRememberLastPosition: (Boolean) -> Unit,
    onSetAllowSimultaneousPlayback: (Boolean) -> Unit,
    onSetAutoPlayOnNextPrevious: (Boolean) -> Unit = {},
    onSetKillPlayerOnDismiss: (KillPlayerOnDismissMode) -> Unit = {},
    onSetOnNotificationTap: (NotificationTapAction) -> Unit = {},
    onSetDismissibleMiniplayer: (Boolean) -> Unit = {},
    onSetAutoKillIdleMinutes: (Int) -> Unit = {}
) {
    item {
        SettingsBackgroundPlaybackCard(
            settings = settings,
            highlighted = activeHighlightKey == "background_playback",
            onSetKillPlayerOnDismiss = onSetKillPlayerOnDismiss,
            onSetOnNotificationTap = onSetOnNotificationTap,
            onSetDismissibleMiniplayer = onSetDismissibleMiniplayer,
            onSetAutoPlayOnNextPrevious = onSetAutoPlayOnNextPrevious,
            onSetAutoKillIdleMinutes = onSetAutoKillIdleMinutes
        )
    }

    item {
        HighlightableSectionWrapper(highlighted = activeHighlightKey == "playback_audio") {
            PlaybackAudioAndQueueExtras(
                settings = settings,
                onToggleSkipSilence = onSetSkipSilence,
                onToggleGapless = onSetGapless,
                onToggleCrossfadeEnabled = onSetCrossfadeEnabled,
                onCrossfadeDurationMs = onSetCrossfadeDurationMs,
                onCrossfadeTriggerSec = onSetCrossfadeTriggerLastSec,
                onCrossfadeStyle = onSetCrossfadeStyle,
                onTogglePlayPauseFade = onSetPlayPauseFadeEnabled,
                onPlayFadeDurationMs = onSetPlayFadeDurationMs,
                onPauseFadeDurationMs = onSetPauseFadeDurationMs,
                onToggleJumpToFirst = onSetJumpToFirstAfterQueue,
                onTogglePreviousReplays = onSetPreviousButtonReplays,
                onSkipIntervalSec = onSetSkipInterval,
                onRestoreMinDurationMin = onSetRestorePositionMinDurationMin,
                onToggleAutoPlayOnNextPrevious = onSetAutoPlayOnNextPrevious
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Session & Audio Focus",
            highlighted = activeHighlightKey == "session_focus"
        ) {
            SettingsSwitchRow(
                title = "Remember Last Position",
                checked = settings.rememberLastPosition,
                onCheckedChange = onSetRememberLastPosition
            )

            SettingsSwitchRowWithSubtitle(
                title = "Play Alongside Other Apps",
                subtitle = "Continue playing even when another player app starts audio",
                checked = settings.allowSimultaneousPlayback,
                onCheckedChange = onSetAllowSimultaneousPlayback,
                modifier = Modifier.testTag("simultaneous_playback_switch")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackAudioAndQueueExtras(
    settings: AppSettings,
    onToggleSkipSilence: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleCrossfadeEnabled: (Boolean) -> Unit,
    onCrossfadeDurationMs: (Int) -> Unit,
    onCrossfadeTriggerSec: (Int) -> Unit,
    onCrossfadeStyle: (CrossfadeStyle) -> Unit,
    onTogglePlayPauseFade: (Boolean) -> Unit,
    onPlayFadeDurationMs: (Int) -> Unit,
    onPauseFadeDurationMs: (Int) -> Unit,
    onToggleJumpToFirst: (Boolean) -> Unit,
    onTogglePreviousReplays: (Boolean) -> Unit,
    onSkipIntervalSec: (Int) -> Unit,
    onRestoreMinDurationMin: (Int) -> Unit,
    onToggleAutoPlayOnNextPrevious: (Boolean) -> Unit = {}
) {
    var showStyleMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                ExtrasSwitchRow(
                    icon = MikaIcons.NextBold,
                    title = "Skip Silence",
                    subtitle = null,
                    checked = settings.skipSilence,
                    onCheckedChange = onToggleSkipSilence,
                    testTag = "skip_silence_switch"
                )
                ExtrasSwitchRow(
                    icon = MikaIcons.Disc,
                    title = "Gapless Playback",
                    subtitle = null,
                    checked = settings.gaplessPlayback,
                    onCheckedChange = onToggleGapless,
                    testTag = "gapless_playback_switch"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                ExtrasSwitchRow(
                    icon = MikaIcons.PlaylistAdd,
                    title = "Enable Crossfade Effect",
                    subtitle = null,
                    checked = settings.crossfadeEnabled,
                    onCheckedChange = onToggleCrossfadeEnabled,
                    testTag = "crossfade_enabled_switch"
                )

                AnimatedVisibility(visible = settings.crossfadeEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(start = 18.dp, end = 10.dp, bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(MikaIcons.Disc, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Crossfade duration", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    PlaybackValueBadge(
                                        text = "${settings.crossfadeDurationMs}ms",
                                        testTag = "crossfade_duration_dial"
                                    )
                                }
                                Slider(
                                    value = settings.crossfadeDurationMs.toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = ((raw / 100f).roundToInt() * 100).coerceIn(200, 12000)
                                        onCrossfadeDurationMs(snapped)
                                    },
                                    valueRange = 200f..12000f
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(500 to "0.5s", 1000 to "1s", 2000 to "2s", 4000 to "4s", 8000 to "8s").forEach { (ms, label) ->
                                        FilterChip(
                                            selected = settings.crossfadeDurationMs == ms,
                                            onClick = { onCrossfadeDurationMs(ms) },
                                            label = { Text(label, fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(MikaIcons.Clock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Trigger in last ${settings.crossfadeTriggerLastSec} seconds",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PlaybackValueBadge(
                                        text = "${settings.crossfadeTriggerLastSec}s",
                                        testTag = "crossfade_trigger_dial"
                                    )
                                }
                                Slider(
                                    value = settings.crossfadeTriggerLastSec.toFloat(),
                                    onValueChange = { raw ->
                                        onCrossfadeTriggerSec(raw.roundToInt().coerceIn(1, 15))
                                    },
                                    valueRange = 1f..15f
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(2, 5, 8, 12).forEach { sec ->
                                        FilterChip(
                                            selected = settings.crossfadeTriggerLastSec == sec,
                                            onClick = { onCrossfadeTriggerSec(sec) },
                                            label = { Text("${sec}s", fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }
                            }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 40.dp)
                                        .clickable { showStyleMenu = true }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(MikaIcons.Palette, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Style", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(
                                        text = settings.crossfadeStyle.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                DropdownMenu(expanded = showStyleMenu, onDismissRequest = { showStyleMenu = false }) {
                                    CrossfadeStyle.entries.forEach { st ->
                                        DropdownMenuItem(
                                            text = { Text(st.label) },
                                            onClick = {
                                                showStyleMenu = false
                                                onCrossfadeStyle(st)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                ExtrasSwitchRow(
                    icon = MikaIcons.PauseBold,
                    title = "Enable Fade Effect on Play/Pause",
                    subtitle = null,
                    checked = settings.playPauseFadeEnabled,
                    onCheckedChange = onTogglePlayPauseFade,
                    testTag = "play_pause_fade_switch"
                )
                AnimatedVisibility(visible = settings.playPauseFadeEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(start = 18.dp, end = 10.dp, bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(MikaIcons.PlayBold, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Play Fade Duration", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    PlaybackValueBadge(
                                        text = "${settings.playFadeDurationMs}ms",
                                        testTag = "play_fade_dial"
                                    )
                                }
                                Slider(
                                    value = settings.playFadeDurationMs.toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = ((raw / 50f).roundToInt() * 50).coerceIn(0, 3000)
                                        onPlayFadeDurationMs(snapped)
                                    },
                                    valueRange = 0f..3000f
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(0 to "Off", 200 to "200ms", 500 to "500ms", 800 to "800ms", 1500 to "1.5s").forEach { (ms, label) ->
                                        FilterChip(
                                            selected = settings.playFadeDurationMs == ms,
                                            onClick = { onPlayFadeDurationMs(ms) },
                                            label = { Text(label, fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(MikaIcons.PauseBold, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Pause Fade Duration", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    PlaybackValueBadge(
                                        text = "${settings.pauseFadeDurationMs}ms",
                                        testTag = "pause_fade_dial"
                                    )
                                }
                                Slider(
                                    value = settings.pauseFadeDurationMs.toFloat(),
                                    onValueChange = { raw ->
                                        val snapped = ((raw / 50f).roundToInt() * 50).coerceIn(0, 3000)
                                        onPauseFadeDurationMs(snapped)
                                    },
                                    valueRange = 0f..3000f
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(0 to "Off", 200 to "200ms", 500 to "500ms", 800 to "800ms", 1500 to "1.5s").forEach { (ms, label) ->
                                        FilterChip(
                                            selected = settings.pauseFadeDurationMs == ms,
                                            onClick = { onPauseFadeDurationMs(ms) },
                                            label = { Text(label, fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                ExtrasSwitchRow(
                    icon = MikaIcons.Repeat,
                    title = "Jump to first track after finishing queue",
                    subtitle = null,
                    checked = settings.jumpToFirstAfterQueue,
                    onCheckedChange = onToggleJumpToFirst,
                    testTag = "jump_first_after_queue_switch"
                )
                ExtrasSwitchRow(
                    icon = MikaIcons.Replay,
                    title = "Previous button replays",
                    subtitle = "If pressed while current position is greater than seek duration",
                    checked = settings.previousButtonReplays,
                    onCheckedChange = onTogglePreviousReplays,
                    testTag = "previous_replays_switch"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                ExtrasSwitchRow(
                    icon = MikaIcons.PlayNext,
                    title = "Auto Play on Next/Previous",
                    subtitle = null,
                    checked = settings.autoPlayOnNextPrevious,
                    onCheckedChange = onToggleAutoPlayOnNextPrevious,
                    testTag = "auto_play_on_next_previous_switch"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(MikaIcons.Forward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Seek Duration (Seconds)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Tap current time to rewind or total time to fast-forward",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PlaybackValueBadge(
                            text = "${settings.skipIntervalSec}s",
                            testTag = "seek_duration_dial"
                        )
                    }
                    Slider(
                        value = settings.skipIntervalSec.toFloat(),
                        onValueChange = { raw ->
                            onSkipIntervalSec(raw.roundToInt().coerceIn(3, 60))
                        },
                        valueRange = 3f..60f
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(MikaIcons.Restore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Minimum track duration to restore last played position",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        PlaybackValueBadge(
                            text = "${settings.restorePositionMinDurationMin}m",
                            testTag = "restore_min_duration_dial"
                        )
                    }
                    Slider(
                        value = settings.restorePositionMinDurationMin.toFloat(),
                        onValueChange = { raw ->
                            onRestoreMinDurationMin(raw.roundToInt().coerceIn(0, 60))
                        },
                        valueRange = 0f..60f
                    )
                }
            }
        }
    }
}
