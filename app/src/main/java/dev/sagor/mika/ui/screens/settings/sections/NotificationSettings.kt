package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsIconSwitchRow

internal fun LazyListScope.settingsNotificationCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    onSetNotificationStyle: (NotificationStyle) -> Unit,
    onSetNotificationLockScreenControls: (Boolean) -> Unit,
    onSetNotificationShowArtwork: (Boolean) -> Unit,
    onSetNotificationButtons: (
        previous: Boolean?,
        playPause: Boolean?,
        next: Boolean?,
        favorite: Boolean?,
        close: Boolean?
    ) -> Unit
) {
    item {
        SettingsSectionCard(
            title = "Notification Style",
            highlighted = activeHighlightKey == "notification_style"
        ) {
            Text(
                text = "Choose how the media player notification displays controls and actions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NotificationStyle.entries.forEach { style ->
                    val selected = settings.notificationStyle == style
                    Surface(
                        onClick = { onSetNotificationStyle(style) },
                        shape = RoundedCornerShape(12.dp),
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
                            .testTag("notification_style_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.NotificationCard,
                                contentDescription = null,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = MikaIcons.Check,
                                    contentDescription = "Selected",
                                    tint = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Lock Screen & Artwork",
            highlighted = activeHighlightKey == "notification_visibility"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Show Controls on Lock Screen",
                subtitle = "Display playback controls when your device is locked",
                checked = settings.showNotificationControlsOnLockScreen,
                onCheckedChange = onSetNotificationLockScreenControls,
                modifier = Modifier.testTag("notification_lock_screen_switch")
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsSwitchRowWithSubtitle(
                title = "Show Artwork in Notification",
                subtitle = "Include track album cover inside the media notification shade",
                checked = settings.showNotificationArtwork,
                onCheckedChange = onSetNotificationShowArtwork,
                modifier = Modifier.testTag("notification_artwork_switch")
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Notification Controls",
            highlighted = activeHighlightKey == "notification_controls"
        ) {
            Text(
                text = "Toggle individual transport and quick action buttons in the media notification.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingsIconSwitchRow(
                icon = MikaIcons.PreviousBold,
                title = "Previous",
                subtitle = "Jump to previous track or restart current track",
                checked = settings.notificationShowPrevious,
                onCheckedChange = { onSetNotificationButtons(it, null, null, null, null) },
                switchTestTag = "notification_btn_previous_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsIconSwitchRow(
                icon = MikaIcons.PlayBold,
                title = "Play / Pause",
                subtitle = "Primary transport play and pause toggle",
                checked = settings.notificationShowPlayPause,
                onCheckedChange = { onSetNotificationButtons(null, it, null, null, null) },
                switchTestTag = "notification_btn_play_pause_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsIconSwitchRow(
                icon = MikaIcons.NextBold,
                title = "Next",
                subtitle = "Skip to next track in queue",
                checked = settings.notificationShowNext,
                onCheckedChange = { onSetNotificationButtons(null, null, it, null, null) },
                switchTestTag = "notification_btn_next_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsIconSwitchRow(
                icon = MikaIcons.HeartLinear,
                title = "Favorite",
                subtitle = "Like or unlike the current song directly from the notification",
                checked = settings.notificationShowFavorite,
                onCheckedChange = { onSetNotificationButtons(null, null, null, it, null) },
                switchTestTag = "notification_btn_favorite_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsIconSwitchRow(
                icon = MikaIcons.Close,
                title = "Close",
                subtitle = "Stop playback and dismiss the notification",
                checked = settings.notificationShowClose,
                onCheckedChange = { onSetNotificationButtons(null, null, null, null, it) },
                switchTestTag = "notification_btn_close_switch"
            )
        }
    }
}
