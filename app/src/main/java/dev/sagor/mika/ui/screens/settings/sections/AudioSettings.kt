package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.ui.components.MikaSlimSlider
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.ExtrasSwitchRow
import dev.sagor.mika.ui.screens.settings.HighlightableSectionWrapper
import dev.sagor.mika.ui.screens.settings.PlaybackValueBadge
import dev.sagor.mika.ui.screens.settings.SettingsBackgroundPlaybackCard
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRow
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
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
            onSetAutoKillIdleMinutes = onSetAutoKillIdleMinutes,
            activeHighlightKey = activeHighlightKey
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
                onToggleAutoPlayOnNextPrevious = onSetAutoPlayOnNextPrevious,
                activeHighlightKey = activeHighlightKey
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Session & Audio Focus",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "remember_last_position") {
                SettingsSwitchRow(
                    title = "Remember Last Position",
                    checked = settings.rememberLastPosition,
                    onCheckedChange = onSetRememberLastPosition
                )
            }

            SettingsHighlightableRow(highlighted = activeHighlightKey == "simultaneous_playback") {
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
    onToggleAutoPlayOnNextPrevious: (Boolean) -> Unit = {},
    activeHighlightKey: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                SettingsHighlightableRow(highlighted = activeHighlightKey == "skip_silence") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.NextBold,
                        title = "Skip Silence",
                        subtitle = null,
                        checked = settings.skipSilence,
                        onCheckedChange = onToggleSkipSilence,
                        testTag = "skip_silence_switch"
                    )
                }
                SettingsHighlightableRow(highlighted = activeHighlightKey == "gapless_playback") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.Disc,
                        title = "Gapless Playback",
                        subtitle = null,
                        checked = settings.gaplessPlayback,
                        onCheckedChange = onToggleGapless,
                        testTag = "gapless_playback_switch"
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                SettingsHighlightableRow(highlighted = activeHighlightKey == "crossfade_enabled") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.PlaylistAdd,
                        title = "Enable Crossfade Effect",
                        subtitle = null,
                        checked = settings.crossfadeEnabled,
                        onCheckedChange = onToggleCrossfadeEnabled,
                        testTag = "crossfade_enabled_switch"
                    )
                }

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
                            val showCrossfadeDurDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                            dev.sagor.mika.ui.components.MikaSliderSettingRow(
                                title = "Crossfade duration",
                                valueText = "${settings.crossfadeDurationMs}ms",
                                icon = MikaIcons.Disc,
                                onClick = { showCrossfadeDurDialog.value = true },
                                modifier = Modifier.testTag("crossfade_duration_dial")
                            )
                            if (showCrossfadeDurDialog.value) {
                                dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                    title = "Crossfade duration",
                                    subtitle = "Smooth overlap between tracks",
                                    value = settings.crossfadeDurationMs.toFloat(),
                                    valueRange = 200f..12000f,
                                    defaultValue = 3000f,
                                    formatValue = { "${((it / 100f).roundToInt() * 100)}ms" },
                                    presets = listOf(500 to "0.5s", 1000 to "1s", 2000 to "2s", 4000 to "4s", 8000 to "8s").map { (ms, lbl) ->
                                        dev.sagor.mika.ui.components.SliderPresetOption(lbl, ms.toFloat())
                                    },
                                    icon = MikaIcons.Disc,
                                    onConfirm = { raw ->
                                        onCrossfadeDurationMs(((raw / 100f).roundToInt() * 100).coerceIn(200, 12000))
                                    },
                                    onDismiss = { showCrossfadeDurDialog.value = false },
                                    testTagPrefix = "crossfade_duration_dialog"
                                )
                            }

                            val showCrossfadeTriggerDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                            dev.sagor.mika.ui.components.MikaSliderSettingRow(
                                title = "Trigger before end",
                                valueText = "${settings.crossfadeTriggerLastSec}s",
                                icon = MikaIcons.Clock,
                                onClick = { showCrossfadeTriggerDialog.value = true },
                                modifier = Modifier.testTag("crossfade_trigger_dial")
                            )
                            if (showCrossfadeTriggerDialog.value) {
                                dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                    title = "Crossfade trigger",
                                    subtitle = "Start fading in the last N seconds",
                                    value = settings.crossfadeTriggerLastSec.toFloat(),
                                    valueRange = 1f..15f,
                                    defaultValue = 5f,
                                    formatValue = { "${it.roundToInt()}s" },
                                    presets = listOf(2, 5, 8, 12).map { sec ->
                                        dev.sagor.mika.ui.components.SliderPresetOption("${sec}s", sec.toFloat())
                                    },
                                    icon = MikaIcons.Clock,
                                    onConfirm = { raw ->
                                        onCrossfadeTriggerSec(raw.roundToInt().coerceIn(1, 15))
                                    },
                                    onDismiss = { showCrossfadeTriggerDialog.value = false },
                                    testTagPrefix = "crossfade_trigger_dialog"
                                )
                            }

                            SettingsDropdownRow(
                                title = "Style",
                                selectedValue = settings.crossfadeStyle,
                                options = CrossfadeStyle.entries.map { st ->
                                    SettingsDropdownOption(
                                        value = st,
                                        label = st.label,
                                        testTag = "crossfade_style_${st.name.lowercase()}"
                                    )
                                },
                                onSelect = onCrossfadeStyle,
                                leadingIcon = MikaIcons.Palette,
                                rowTestTag = "crossfade_style_dropdown",
                                popupTestTag = "crossfade_style_popup",
                                contentPadding = PaddingValues(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                SettingsHighlightableRow(highlighted = activeHighlightKey == "play_pause_fade") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.PauseBold,
                        title = "Enable Fade Effect on Play/Pause",
                        subtitle = null,
                        checked = settings.playPauseFadeEnabled,
                        onCheckedChange = onTogglePlayPauseFade,
                        testTag = "play_pause_fade_switch"
                    )
                }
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
                            val showPlayFadeDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                            dev.sagor.mika.ui.components.MikaSliderSettingRow(
                                title = "Play Fade Duration",
                                valueText = "${settings.playFadeDurationMs}ms",
                                icon = MikaIcons.PlayBold,
                                onClick = { showPlayFadeDialog.value = true },
                                modifier = Modifier.testTag("play_fade_dial")
                            )
                            if (showPlayFadeDialog.value) {
                                dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                    title = "Play Fade Duration",
                                    subtitle = "Smooth fade-in when playback resumes",
                                    value = settings.playFadeDurationMs.toFloat(),
                                    valueRange = 0f..3000f,
                                    defaultValue = 200f,
                                    formatValue = { "${((it / 50f).roundToInt() * 50)}ms" },
                                    presets = listOf(0 to "Off", 200 to "200ms", 500 to "500ms", 800 to "800ms", 1500 to "1.5s").map { (ms, lbl) ->
                                        dev.sagor.mika.ui.components.SliderPresetOption(lbl, ms.toFloat())
                                    },
                                    icon = MikaIcons.PlayBold,
                                    onConfirm = { raw ->
                                        onPlayFadeDurationMs(((raw / 50f).roundToInt() * 50).coerceIn(0, 3000))
                                    },
                                    onDismiss = { showPlayFadeDialog.value = false },
                                    testTagPrefix = "play_fade_dialog"
                                )
                            }

                            val showPauseFadeDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                            dev.sagor.mika.ui.components.MikaSliderSettingRow(
                                title = "Pause Fade Duration",
                                valueText = "${settings.pauseFadeDurationMs}ms",
                                icon = MikaIcons.PauseBold,
                                onClick = { showPauseFadeDialog.value = true },
                                modifier = Modifier.testTag("pause_fade_dial")
                            )
                            if (showPauseFadeDialog.value) {
                                dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                                    title = "Pause Fade Duration",
                                    subtitle = "Smooth fade-out when playback pauses",
                                    value = settings.pauseFadeDurationMs.toFloat(),
                                    valueRange = 0f..3000f,
                                    defaultValue = 200f,
                                    formatValue = { "${((it / 50f).roundToInt() * 50)}ms" },
                                    presets = listOf(0 to "Off", 200 to "200ms", 500 to "500ms", 800 to "800ms", 1500 to "1.5s").map { (ms, lbl) ->
                                        dev.sagor.mika.ui.components.SliderPresetOption(lbl, ms.toFloat())
                                    },
                                    icon = MikaIcons.PauseBold,
                                    onConfirm = { raw ->
                                        onPauseFadeDurationMs(((raw / 50f).roundToInt() * 50).coerceIn(0, 3000))
                                    },
                                    onDismiss = { showPauseFadeDialog.value = false },
                                    testTagPrefix = "pause_fade_dialog"
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = dev.sagor.mika.ui.theme.mikaRoundedShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                SettingsHighlightableRow(highlighted = activeHighlightKey == "jump_first_after_queue") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.Repeat,
                        title = "Jump to first track after finishing queue",
                        subtitle = null,
                        checked = settings.jumpToFirstAfterQueue,
                        onCheckedChange = onToggleJumpToFirst,
                        testTag = "jump_first_after_queue_switch"
                    )
                }
                SettingsHighlightableRow(highlighted = activeHighlightKey == "previous_button_replays") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.Replay,
                        title = "Previous button replays",
                        subtitle = "If pressed while current position is greater than seek duration",
                        checked = settings.previousButtonReplays,
                        onCheckedChange = onTogglePreviousReplays,
                        testTag = "previous_replays_switch"
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_play_on_next_previous") {
                    ExtrasSwitchRow(
                        icon = MikaIcons.PlayNext,
                        title = "Auto Play on Next/Previous",
                        subtitle = null,
                        checked = settings.autoPlayOnNextPrevious,
                        onCheckedChange = onToggleAutoPlayOnNextPrevious,
                        testTag = "auto_play_on_next_previous_switch"
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                SettingsHighlightableRow(highlighted = activeHighlightKey == "seek_duration_sec") {
                    val showSeekDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    dev.sagor.mika.ui.components.MikaSliderSettingRow(
                        title = "Seek Duration (Seconds)",
                        subtitle = "Tap current/total time to rewind or fast-forward",
                        valueText = "${settings.skipIntervalSec}s",
                        icon = MikaIcons.Forward,
                        onClick = { showSeekDialog.value = true },
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("seek_duration_dial")
                    )
                    if (showSeekDialog.value) {
                        dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                            title = "Seek Duration",
                            subtitle = "Jump step when skipping forward or backward",
                            value = settings.skipIntervalSec.toFloat(),
                            valueRange = 3f..60f,
                            defaultValue = 10f,
                            formatValue = { "${it.roundToInt()}s" },
                            presets = listOf(5, 10, 15, 30).map { s ->
                                dev.sagor.mika.ui.components.SliderPresetOption("${s}s", s.toFloat())
                            },
                            icon = MikaIcons.Forward,
                            onConfirm = { raw -> onSkipIntervalSec(raw.roundToInt().coerceIn(3, 60)) },
                            onDismiss = { showSeekDialog.value = false },
                            testTagPrefix = "seek_duration_dialog"
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                SettingsHighlightableRow(highlighted = activeHighlightKey == "restore_min_duration") {
                    val showRestoreMinDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    dev.sagor.mika.ui.components.MikaSliderSettingRow(
                        title = "Minimum duration to restore position",
                        valueText = "${settings.restorePositionMinDurationMin}m",
                        icon = MikaIcons.Restore,
                        onClick = { showRestoreMinDialog.value = true },
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("restore_min_duration_dial")
                    )
                    if (showRestoreMinDialog.value) {
                        dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                            title = "Restore Position Threshold",
                            subtitle = "Remember last position for tracks longer than this",
                            value = settings.restorePositionMinDurationMin.toFloat(),
                            valueRange = 0f..60f,
                            defaultValue = 5f,
                            formatValue = { "${it.roundToInt()}m" },
                            presets = listOf(0, 5, 10, 20, 30).map { m ->
                                dev.sagor.mika.ui.components.SliderPresetOption(if (m == 0) "Off" else "${m}m", m.toFloat())
                            },
                            icon = MikaIcons.Restore,
                            onConfirm = { raw -> onRestoreMinDurationMin(raw.roundToInt().coerceIn(0, 60)) },
                            onDismiss = { showRestoreMinDialog.value = false },
                            testTagPrefix = "restore_min_duration_dialog"
                        )
                    }
                }
            }
        }
    }
}
