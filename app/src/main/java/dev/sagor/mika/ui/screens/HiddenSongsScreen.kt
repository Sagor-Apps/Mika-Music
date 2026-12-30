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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.toLibrarySong
import dev.sagor.mika.ui.components.MikaDropdownDivider
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionAction
import dev.sagor.mika.ui.components.MikaSelectionBottomBar
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaSwipeableRow
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaDragSelectVertical
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters

private enum class HiddenMediaFilter(val label: String) {
    ALL("All"),
    AUDIO("Audio"),
    VIDEOS("Videos")
}

private sealed class HiddenEntry(val selectionKey: String) {
    data class AudioEntry(val song: Song) : HiddenEntry("audio:${song.id}")
    data class VideoEntry(val video: VideoItem) : HiddenEntry("video:${video.contentUri}")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HiddenSongsScreen(
    hiddenSongs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onUnhideSong: (Long) -> Unit,
    onUnhideAll: () -> Unit,
    hiddenVideos: List<VideoItem> = emptyList(),
    currentVideoUri: String? = null,
    isPlayingVideo: Boolean = false,
    onPlayHiddenVideo: (VideoItem, List<VideoItem>) -> Unit = { _, _ -> },
    onUnhideSongs: (List<Long>) -> Unit = { ids -> ids.forEach(onUnhideSong) },
    onUnhideVideos: (Set<String>) -> Unit = {},
    onMoveHiddenSongsToTrash: (List<Song>) -> Unit = {},
    onMoveHiddenVideosToTrash: (List<VideoItem>) -> Unit = {},
    onToggleVideoFavorite: (VideoItem) -> Unit = {},
    onRateAndMoodVideo: ((VideoItem) -> Unit)? = null,
    onCopyVideos: (List<VideoItem>) -> Unit = {},
    onMoveVideos: (List<VideoItem>) -> Unit = {},
    onCopySongs: (List<Song>) -> Unit = {},
    onMoveSongs: (List<Song>) -> Unit = {},
    onShareVideos: (List<VideoItem>) -> Unit = {},
    onShowSongInfo: (Song) -> Unit = {},
    onVideoMoreClick: ((VideoItem) -> Unit)? = null,
    swipeLeftAction: TrackSwipeAction = TrackSwipeAction.NONE,
    swipeRightAction: TrackSwipeAction = TrackSwipeAction.NONE,
    onExecuteSwipeAction: (Song, TrackSwipeAction) -> Unit = { _, _ -> }
) {
    val accent = MaterialTheme.colorScheme.primary
    val dangerColor = MaterialTheme.colorScheme.error
    var activeFilter by remember { mutableStateOf(HiddenMediaFilter.ALL) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dragSelectActive by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingTrashMixed by remember { mutableStateOf<Pair<List<Song>, List<VideoItem>>?>(null) }

    val audioEntries = remember(hiddenSongs) {
        hiddenSongs.map { HiddenEntry.AudioEntry(it) }
    }
    val videoEntries = remember(hiddenVideos) {
        hiddenVideos.map { HiddenEntry.VideoEntry(it) }
    }
    val allEntries = remember(audioEntries, videoEntries) {
        audioEntries + videoEntries
    }
    val visibleEntries = remember(activeFilter, allEntries, audioEntries, videoEntries) {
        when (activeFilter) {
            HiddenMediaFilter.ALL -> allEntries
            HiddenMediaFilter.AUDIO -> audioEntries
            HiddenMediaFilter.VIDEOS -> videoEntries
        }
    }

    LaunchedEffect(allEntries) {
        val valid = allEntries.mapTo(HashSet()) { it.selectionKey }
        selectedKeys = selectedKeys.intersect(valid)
        if (selectedKeys.isEmpty()) dragSelectActive = false
    }

    val isSelectionMode = selectedKeys.isNotEmpty()
    BackHandler(enabled = isSelectionMode) {
        selectedKeys = emptySet()
        dragSelectActive = false
    }

    infoVideo?.let { target ->
        VideoInfoDialog(video = target, onDismiss = { infoVideo = null })
    }

    fun toggleKey(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
        if (selectedKeys.isEmpty()) dragSelectActive = false
    }

    fun resolveSelectedTargets(): Pair<List<Song>, List<VideoItem>> {
        val songs = visibleEntries.filterIsInstance<HiddenEntry.AudioEntry>()
            .filter { it.selectionKey in selectedKeys }
            .map { it.song }
        val videos = visibleEntries.filterIsInstance<HiddenEntry.VideoEntry>()
            .filter { it.selectionKey in selectedKeys }
            .map { it.video }
        return songs to videos
    }

    pendingTrashMixed?.let { (songsToTrash, videosToTrash) ->
        val total = songsToTrash.size + videosToTrash.size
        AlertDialog(
            onDismissRequest = { pendingTrashMixed = null },
            title = {
                Text(
                    text = if (total == 1) "Move to Trash?" else "Move $total Items to Trash?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val singleName = songsToTrash.firstOrNull()?.title ?: videosToTrash.firstOrNull()?.title
                val msg = if (total == 1 && singleName != null) {
                    "\"$singleName\" will be moved to the Trash Bin where you can restore or permanently delete it."
                } else {
                    "$total hidden items will be moved to the Trash Bin where you can restore or permanently delete them."
                }
                Text(msg)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingTrashMixed = null
                        selectedKeys = emptySet()
                        dragSelectActive = false
                        if (songsToTrash.isNotEmpty()) onMoveHiddenSongsToTrash(songsToTrash)
                        if (videosToTrash.isNotEmpty()) onMoveHiddenVideosToTrash(videosToTrash)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = dangerColor)
                ) {
                    Text("Move to Trash", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTrashMixed = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedKeys.size,
                    totalVisibleCount = visibleEntries.size,
                    dragSelectActive = dragSelectActive,
                    onToggleDragSelect = { dragSelectActive = !dragSelectActive },
                    showQuickActionsInTopBar = false,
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
                    applyStatusBarsPadding = true
                )
            } else {
                MikaScreenHeader(
                    title = "Hidden Media",
                    onNavigationClick = onBack,
                    actions = {
                        if (visibleEntries.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    when (activeFilter) {
                                        HiddenMediaFilter.ALL -> {
                                            if (hiddenSongs.isNotEmpty()) onUnhideAll()
                                            if (hiddenVideos.isNotEmpty()) {
                                                onUnhideVideos(hiddenVideos.map { it.contentUri }.toSet())
                                            }
                                        }
                                        HiddenMediaFilter.AUDIO -> onUnhideAll()
                                        HiddenMediaFilter.VIDEOS ->
                                            onUnhideVideos(hiddenVideos.map { it.contentUri }.toSet())
                                    }
                                },
                                modifier = Modifier.testTag("unhide_all_button")
                            ) {
                                Text("Unhide All", fontWeight = FontWeight.Bold)
                            }
                            MikaTooltipIconButton(
                                description = "Move all hidden items to trash",
                                onClick = {
                                    pendingTrashMixed = when (activeFilter) {
                                        HiddenMediaFilter.ALL -> hiddenSongs to hiddenVideos
                                        HiddenMediaFilter.AUDIO -> hiddenSongs to emptyList()
                                        HiddenMediaFilter.VIDEOS -> emptyList<Song>() to hiddenVideos
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("trash_all_hidden_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Trash,
                                    contentDescription = "Move all hidden items to trash",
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
                        id = "copy",
                        label = "Copy",
                        icon = MikaIcons.Copy,
                        onClick = {
                            selectedKeys = emptySet()
                            dragSelectActive = false
                            if (songs.isNotEmpty()) onCopySongs(songs)
                            else if (videos.isNotEmpty()) onCopyVideos(videos)
                        }
                    ),
                    MikaSelectionAction(
                        id = "move",
                        label = "Move",
                        icon = MikaIcons.FolderMove,
                        onClick = {
                            selectedKeys = emptySet()
                            dragSelectActive = false
                            if (songs.isNotEmpty()) onMoveSongs(songs)
                            else if (videos.isNotEmpty()) onMoveVideos(videos)
                        }
                    ),
                    MikaSelectionAction(
                        id = "unhide",
                        label = "Unhide",
                        icon = MikaIcons.Eye,
                        onClick = {
                            selectedKeys = emptySet()
                            dragSelectActive = false
                            if (songs.isNotEmpty()) onUnhideSongs(songs.map { it.id })
                            if (videos.isNotEmpty()) onUnhideVideos(videos.map { it.contentUri }.toSet())
                        }
                    ),
                    MikaSelectionAction(
                        id = "delete",
                        label = "Delete",
                        icon = MikaIcons.Trash,
                        isDestructive = true,
                        onClick = { pendingTrashMixed = songs to videos }
                    )
                )
            }
            MikaSelectionBottomBar(
                visible = isSelectionMode,
                actions = selectionActions
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("hidden_songs_screen")
        ) {
            // All / Audio / Videos Segmented Switcher — matches TrashScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HiddenMediaFilter.entries.forEach { tab ->
                    val count = when (tab) {
                        HiddenMediaFilter.ALL -> allEntries.size
                        HiddenMediaFilter.AUDIO -> audioEntries.size
                        HiddenMediaFilter.VIDEOS -> videoEntries.size
                    }
                    val icon = when (tab) {
                        HiddenMediaFilter.ALL -> MikaIcons.Category
                        HiddenMediaFilter.AUDIO -> MikaIcons.MusicNote
                        HiddenMediaFilter.VIDEOS -> MikaIcons.VideoLinear
                    }
                    val selected = activeFilter == tab
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        onClick = {
                            if (activeFilter != tab) {
                                activeFilter = tab
                                selectedKeys = emptySet()
                                dragSelectActive = false
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hidden_tab_${tab.name.lowercase()}")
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

            if (visibleEntries.isEmpty()) {
                val (emptyTitle, emptySubtitle, emptyTag) = when (activeFilter) {
                    HiddenMediaFilter.ALL -> Triple(
                        "No Hidden Media",
                        "Audio and video files you hide stay private here with isolated playback until you unhide them.",
                        "hidden_screen_empty"
                    )
                    HiddenMediaFilter.AUDIO -> Triple(
                        "No Hidden Audio Tracks",
                        "Hidden songs appear here for playback preview, restore, or cleanup.",
                        "hidden_audio_empty"
                    )
                    HiddenMediaFilter.VIDEOS -> Triple(
                        "No Hidden Videos",
                        "Hidden videos appear here so you can preview, unhide, or move them to Trash.",
                        "hidden_videos_empty"
                    )
                }
                EmptyHiddenPlaceholder(
                    title = emptyTitle,
                    subtitle = emptySubtitle,
                    testTagName = emptyTag,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp)
                )
            } else {
                val listState = dev.sagor.mika.ui.components.rememberPersistentLazyListState("hidden_${activeFilter.name}")
                val orderedKeys = remember(visibleEntries) { visibleEntries.map { it.selectionKey } }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .mikaDragSelectVertical(
                            listState = listState,
                            orderedKeys = orderedKeys,
                            selectedKeys = selectedKeys,
                            isSelectionMode = isSelectionMode,
                            dragSelectModeEnabled = dragSelectActive,
                            itemIndexOffset = 0,
                            onSelectionChange = { selectedKeys = it }
                        )
                        .testTag(if (activeFilter == HiddenMediaFilter.VIDEOS) "hidden_videos_list" else "hidden_media_list"),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = visibleEntries,
                        key = { it.selectionKey },
                        contentType = { if (it is HiddenEntry.AudioEntry) "hidden_song_row" else "hidden_video_row" }
                    ) { entry ->
                        when (entry) {
                            is HiddenEntry.AudioEntry -> {
                                val song = entry.song
                                val isSelected = entry.selectionKey in selectedKeys
                                val isCurrent = song.id == currentSongId
                                HiddenSongRowCard(
                                    song = song,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = isSelected,
                                    accent = accent,
                                    dangerColor = dangerColor,
                                    onClick = {
                                        if (isSelectionMode) toggleKey(entry.selectionKey)
                                        else onPlaySong(song, hiddenSongs)
                                    },
                                    onLongClick = { toggleKey(entry.selectionKey) },
                                    onToggleChecked = { checked ->
                                        selectedKeys = if (checked) selectedKeys + entry.selectionKey else selectedKeys - entry.selectionKey
                                    },
                                    onUnhide = { onUnhideSong(song.id) },
                                    onCopy = { onCopySongs(listOf(song)) },
                                    onMove = { onMoveSongs(listOf(song)) },
                                    onShowInfo = { onShowSongInfo(song) },
                                    onMoveToTrash = { pendingTrashMixed = listOf(song) to emptyList() }
                                )
                            }

                            is HiddenEntry.VideoEntry -> {
                                val video = entry.video
                                val isSelected = entry.selectionKey in selectedKeys
                                val isCurrent = video.contentUri == currentVideoUri
                                MikaSwipeableRow(
                                    key = "hidden_vd_swipe_${video.id}_${video.contentUri}",
                                    isFavorite = video.isFavorite,
                                    swipeLeftAction = swipeLeftAction,
                                    swipeRightAction = swipeRightAction,
                                    onExecuteSwipeAction = { action ->
                                        onExecuteSwipeAction(video.toLibrarySong(), action)
                                    }
                                ) {
                                    HiddenVideoRowCard(
                                        video = video,
                                        isCurrent = isCurrent,
                                        isPlaying = isCurrent && isPlayingVideo,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = isSelected,
                                        accent = accent,
                                        dangerColor = dangerColor,
                                        onClick = {
                                            if (isSelectionMode) toggleKey(entry.selectionKey)
                                            else onPlayHiddenVideo(video, hiddenVideos)
                                        },
                                        onLongClick = { toggleKey(entry.selectionKey) },
                                        onToggleChecked = { checked ->
                                            selectedKeys = if (checked) selectedKeys + entry.selectionKey else selectedKeys - entry.selectionKey
                                        },
                                        onUnhide = { onUnhideVideos(setOf(video.contentUri)) },
                                        onToggleFavorite = { onToggleVideoFavorite(video) },
                                        onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                        onCopy = { onCopyVideos(listOf(video)) },
                                        onMove = { onMoveVideos(listOf(video)) },
                                        onShare = { onShareVideos(listOf(video)) },
                                        onShowInfo = { infoVideo = video },
                                        onMoveToTrash = { pendingTrashMixed = emptyList<Song>() to listOf(video) },
                                        onMoreClick = onVideoMoreClick?.let { cb -> { cb(video) } }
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
private fun HiddenSongRowCard(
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
    onUnhide: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShowInfo: () -> Unit,
    onMoveToTrash: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    MikaGlassSurface(
        shape = RoundedCornerShape(12.dp),
        tintColor = if (isSelected || isCurrent) accent else Color.Transparent,
        tintStrength = if (isSelected) 0.14f else if (isCurrent) 0.09f else 0.04f,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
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
                    text = "${song.artist.ifBlank { "Unknown Artist" }} · ${Formatters.formatDuration(song.durationMs)} · ${Formatters.formatFileSize(song.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isSelectionMode) {
                IconButton(
                    onClick = onUnhide,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("unhide_song_${song.id}")
                ) {
                    Icon(
                        imageVector = MikaIcons.Eye,
                        contentDescription = "Unhide ${song.title}",
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onMoveToTrash,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Trash,
                        contentDescription = "Move ${song.title} to trash",
                        tint = dangerColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Box {
                    MikaTooltipIconButton(
                        description = "More options",
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hidden_audio_more_${song.id}")
                    ) {
                        Icon(
                            imageVector = MikaIcons.MoreVert,
                            contentDescription = "More options",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    MikaDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Play", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuExpanded = false
                                onClick()
                            }
                        )
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.Eye, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Unhide", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuExpanded = false
                                onUnhide()
                            }
                        )
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Copy", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuExpanded = false
                                onCopy()
                            }
                        )
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.FolderMove, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Move", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuExpanded = false
                                onMove()
                            }
                        )
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.InfoCircle, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Track Info", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuExpanded = false
                                onShowInfo()
                            }
                        )
                        MikaDropdownDivider()
                        MikaDropdownMenuItem(
                            destructive = true,
                            leadingIcon = { Icon(MikaIcons.Trash, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Delete", fontWeight = FontWeight.Bold) },
                            onClick = {
                                menuExpanded = false
                                onMoveToTrash()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HiddenVideoRowCard(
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
    onUnhide: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRateAndMood: (() -> Unit)?,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onShowInfo: () -> Unit,
    onMoveToTrash: () -> Unit,
    onMoreClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var thumbBitmap by remember(video.contentUri) {
        mutableStateOf(VideoScanner.getCachedMemoryThumbnail(video.contentUri))
    }
    LaunchedEffect(video.contentUri) {
        if (thumbBitmap == null) {
            thumbBitmap = VideoScanner.getOrLoadThumbnail(context, video)
        }
    }

    MikaGlassSurface(
        shape = RoundedCornerShape(12.dp),
        tintColor = if (isSelected || isCurrent) accent else Color.Transparent,
        tintStrength = if (isSelected) 0.14f else if (isCurrent) 0.09f else 0.04f,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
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
                    .clip(RoundedCornerShape(12.dp))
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
                    onClick = onUnhide,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Eye,
                        contentDescription = "Unhide ${video.title}",
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onMoveToTrash,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Trash,
                        contentDescription = "Move ${video.title} to trash",
                        tint = dangerColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Box {
                    MikaTooltipIconButton(
                        description = "Video options",
                        onClick = {
                            if (onMoreClick != null) onMoreClick() else menuExpanded = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hidden_video_more_${video.id}")
                    ) {
                        Icon(
                            imageVector = MikaIcons.MoreVert,
                            contentDescription = "Video options",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (onMoreClick == null) {
                        VideoItemDropdownMenu(
                            expanded = menuExpanded,
                            onDismiss = { menuExpanded = false },
                            onPlay = onClick,
                            isFavorite = video.isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onRateAndMood = onRateAndMood,
                            onCopy = onCopy,
                            onMove = onMove,
                            onHide = onUnhide,
                            hideLabel = "Unhide",
                            onShare = onShare,
                            onInfo = onShowInfo,
                            onRemove = onMoveToTrash
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHiddenPlaceholder(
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
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MikaIcons.EyeSlash,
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
