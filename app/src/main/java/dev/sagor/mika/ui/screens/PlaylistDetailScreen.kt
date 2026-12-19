package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.CreateOrRenamePlaylistDialog
import dev.sagor.mika.ui.components.MikaReorderHandle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.SubpageHeader
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaReorderLongPressDrag
import dev.sagor.mika.ui.components.rememberMikaReorderableState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaSubpageHeaderStyles
import dev.sagor.mika.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist?,
    allSongs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>, Boolean) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onAddSongs: (List<Long>) -> Unit,
    onRemoveSong: (Long) -> Unit,
    onReorderSongs: (List<Long>) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    selectedSongIds: Set<Long> = emptySet(),
    onToggleSongSelection: (Long) -> Unit = {},
    onSelectAllVisible: (List<Song>) -> Unit = {},
    onInvertSelection: (List<Song>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBulkFavorite: () -> Unit = {},
    onBulkEditTags: () -> Unit = {},
    onBulkAddToQueue: () -> Unit = {},
    onBulkAddToPlaylist: () -> Unit = {},
    onBulkCopyOrMove: () -> Unit = {},
    onBulkHide: () -> Unit = {},
    onBulkMoveToTrash: () -> Unit = {},
    onSongMoreClick: ((Song) -> Unit)? = null,
    existingNamesLowercase: Set<String> = emptySet()
) {
    LaunchedEffect(playlist == null) {
        if (playlist == null) onBack()
    }
    if (playlist == null) return

    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    var showAddPicker by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }

    if (showRename) {
        CreateOrRenamePlaylistDialog(
            title = "Rename Playlist",
            initialName = playlist.name,
            confirmLabel = "Save",
            existingNamesLowercase = existingNamesLowercase,
            excludeOriginalName = playlist.name,
            onConfirm = onRenamePlaylist,
            onDismiss = { showRename = false }
        )
    }

    if (showAddPicker) {
        var pickedIds by remember { mutableStateOf(emptySet<Long>()) }
        ModalBottomSheet(onDismissRequest = { showAddPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Songs (${pickedIds.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = {
                            onAddSongs(pickedIds.toList())
                            showAddPicker = false
                        },
                        enabled = pickedIds.isNotEmpty()
                    ) {
                        Text("Add")
                    }
                }
                LazyColumn(modifier = Modifier.height(380.dp)) {
                    items(allSongs, key = { it.id }, contentType = { "song_pick_row" }) { song ->
                        val checked = song.id in pickedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pickedIds = if (checked) pickedIds - song.id else pickedIds + song.id
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Spacer(Modifier.width(10.dp))
                            TrackArtwork(song = song, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    song.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(playlist.songs) },
                    onInvertSelection = { onInvertSelection(playlist.songs) },
                    onBulkFavorite = onBulkFavorite,
                    onBulkEditTags = onBulkEditTags,
                    onBulkAddToQueue = onBulkAddToQueue,
                    onBulkAddToPlaylist = onBulkAddToPlaylist,
                    onBulkCopyOrMove = onBulkCopyOrMove,
                    onBulkHide = onBulkHide,
                    onBulkMoveToTrash = onBulkMoveToTrash,
                    applyStatusBarsPadding = true
                )
            } else {
                MikaScreenHeader(
                    title = playlist.name,
                    onNavigationClick = onBack,
                    actions = {
                        TextButton(onClick = { isReorderMode = !isReorderMode }) {
                            Text(if (isReorderMode) "Done" else "Reorder")
                        }
                        MikaTooltipIconButton(description = "Rename playlist", onClick = { showRename = true }, modifier = Modifier.size(48.dp)) {
                            Icon(MikaIcons.Edit, contentDescription = "Rename playlist", modifier = Modifier.size(22.dp))
                        }
                        MikaTooltipIconButton(description = "Add songs", onClick = { showAddPicker = true }, modifier = Modifier.size(48.dp)) {
                            Icon(MikaIcons.Add, contentDescription = "Add songs", modifier = Modifier.size(24.dp))
                        }
                    }
                )
            }
        }
    ) { padding ->
        val detailListState = rememberLazyListState()
        val disambiguatedEntries = remember(playlist.songs) {
            val songKeyOccurrence = HashMap<Long, Int>(playlist.songs.size)
            playlist.songs.map { song ->
                val count = (songKeyOccurrence[song.id] ?: 0) + 1
                songKeyOccurrence[song.id] = count
                "${song.id}_$count" to song
            }
        }
        val reorderState = rememberMikaReorderableState(
            items = disambiguatedEntries,
            keySelector = { it.first },
            spacing = 8.dp,
            lazyListState = detailListState,
            onCommitOrder = { ordered, _, _ ->
                onReorderSongs(ordered.map { it.second.id })
            }
        )
        MikaVerticalFastScroller(
            listState = detailListState,
            totalItems = playlist.songs.size + 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = detailListState,
                userScrollEnabled = reorderState.draggingKey == null,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "playlist_detail_header") {
                    val representative = playlist.songs.firstOrNull { it.hasArtwork } ?: playlist.songs.firstOrNull()
                    SubpageHeader(
                        style = LocalMikaSubpageHeaderStyles.current.playlist,
                        title = playlist.name,
                        subtitle = "${playlist.songCount} tracks · ${Formatters.formatDuration(playlist.totalDurationMs)}",
                        backdropSong = representative,
                        onPlayAll = { onPlayAll(playlist.songs, false) },
                        onShuffle = { onPlayAll(playlist.songs, true) },
                        actionsEnabled = playlist.songs.isNotEmpty(),
                        artworkContent = { artModifier, radius ->
                            PlaylistCollageArtwork(
                                songs = playlist.songs,
                                cornerRadius = radius,
                                modifier = artModifier
                            )
                        }
                    )
                }

                if (reorderState.items.isEmpty()) {
                    item(key = "playlist_detail_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("This playlist is empty", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { showAddPicker = true }) {
                                Text("Add Songs")
                            }
                        }
                    }
                } else {
                    itemsIndexed(reorderState.items, key = { _, entry -> entry.first }, contentType = { _, _ -> "playlist_song_row" }) { _, entry ->
                        val entryKey = entry.first
                        val song = entry.second
                        val isCurrent = song.id == currentSongId
                        val isSelected = song.id in selectedSongIds
                        val isDragging = isReorderMode && reorderState.isDraggingKey(entryKey)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isDragging) Modifier
                                    else Modifier.animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = null,
                                        placementSpec = spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioNoBouncy
                                        )
                                    )
                                )
                                .zIndex(if (isDragging) 10f else 0f)
                                .onSizeChanged { size ->
                                    if (size.height > 0) {
                                        reorderState.itemHeights[entryKey] = size.height
                                        reorderState.fallbackItemHeightPx = size.height.toFloat()
                                    }
                                }
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = reorderState.dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        shadowElevation = 12f
                                    }
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                        else -> Color.Transparent
                                    }
                                )
                                .then(
                                    when {
                                        isDragging -> Modifier.border(
                                            width = 1.5.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        isSelected -> Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        else -> Modifier
                                    }
                                )
                                .mikaReorderLongPressDrag(
                                    state = reorderState,
                                    itemKey = entryKey,
                                    enabled = isReorderMode && !isSelectionMode
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) onToggleSongSelection(song.id)
                                        else if (!isReorderMode) onPlaySong(song, playlist.songs)
                                    },
                                    onLongClick = {
                                        if (!isReorderMode) onToggleSongSelection(song.id)
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                song = song,
                                cornerRadius = 10.dp,
                                isCurrentTrack = isCurrent,
                                isPlaying = isPlaying,
                                modifier = Modifier.size(50.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (isSelectionMode) {
                                IconButton(
                                    onClick = { onToggleSongSelection(song.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) MikaIcons.TickCircle else MikaIcons.Check,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else if (isReorderMode) {
                                MikaReorderHandle(
                                    state = reorderState,
                                    itemKey = entryKey,
                                    contentDescription = "Drag to reorder ${song.title}",
                                    modifier = Modifier.testTag("playlist_drag_handle_${song.id}")
                                )
                            } else {
                                IconButton(onClick = { onRemoveSong(song.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        imageVector = MikaIcons.Remove,
                                        contentDescription = "Remove from playlist",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                onSongMoreClick?.let { moreClick ->
                                    IconButton(
                                        onClick = { moreClick(song) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("playlist_song_more_${song.id}")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.MoreVert,
                                            contentDescription = "Track options",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
