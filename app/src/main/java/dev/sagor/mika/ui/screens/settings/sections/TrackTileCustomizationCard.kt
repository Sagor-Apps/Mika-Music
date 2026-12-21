package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaSlimSlider
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.HighlightableSectionWrapper
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlin.math.roundToInt

private const val DEFAULT_THUMB_SIZE_DP = 54
private const val DEFAULT_TILE_HEIGHT_DP = 64

@Composable
internal fun TrackTileCustomizationCard(
    settings: AppSettings,
    accent: Color,
    highlighted: Boolean,
    activeHighlightKey: String? = null,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    onSetForceSquaredTrackThumbnail: (Boolean) -> Unit,
    onSetTrackThumbnailSizeDp: (Int) -> Unit,
    onSetTrackTileHeightDp: (Int) -> Unit,
    onSetTrackSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit,
    onSetListArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var swipeExpanded by remember { mutableStateOf(true) }
    var gesturesExpanded by remember { mutableStateOf(true) }
    var showThumbSizeDialog by remember { mutableStateOf(false) }
    var showTileHeightDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pendingExpandGroupKey) {
        if (pendingExpandGroupKey == "track_tile_customization") {
            expanded = true
            onConsumedExpandKey()
        }
    }

    val effectiveThumbSize = if (settings.trackThumbnailSizeDp > 0) {
        settings.trackThumbnailSizeDp
    } else {
        DEFAULT_THUMB_SIZE_DP
    }
    val effectiveTileHeight = if (settings.trackTileHeightDp > 0) {
        settings.trackTileHeightDp
    } else {
        DEFAULT_TILE_HEIGHT_DP
    }

    if (showThumbSizeDialog) {
        NumericSliderSettingDialog(
            title = "Size of Track Thumbnail",
            initialValue = effectiveThumbSize,
            defaultValue = DEFAULT_THUMB_SIZE_DP,
            valueRange = 36f..80f,
            accent = accent,
            unit = "dp",
            sliderTestTag = "track_thumb_size_slider",
            onConfirm = { newVal ->
                onSetTrackThumbnailSizeDp(newVal)
                showThumbSizeDialog = false
            },
            onReset = {
                onSetTrackThumbnailSizeDp(0)
                showThumbSizeDialog = false
            },
            onDismiss = { showThumbSizeDialog = false }
        )
    }

    if (showTileHeightDialog) {
        NumericSliderSettingDialog(
            title = "Height of Track Tile",
            initialValue = effectiveTileHeight,
            defaultValue = DEFAULT_TILE_HEIGHT_DP,
            valueRange = 48f..96f,
            accent = accent,
            unit = "dp",
            sliderTestTag = "track_tile_height_slider",
            onConfirm = { newVal ->
                onSetTrackTileHeightDp(newVal)
                showTileHeightDialog = false
            },
            onReset = {
                onSetTrackTileHeightDp(0)
                showTileHeightDialog = false
            },
            onDismiss = { showTileHeightDialog = false }
        )
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "track_tile_chevron"
    )
    val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)

    HighlightableSectionWrapper(highlighted = highlighted) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("track_tile_customization_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("track_tile_customization_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.TrackTile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(mikaScaledIcon(22.dp))
                    )
                    Text(
                        text = "Track Tile Customization",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = MikaIcons.ArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }

                AnimatedVisibility(visible = expanded) {
                    IndentedGuideColumn(
                        guideColor = guideColor,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    ) {
                        SettingsHighlightableRow(highlighted = activeHighlightKey == "force_squared_track_thumbnail") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSetForceSquaredTrackThumbnail(!settings.forceSquaredTrackThumbnail)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Crop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(20.dp))
                                )
                                Text(
                                    text = "Force Squared Track Thumbnail",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                MikaSwitch(
                                    checked = settings.forceSquaredTrackThumbnail,
                                    onCheckedChange = onSetForceSquaredTrackThumbnail,
                                    modifier = Modifier.testTag("force_squared_thumb_switch")
                                )
                            }
                        }

                        SettingsHighlightableRow(highlighted = activeHighlightKey == "track_thumbnail_size") {
                            NumericValueSettingRow(
                                icon = MikaIcons.MaximizeSquare,
                                title = "Size of Track Thumbnail",
                                valueText = effectiveThumbSize.toString(),
                                onClick = { showThumbSizeDialog = true },
                                modifier = Modifier.testTag("track_thumb_size_row")
                            )
                        }

                        SettingsHighlightableRow(highlighted = activeHighlightKey == "track_tile_height") {
                            NumericValueSettingRow(
                                icon = MikaIcons.VerticalResize,
                                title = "Height of Track Tile",
                                valueText = effectiveTileHeight.toString(),
                                onClick = { showTileHeightDialog = true },
                                modifier = Modifier.testTag("track_tile_height_row")
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        NestedCollapsibleSubGroup(
                            icon = MikaIcons.SwapHorizontal,
                            title = "Swipe Actions",
                            expanded = swipeExpanded,
                            onToggle = { swipeExpanded = !swipeExpanded },
                            guideColor = guideColor,
                            headerTestTag = "track_tile_swipe_actions_header"
                        ) {
                            val swipeOptions = remember {
                                TrackSwipeAction.entries.map { action ->
                                    SettingsDropdownOption(
                                        value = action,
                                        label = action.label,
                                        testTag = "tile_swipe_${action.name.lowercase()}"
                                    )
                                }
                            }
                            SettingsDropdownRow(
                                title = "Left Action",
                                selectedValue = settings.swipeLeftAction,
                                options = swipeOptions,
                                onSelect = { onSetTrackSwipeActions(it, null) },
                                leadingIcon = MikaIcons.ArrowLeft,
                                rowTestTag = "tile_swipe_left_dropdown",
                                popupTestTag = "tile_swipe_left_popup",
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            )
                            SettingsDropdownRow(
                                title = "Right Action",
                                selectedValue = settings.swipeRightAction,
                                options = swipeOptions,
                                onSelect = { onSetTrackSwipeActions(null, it) },
                                leadingIcon = MikaIcons.ArrowRight,
                                rowTestTag = "tile_swipe_right_dropdown",
                                popupTestTag = "tile_swipe_right_popup",
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        NestedCollapsibleSubGroup(
                            icon = MikaIcons.ArtworkImage,
                            title = "Artwork Gestures",
                            expanded = gesturesExpanded,
                            onToggle = { gesturesExpanded = !gesturesExpanded },
                            guideColor = guideColor,
                            headerTestTag = "track_tile_artwork_gestures_header"
                        ) {
                            val gestureOptions = remember {
                                ArtworkGestureAction.entries.map { action ->
                                    SettingsDropdownOption(
                                        value = action,
                                        label = action.label,
                                        testTag = "tile_art_gesture_${action.name.lowercase()}"
                                    )
                                }
                            }
                            SettingsDropdownRow(
                                title = "Tap Action",
                                selectedValue = settings.listArtworkTapAction,
                                options = gestureOptions,
                                onSelect = { onSetListArtworkGestures(it, null, null, null) },
                                leadingIcon = MikaIcons.TouchTap,
                                rowTestTag = "tile_artwork_tap_dropdown",
                                popupTestTag = "tile_artwork_tap_popup",
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            )
                            SettingsDropdownRow(
                                title = "Long-Press Action",
                                selectedValue = settings.listArtworkLongPressAction,
                                options = gestureOptions,
                                onSelect = { onSetListArtworkGestures(null, null, it, null) },
                                leadingIcon = MikaIcons.LongPress,
                                rowTestTag = "tile_artwork_long_press_dropdown",
                                popupTestTag = "tile_artwork_long_press_popup",
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun IndentedGuideColumn(
    guideColor: Color,
    modifier: Modifier = Modifier,
    startIndentDp: Float = 16f,
    contentGapDp: Float = 14f,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndentDp.dp)
            .drawBehind {
                val insetY = 6.dp.toPx()
                drawLine(
                    color = guideColor,
                    start = Offset(0f, insetY),
                    end = Offset(0f, (size.height - insetY).coerceAtLeast(insetY)),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(start = contentGapDp.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
private fun NumericValueSettingRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(20.dp))
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 6.dp)
        )
    }
}

@Composable
private fun NestedCollapsibleSubGroup(
    icon: ImageVector,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    guideColor: Color,
    headerTestTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "nested_subgroup_chevron_$title"
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag(headerTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(20.dp))
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = MikaIcons.ArrowDown,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(rotation)
                )
            }
            AnimatedVisibility(visible = expanded) {
                IndentedGuideColumn(
                    guideColor = guideColor,
                    startIndentDp = 12f,
                    contentGapDp = 12f,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun NumericSliderSettingDialog(
    title: String,
    initialValue: Int,
    defaultValue: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    unit: String,
    sliderTestTag: String,
    onConfirm: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(initialValue) { mutableFloatStateOf(initialValue.toFloat()) }
    val rounded = draft.roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$rounded $unit",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MikaSlimSlider(
                    value = draft,
                    onValueChange = { draft = it },
                    valueRange = valueRange,
                    accentColor = accent,
                    throttleMs = 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(sliderTestTag)
                )
                Text(
                    text = "Default: $defaultValue $unit",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onReset) {
                    Text("Reset", fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(rounded) }) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }
    )
}
