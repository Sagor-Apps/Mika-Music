package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrashedVideoRecord
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionAction
import dev.sagor.mika.ui.components.MikaSelectionBottomBar
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaDragSelectVertical
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters

private enum class TrashTab(val label: String) {
    ALL("All"),
    AUDIO("Audio"),
    VIDEOS("Videos")
}

private sealed interface TrashListEntry {
    val selectionKey: String
    val sortTimestampMs: Long

    data class AudioEntry(val song: Song) : TrashListEntry {
        override val selectionKey: String = "audio:${song.id}:${song.contentUri}"
        override val sortTimestampMs: Long =
            if (song.trashedAt > 0L) song.trashedAt else song.dateModifiedSec * 1000L
    }

    data class VideoEntry(val record: TrashedVideoRecord) : TrashListEntry {
        override val selectionKey: String = "video:${record.video.contentUri}"
        override val sortTimestampMs: Long =
            if (record.trashedAtMs > 0L) record.trashedAtMs else record.video.dateAddedSec * 1000L
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    trashedSongs: List<Song>,
    trashedVideos: List<TrashedVideoRecord> = emptyList(),
    currentSongId: Long? = null,
    isPlayingAudio: Boolean = false,
    currentVideoUri: String? = null,
    isPlayingVideo: Boolean = false,
    isRefreshing: Boolean = false,
    onRefreshTrash: () -> Unit = {},
    onBack: () -> Unit,
    onPlayTrashedSong: (Song, List<Song>) -> Unit = { _, _ -> },
    onPlayTrashedVideo: (VideoItem, List<VideoItem>) -> Unit = { _, _ -> },
    onRestoreSong: (Song) -> Unit,
    onRestoreSongs: (List<Song>) -> Unit = { list -> list.forEach(onRestoreSong) },
    onRestoreAll: () -> Unit,
    onPermanentDeleteSongs: (List<Song>) -> Unit,
    onRestoreVideo: (VideoItem) -> Unit = {},
    onRestoreVideos: (List<VideoItem>) -> Unit = { list -> list.forEach(onRestoreVideo) },
    onRestoreAllVideos: () -> Unit = {},
    onPermanentDeleteVideos: (List<VideoItem>) -> Unit = {}
) {
    var activeTab by remember { mutableStateOf(TrashTab.ALL) }
    var pendingDeleteMixed by remember { mutableStateOf<Pair<List<Song>, List<VideoItem>>?>(null) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dragSelectActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshTrash()
    }

    val audioEntries = remember(trashedSongs) {
        trashedSongs.map { TrashListEntry.AudioEntry(it) }
    }
    val videoEntries = remember(trashedVideos) {
        trashedVideos.map { TrashListEntry.VideoEntry(it) }
    }
    val allEntries = remember(audioEntries, videoEntries) {
        (audioEntries + videoEntries).sortedByDescending { it.sortTimestampMs }
    }

    val visibleEntries = remember(activeTab, allEntries, audioEntries, videoEntries) {
        when (activeTab) {
            TrashTab.ALL -> allEntries
            TrashTab.AUDIO -> audioEntries
            TrashTab.VIDEOS -> videoEntries
        }
    }

    LaunchedEffect(allEntries) {
        val valid = allEntries.mapTo(HashSet()) { it.selectionKey }
        selectedKeys = selectedKeys.intersect(valid)
        if (selectedKeys.isEmpty()) {
            dragSelectActive = false
        }
    }

    val isSelectionActive = selectedKeys.isNotEmpty()

    BackHandler(enabled = isSelectionActive) {
        selectedKeys = emptySet()
        dragSelectActive = false
    }

    val accent = MaterialTheme.colorScheme.primary
    val dangerColor = MaterialTheme.colorScheme.error
    val allTrashedVideos = remember(trashedVideos) { trashedVideos.map { it.video } }

    fun toggleKey(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }

    fun resolveSelectedTargets(): Pair<List<Song>, List<VideoItem>> {
        val songs = visibleEntries.filterIsInstance<TrashListEntry.AudioEntry>()
            .filter { it.selectionKey in selectedKeys }
            .map { it.song }
        val videos = visibleEntries.filterIsInstance<TrashListEntry.VideoEntry>()
            .filter { it.selectionKey in selectedKeys }
            .map { it.record.video }
        return songs to videos
    }

    pendingDeleteMixed?.let { (songsToDelete, videosToDelete) ->
        val total = songsToDelete.size + videosToDelete.size
        AlertDialog(
            onDismissRequest = { pendingDeleteMixed = null },
            title = {
                Text(
                    text = if (total == 1) "Delete Permanently?" else "Delete $total Items Forever?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val singleName = songsToDelete.firstOrNull()?.title ?: videosToDelete.firstOrNull()?.title
                val msg = if (total == 1 && singleName != null) {
                    "\"$singleName\" will be permanently removed from Mika Player and your device storage. This cannot be undone."
                } else {
                    "$total items in Trash will be permanently deleted from device storage. This cannot be undone."
                }
                Text(msg)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteMixed = null
                        selectedKeys = emptySet()
                        dragSelectActive = false
                        if (songsToDelete.isNotEmpty()) onPermanentDeleteSongs(songsToDelete)
                        if (videosToDelete.isNotEmpty()) onPermanentDeleteVideos(videosToDelete)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = dangerColor)
                ) {
                    Text("Delete Forever", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMixed = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionActive) {
                MikaSelectionTopBar(
                    selectedCount = selectedKeys.size,
                    totalVisibleCount = visibleEntries.size,
                    onClearSelection = {
                        selectedKeys = emptySet()
                        dragSelectActive = false
                    },
                    onSelectAllVisible = {
                        selectedKeys = visibleEntries.map { it.selectionKey }.toSet()
                    },
                    onInvertSelection = {
                        val all = visibleEntries.map { it.selectionKey }.toSet()
                        selectedKeys = all - selectedKeys
                    },
                    dragSelectActive = dragSelectActive,
                    onToggleDragSelect = { dragSelectActive = !dragSelectActive },
                    showQuickActionsInTopBar = false,
                    applyStatusBarsPadding = true
                )
            } else {
                MikaScreenHeader(
                    title = "Trash Bin",
                    onNavigationClick = onBack,
                    actions = {
                        MikaTooltipIconButton(
                            description = "Scan device trash",
                            onClick = onRefreshTrash,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("refresh_trash_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Scan device trash",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (visibleEntries.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    when (activeTab) {
                                        TrashTab.ALL -> {
                                            if (trashedSongs.isNotEmpty()) onRestoreAll()
                                            if (allTrashedVideos.isNotEmpty()) onRestoreAllVideos()
                                        }
                                        TrashTab.AUDIO -> onRestoreAll()
                                        TrashTab.VIDEOS -> onRestoreAllVideos()
                                    }
                                }
                            ) {
                                Text("Restore All", fontWeight = FontWeight.Bold)
                            }
                            MikaTooltipIconButton(
                                description = "Empty trash",
                                onClick = {
                                    pendingDeleteMixed = when (activeTab) {
                                        TrashTab.ALL -> trashedSongs to allTrashedVideos
                                        TrashTab.AUDIO -> trashedSongs to emptyList()
                                        TrashTab.VIDEOS -> emptyList<Song>() to allTrashedVideos
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(if (activeTab == TrashTab.VIDEOS) "empty_video_trash_button" else "empty_trash_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Trash,
                                    contentDescription = "Empty trash",
                                    tint = dangerColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            val selectionActions = remember(selectedKeys, visibleEntries) {
                val (songs, videos) = resolveSelectedTargets()
                listOf(
                    MikaSelectionAction(
                        id = "select_all",
                        label = "All",
                        icon = MikaIcons.SelectAll,
                        onClick = { selectedKeys = visibleEntries.map { it.selectionKey }.toSet() }
                    ),
                    MikaSelectionAction(
                        id = "invert",
                        label = "Invert",
                        icon = MikaIcons.InvertSelection,
                        onClick = {
                            val all = visibleEntries.map { it.selectionKey }.toSet()
                            selectedKeys = all - selectedKeys
                        }
                    ),
                    MikaSelectionAction(
                        id = "restore",
                        label = "Restore",
                        icon = MikaIcons.Restore,
                        onClick = {
                            selectedKeys = emptySet()
                            dragSelectActive = false
                            if (songs.isNotEmpty()) onRestoreSongs(songs)
                            if (videos.isNotEmpty()) onRestoreVideos(videos)
                        }
                    ),
                    MikaSelectionAction(
                        id = "delete",
                        label = "Delete",
                        icon = MikaIcons.Trash,
                        isDestructive = true,
                        onClick = { pendingDeleteMixed = songs to videos }
                    )
                )
            }
            MikaSelectionBottomBar(
                visible = isSelectionActive,
                actions = selectionActions
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // All / Audio / Videos Segmented Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrashTab.entries.forEach { tab ->
                    val count = when (tab) {
                        TrashTab.ALL -> allEntries.size
                        TrashTab.AUDIO -> audioEntries.size
                        TrashTab.VIDEOS -> videoEntries.size
                    }
                    val icon = when (tab) {
                        TrashTab.ALL -> MikaIcons.Category
                        TrashTab.AUDIO -> MikaIcons.MusicNote
                        TrashTab.VIDEOS -> MikaIcons.VideoLinear
                    }
                    val selected = activeTab == tab
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        onClick = {
                            if (activeTab != tab) {
                                activeTab = tab
                                selectedKeys = emptySet()
                                dragSelectActive = false
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trash_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${tab.label} ($count)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefreshTrash,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (visibleEntries.isEmpty()) {
                    val (emptyTitle, emptySubtitle, emptyTag) = when (activeTab) {
                        TrashTab.ALL -> Triple(
                            "Trash is Empty",
                            "Audio and video files moved to Trash inside Mika Player or from your device storage appear here.",
                            "trash_screen_empty"
                        )
                        TrashTab.AUDIO -> Triple(
                            "Audio Trash is Empty",
                            "Audio files deleted inside or outside the app appear here for playback preview, restore, or cleanup.",
                            "trash_audio_empty"
                        )
                        TrashTab.VIDEOS -> Triple(
                            "Video Trash is Empty",
                            "Videos deleted inside or outside the app appear here so you can preview, restore, or permanently remove them.",
                            "trash_videos_empty"
                        )
                    }
                    EmptyTrashPlaceholder(
                        title = emptyTitle,
                        subtitle = emptySubtitle,
                        testTagName = emptyTag,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    )
                } else {
                    val listState = rememberLazyListState()
                    val orderedKeys = remember(visibleEntries) { visibleEntries.map { it.selectionKey } }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .mikaDragSelectVertical(
                                listState = listState,
                                orderedKeys = orderedKeys,
                                selectedKeys = selectedKeys,
                                isSelectionMode = isSelectionActive,
                                dragSelectModeEnabled = dragSelectActive,
                                itemIndexOffset = 1,
                                onSelectionChange = { selectedKeys = it }
                            )
                            .testTag(if (activeTab == TrashTab.VIDEOS) "trash_videos_list" else "trash_screen"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "trash_header_banner") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MikaGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = accent,
                                    tintStrength = 0.08f,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.PlayLinear,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Tap any item to preview in an isolated queue without affecting your main queue.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            when (activeTab) {
                                                TrashTab.ALL -> {
                                                    if (trashedSongs.isNotEmpty()) onRestoreAll()
                                                    if (allTrashedVideos.isNotEmpty()) onRestoreAllVideos()
                                                }
                                                TrashTab.AUDIO -> onRestoreAll()
                                                TrashTab.VIDEOS -> onRestoreAllVideos()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(MikaIcons.Restore, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore All", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pendingDeleteMixed = when (activeTab) {
                                                TrashTab.ALL -> trashedSongs to allTrashedVideos
                                                TrashTab.AUDIO -> trashedSongs to emptyList()
                                                TrashTab.VIDEOS -> emptyList<Song>() to allTrashedVideos
                                            }
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerColor),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(MikaIcons.Trash, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Empty Trash", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        items(
                            items = visibleEntries,
                            key = { it.selectionKey },
                            contentType = { if (it is TrashListEntry.AudioEntry) "trash_song_row" else "trash_video_row" }
                        ) { entry ->
                            when (entry) {
                                is TrashListEntry.AudioEntry -> {
                                    val song = entry.song
                                    val isSelected = entry.selectionKey in selectedKeys
                                    val isCurrent = song.id == currentSongId
                                    TrashedSongRowCard(
                                        song = song,
                                        isCurrent = isCurrent,
                                        isPlaying = isCurrent && isPlayingAudio,
                                        isSelectionMode = isSelectionActive,
                                        isSelected = isSelected,
                                        accent = accent,
                                        dangerColor = dangerColor,
                                        onClick = {
                                            if (isSelectionActive) {
                                                toggleKey(entry.selectionKey)
                                            } else {
                                                onPlayTrashedSong(song, trashedSongs)
                                            }
                                        },
                                        onLongClick = { toggleKey(entry.selectionKey) },
                                        onToggleChecked = { checked ->
                                            selectedKeys = if (checked) selectedKeys + entry.selectionKey else selectedKeys - entry.selectionKey
                                        },
                                        onRestore = { onRestoreSong(song) },
                                        onDeleteForever = {
                                            pendingDeleteMixed = listOf(song) to emptyList()
                                        }
                                    )
                                }

                                is TrashListEntry.VideoEntry -> {
                                    val video = entry.record.video
                                    val isSelected = entry.selectionKey in selectedKeys
                                    val isCurrent = video.contentUri == currentVideoUri
                                    TrashedVideoRowCard(
                                        video = video,
                                        isCurrent = isCurrent,
                                        isPlaying = isCurrent && isPlayingVideo,
                                        isSelectionMode = isSelectionActive,
                                        isSelected = isSelected,
                                        accent = accent,
                                        dangerColor = dangerColor,
                                        onClick = {
                                            if (isSelectionActive) {
                                                toggleKey(entry.selectionKey)
                                            } else {
                                                onPlayTrashedVideo(video, allTrashedVideos)
                                            }
                                        },
                                        onLongClick = { toggleKey(entry.selectionKey) },
                                        onToggleChecked = { checked ->
                                            selectedKeys = if (checked) selectedKeys + entry.selectionKey else selectedKeys - entry.selectionKey
                                        },
                                        onRestore = { onRestoreVideo(video) },
                                        onDeleteForever = {
                                            pendingDeleteMixed = emptyList<Song>() to listOf(video)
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashedSongRowCard(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    accent: Color,
    dangerColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleChecked: (Boolean) -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    MikaGlassSurface(
        shape = RoundedCornerShape(18.dp),
        tintColor = if (isSelected || isCurrent) accent else Color.Transparent,
        tintStrength = if (isSelected) 0.14f else if (isCurrent) 0.09f else 0.04f,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = onToggleChecked
                )
                Spacer(Modifier.width(4.dp))
            }
            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    song = song,
                    cornerRadius = 12.dp,
                    isCurrentTrack = isCurrent,
                    isPlaying = isPlaying,
                    bitmapSizePx = 150,
                    modifier = Modifier.size(50.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Audio",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${song.artist} · ${Formatters.formatDuration(song.durationMs)} · ${Formatters.formatFileSize(song.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isSelectionMode) {
                IconButton(
                    onClick = onRestore,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Restore,
                        contentDescription = "Restore ${song.title}",
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteForever,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Trash,
                        contentDescription = "Delete ${song.title} permanently",
                        tint = dangerColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashedVideoRowCard(
    video: VideoItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    accent: Color,
    dangerColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleChecked: (Boolean) -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val context = LocalContext.current
    var thumbBitmap by remember(video.contentUri) {
        mutableStateOf(VideoScanner.getCachedMemoryThumbnail(video.contentUri))
    }
    LaunchedEffect(video.contentUri) {
        if (thumbBitmap == null) {
            thumbBitmap = VideoScanner.getOrLoadThumbnail(context, video)
        }
    }

    MikaGlassSurface(
        shape = RoundedCornerShape(18.dp),
        tintColor = if (isSelected || isCurrent) accent else Color.Transparent,
        tintStrength = if (isSelected) 0.14f else if (isCurrent) 0.09f else 0.04f,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = onToggleChecked
                )
                Spacer(Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .size(width = 68.dp, height = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = MikaIcons.VideoLinear,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Video",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${video.folderName.ifBlank { "Videos" }} · ${Formatters.formatDuration(video.durationMs)} · ${Formatters.formatFileSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isSelectionMode) {
                IconButton(
                    onClick = onRestore,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Restore,
                        contentDescription = "Restore ${video.title}",
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteForever,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Trash,
                        contentDescription = "Delete ${video.title} permanently",
                        tint = dangerColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTrashPlaceholder(
    title: String,
    subtitle: String,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.testTag(testTagName),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MikaIcons.Trash,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
