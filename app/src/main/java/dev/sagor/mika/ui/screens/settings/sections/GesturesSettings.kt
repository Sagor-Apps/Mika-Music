package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow

internal fun LazyListScope.settingsGesturesCategoryItems(
    settings: AppSettings,
    activeHighlightKey: String?,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    onSetPlayerArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit,
    onResetPlayerArtworkGestures: () -> Unit,
    onSetListArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit,
    onResetListArtworkGestures: () -> Unit,
    onSetSwipeToOpenDrawer: (Boolean) -> Unit,
    onSetTrackSwipeEnabled: (Boolean) -> Unit,
    onSetTrackSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit,
    onSetQueueSwipeEnabled: (Boolean) -> Unit,
    onSetQueueSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit
) {
    item {
        SettingsHighlightableRow(highlighted = activeHighlightKey == "player_artwork_gestures") {
            PlayerArtworkGesturesCollapsibleCard(
                settings = settings,
                pendingExpandGroupKey = pendingExpandGroupKey,
                onConsumedExpandKey = onConsumedExpandKey,
                onSelectTapAction = { onSetPlayerArtworkGestures(it, null, null, null) },
                onSelectDoubleTapAction = { onSetPlayerArtworkGestures(null, it, null, null) },
                onSelectLongPressAction = { onSetPlayerArtworkGestures(null, null, it, null) },
                onSelectSwipeAction = { onSetPlayerArtworkGestures(null, null, null, it) },
                onReset = onResetPlayerArtworkGestures
            )
        }
    }

    item {
        SettingsHighlightableRow(highlighted = activeHighlightKey == "list_artwork_gestures") {
            ListArtworkGesturesCollapsibleCard(
                settings = settings,
                pendingExpandGroupKey = pendingExpandGroupKey,
                onConsumedExpandKey = onConsumedExpandKey,
                onSelectTapAction = { onSetListArtworkGestures(it, null, null, null) },
                onSelectDoubleTapAction = { onSetListArtworkGestures(null, it, null, null) },
                onSelectLongPressAction = { onSetListArtworkGestures(null, null, it, null) },
                onSelectSwipeAction = { onSetListArtworkGestures(null, null, null, it) },
                onReset = onResetListArtworkGestures
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Track & Drawer Swipe Gestures",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "swipe_open_drawer") {
                SettingsSwitchRowWithSubtitle(
                    title = "Swipe Screen Edge to Open Drawer",
                    subtitle = "Disable if edge swipes conflict with song row swipe gestures",
                    checked = settings.swipeToOpenDrawer,
                    onCheckedChange = onSetSwipeToOpenDrawer,
                    modifier = Modifier.testTag("swipe_open_drawer_switch")
                )
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "track_swipe") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsSwitchRowWithSubtitle(
                        title = "Enable Track Swipe Gestures",
                        subtitle = "Swipe song rows left or right to queue, favorite, tag, or share",
                        checked = settings.trackSwipeEnabled,
                        onCheckedChange = onSetTrackSwipeEnabled,
                        modifier = Modifier.testTag("track_swipe_enabled_switch")
                    )
                    AnimatedVisibility(visible = settings.trackSwipeEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SwipeActionDropdownSelector(
                                title = "Swipe Track Right Action",
                                selectedAction = settings.swipeRightAction,
                                onSelectAction = { onSetTrackSwipeActions(null, it) },
                                isQueueContext = false,
                                tagPrefix = "track_swipe_right"
                            )
                            SwipeActionDropdownSelector(
                                title = "Swipe Track Left Action",
                                selectedAction = settings.swipeLeftAction,
                                onSelectAction = { onSetTrackSwipeActions(it, null) },
                                isQueueContext = false,
                                tagPrefix = "track_swipe_left"
                            )
                        }
                    }
                }
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Queue Swipe Gestures",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "queue_swipe") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsSwitchRowWithSubtitle(
                        title = "Queue Swipe Gestures",
                        subtitle = "Configure separate left and right swipe actions for tracks in the Play Queue",
                        checked = settings.queueSwipeEnabled,
                        onCheckedChange = onSetQueueSwipeEnabled,
                        modifier = Modifier.testTag("queue_swipe_enabled_switch")
                    )
                    AnimatedVisibility(visible = settings.queueSwipeEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SwipeActionDropdownSelector(
                                title = "Swipe Queue Right Action",
                                selectedAction = settings.queueSwipeRightAction,
                                onSelectAction = { onSetQueueSwipeActions(null, it) },
                                isQueueContext = true,
                                tagPrefix = "queue_swipe_right"
                            )
                            SwipeActionDropdownSelector(
                                title = "Swipe Queue Left Action",
                                selectedAction = settings.queueSwipeLeftAction,
                                onSelectAction = { onSetQueueSwipeActions(it, null) },
                                isQueueContext = true,
                                tagPrefix = "queue_swipe_left"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerArtworkGesturesCollapsibleCard(
    settings: AppSettings,
    pendingExpandGroupKey: String? = null,
    onConsumedExpandKey: () -> Unit = {},
    onSelectTapAction: (ArtworkGestureAction) -> Unit,
    onSelectDoubleTapAction: (ArtworkGestureAction) -> Unit,
    onSelectLongPressAction: (ArtworkGestureAction) -> Unit,
    onSelectSwipeAction: (ArtworkGestureAction) -> Unit,
    onReset: () -> Unit
) {
    ContextArtworkGesturesCard(
        title = "Full-Screen Player Artwork Gestures",
        subtitle = "Tap, double-tap, long-press & swipe on the player cover",
        icon = MikaIcons.Disc,
        groupKey = "player_artwork_gestures",
        pendingExpandGroupKey = pendingExpandGroupKey,
        onConsumedExpandKey = onConsumedExpandKey,
        tapAction = settings.playerArtworkTapAction,
        doubleTapAction = settings.playerArtworkDoubleTapAction,
        longPressAction = settings.playerArtworkLongPressAction,
        swipeAction = settings.playerArtworkSwipeAction,
        onSelectTapAction = onSelectTapAction,
        onSelectDoubleTapAction = onSelectDoubleTapAction,
        onSelectLongPressAction = onSelectLongPressAction,
        onSelectSwipeAction = onSelectSwipeAction,
        onReset = onReset,
        cardTestTag = "player_artwork_gestures_card"
    )
}

@Composable
internal fun ListArtworkGesturesCollapsibleCard(
    settings: AppSettings,
    pendingExpandGroupKey: String? = null,
    onConsumedExpandKey: () -> Unit = {},
    onSelectTapAction: (ArtworkGestureAction) -> Unit,
    onSelectDoubleTapAction: (ArtworkGestureAction) -> Unit,
    onSelectLongPressAction: (ArtworkGestureAction) -> Unit,
    onSelectSwipeAction: (ArtworkGestureAction) -> Unit,
    onReset: () -> Unit
) {
    ContextArtworkGesturesCard(
        title = "Song List Artwork Gestures",
        subtitle = "Tap, double-tap, long-press & swipe on list thumbnails",
        icon = MikaIcons.MusicNote,
        groupKey = "list_artwork_gestures",
        pendingExpandGroupKey = pendingExpandGroupKey,
        onConsumedExpandKey = onConsumedExpandKey,
        tapAction = settings.listArtworkTapAction,
        doubleTapAction = settings.listArtworkDoubleTapAction,
        longPressAction = settings.listArtworkLongPressAction,
        swipeAction = settings.listArtworkSwipeAction,
        onSelectTapAction = onSelectTapAction,
        onSelectDoubleTapAction = onSelectDoubleTapAction,
        onSelectLongPressAction = onSelectLongPressAction,
        onSelectSwipeAction = onSelectSwipeAction,
        onReset = onReset,
        cardTestTag = "list_artwork_gestures_card"
    )
}

@Composable
private fun ContextArtworkGesturesCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    groupKey: String,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    tapAction: ArtworkGestureAction,
    doubleTapAction: ArtworkGestureAction,
    longPressAction: ArtworkGestureAction,
    swipeAction: ArtworkGestureAction,
    onSelectTapAction: (ArtworkGestureAction) -> Unit,
    onSelectDoubleTapAction: (ArtworkGestureAction) -> Unit,
    onSelectLongPressAction: (ArtworkGestureAction) -> Unit,
    onSelectSwipeAction: (ArtworkGestureAction) -> Unit,
    onReset: () -> Unit,
    cardTestTag: String
) {
    var expanded by remember(groupKey) { mutableStateOf(true) }
    LaunchedEffect(pendingExpandGroupKey, groupKey) {
        if (pendingExpandGroupKey == groupKey) {
            expanded = true
            onConsumedExpandKey()
        }
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "artwork_gesture_chevron_$groupKey"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = Modifier.testTag(cardTestTag)
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MikaTooltipIconButton(
                    description = "Reset $title",
                    onClick = onReset,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(MikaIcons.Restore, contentDescription = "Reset $title", modifier = Modifier.size(19.dp))
                }
                Icon(
                    imageVector = MikaIcons.ArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                ) {
                    ArtworkGestureDropdownRow(
                        icon = MikaIcons.Disc,
                        label = "Tap Action",
                        currentAction = tapAction,
                        onSelect = onSelectTapAction,
                        testTag = "${groupKey}_tap"
                    )
                    ArtworkGestureDropdownRow(
                        icon = MikaIcons.Lyrics,
                        label = "Double-Tap Action",
                        currentAction = doubleTapAction,
                        onSelect = onSelectDoubleTapAction,
                        testTag = "${groupKey}_double_tap"
                    )
                    ArtworkGestureDropdownRow(
                        icon = MikaIcons.Shield,
                        label = "Long-Press Action",
                        currentAction = longPressAction,
                        onSelect = onSelectLongPressAction,
                        testTag = "${groupKey}_long_press"
                    )
                    ArtworkGestureDropdownRow(
                        icon = MikaIcons.SwapHorizontal,
                        label = "Swipe Action",
                        currentAction = swipeAction,
                        onSelect = onSelectSwipeAction,
                        testTag = "${groupKey}_swipe"
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtworkGestureDropdownRow(
    icon: ImageVector,
    label: String,
    currentAction: ArtworkGestureAction,
    onSelect: (ArtworkGestureAction) -> Unit,
    testTag: String
) {
    SettingsDropdownRow(
        title = label,
        selectedValue = currentAction,
        options = ArtworkGestureAction.entries.map { action ->
            SettingsDropdownOption(
                value = action,
                label = action.label,
                testTag = "${testTag}_${action.name.lowercase()}"
            )
        },
        onSelect = onSelect,
        leadingIcon = icon,
        rowTestTag = testTag,
        popupTestTag = "${testTag}_popup",
        contentPadding = PaddingValues(vertical = 8.dp)
    )
}

@Composable
private fun SwipeActionDropdownSelector(
    title: String,
    selectedAction: TrackSwipeAction,
    onSelectAction: (TrackSwipeAction) -> Unit,
    isQueueContext: Boolean,
    tagPrefix: String
) {
    val options = remember(isQueueContext, tagPrefix) {
        TrackSwipeAction.entries.map { action ->
            val displayLabel = if (isQueueContext && action == TrackSwipeAction.TRASH) {
                "Remove from Queue"
            } else {
                action.label
            }
            SettingsDropdownOption(
                value = action,
                label = displayLabel,
                testTag = "${tagPrefix}_${action.name.lowercase()}"
            )
        }
    }
    SettingsDropdownRow(
        title = title,
        selectedValue = selectedAction,
        options = options,
        onSelect = onSelectAction,
        rowTestTag = "${tagPrefix}_dropdown",
        popupTestTag = "${tagPrefix}_popup"
    )
}
