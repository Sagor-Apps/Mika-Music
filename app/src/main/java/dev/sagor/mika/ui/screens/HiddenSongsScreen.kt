package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import dev.sagor.mika.ui.components.MikaDropdownDivider
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionAction
import dev.sagor.mika.ui.components.MikaSelectionBottomBar
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaDragSelectVertical
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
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
    onShowSongInfo: (Song) -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(HiddenMediaFilter.ALL) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dragSelectActive by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    val allEntries = remember(hiddenSongs, hiddenVideos) {
        buildList {
            hiddenSongs.forEach { add(HiddenEntry.AudioEntry(it)) }
            hiddenVideos.forEach { add(HiddenEntry.VideoEntry(it)) }
        }
    }
    val visibleEntries = remember(allEntries, activeFilter) {
        when (activeFilter) {
            HiddenMediaFilter.ALL -> allEntries
            HiddenMediaFilter.AUDIO -> allEntries.filterIsInstance<HiddenEntry.AudioEntry>()
            HiddenMediaFilter.VIDEOS -> allEntries.filterIsInstance<HiddenEntry.VideoEntry>()
        }
    }

    LaunchedEffect(allEntries) {
        val valid = allEntries.mapTo(HashSet()) { it.selectionKey }
        selectedKeys = selectedKeys.filterTo(LinkedHashSet()) { it in valid }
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
        val next = selectedKeys.toMutableSet()
        if (!next.add(key)) next.remove(key)
        selectedKeys = next
        if (next.isEmpty()) dragSelectActive = false
    }

    val selectedAudioTargets = remember(selectedKeys, hiddenSongs) {
        hiddenSongs.filter { "audio:${it.id}" in selectedKeys }
    }
    val selectedVideoTargets = remember(selectedKeys, hiddenVideos) {
        hiddenVideos.filter { "video:${it.contentUri}" in selectedKeys }
    }
    val unhideSelected: () -> Unit = {
        if (selectedAudioTargets.isNotEmpty()) {
            onUnhideSongs(selectedAudioTargets.map { it.id })
        }
        if (selectedVideoTargets.isNotEmpty()) {
            onUnhideVideos(selectedVideoTargets.map { it.contentUri }.toSet())
        }
        selectedKeys = emptySet()
        dragSelectActive = false
    }
    val trashSelected: () -> Unit = {
        if (selectedAudioTargets.isNotEmpty()) {
            onMoveHiddenSongsToTrash(selectedAudioTargets)
        }
        if (selectedVideoTargets.isNotEmpty()) {
            onMoveHiddenVideosToTrash(selectedVideoTargets)
        }
        selectedKeys = emptySet()
        dragSelectActive = false
    }
    val unhideAllCombined: () -> Unit = {
        if (hiddenSongs.isNotEmpty()) onUnhideAll()
        if (hiddenVideos.isNotEmpty()) onUnhideVideos(hiddenVideos.map { it.contentUri }.toSet())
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
                        selectedKeys = visibleEntries.mapTo(LinkedHashSet()) { it.selectionKey }
                    },
                    onInvertSelection = {
                        val visibleKeys = visibleEntries.map { it.selectionKey }
                        selectedKeys = visibleKeys.filterTo(LinkedHashSet()) { it !in selectedKeys }
                    },
                    applyStatusBarsPadding = true
                )
            } else {
                MikaScreenHeader(
                    title = "Hidden Media",
                    subtitle = "${hiddenSongs.size + hiddenVideos.size} private items",
                    onNavigationClick = onBack,
                    actions = {
                        if (allEntries.isNotEmpty()) {
                            TextButton(onClick = unhideAllCombined) {
                                Icon(MikaIcons.Eye, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unhide All", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("hidden_songs_screen")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        val allSelected = activeFilter == HiddenMediaFilter.ALL
                        FilterChip(
                            selected = allSelected,
                            onClick = { activeFilter = HiddenMediaFilter.ALL },
                            label = {
                                Text("All (${allEntries.size})", fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier.testTag("hidden_tab_all")
                        )
                    }
                    item {
                        val audioSelected = activeFilter == HiddenMediaFilter.AUDIO
                        FilterChip(
                            selected = audioSelected,
                            onClick = { activeFilter = HiddenMediaFilter.AUDIO },
                            leadingIcon = { Icon(MikaIcons.MusicNote, null, modifier = Modifier.size(15.dp)) },
                            label = {
                                Text("Audio (${hiddenSongs.size})", fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier.testTag("hidden_tab_audio")
                        )
                    }
                    item {
                        val videoSelected = activeFilter == HiddenMediaFilter.VIDEOS
                        FilterChip(
                            selected = videoSelected,
                            onClick = { activeFilter = HiddenMediaFilter.VIDEOS },
                            leadingIcon = { Icon(MikaIcons.VideoLinear, null, modifier = Modifier.size(15.dp)) },
                            label = {
                                Text("Videos (${hiddenVideos.size})", fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier.testTag("hidden_tab_videos")
                        )
                    }
                }

                if (visibleEntries.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.EyeSlash,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = when (activeFilter) {
                                HiddenMediaFilter.ALL -> "No Hidden Media"
                                HiddenMediaFilter.AUDIO -> "No Hidden Audio Tracks"
                                HiddenMediaFilter.VIDEOS -> "No Hidden Videos"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Items you hide stay private here with isolated playback until you unhide them.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val listState = rememberLazyListState()
                    val orderedKeys = remember(visibleEntries) { visibleEntries.map { it.selectionKey } }
                    MikaVerticalFastScroller(
                        listState = listState,
                        totalItems = visibleEntries.size,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .mikaDragSelectVertical(
                                    listState = listState,
                                    orderedKeys = orderedKeys,
                                    selectedKeys = selectedKeys,
                                    isSelectionMode = isSelectionMode,
                                    dragSelectModeEnabled = dragSelectActive,
                                    onSelectionChange = { selectedKeys = it }
                                ),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 6.dp,
                                bottom = (if (isSelectionMode) 88.dp else 32.dp) + LocalMikaMiniPlayerBottomInset.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleEntries, key = { it.selectionKey }) { entry ->
                                when (entry) {
                                    is HiddenEntry.AudioEntry -> {
                                        val song = entry.song
                                        val selected = entry.selectionKey in selectedKeys
                                        val active = song.id == currentSongId
                                        var menuExpanded by remember { mutableStateOf(false) }

                                        MikaGlassSurface(
                                            shape = RoundedCornerShape(12.dp),
                                            tintColor = if (selected || active) accent else Color.Transparent,
                                            tintStrength = when {
                                                selected -> 0.16f
                                                active -> 0.11f
                                                else -> 0.04f
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (isSelectionMode) {
                                                                toggleKey(entry.selectionKey)
                                                            } else {
                                                                onPlaySong(song, hiddenSongs)
                                                            }
                                                        },
                                                        onLongClick = { toggleKey(entry.selectionKey) }
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isSelectionMode) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(end = 10.dp)
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (selected) accent else MaterialTheme.colorScheme.surfaceContainerHighest
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (selected) MikaIcons.TickCircle else MikaIcons.Check,
                                                            contentDescription = if (selected) "Selected" else "Not selected",
                                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                }
                                                TrackArtwork(
                                                    song = song,
                                                    cornerRadius = 12.dp,
                                                    isCurrentTrack = active,
                                                    isPlaying = isPlaying,
                                                    bitmapSizePx = 120,
                                                    modifier = Modifier.size(50.dp)
                                                )
                                                Spacer(Modifier.width(11.dp))
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = song.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${song.artist.ifBlank { "Unknown Artist" }} · ${Formatters.formatDuration(song.durationMs)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (!isSelectionMode) {
                                                    FilledTonalButton(
                                                        onClick = { onUnhideSong(song.id) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .padding(end = 2.dp)
                                                            .testTag("unhide_song_${song.id}")
                                                    ) {
                                                        Icon(MikaIcons.Eye, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Unhide", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
                                                                    onPlaySong(song, hiddenSongs)
                                                                }
                                                            )
                                                            MikaDropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.Eye, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Unhide", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onUnhideSong(song.id)
                                                                }
                                                            )
                                                            MikaDropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Copy", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onCopySongs(listOf(song))
                                                                }
                                                            )
                                                            MikaDropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.FolderMove, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Move", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onMoveSongs(listOf(song))
                                                                }
                                                            )
                                                            MikaDropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.InfoCircle, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Track Info", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onShowSongInfo(song)
                                                                }
                                                            )
                                                            MikaDropdownDivider()
                                                            MikaDropdownMenuItem(
                                                                destructive = true,
                                                                leadingIcon = {
                                                                    Icon(
                                                                        MikaIcons.Trash,
                                                                        null,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                },
                                                                text = {
                                                                    Text(
                                                                        "Delete",
                                                                        fontWeight = FontWeight.Bold
                                                                    )
                                                                },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onMoveHiddenSongsToTrash(listOf(song))
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    is HiddenEntry.VideoEntry -> {
                                        val video = entry.video
                                        val selected = entry.selectionKey in selectedKeys
                                        val active = video.contentUri == currentVideoUri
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
                                            tintColor = if (selected || active) accent else Color.Transparent,
                                            tintStrength = when {
                                                selected -> 0.16f
                                                active -> 0.11f
                                                else -> 0.04f
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (isSelectionMode) {
                                                                toggleKey(entry.selectionKey)
                                                            } else {
                                                                onPlayHiddenVideo(video, hiddenVideos)
                                                            }
                                                        },
                                                        onLongClick = { toggleKey(entry.selectionKey) }
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isSelectionMode) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(end = 10.dp)
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (selected) accent else MaterialTheme.colorScheme.surfaceContainerHighest
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (selected) MikaIcons.TickCircle else MikaIcons.Check,
                                                            contentDescription = if (selected) "Selected" else "Not selected",
                                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(74.dp)
                                                        .height(50.dp)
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
                                                            modifier = Modifier.size(24.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(11.dp))
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = video.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val videoMeta = buildList {
                                                        if (video.isFavorite) add("♥")
                                                        if (video.rating > 0) add("★${video.rating}")
                                                        if (video.mood.isNotBlank()) add(video.mood)
                                                        if (video.folderName.isNotBlank()) add(video.folderName)
                                                        if (video.durationMs > 0L) add(Formatters.formatDuration(video.durationMs))
                                                    }.joinToString(" · ")
                                                    Text(
                                                        text = videoMeta.ifBlank { "Hidden Video" },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (!isSelectionMode) {
                                                    FilledTonalButton(
                                                        onClick = { onUnhideVideos(setOf(video.contentUri)) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                        modifier = Modifier.padding(end = 2.dp)
                                                    ) {
                                                        Icon(MikaIcons.Eye, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Unhide", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                    }
                                                    Box {
                                                        MikaTooltipIconButton(
                                                            description = "Video options",
                                                            onClick = { menuExpanded = true },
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
                                                        VideoItemDropdownMenu(
                                                            expanded = menuExpanded,
                                                            onDismiss = { menuExpanded = false },
                                                            onPlay = { onPlayHiddenVideo(video, hiddenVideos) },
                                                            isFavorite = video.isFavorite,
                                                            onToggleFavorite = { onToggleVideoFavorite(video) },
                                                            onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                                            onCopy = { onCopyVideos(listOf(video)) },
                                                            onMove = { onMoveVideos(listOf(video)) },
                                                            onHide = { onUnhideVideos(setOf(video.contentUri)) },
                                                            hideLabel = "Unhide",
                                                            onShare = { onShareVideos(listOf(video)) },
                                                            onInfo = { infoVideo = video },
                                                            onRemove = { onMoveHiddenVideosToTrash(listOf(video)) }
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
            }

            MikaSelectionBottomBar(
                visible = isSelectionMode,
                actions = listOf(
                    MikaSelectionAction(
                        id = "all",
                        label = "All",
                        icon = MikaIcons.SelectAll,
                        onClick = { selectedKeys = visibleEntries.mapTo(LinkedHashSet()) { it.selectionKey } }
                    ),
                    MikaSelectionAction(
                        id = "invert",
                        label = "Invert",
                        icon = MikaIcons.InvertSelection,
                        onClick = {
                            val visibleKeys = visibleEntries.map { it.selectionKey }
                            selectedKeys = visibleKeys.filterTo(LinkedHashSet()) { it !in selectedKeys }
                        }
                    ),
                    MikaSelectionAction(
                        id = "copy",
                        label = "Copy",
                        icon = MikaIcons.Copy,
                        onClick = {
                            val aud = selectedAudioTargets
                            val vid = selectedVideoTargets
                            selectedKeys = emptySet()
                            dragSelectActive = false
                            if (aud.isNotEmpty()) onCopySongs(aud)
                            else if (vid.isNotEmpty()) onCopyVideos(vid)
                        }
                    ),
                    MikaSelectionAction(
                        id = "move",
                        label = "Move",
                        icon = MikaIcons.FolderMove,
                        onClick = {
                            val aud = selectedAudioTargets
                            val vid = selectedVideoTargets
                            selectedKeys = emptySet()
                            dragSelectActive = false
                            if (aud.isNotEmpty()) onMoveSongs(aud)
                            else if (vid.isNotEmpty()) onMoveVideos(vid)
                        }
                    ),
                    MikaSelectionAction(
                        id = "unhide",
                        label = "Unhide",
                        icon = MikaIcons.Eye,
                        onClick = unhideSelected
                    ),
                    MikaSelectionAction(
                        id = "trash",
                        label = "Delete",
                        icon = MikaIcons.Trash,
                        isDestructive = true,
                        onClick = trashSelected
                    )
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = LocalMikaMiniPlayerBottomInset.current)
            )
        }
    }
}
