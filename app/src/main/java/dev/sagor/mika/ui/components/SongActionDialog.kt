package dev.sagor.mika.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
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
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.MikaMotion
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SongActionDialog(
    songs: List<Song>,
    isFavorite: Boolean,
    inDialogFeedback: String?,
    onClearFeedback: () -> Unit,
    onDismiss: () -> Unit,
    // Single-song callbacks
    onOpenSongInfo: () -> Unit,
    onGoToAlbum: () -> Unit,
    onAddAlbumToQueue: () -> Unit,
    onGoToArtist: () -> Unit,
    onAddArtistToQueue: () -> Unit,
    onGoToFolder: () -> Unit,
    onAddFolderToQueue: () -> Unit,
    onEditTags: () -> Unit,
    onOpenLyricsEditor: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNow: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSoftDelete: () -> Unit,
    onOpenMoodAndRating: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayLast: () -> Unit,
    // Multi-selection specific callbacks
    onHideSongs: () -> Unit,
    onShareSongs: () -> Unit
) {
    if (songs.isEmpty()) return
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

    LaunchedEffect(songs.map { it.id }) {
        isClosing = false
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = MikaMotion.EmphasizedDecelerate)
        )
    }

    LaunchedEffect(inDialogFeedback) {
        if (!inDialogFeedback.isNullOrBlank()) {
            delay(2200L)
            onClearFeedback()
        }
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

            // Backdrop dim scrim as a sibling behind the card (avoids merging card/snackbar semantics)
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

            val accent = MaterialTheme.colorScheme.primary
            val surfaceBrush = mikaColors.surfaceBrush(mikaColors.actionDialogSurface, alphaScale = 0.65f)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = mikaColors.actionDialogSurface,
                border = BorderStroke(1.dp, mikaColors.actionDialogBorder),
                shadowElevation = 10.dp,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 440.dp)
                    .heightIn(max = maxDialogHeight)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = progress
                    }
                    .pointerInput(Unit) { detectTapGestures { } }
                    .testTag("song_action_dialog")
            ) {
                Box(modifier = Modifier.background(surfaceBrush)) {
                if (songs.size == 1) {
                    val song = songs.first()
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // HEADER: cohesive elevated song showcase with artwork, metadata, duration pill, and chevron
                        val extLabel = remember(song.filePath) {
                            song.filePath.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..5 }
                        }
                        Surface(
                            onClick = { closeWithAnimation(onOpenSongInfo) },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (mikaColors.isDark) 0.56f else 0.86f),
                            border = BorderStroke(1.dp, accent.copy(alpha = if (mikaColors.isDark) 0.28f else 0.20f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)
                                .testTag("song_action_header")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(
                                                accent.copy(alpha = if (mikaColors.isDark) 0.14f else 0.08f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(
                                        song = song,
                                        cornerRadius = 14.dp,
                                        bitmapSizePx = 192,
                                        modifier = Modifier.size(60.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                lineHeight = 20.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist.ifBlank { "Unknown Artist" },
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = song.album.ifBlank { "Unknown Album" },
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = accent.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = buildString {
                                                        append(Formatters.formatDuration(song.durationMs))
                                                        if (extLabel != null) append(" · $extLabel")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = accent,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = accent.copy(alpha = 0.15f),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = MikaIcons.ArrowRight,
                                                contentDescription = "Song info",
                                                tint = accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // MENU ROWS (scrollable if constrained vertically)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        ) {
                            SongActionMenuRow(
                                icon = MikaIcons.Disc,
                                title = "Go to Album",
                                subtitle = song.album.ifBlank { "Unknown Album" },
                                onRowClick = { closeWithAnimation(onGoToAlbum) },
                                trailingIcon = MikaIcons.Add,
                                trailingContentDescription = "Add album songs to queue",
                                trailingTestTag = "song_action_add_album_queue",
                                onTrailingClick = onAddAlbumToQueue,
                                modifier = Modifier.testTag("song_action_go_album")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.User,
                                title = "Go to Artist",
                                subtitle = song.artist.ifBlank { "Unknown Artist" },
                                onRowClick = { closeWithAnimation(onGoToArtist) },
                                trailingIcon = MikaIcons.Add,
                                trailingContentDescription = "Add artist songs to queue",
                                trailingTestTag = "song_action_add_artist_queue",
                                onTrailingClick = onAddArtistToQueue,
                                modifier = Modifier.testTag("song_action_go_artist")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.Folder,
                                title = "Go to Folder",
                                subtitle = song.folderName.ifBlank { "Music" },
                                onRowClick = { closeWithAnimation(onGoToFolder) },
                                trailingIcon = MikaIcons.Add,
                                trailingContentDescription = "Add folder songs to queue",
                                trailingTestTag = "song_action_add_folder_queue",
                                onTrailingClick = onAddFolderToQueue,
                                modifier = Modifier.testTag("song_action_go_folder")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.TagEdit,
                                title = "Edit Tags",
                                subtitle = "Title, artist, album, cover & tags",
                                onRowClick = { closeWithAnimation(onEditTags) },
                                trailingIcon = MikaIcons.Lyrics,
                                trailingContentDescription = "Edit lyrics",
                                trailingTestTag = "song_action_lyrics_button",
                                onTrailingClick = { closeWithAnimation(onOpenLyricsEditor) },
                                modifier = Modifier.testTag("song_action_edit_tags")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.StyleTune,
                                title = "Advanced",
                                subtitle = "Clear, Move, Rename, Hide, Re-index & more",
                                onRowClick = { closeWithAnimation(onOpenAdvanced) },
                                modifier = Modifier.testTag("song_action_advanced")
                            )
                        }

                        // BOTTOM DOCK: unified surface pairing the 5 quick actions with Play Next | Play Last
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (mikaColors.isDark) 0.50f else 0.80f),
                            border = BorderStroke(0.9.dp, mikaColors.actionDialogBorder.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QuickActionIconButton(
                                        icon = MikaIcons.PlaylistAdd,
                                        contentDescription = "Add to playlist",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        onClick = { closeWithAnimation(onAddToPlaylist) },
                                        modifier = Modifier.testTag("quick_action_playlist")
                                    )
                                    QuickActionIconButton(
                                        icon = MikaIcons.PlayLinear,
                                        contentDescription = "Play",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        onClick = { closeWithAnimation(onPlayNow) },
                                        modifier = Modifier.testTag("quick_action_play")
                                    )
                                    QuickActionIconButton(
                                        icon = if (isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                        tint = if (isFavorite) accent else MaterialTheme.colorScheme.onSurface,
                                        containerColor = if (isFavorite) accent.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        onClick = onToggleFavorite,
                                        modifier = Modifier.testTag("quick_action_favorite")
                                    )
                                    QuickActionIconButton(
                                        icon = MikaIcons.Trash,
                                        contentDescription = "Delete to trash",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        onClick = { closeWithAnimation(onSoftDelete) },
                                        modifier = Modifier.testTag("quick_action_delete")
                                    )
                                    QuickActionIconButton(
                                        icon = MikaIcons.Mood,
                                        contentDescription = "Mood and rating",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        onClick = { closeWithAnimation(onOpenMoodAndRating) },
                                        modifier = Modifier.testTag("quick_action_mood")
                                    )
                                }
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = mikaColors.actionDialogBorder.copy(alpha = 0.55f),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BottomHalfAction(
                                        icon = MikaIcons.PlayNext,
                                        label = "Play Next",
                                        containerColor = accent,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        onClick = { closeWithAnimation(onPlayNext) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("song_action_play_next")
                                    )
                                    BottomHalfAction(
                                        icon = MikaIcons.Queue,
                                        label = "Play Last",
                                        containerColor = accent.copy(alpha = 0.14f),
                                        contentColor = accent,
                                        onClick = { closeWithAnimation(onPlayLast) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("song_action_play_last")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // MULTI-SELECTION MODE ("N songs" header + 6 actions ONLY)
                    val totalDurationMs = remember(songs) { songs.sumOf { it.durationMs } }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("song_action_multi_header"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MusicNote,
                                    contentDescription = "${songs.size} songs selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${songs.size} songs",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Total duration · ${Formatters.formatDuration(totalDurationMs)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                            SongActionMenuRow(
                                icon = MikaIcons.PlayNext,
                                title = "Play Next",
                                subtitle = "Insert after the currently playing song",
                                onRowClick = { closeWithAnimation(onPlayNext) },
                                modifier = Modifier.testTag("multi_action_play_next")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.Queue,
                                title = "Play Last",
                                subtitle = "Append to the end of the queue",
                                onRowClick = { closeWithAnimation(onPlayLast) },
                                modifier = Modifier.testTag("multi_action_play_last")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.PlaylistAdd,
                                title = "Add to Playlist",
                                subtitle = "Save selected tracks to a playlist",
                                onRowClick = { closeWithAnimation(onAddToPlaylist) },
                                modifier = Modifier.testTag("multi_action_playlist")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.EyeSlash,
                                title = "Hide",
                                subtitle = "Hide from the library, files stay on your phone",
                                onRowClick = { closeWithAnimation(onHideSongs) },
                                modifier = Modifier.testTag("multi_action_hide")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.Trash,
                                title = "Move to Trash",
                                subtitle = "Move selected tracks to app trash",
                                onRowClick = { closeWithAnimation(onSoftDelete) },
                                modifier = Modifier.testTag("multi_action_trash")
                            )
                            SongActionMenuRow(
                                icon = MikaIcons.Share,
                                title = "Share",
                                subtitle = "Send ${songs.size} audio files",
                                onRowClick = { closeWithAnimation(onShareSongs) },
                                modifier = Modifier.testTag("multi_action_share")
                            )
                        }
                    }
                }
                }
            }

            // In-dialog Snackbar pill for non-closing "+" actions so feedback renders above the dialog window
            AnimatedVisibility(
                visible = !inDialogFeedback.isNullOrBlank(),
                enter = fadeIn(tween(150)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 28.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.testTag("song_action_in_dialog_snackbar")
                ) {
                    Text(
                        text = inDialogFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SongActionMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onRowClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    trailingContentDescription: String? = null,
    trailingTestTag: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(14.dp))
            .heightIn(min = 54.dp)
            .clickable(onClick = onRowClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accent.copy(alpha = 0.11f),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingIcon != null && onTrailingClick != null) {
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(36.dp)
            ) {
                IconButton(
                    onClick = onTrailingClick,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (trailingTestTag != null) Modifier.testTag(trailingTestTag) else Modifier)
                ) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = trailingContentDescription ?: title,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(containerColor)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun BottomHalfAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
