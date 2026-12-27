package dev.sagor.mika.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.DEFAULT_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.MAX_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.MIN_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.clampAutoKillIdleMinutes
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.CompactSlimSlider
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import kotlin.math.roundToInt

@Composable
internal fun SettingsBackgroundPlaybackCard(
    settings: AppSettings,
    highlighted: Boolean,
    onSetKillPlayerOnDismiss: (KillPlayerOnDismissMode) -> Unit,
    onSetOnNotificationTap: (NotificationTapAction) -> Unit,
    onSetDismissibleMiniplayer: (Boolean) -> Unit,
    onSetAutoPlayOnNextPrevious: (Boolean) -> Unit,
    onSetAutoKillIdleMinutes: (Int) -> Unit,
    activeHighlightKey: String? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    var lastPositiveIdleMinutes by remember {
        mutableIntStateOf(
            if (settings.autoKillIdleMinutes > 0) {
                clampAutoKillIdleMinutes(settings.autoKillIdleMinutes)
            } else {
                DEFAULT_AUTO_KILL_IDLE_MINUTES
            }
        )
    }
    var idleMinutesInput by remember {
        mutableStateOf(
            if (settings.autoKillIdleMinutes > 0) {
                settings.autoKillIdleMinutes.toString()
            } else {
                lastPositiveIdleMinutes.toString()
            }
        )
    }

    LaunchedEffect(settings.autoKillIdleMinutes) {
        if (settings.autoKillIdleMinutes > 0) {
            lastPositiveIdleMinutes = settings.autoKillIdleMinutes
            val currentParsed = idleMinutesInput.toIntOrNull()?.let { clampAutoKillIdleMinutes(it) }
            if (idleMinutesInput.isNotEmpty() && currentParsed != settings.autoKillIdleMinutes) {
                idleMinutesInput = settings.autoKillIdleMinutes.toString()
            } else if (idleMinutesInput.isEmpty()) {
                // Preserve empty input while user is actively clearing to type a new number
            }
        }
    }

    SettingsSectionCard(
        title = stringResource(R.string.settings_bg_playback_title),
        highlighted = highlighted
    ) {
        // 1. Kill player after dismissing app
        SettingsHighlightableRow(highlighted = activeHighlightKey == "kill_player_dismiss") {
            val killOptions = KillPlayerOnDismissMode.entries.map { mode ->
                SettingsDropdownOption(
                    value = mode,
                    label = killModeLabel(mode),
                    icon = MikaIcons.Stop,
                    testTag = "kill_player_dismiss_option_${mode.name.lowercase()}"
                )
            }
            SettingsDropdownRow(
                title = stringResource(R.string.settings_kill_player_dismiss_title),
                selectedValue = settings.killPlayerOnDismiss,
                options = killOptions,
                onSelect = onSetKillPlayerOnDismiss,
                leadingIcon = MikaIcons.Stop,
                leadingIconTint = accent.copy(alpha = 0.85f),
                rowTestTag = "kill_player_dismiss_row",
                popupTestTag = "kill_player_dismiss_popup"
            )
        }

        // 2. On Notification Tap
        SettingsHighlightableRow(highlighted = activeHighlightKey == "notification_tap") {
            val notificationTapOptions = NotificationTapAction.entries.map { action ->
                SettingsDropdownOption(
                    value = action,
                    label = notificationTapLabel(action),
                    icon = MikaIcons.NotificationCard,
                    testTag = "notification_tap_option_${action.name.lowercase()}"
                )
            }
            SettingsDropdownRow(
                title = stringResource(R.string.settings_notification_tap_title),
                selectedValue = settings.onNotificationTap,
                options = notificationTapOptions,
                onSelect = onSetOnNotificationTap,
                leadingIcon = MikaIcons.NotificationCard,
                leadingIconTint = accent.copy(alpha = 0.85f),
                rowTestTag = "notification_tap_row",
                popupTestTag = "notification_tap_popup"
            )
        }

        // 3. Dismissible Miniplayer
        SettingsHighlightableRow(highlighted = activeHighlightKey == "dismissible_miniplayer") {
            BackgroundSwitchRow(
                icon = MikaIcons.MiniplayerDismiss,
                title = stringResource(R.string.settings_dismissible_miniplayer_title),
                checked = settings.dismissibleMiniplayer,
                onCheckedChange = onSetDismissibleMiniplayer,
                switchTestTag = "dismissible_miniplayer_switch"
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        // 4. Auto Play on Next/Previous
        SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_play_on_next_previous") {
            BackgroundSwitchRow(
                icon = MikaIcons.PlayNext,
                title = stringResource(R.string.settings_auto_play_next_prev_title),
                checked = settings.autoPlayOnNextPrevious,
                onCheckedChange = onSetAutoPlayOnNextPrevious,
                switchTestTag = "background_auto_play_on_next_previous_switch"
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        // 5. Auto-kill when idle
        val isIdleKillEnabled = settings.autoKillIdleMinutes > 0
        SettingsHighlightableRow(highlighted = activeHighlightKey == "auto_kill_idle") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable {
                        if (isIdleKillEnabled) {
                            onSetAutoKillIdleMinutes(0)
                        } else {
                            val restored = clampAutoKillIdleMinutes(lastPositiveIdleMinutes)
                            idleMinutesInput = restored.toString()
                            onSetAutoKillIdleMinutes(restored)
                        }
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = MikaIcons.Clock,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_auto_kill_idle_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_auto_kill_idle_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (isIdleKillEnabled) {
                        stringResource(R.string.settings_auto_kill_idle_minutes_fmt, settings.autoKillIdleMinutes)
                    } else {
                        stringResource(R.string.settings_auto_kill_idle_off)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isIdleKillEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("auto_kill_idle_value")
                )
                MikaSwitch(
                    checked = isIdleKillEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            val restored = clampAutoKillIdleMinutes(lastPositiveIdleMinutes)
                            idleMinutesInput = restored.toString()
                            onSetAutoKillIdleMinutes(restored)
                        } else {
                            onSetAutoKillIdleMinutes(0)
                        }
                    },
                    modifier = Modifier.testTag("auto_kill_idle_switch")
                )
            }

            AnimatedVisibility(visible = isIdleKillEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val showIdleDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    dev.sagor.mika.ui.components.MikaSliderSettingRow(
                        title = "Idle timeout",
                        valueText = "${settings.autoKillIdleMinutes.coerceIn(MIN_AUTO_KILL_IDLE_MINUTES, MAX_AUTO_KILL_IDLE_MINUTES)} min",
                        accentColor = accent,
                        onClick = { showIdleDialog.value = true },
                        modifier = Modifier.testTag("auto_kill_idle_row")
                    )
                    if (showIdleDialog.value) {
                        dev.sagor.mika.ui.components.MikaSliderSettingDialog(
                            title = "Idle Timeout",
                            subtitle = "Automatically stop service after inactivity",
                            value = settings.autoKillIdleMinutes
                                .coerceIn(MIN_AUTO_KILL_IDLE_MINUTES, MAX_AUTO_KILL_IDLE_MINUTES)
                                .toFloat(),
                            valueRange = MIN_AUTO_KILL_IDLE_MINUTES.toFloat()..MAX_AUTO_KILL_IDLE_MINUTES.toFloat(),
                            defaultValue = 30f,
                            formatValue = { "${it.roundToInt()} min" },
                            presets = listOf(10, 20, 30, 60).map {
                                dev.sagor.mika.ui.components.SliderPresetOption("${it}m", it.toFloat())
                            },
                            accentColor = accent,
                            onConfirm = { raw ->
                                val clamped = clampAutoKillIdleMinutes(raw.roundToInt())
                                idleMinutesInput = clamped.toString()
                                onSetAutoKillIdleMinutes(clamped)
                            },
                            onDismiss = { showIdleDialog.value = false },
                            testTagPrefix = "auto_kill_idle_dialog"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val next = clampAutoKillIdleMinutes(settings.autoKillIdleMinutes - 1)
                                idleMinutesInput = next.toString()
                                onSetAutoKillIdleMinutes(next)
                            },
                            enabled = settings.autoKillIdleMinutes > MIN_AUTO_KILL_IDLE_MINUTES,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("auto_kill_idle_minus")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Remove,
                                contentDescription = stringResource(R.string.settings_auto_kill_idle_decrease_desc)
                            )
                        }

                        OutlinedTextField(
                            value = idleMinutesInput,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(3)
                                idleMinutesInput = digits
                                digits.toIntOrNull()?.let { parsed ->
                                    val clamped = clampAutoKillIdleMinutes(parsed)
                                    onSetAutoKillIdleMinutes(clamped)
                                }
                            },
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_auto_kill_idle_minutes_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auto_kill_idle_input")
                        )

                        FilledTonalIconButton(
                            onClick = {
                                val next = clampAutoKillIdleMinutes(settings.autoKillIdleMinutes + 1)
                                idleMinutesInput = next.toString()
                                onSetAutoKillIdleMinutes(next)
                            },
                            enabled = settings.autoKillIdleMinutes < MAX_AUTO_KILL_IDLE_MINUTES,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("auto_kill_idle_plus")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Add,
                                contentDescription = stringResource(R.string.settings_auto_kill_idle_increase_desc)
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BackgroundSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        MikaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}

@Composable
private fun killModeLabel(mode: KillPlayerOnDismissMode): String = when (mode) {
    KillPlayerOnDismissMode.ALWAYS -> stringResource(R.string.settings_kill_mode_always)
    KillPlayerOnDismissMode.IF_NOT_PLAYING -> stringResource(R.string.settings_kill_mode_if_not_playing)
    KillPlayerOnDismissMode.NEVER -> stringResource(R.string.settings_kill_mode_never)
}

@Composable
private fun notificationTapLabel(action: NotificationTapAction): String = when (action) {
    NotificationTapAction.OPEN_APP -> stringResource(R.string.settings_notification_tap_open_app)
    NotificationTapAction.OPEN_MINIPLAYER -> stringResource(R.string.settings_notification_tap_open_miniplayer)
    NotificationTapAction.OPEN_QUEUE -> stringResource(R.string.settings_notification_tap_open_queue)
}
