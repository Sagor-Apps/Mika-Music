package dev.sagor.mika.ui.components

import android.media.RingtoneManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AdvancedDialog(
    song: Song,
    dominantColorArgb: Int?,
    isReindexingArtwork: Boolean = false,
    isReindexingMetadata: Boolean = false,
    onDismiss: () -> Unit,
    onOpenClearDialog: () -> Unit,
    onOpenMoveDialog: () -> Unit,
    onOpenRenameDialog: () -> Unit,
    onHideSong: () -> Unit,
    onSoftDelete: () -> Unit,
    onShare: () -> Unit,
    onOpenSetAsDialog: () -> Unit,
    onReindexArtwork: () -> Unit,
    onReindexMetadata: () -> Unit,
    onOpenColorPalette: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val scope = rememberCoroutineScope()
    val animProgress = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }

    val view = LocalView.current
    LaunchedEffect(view) {
        runCatching {
            (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        }
    }

    LaunchedEffect(song.id) {
        isClosing = false
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
        )
    }

    fun closeWithAnimation(afterClose: () -> Unit = {}) {
        if (isClosing) return
        isClosing = true
        scope.launch {
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
            onDismiss()
            afterClose()
        }
    }

    BackHandler(enabled = !isClosing) {
        closeWithAnimation()
    }

    val fileName = remember(song.filePath, song.title) {
        if (song.filePath.isNotBlank()) File(song.filePath).name else song.title
    }
    val circleColor = remember(song.customAccentArgb, dominantColorArgb, mikaColors.playerAccent) {
        when {
            song.customAccentArgb != 0L -> Color(song.customAccentArgb.toInt())
            dominantColorArgb != null -> Color(dominantColorArgb)
            else -> mikaColors.playerAccent
        }
    }

    Dialog(
        onDismissRequest = { closeWithAnimation() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val progress = animProgress.value
        val scale = 0.92f + (0.08f * progress)

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = maxHeight * 0.80f

            // Backdrop dim scrim as a sibling behind the card (avoids merging card/row semantics)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.40f * progress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { closeWithAnimation() }
                    )
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = mikaColors.actionDialogSurface,
                border = BorderStroke(1.dp, mikaColors.actionDialogBorder),
                shadowElevation = 6.dp,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 460.dp)
                    .heightIn(max = maxDialogHeight)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = progress
                    }
                    .pointerInput(Unit) { detectTapGestures { } }
                    .testTag("advanced_song_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Advanced",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { closeWithAnimation() },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Close,
                                contentDescription = "Close Advanced",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = mikaColors.actionDialogBorder.copy(alpha = 0.75f)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // 1. Clear
                        AdvancedDialogRow(
                            icon = MikaIcons.Cleaning,
                            title = "Clear",
                            subtitle = "Choose what to clear",
                            onClick = { closeWithAnimation(onOpenClearDialog) },
                            modifier = Modifier.testTag("advanced_row_clear")
                        )

                        // 2. Move
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable { closeWithAnimation(onOpenMoveDialog) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("advanced_row_move"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MikaIcons.FolderAdd,
                                contentDescription = "Move",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Move",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = song.folderPath.ifBlank { "/Music" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = { closeWithAnimation(onOpenMoveDialog) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("advanced_move_icon_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.ArrowRight,
                                    contentDescription = "Choose destination folder",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // 3. Rename
                        AdvancedDialogRow(
                            icon = MikaIcons.Edit,
                            title = "Rename",
                            subtitle = fileName,
                            onClick = { closeWithAnimation(onOpenRenameDialog) },
                            modifier = Modifier.testTag("advanced_row_rename")
                        )

                        // 4. Hide
                        AdvancedDialogRow(
                            icon = MikaIcons.EyeSlash,
                            title = "Hide",
                            subtitle = "Hide from the library, the file stays on your phone",
                            onClick = { closeWithAnimation(onHideSong) },
                            modifier = Modifier.testTag("advanced_row_hide")
                        )

                        // 5. Delete
                        AdvancedDialogRow(
                            icon = MikaIcons.Trash,
                            title = "Delete",
                            subtitle = "Move to app trash, can be restored later",
                            onClick = { closeWithAnimation(onSoftDelete) },
                            modifier = Modifier.testTag("advanced_row_delete")
                        )

                        // 6. Share
                        AdvancedDialogRow(
                            icon = MikaIcons.Share,
                            title = "Share",
                            subtitle = "Share audio file",
                            onClick = { closeWithAnimation(onShare) },
                            modifier = Modifier.testTag("advanced_row_share")
                        )

                        // 7. Set as
                        AdvancedDialogRow(
                            icon = MikaIcons.AudioSquare,
                            title = "Set as",
                            subtitle = "Ringtone, Notification, Alarm",
                            onClick = { closeWithAnimation(onOpenSetAsDialog) },
                            modifier = Modifier.testTag("advanced_row_set_as")
                        )

                        // 8. Re-index (Artwork x, Metadata x)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("advanced_row_reindex"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Re-index",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Re-index",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Re-scan artwork or metadata",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ReindexChip(
                                    label = "Artwork ×",
                                    isBusy = isReindexingArtwork,
                                    onClick = onReindexArtwork,
                                    modifier = Modifier.testTag("reindex_artwork_chip")
                                )
                                ReindexChip(
                                    label = "Metadata ×",
                                    isBusy = isReindexingMetadata,
                                    onClick = onReindexMetadata,
                                    modifier = Modifier.testTag("reindex_metadata_chip")
                                )
                            }
                        }

                        // 9. Color Palette
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable { closeWithAnimation(onOpenColorPalette) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("advanced_row_color_palette"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MikaIcons.Palette,
                                contentDescription = "Color Palette",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Color Palette",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (song.customAccentArgb != 0L) {
                                        "Custom player accent applied"
                                    } else {
                                        "Pick accent color for Player"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(circleColor)
                                    .border(
                                        width = 1.5.dp,
                                        color = mikaColors.actionDialogBorder,
                                        shape = CircleShape
                                    )
                                    .testTag("advanced_palette_preview_circle")
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedDialogRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReindexChip(
    label: String,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    Surface(
        onClick = onClick,
        enabled = !isBusy,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, mikaColors.actionDialogBorder),
        modifier = modifier.heightIn(min = 34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun ClearSongDataDialog(
    song: Song,
    clearArtworkCache: Boolean,
    clearPlayHistory: Boolean,
    clearListenCount: Boolean,
    clearTagsCache: Boolean,
    onToggleArtworkCache: (Boolean) -> Unit,
    onTogglePlayHistory: (Boolean) -> Unit,
    onToggleListenCount: (Boolean) -> Unit,
    onToggleTagsCache: (Boolean) -> Unit,
    onConfirmClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val hasSelection = clearArtworkCache || clearPlayHistory || clearListenCount || clearTagsCache

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = mikaColors.actionDialogSurface,
            border = BorderStroke(1.dp, mikaColors.actionDialogBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 400.dp)
                .testTag("clear_song_data_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Clear Track Data",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Choose cached or history entries to clear for \"${song.title}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
                ClearCheckboxRow(
                    label = "Artwork cache",
                    checked = clearArtworkCache,
                    onCheckedChange = onToggleArtworkCache,
                    modifier = Modifier.testTag("clear_check_artwork")
                )
                ClearCheckboxRow(
                    label = "Play history",
                    checked = clearPlayHistory,
                    onCheckedChange = onTogglePlayHistory,
                    modifier = Modifier.testTag("clear_check_history")
                )
                ClearCheckboxRow(
                    label = "Listen count",
                    checked = clearListenCount,
                    onCheckedChange = onToggleListenCount,
                    modifier = Modifier.testTag("clear_check_listen_count")
                )
                ClearCheckboxRow(
                    label = "Tags cache",
                    checked = clearTagsCache,
                    onCheckedChange = onToggleTagsCache,
                    modifier = Modifier.testTag("clear_check_tags")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirmClear,
                        enabled = hasSelection,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("clear_song_confirm")
                    ) {
                        Text("Clear Selected", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SetAsSoundDialog(
    song: Song,
    onSelectType: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = mikaColors.actionDialogSurface,
            border = BorderStroke(1.dp, mikaColors.actionDialogBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 380.dp)
                .testTag("set_as_sound_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                    Text(
                        text = "Set as",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = mikaColors.actionDialogBorder.copy(alpha = 0.7f))
                AdvancedDialogRow(
                    icon = MikaIcons.MusicNote,
                    title = "Ringtone",
                    subtitle = "Default incoming call ringtone",
                    onClick = { onSelectType(RingtoneManager.TYPE_RINGTONE) },
                    modifier = Modifier.testTag("set_as_ringtone")
                )
                AdvancedDialogRow(
                    icon = MikaIcons.AudioSquare,
                    title = "Notification",
                    subtitle = "Default notification sound",
                    onClick = { onSelectType(RingtoneManager.TYPE_NOTIFICATION) },
                    modifier = Modifier.testTag("set_as_notification")
                )
                AdvancedDialogRow(
                    icon = MikaIcons.Clock,
                    title = "Alarm",
                    subtitle = "Default alarm tone",
                    onClick = { onSelectType(RingtoneManager.TYPE_ALARM) },
                    modifier = Modifier.testTag("set_as_alarm")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongColorPaletteDialog(
    song: Song,
    swatches: List<ArtworkManager.SongPaletteSwatch>,
    isLoading: Boolean,
    onSelectAccentArgb: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = mikaColors.actionDialogSurface,
            border = BorderStroke(1.dp, mikaColors.actionDialogBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 420.dp)
                .testTag("song_color_palette_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Color Palette",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Apply an artwork swatch as Player accent for \"${song.title}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (swatches.isEmpty()) {
                    Text(
                        text = "No artwork swatches found for this track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        swatches.forEachIndexed { index, swatch ->
                            val swatchColor = Color(swatch.argb)
                            val isSelected = song.customAccentArgb != 0L &&
                                song.customAccentArgb.toInt() == swatch.argb
                            val checkTint = if (swatchColor.luminance() > 0.55f) Color.Black else Color.White

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectAccentArgb(swatch.argb.toLong())
                                    }
                                    .padding(4.dp)
                                    .testTag("palette_swatch_$index")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                mikaColors.actionDialogBorder
                                            },
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = "Selected swatch",
                                            tint = checkTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = swatch.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (song.customAccentArgb != 0L) {
                        TextButton(
                            onClick = { onSelectAccentArgb(0L) },
                            modifier = Modifier.testTag("palette_reset_default")
                        ) {
                            Text("Reset Default", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
