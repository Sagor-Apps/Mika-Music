package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.NotificationActionButton
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsIconSwitchRow
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon

internal fun NotificationActionButton.iconVector(): ImageVector = when (this) {
    NotificationActionButton.FAVORITE -> MikaIcons.HeartLinear
    NotificationActionButton.STOP -> MikaIcons.Close
    NotificationActionButton.STOP_AFTER_THIS_TRACK -> MikaIcons.StopAfterTrack
    NotificationActionButton.SHUFFLE -> MikaIcons.Shuffle
    NotificationActionButton.REPEAT_MODE -> MikaIcons.Repeat
    NotificationActionButton.SEEK_BACKWARD -> MikaIcons.Replay
    NotificationActionButton.SEEK_FORWARD -> MikaIcons.Forward
    NotificationActionButton.PREVIOUS_CHAPTER -> MikaIcons.PrevChapter
    NotificationActionButton.NEXT_CHAPTER -> MikaIcons.NextChapter
    NotificationActionButton.SLEEP_TIMER -> MikaIcons.SleepTimer
    NotificationActionButton.ADD_TO_PLAYLIST -> MikaIcons.PlaylistAdd
    NotificationActionButton.ADD_BOOKMARK -> MikaIcons.BookmarkAdd
}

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
    ) -> Unit,
    onSetNotificationCustomButtons: (List<NotificationActionButton>) -> Unit = {}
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
        var showReorderDialog by remember { mutableStateOf(false) }

        if (showReorderDialog) {
            NotificationButtonsReorderDialog(
                initialSelected = settings.notificationCustomButtons,
                accent = accent,
                onDismiss = { showReorderDialog = false },
                onConfirm = { updated ->
                    onSetNotificationCustomButtons(updated)
                    showReorderDialog = false
                }
            )
        }

        SettingsSectionCard(
            title = "Notification Controls",
            highlighted = activeHighlightKey == "notification_controls"
        ) {
            Text(
                text = "Customize transport buttons and reorder custom notification actions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                onClick = { showReorderDialog = true },
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notification_buttons_reorderable_row")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.StyleTune,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notification buttons (Reorderable)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (settings.notificationCustomButtons.isEmpty()) {
                                    "Tap to pick and reorder custom actions"
                                } else {
                                    settings.notificationCustomButtons.joinToString(", ") { it.label }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${settings.notificationCustomButtons.size}/${NotificationActionButton.entries.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = MikaIcons.PrevLinear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = MikaIcons.PlayLinear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = MikaIcons.NextLinear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        settings.notificationCustomButtons.take(4).forEach { btn ->
                            Icon(
                                imageVector = btn.iconVector(),
                                contentDescription = btn.label,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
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

@Composable
private fun NotificationButtonsReorderDialog(
    initialSelected: List<NotificationActionButton>,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (List<NotificationActionButton>) -> Unit
) {
    val mikaColors = LocalMikaColors.current
    var selectedButtons by remember(initialSelected) { mutableStateOf(initialSelected) }
    val unselectedButtons = remember(selectedButtons) {
        NotificationActionButton.entries.filter { it !in selectedButtons }
    }

    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableIntStateOf(140) }

    val dialogContainer = if (mikaColors.isDark) {
        mikaColors.surfaceElevated
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val previewStripColor = if (mikaColors.isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val selectedRowColor = if (mikaColors.isDark) {
        accent.copy(alpha = 0.20f)
    } else {
        accent.copy(alpha = 0.14f)
    }
    val unselectedRowColor = MaterialTheme.colorScheme.surfaceVariant.copy(
        alpha = if (mikaColors.isDark) 0.36f else 0.52f
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = dialogContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 380.dp)
                .testTag("notification_buttons_reorder_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Notification buttons (Reorderable)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                // Live notification shade preview bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = previewStripColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notification_buttons_preview_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = MikaIcons.PrevLinear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Icon(
                            imageVector = MikaIcons.PlayLinear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Icon(
                            imageVector = MikaIcons.NextLinear,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        selectedButtons.take(4).forEach { btn ->
                            Icon(
                                imageVector = btn.iconVector(),
                                contentDescription = btn.label,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Scrollable list: numbered active items first (long-press drag or arrow reorder), unchecked below
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedButtons.forEachIndexed { index, button ->
                        val isDragging = draggedIndex == index
                        val elevation by animateDpAsState(
                            targetValue = if (isDragging) 6.dp else 0.dp,
                            label = "notif_btn_drag_elev"
                        )
                        val rowBg by animateColorAsState(
                            targetValue = if (isDragging) accent.copy(alpha = 0.28f) else selectedRowColor,
                            label = "notif_btn_row_bg"
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = rowBg,
                            tonalElevation = elevation,
                            border = BorderStroke(
                                width = if (isDragging) 1.5.dp else 1.dp,
                                color = accent.copy(alpha = if (isDragging) 0.85f else 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 2f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                }
                                .onSizeChanged { size ->
                                    if (size.height > 0) rowHeightPx = size.height
                                }
                                .pointerInput(selectedButtons) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggedIndex = selectedButtons.indexOf(button)
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            if (draggedIndex !in selectedButtons.indices) return@detectDragGesturesAfterLongPress
                                            dragOffsetY += dragAmount.y
                                            val threshold = (rowHeightPx * 0.72f).coerceAtLeast(48f)
                                            if (dragOffsetY > threshold && draggedIndex < selectedButtons.lastIndex) {
                                                val mutable = selectedButtons.toMutableList()
                                                val moved = mutable.removeAt(draggedIndex)
                                                mutable.add(draggedIndex + 1, moved)
                                                selectedButtons = mutable
                                                draggedIndex += 1
                                                dragOffsetY -= threshold
                                            } else if (dragOffsetY < -threshold && draggedIndex > 0) {
                                                val mutable = selectedButtons.toMutableList()
                                                val moved = mutable.removeAt(draggedIndex)
                                                mutable.add(draggedIndex - 1, moved)
                                                selectedButtons = mutable
                                                draggedIndex -= 1
                                                dragOffsetY += threshold
                                            }
                                        },
                                        onDragEnd = {
                                            draggedIndex = -1
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggedIndex = -1
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                                .clickable {
                                    selectedButtons = selectedButtons - button
                                }
                                .testTag("notif_action_item_${button.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = button.iconVector(),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = "${index + 1}. ${button.label}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selectedButtons.size > 1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(
                                            onClick = {
                                                if (index > 0) {
                                                    val mutable = selectedButtons.toMutableList()
                                                    val item = mutable.removeAt(index)
                                                    mutable.add(index - 1, item)
                                                    selectedButtons = mutable
                                                }
                                            },
                                            enabled = index > 0,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.ArrowUp,
                                                contentDescription = "Move ${button.label} up",
                                                tint = if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (index < selectedButtons.lastIndex) {
                                                    val mutable = selectedButtons.toMutableList()
                                                    val item = mutable.removeAt(index)
                                                    mutable.add(index + 1, item)
                                                    selectedButtons = mutable
                                                }
                                            },
                                            enabled = index < selectedButtons.lastIndex,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.ArrowDown,
                                                contentDescription = "Move ${button.label} down",
                                                tint = if (index < selectedButtons.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.Check,
                                        contentDescription = "Enabled",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    unselectedButtons.forEach { button ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = unselectedRowColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedButtons = selectedButtons + button
                                }
                                .testTag("notif_action_item_${button.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = button.iconVector(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = button.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .border(
                                            width = 1.5.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }

                // Bottom-right "Done" pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        onClick = { onConfirm(selectedButtons) },
                        shape = RoundedCornerShape(999.dp),
                        color = previewStripColor,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("notif_actions_done_button")
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

