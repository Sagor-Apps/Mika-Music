package dev.sagor.mika.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaIconTooltip
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaActualArtworkRatio
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaPlayingHighlightStyle
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.swipeIcon
import dev.sagor.mika.ui.components.swipeTint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    playbackState: PlaybackUiState,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onClearQueue: () -> Unit,
    onDismiss: () -> Unit,
    allSongs: List<Song> = emptyList(),
    onTogglePlayPause: () -> Unit = {},
    onToggleFavorite: (Long) -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onAddSongsToQueue: (List<Song>) -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    queueSwipeEnabled: Boolean = true,
    queueSwipeLeftAction: TrackSwipeAction = TrackSwipeAction.TRASH,
    queueSwipeRightAction: TrackSwipeAction = TrackSwipeAction.FAVORITE,
    onExecuteQueueSwipeAction: ((Song, Int, TrackSwipeAction) -> Unit)? = null,
    onSaveQueueAsPlaylist: ((String) -> Unit)? = null
) {
    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = mikaColors.accentSecondary
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(164f) }
    val itemSpacingPx = with(density) { 4.dp.toPx() }
    var headerDismissDragPx by remember { mutableFloatStateOf(0f) }
    val latestMoveItem by rememberUpdatedState(onMoveItem)
    val latestDismiss by rememberUpdatedState(onDismiss)

    var showFilter by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    val isFiltered = filterQuery.isNotBlank()
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddTracksDialog by remember { mutableStateOf(false) }
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var savePlaylistName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (playbackState.queue.isNotEmpty() && playbackState.currentIndex >= 0) {
            listState.scrollToItem((playbackState.currentIndex - 1).coerceIn(0, playbackState.queue.lastIndex))
        }
    }

    var pendingCommitSongIds by remember { mutableStateOf<List<Long>?>(null) }
    var pendingCommitDeadlineMs by remember { mutableLongStateOf(0L) }

    val canonicalEntries = remember(playbackState.queue) {
        buildQueueDragEntries(playbackState.queue)
    }
    val draftEntries = remember {
        mutableStateListOf<QueueDragEntry>().apply { addAll(canonicalEntries) }
    }
    LaunchedEffect(canonicalEntries, draggingKey) {
        if (draggingKey != null) return@LaunchedEffect
        val pending = pendingCommitSongIds
        if (pending != null) {
            if (canonicalEntries.map { it.song.id } == pending) {
                pendingCommitSongIds = null
                if (!queueEntriesMatch(draftEntries, canonicalEntries)) {
                    draftEntries.clear()
                    draftEntries.addAll(canonicalEntries)
                }
                return@LaunchedEffect
            }
            val remainingMs = pendingCommitDeadlineMs - SystemClock.elapsedRealtime()
            if (remainingMs > 0L) {
                delay(remainingMs)
                if (draggingKey == null && pendingCommitSongIds != null) {
                    pendingCommitSongIds = null
                    if (!queueEntriesMatch(draftEntries, canonicalEntries)) {
                        draftEntries.clear()
                        draftEntries.addAll(canonicalEntries)
                    }
                }
                return@LaunchedEffect
            } else {
                pendingCommitSongIds = null
            }
        }
        if (!queueEntriesMatch(draftEntries, canonicalEntries)) {
            draftEntries.clear()
            draftEntries.addAll(canonicalEntries)
        }
    }

    LaunchedEffect(draggingKey) {
        val activeKey = draggingKey ?: return@LaunchedEffect
        val edgeThresholdPx = with(density) { 56.dp.toPx() }
        val maxScrollPerFramePx = with(density) { 10.dp.toPx() }
        while (draggingKey == activeKey) {
            val layoutInfo = listState.layoutInfo
            val activeInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeKey }
            if (activeInfo != null) {
                val viewportStart = layoutInfo.viewportStartOffset.toFloat()
                val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
                val visualTop = activeInfo.offset + dragOffsetY
                val visualBottom = visualTop + activeInfo.size
                val delta = when {
                    visualBottom > viewportEnd - edgeThresholdPx -> {
                        val ratio = ((visualBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1.5f)
                        maxScrollPerFramePx * ratio
                    }
                    visualTop < viewportStart + edgeThresholdPx -> {
                        val ratio = (((viewportStart + edgeThresholdPx) - visualTop) / edgeThresholdPx).coerceIn(0f, 1.5f)
                        -maxScrollPerFramePx * ratio
                    }
                    else -> 0f
                }
                if (abs(delta) > 0.5f) {
                    val consumed = listState.scrollBy(delta)
                    if (abs(consumed) > 0.5f) {
                        val updatedInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeKey }
                        val idx = dragCurrentIndex
                        if (updatedInfo != null && idx >= 0) {
                            val center = updatedInfo.offset + dragOffsetY + updatedInfo.size / 2f
                            if (delta > 0f && idx < draftEntries.lastIndex) {
                                val nextInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx + 1 }
                                if (nextInfo != null && center > nextInfo.offset + nextInfo.size / 2f) {
                                    val moved = draftEntries.removeAt(idx)
                                    draftEntries.add(idx + 1, moved)
                                    dragCurrentIndex = idx + 1
                                    dragOffsetY -= (nextInfo.offset - updatedInfo.offset).toFloat()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            } else if (delta < 0f && idx > 0) {
                                val prevInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx - 1 }
                                if (prevInfo != null && center < prevInfo.offset + prevInfo.size / 2f) {
                                    val moved = draftEntries.removeAt(idx)
                                    draftEntries.add(idx - 1, moved)
                                    dragCurrentIndex = idx - 1
                                    dragOffsetY += (updatedInfo.offset - prevInfo.offset).toFloat()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }
                }
            }
            delay(16L)
        }
    }

    val totalDurationMs = remember(playbackState.queue) {
        playbackState.queue.sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val queueCount = playbackState.queue.size
    val queuePos = if (queueCount > 0) (playbackState.currentIndex + 1).coerceIn(1, queueCount) else 0

    if (showAddTracksDialog && allSongs.isNotEmpty()) {
        val currentIds = remember(playbackState.queue) { playbackState.queue.map { it.id }.toSet() }
        val candidates = remember(allSongs, currentIds) {
            allSongs.filter { it.id !in currentIds }.take(60)
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showAddTracksDialog = false },
            title = { Text("Add Tracks to Queue", fontWeight = FontWeight.Bold) },
            text = {
                if (candidates.isEmpty()) {
                    Text("All library tracks are already in your queue.")
                } else {
                    LazyColumn(modifier = Modifier.height(340.dp)) {
                        items(candidates, key = { it.id }) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onAddSongsToQueue(listOf(candidate))
                                        showAddTracksDialog = false
                                    }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArtwork(song = candidate, cornerRadius = 8.dp, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        Formatters.formatArtistAndAlbum(candidate.artist, candidate.album),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(MikaIcons.AddCircle, contentDescription = "Add to queue", tint = accent, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddTracksDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showSavePlaylistDialog && onSaveQueueAsPlaylist != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSavePlaylistDialog = false },
            title = { Text("Save Queue as Playlist", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Save ${playbackState.queue.size} queued tracks to a new playlist.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = savePlaylistName,
                        onValueChange = { savePlaylistName = it },
                        singleLine = true,
                        label = { Text("Playlist name") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("queue_save_playlist_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = savePlaylistName.trim().ifBlank { "Queue Playlist" }
                        onSaveQueueAsPlaylist(trimmed)
                        showSavePlaylistDialog = false
                    },
                    enabled = savePlaylistName.isNotBlank() && playbackState.queue.isNotEmpty(),
                    modifier = Modifier.testTag("queue_save_playlist_confirm")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePlaylistDialog = false }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    BackHandler(enabled = !showAddTracksDialog && !showSavePlaylistDialog) {
        onDismiss()
    }

    val swipeDismissPx = with(density) { 40.dp.toPx() }
    val swipeHeaderModifier = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { headerDismissDragPx = 0f },
            onVerticalDrag = { _, dragAmount ->
                headerDismissDragPx = (headerDismissDragPx + dragAmount).coerceAtLeast(0f)
                if (headerDismissDragPx >= swipeDismissPx) {
                    headerDismissDragPx = 0f
                    latestDismiss()
                }
            },
            onDragEnd = { headerDismissDragPx = 0f },
            onDragCancel = { headerDismissDragPx = 0f }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(
                Brush.verticalGradient(
                    listOf(
                        mikaColors.gradientStart,
                        MaterialTheme.colorScheme.background,
                        mikaColors.gradientEnd
                    )
                )
            )
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("queue_sheet")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Floating Now-Playing Card (swipe downward or tap to minimize)
            playbackState.currentSong?.let { currentSong ->
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(22.dp),
                    color = mikaColors.glassSurface,
                    border = BorderStroke(1.dp, mikaColors.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(swipeHeaderModifier)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                song = currentSong,
                                cornerRadius = 14.dp,
                                bitmapSizePx = 192,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentSong.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentSong.artist.ifBlank { "Unknown Artist" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            MikaIconTooltip(
                                description = if (playbackState.isPlaying) "Pause" else "Play"
                            ) {
                                Surface(
                                    onClick = onTogglePlayPause,
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (playbackState.isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Queue Body Card Container
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, mikaColors.glassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Queue Header (swipe downward to close; no Equalizer button)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(swipeHeaderModifier)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                                    .align(Alignment.CenterHorizontally)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(
                                        text = "Queue",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$queuePos/$queueCount • ${Formatters.formatDurationNoSeconds(totalDurationMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    val canLocateCurrent = playbackState.queue.isNotEmpty() &&
                                        playbackState.currentIndex in playbackState.queue.indices
                                    MikaTooltipIconButton(
                                        description = "Locate current track",
                                        enabled = canLocateCurrent,
                                        onClick = {
                                            if (canLocateCurrent) {
                                                coroutineScope.launch {
                                                    listState.animateScrollToItem(
                                                        playbackState.currentIndex.coerceIn(0, playbackState.queue.lastIndex)
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("queue_locate_current_btn")
                                    ) {
                                        Icon(
                                            MikaIcons.LocateCurrent,
                                            contentDescription = "Locate current track",
                                            tint = if (canLocateCurrent) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                            },
                                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                                        )
                                    }
                                    if (onSaveQueueAsPlaylist != null) {
                                        val canSaveQueue = playbackState.queue.isNotEmpty()
                                        MikaTooltipIconButton(
                                            description = "Save queue as playlist",
                                            enabled = canSaveQueue,
                                            onClick = {
                                                savePlaylistName = "Queue • ${playbackState.queue.size} tracks"
                                                showSavePlaylistDialog = true
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("queue_save_playlist_btn")
                                        ) {
                                            Icon(
                                                MikaIcons.PlaylistAdd,
                                                contentDescription = "Save queue as playlist",
                                                tint = if (canSaveQueue) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                                },
                                                modifier = Modifier.size(mikaScaledIcon(20.dp))
                                            )
                                        }
                                    }
                                    MikaTooltipIconButton(
                                        description = "Filter queue",
                                        onClick = { showFilter = !showFilter; if (!showFilter) filterQuery = "" },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            MikaIcons.Filter,
                                            contentDescription = "Filter queue",
                                            tint = if (showFilter) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(mikaScaledIcon(21.dp))
                                        )
                                    }
                                    Box {
                                        MikaTooltipIconButton(
                                            description = "Queue options",
                                            onClick = { showMoreMenu = true },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                MikaIcons.MoreVert,
                                                contentDescription = "Queue options",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(mikaScaledIcon(21.dp))
                                            )
                                        }
                                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(MikaIcons.LocateCurrent, null, modifier = Modifier.size(18.dp)) },
                                                text = { Text("Locate current track") },
                                                onClick = {
                                                    showMoreMenu = false
                                                    if (playbackState.queue.isNotEmpty() && playbackState.currentIndex >= 0) {
                                                        coroutineScope.launch {
                                                            listState.animateScrollToItem(playbackState.currentIndex.coerceIn(0, playbackState.queue.lastIndex))
                                                        }
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(MikaIcons.BroomBold, null, modifier = Modifier.size(18.dp)) },
                                                text = { Text("Clear Queue") },
                                                onClick = {
                                                    showMoreMenu = false
                                                    onClearQueue()
                                                    onDismiss()
                                                }
                                            )
                                        }
                                    }
                                    MikaTooltipIconButton(
                                        description = "Close queue",
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("queue_collapse_button")
                                    ) {
                                        Icon(
                                            MikaIcons.ArrowDown,
                                            contentDescription = "Close queue",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(mikaScaledIcon(23.dp))
                                        )
                                    }
                                }
                            }
                        }

                        if (showFilter) {
                            OutlinedTextField(
                                value = filterQuery,
                                onValueChange = { filterQuery = it },
                                placeholder = { Text("Filter queue tracks...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }

                        HorizontalDivider(color = mikaColors.glassBorder)

                        val visibleEntries = remember(draftEntries.toList(), filterQuery) {
                            val q = filterQuery.trim()
                            if (q.isEmpty()) draftEntries.toList()
                            else draftEntries.filter { entry ->
                                val s = entry.song
                                s.title.contains(q, ignoreCase = true) ||
                                    s.artist.contains(q, ignoreCase = true) ||
                                    s.album.contains(q, ignoreCase = true)
                            }
                        }

                        if (visibleEntries.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (playbackState.queue.isEmpty()) "Queue is empty" else "No matching tracks in queue",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = draggingKey == null,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(
                                    items = visibleEntries,
                                    key = { _, entry -> entry.stableKey },
                                    contentType = { _, _ -> "queue_item" }
                                ) { visibleIdx, entry ->
                                    val song = entry.song
                                    val itemKey = entry.stableKey
                                    val queueIndex = entry.originalIndex
                                    val isCurrent = queueIndex == playbackState.currentIndex
                                    val isDragging = itemKey == draggingKey
                                    val latestCurrentPos by rememberUpdatedState(visibleIdx)
                                    val rowShape = RoundedCornerShape(14.dp)

                                    val queueHighlightStyle = LocalMikaPlayingHighlightStyle.current
                                    val mikaColors = LocalMikaColors.current
                                    val bgModifier = when {
                                        isDragging -> Modifier
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, rowShape)
                                            .border(1.5.dp, accent, rowShape)
                                        isCurrent -> when (queueHighlightStyle) {
                                            PlayingTrackHighlightStyle.AURORA_GLOW -> Modifier
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(
                                                            accent.copy(alpha = 0.24f),
                                                            secondaryAccent.copy(alpha = 0.12f)
                                                        )
                                                    ),
                                                    rowShape
                                                )
                                                .border(1.2.dp, accent.copy(alpha = 0.65f), rowShape)
                                            PlayingTrackHighlightStyle.LEFT_ACCENT_BAR -> Modifier
                                                .background(accent.copy(alpha = 0.14f), rowShape)
                                            PlayingTrackHighlightStyle.GLASS_PILL -> Modifier
                                                .background(mikaColors.glassSurface, rowShape)
                                                .border(1.dp, accent.copy(alpha = 0.45f), rowShape)
                                            PlayingTrackHighlightStyle.NEON_BORDER -> Modifier
                                                .background(accent.copy(alpha = 0.08f), rowShape)
                                                .border(1.5.dp, Brush.horizontalGradient(listOf(accent, secondaryAccent)), rowShape)
                                            PlayingTrackHighlightStyle.SUBTLE_TINT -> Modifier
                                                .background(accent.copy(alpha = 0.11f), rowShape)
                                        }
                                        else -> Modifier
                                    }

                                    val swipeOffsetX = remember(itemKey) { Animatable(0f) }
                                    val swipeThresholdPx = with(density) { 76.dp.toPx() }
                                    val maxSwipePx = with(density) { 108.dp.toPx() }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = spring(
                                                    stiffness = Spring.StiffnessMediumLow,
                                                    dampingRatio = Spring.DampingRatioNoBouncy
                                                )
                                            )
                                            .zIndex(if (isDragging) 10f else 0f)
                                            .clip(rowShape)
                                    ) {
                                        val swipeFeatureEnabled = queueSwipeEnabled &&
                                            (queueSwipeLeftAction != TrackSwipeAction.NONE || queueSwipeRightAction != TrackSwipeAction.NONE)
                                        val latestCanSwipe by rememberUpdatedState(swipeFeatureEnabled && draggingKey == null)
                                        if (swipeFeatureEnabled && !isDragging && abs(swipeOffsetX.value) > 4f) {
                                            val swipingRight = swipeOffsetX.value > 0f
                                            val activeAction = if (swipingRight) queueSwipeRightAction else queueSwipeLeftAction
                                            if (activeAction != TrackSwipeAction.NONE) {
                                                val swipeTint = activeAction.swipeTint(accent, MaterialTheme.colorScheme.error)
                                                val swipeLabel = if (activeAction == TrackSwipeAction.TRASH) "Remove" else activeAction.label
                                                Row(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .background(swipeTint.copy(alpha = 0.20f), rowShape)
                                                        .padding(horizontal = 16.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = if (swipingRight) Arrangement.Start else Arrangement.End
                                                ) {
                                                    if (swipingRight) {
                                                        Icon(
                                                            imageVector = activeAction.swipeIcon(song.isFavorite),
                                                            contentDescription = swipeLabel,
                                                            tint = swipeTint,
                                                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = swipeLabel,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = swipeTint,
                                                            maxLines = 1
                                                        )
                                                    } else {
                                                        Text(
                                                            text = swipeLabel,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = swipeTint,
                                                            maxLines = 1
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Icon(
                                                            imageVector = activeAction.swipeIcon(song.isFavorite),
                                                            contentDescription = swipeLabel,
                                                            tint = swipeTint,
                                                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                                                .graphicsLayer {
                                                    if (isDragging) {
                                                        translationY = dragOffsetY
                                                        scaleX = 1.02f
                                                        scaleY = 1.02f
                                                        shadowElevation = 14f
                                                    }
                                                }
                                                .onSizeChanged { size ->
                                                    if (size.height > 0) {
                                                        itemHeightPx = size.height.toFloat()
                                                    }
                                                }
                                                .clip(rowShape)
                                                .then(bgModifier)
                                                .then(
                                                    if (swipeFeatureEnabled) {
                                                        Modifier.pointerInput(
                                                            itemKey,
                                                            queueSwipeLeftAction,
                                                            queueSwipeRightAction
                                                        ) {
                                                            detectHorizontalDragGestures(
                                                                onDragEnd = {
                                                                    if (!latestCanSwipe) {
                                                                        coroutineScope.launch { swipeOffsetX.snapTo(0f) }
                                                                        return@detectHorizontalDragGestures
                                                                    }
                                                                    val x = swipeOffsetX.value
                                                                    val triggered = when {
                                                                        x >= swipeThresholdPx && queueSwipeRightAction != TrackSwipeAction.NONE -> queueSwipeRightAction
                                                                        x <= -swipeThresholdPx && queueSwipeLeftAction != TrackSwipeAction.NONE -> queueSwipeLeftAction
                                                                        else -> null
                                                                    }
                                                                    if (triggered != null) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        val targetQueueIdx = latestCurrentPos
                                                                        if (onExecuteQueueSwipeAction != null) {
                                                                            onExecuteQueueSwipeAction(song, targetQueueIdx, triggered)
                                                                        } else {
                                                                            when (triggered) {
                                                                                TrackSwipeAction.TRASH -> onRemoveIndex(targetQueueIdx)
                                                                                TrackSwipeAction.FAVORITE -> onToggleFavorite(song.id)
                                                                                else -> onToggleFavorite(song.id)
                                                                            }
                                                                        }
                                                                    }
                                                                    coroutineScope.launch {
                                                                        swipeOffsetX.animateTo(
                                                                            0f,
                                                                            spring(
                                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                                stiffness = Spring.StiffnessMediumLow
                                                                            )
                                                                        )
                                                                    }
                                                                },
                                                                onDragCancel = {
                                                                    coroutineScope.launch {
                                                                        swipeOffsetX.animateTo(
                                                                            0f,
                                                                            spring(
                                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                                stiffness = Spring.StiffnessMediumLow
                                                                            )
                                                                        )
                                                                    }
                                                                },
                                                                onHorizontalDrag = { _, dragAmount ->
                                                                    if (!latestCanSwipe) return@detectHorizontalDragGestures
                                                                    val minX = if (queueSwipeLeftAction == TrackSwipeAction.NONE) 0f else -maxSwipePx
                                                                    val maxX = if (queueSwipeRightAction == TrackSwipeAction.NONE) 0f else maxSwipePx
                                                                    val nextX = (swipeOffsetX.value + dragAmount).coerceIn(minX, maxX)
                                                                    coroutineScope.launch { swipeOffsetX.snapTo(nextX) }
                                                                }
                                                            )
                                                        }
                                                    } else Modifier
                                                )
                                                .clickable { onSelectIndex(queueIndex) }
                                                .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 7.dp)
                                                .testTag("queue_item_${song.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TrackArtwork(
                                                song = song,
                                                cornerRadius = 10.dp,
                                                isCurrentTrack = isCurrent,
                                                isPlaying = playbackState.isPlaying,
                                                preserveAspectRatio = LocalMikaActualArtworkRatio.current,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = song.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = song.artist.ifBlank { song.album.ifBlank { "Unknown Artist" } },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val latestIsFiltered by rememberUpdatedState(isFiltered)
                                            if (!isFiltered) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .pointerInput(itemKey) {
                                                            awaitEachGesture {
                                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                                if (latestIsFiltered) return@awaitEachGesture
                                                                val startIdx = draftEntries.indexOfFirst { it.stableKey == itemKey }
                                                                if (startIdx < 0) return@awaitEachGesture
                                                                down.consume()
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                draggingKey = itemKey
                                                                dragStartIndex = startIdx
                                                                dragCurrentIndex = startIdx
                                                                dragOffsetY = 0f
                                                                var lastY = down.position.y
                                                                try {
                                                                    while (true) {
                                                                        val event = awaitPointerEvent()
                                                                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                                                        if (!change.pressed) break
                                                                        val dy = change.position.y - lastY
                                                                        lastY = change.position.y
                                                                        change.consume()
                                                                        dragOffsetY += dy
                                                                        val visible = listState.layoutInfo.visibleItemsInfo
                                                                        val currentInfo = visible.firstOrNull { it.key == itemKey }
                                                                        val curIdx = dragCurrentIndex
                                                                        if (currentInfo != null && curIdx >= 0) {
                                                                            val visualCenter = currentInfo.offset + dragOffsetY + currentInfo.size / 2f
                                                                            while (dragCurrentIndex < draftEntries.lastIndex) {
                                                                                val cur = dragCurrentIndex
                                                                                val cInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: currentInfo
                                                                                val nInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur + 1 }
                                                                                val cCenter = cInfo.offset + dragOffsetY + cInfo.size / 2f
                                                                                if (nInfo != null && cCenter > nInfo.offset + nInfo.size / 2f) {
                                                                                    val moved = draftEntries.removeAt(cur)
                                                                                    draftEntries.add(cur + 1, moved)
                                                                                    dragCurrentIndex = cur + 1
                                                                                    dragOffsetY -= (nInfo.offset - cInfo.offset).toFloat().coerceAtLeast(1f)
                                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                                } else break
                                                                            }
                                                                            while (dragCurrentIndex > 0) {
                                                                                val cur = dragCurrentIndex
                                                                                val cInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: currentInfo
                                                                                val pInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur - 1 }
                                                                                val cCenter = cInfo.offset + dragOffsetY + cInfo.size / 2f
                                                                                if (pInfo != null && cCenter < pInfo.offset + pInfo.size / 2f) {
                                                                                    val moved = draftEntries.removeAt(cur)
                                                                                    draftEntries.add(cur - 1, moved)
                                                                                    dragCurrentIndex = cur - 1
                                                                                    dragOffsetY += (cInfo.offset - pInfo.offset).toFloat().coerceAtLeast(1f)
                                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                                } else break
                                                                            }
                                                                        } else {
                                                                            val fullStepPx = (itemHeightPx + itemSpacingPx).coerceAtLeast(48f)
                                                                            val thresholdPx = (fullStepPx * 0.52f).coerceAtLeast(32f)
                                                                            while (dragOffsetY > thresholdPx && dragCurrentIndex < draftEntries.lastIndex) {
                                                                                val next = dragCurrentIndex + 1
                                                                                val moved = draftEntries.removeAt(dragCurrentIndex)
                                                                                draftEntries.add(next, moved)
                                                                                dragCurrentIndex = next
                                                                                dragOffsetY -= fullStepPx
                                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                            }
                                                                            while (dragOffsetY < -thresholdPx && dragCurrentIndex > 0) {
                                                                                val prev = dragCurrentIndex - 1
                                                                                val moved = draftEntries.removeAt(dragCurrentIndex)
                                                                                draftEntries.add(prev, moved)
                                                                                dragCurrentIndex = prev
                                                                                dragOffsetY += fullStepPx
                                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                            }
                                                                        }
                                                                    }
                                                                } finally {
                                                                    val start = dragStartIndex
                                                                    val end = dragCurrentIndex
                                                                    draggingKey = null
                                                                    dragStartIndex = -1
                                                                    dragCurrentIndex = -1
                                                                    dragOffsetY = 0f
                                                                    if (start >= 0 && end >= 0 && start != end) {
                                                                        pendingCommitSongIds = draftEntries.map { it.song.id }
                                                                        pendingCommitDeadlineMs = SystemClock.elapsedRealtime() + 650L
                                                                        latestMoveItem(start, end)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        .testTag("queue_drag_handle_$queueIndex")
                                                ) {
                                                    Icon(
                                                        imageVector = MikaIcons.DragHandle,
                                                        contentDescription = "Drag to reorder",
                                                        tint = if (isDragging || isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onRemoveIndex(queueIndex) },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Icon(
                                                    MikaIcons.Close,
                                                    contentDescription = "Remove from queue",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(mikaScaledIcon(16.dp))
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

            // Bottom Floating Action Bar with opaque high-contrast dark dock so list text never bleeds through
            val dockBg = Color(0xFF131722)
            val dockButtonBg = Color(0xFF21283B)
            val dockButtonBorder = Color.White.copy(alpha = 0.14f)
            val shuffleActiveBg = lerp(dockButtonBg, accent, 0.34f)
            val dockFadeBase = MaterialTheme.colorScheme.surface
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.35f to dockFadeBase.copy(alpha = 0.78f),
                            1.0f to dockFadeBase.copy(alpha = 0.96f)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = dockBg,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .testTag("queue_bottom_dock")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MikaIconTooltip(description = "Clear queue") {
                                Surface(
                                    onClick = {
                                        onClearQueue()
                                        onDismiss()
                                    },
                                    shape = CircleShape,
                                    color = dockButtonBg,
                                    border = BorderStroke(1.dp, dockButtonBorder),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("queue_clear_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            MikaIcons.BroomBold,
                                            contentDescription = "Clear queue",
                                            tint = Color.White,
                                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                                        )
                                    }
                                }
                            }

                            MikaIconTooltip(description = "Add track to queue") {
                                Surface(
                                    onClick = { showAddTracksDialog = true },
                                    shape = CircleShape,
                                    color = dockButtonBg,
                                    border = BorderStroke(1.dp, dockButtonBorder),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("queue_add_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            MikaIcons.AddCircle,
                                            contentDescription = "Add track to queue",
                                            tint = Color.White,
                                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                                        )
                                    }
                                }
                            }

                            MikaIconTooltip(description = "Locate current track") {
                                Surface(
                                    onClick = {
                                        if (playbackState.queue.isNotEmpty() && playbackState.currentIndex >= 0) {
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(playbackState.currentIndex.coerceIn(0, playbackState.queue.lastIndex))
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    color = dockButtonBg,
                                    border = BorderStroke(1.dp, dockButtonBorder),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("queue_scroll_current_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            MikaIcons.LocateCurrent,
                                            contentDescription = "Locate current track",
                                            tint = Color.White,
                                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                                        )
                                    }
                                }
                            }
                        }

                        MikaIconTooltip(
                            description = if (playbackState.shuffleEnabled) "Shuffle queue (On)" else "Shuffle queue"
                        ) {
                            Surface(
                                onClick = onToggleShuffle,
                                shape = RoundedCornerShape(50),
                                color = if (playbackState.shuffleEnabled) shuffleActiveBg else dockButtonBg,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (playbackState.shuffleEnabled) accent else dockButtonBorder
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("queue_shuffle_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        MikaIcons.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (playbackState.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                                    )
                                    Text(
                                        text = "Shuffle",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EqualizerSheet(
    state: EqualizerState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .testTag("equalizer_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Studio Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = onReset
                        )
                        .testTag("equalizer_header_reset")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Equalizer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                    Column {
                        Text("Equalizer & FX", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (state.isSupported) "Studio DSP Active" else "Software DSP",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MikaTooltipIconButton(
                        description = "Reset equalizer",
                        onClick = onReset,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(MikaIcons.Refresh, contentDescription = "Reset equalizer", modifier = Modifier.size(mikaScaledIcon(22.dp)))
                    }
                    Switch(
                        checked = state.enabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("equalizer_enable_switch")
                    )
                }
            }

            // 9 Preset Profiles
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EqPreset.entries) { preset ->
                    FilterChip(
                        selected = state.preset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.label, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            // Compact Vertical Band Faders Side-by-Side
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.bandLevelsMb.forEachIndexed { idx, levelMb ->
                        val freqHz = state.bandFrequenciesHz.getOrElse(idx) { 1000 }
                        VerticalEqFader(
                            frequencyLabel = Formatters.formatFrequencyHz(freqHz),
                            levelMb = levelMb,
                            minMb = state.minBandLevelMb,
                            maxMb = state.maxBandLevelMb,
                            enabled = state.enabled,
                            accentColor = accent,
                            onLevelChange = { onBandChange(idx, it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Compact Side-by-Side Bass Boost & Virtualizer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(MikaIcons.Equalizer, null, tint = accent, modifier = Modifier.size(mikaScaledIcon(18.dp)))
                                Text("Bass", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "${state.bassBoostStrength / 10}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                        CompactSlimSlider(
                            value = state.bassBoostStrength.toFloat(),
                            onValueChange = { onBassBoostChange(it.toInt()) },
                            valueRange = 0f..1000f,
                            accentColor = accent
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(MikaIcons.Disc, null, tint = accent, modifier = Modifier.size(mikaScaledIcon(18.dp)))
                                Text("3D Stage", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "${state.virtualizerStrength / 10}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                        CompactSlimSlider(
                            value = state.virtualizerStrength.toFloat(),
                            onValueChange = { onVirtualizerChange(it.toInt()) },
                            valueRange = 0f..1000f,
                            accentColor = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalEqFader(
    frequencyLabel: String,
    levelMb: Int,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    accentColor: Color,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
    val fraction = ((levelMb - minMb) / range).coerceIn(0f, 1f)
    val dbText = String.format("%+.0f", levelMb / 100f)
    val trackBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val activeColor = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant

    var trackHeightPx by remember { mutableFloatStateOf(1f) }

    fun valueFromY(y: Float): Int {
        val norm = (1f - (y / trackHeightPx)).coerceIn(0f, 1f)
        return (minMb + norm * range).roundToInt().coerceIn(minMb, maxMb)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "${dbText}dB",
            style = MaterialTheme.typography.labelSmall,
            color = if (levelMb != 0 && enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .width(40.dp)
                .height(142.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(minMb, maxMb) {
                    detectTapGestures { offset ->
                        onLevelChange(valueFromY(offset.y))
                    }
                }
                .pointerInput(minMb, maxMb) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        onLevelChange(valueFromY(change.position.y))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 5.dp.toPx()
                val centerX = size.width / 2f
                val pad = 8.dp.toPx()
                val usableH = (size.height - pad * 2).coerceAtLeast(1f)

                // Background rail
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(centerX - trackW / 2f, pad),
                    size = Size(trackW, usableH),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                )

                // 0 dB center marker
                val zeroY = pad + usableH * 0.5f
                drawLine(
                    color = trackBg.copy(alpha = 0.45f),
                    start = Offset(centerX - 9.dp.toPx(), zeroY),
                    end = Offset(centerX + 9.dp.toPx(), zeroY),
                    strokeWidth = 1.5.dp.toPx()
                )

                // Active fill from 0 dB or bottom
                val thumbY = pad + usableH * (1f - fraction)
                val fillTop = minOf(thumbY, zeroY)
                val fillHeight = abs(zeroY - thumbY).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(centerX - trackW / 2f, fillTop),
                    size = Size(trackW, fillHeight),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                )

                // Thumb pill
                drawCircle(
                    color = Color.White,
                    radius = 7.5.dp.toPx(),
                    center = Offset(centerX, thumbY)
                )
                drawCircle(
                    color = activeColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(centerX, thumbY)
                )
            }
        }

        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SleepTimerSheet(
    sleepTimerState: SleepTimerState,
    onStartTimer: (Int, Boolean) -> Unit,
    onExtendTimer: (Int) -> Unit,
    onSetEndOfTrack: () -> Unit,
    onToggleFadeOut: (Boolean) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    var customMinutes by remember { mutableFloatStateOf(25f) }
    val accent = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
                .testTag("sleep_timer_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = {},
                        onDoubleClick = {
                            onCancelTimer()
                            onDismiss()
                        }
                    )
                    .testTag("sleep_timer_header_reset")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MikaIcons.SleepTimer,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(mikaScaledIcon(22.dp))
                    )
                }
                Column {
                    Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (sleepTimerState.isActive) "Playback will pause automatically" else "Auto-stop playback with gentle fade",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (sleepTimerState.isActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TIMER ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                                Text(
                                    text = if (sleepTimerState.stopAtEndOfTrack) {
                                        "Stops at end of current track"
                                    } else {
                                        Formatters.formatDuration(sleepTimerState.remainingMs)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!sleepTimerState.stopAtEndOfTrack) {
                                    FilledTonalButton(onClick = { onExtendTimer(5) }) {
                                        Text("+5m", fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(onClick = {
                                    onCancelTimer()
                                    onDismiss()
                                }) {
                                    Text("Cancel")
                                }
                            }
                        }

                        if (!sleepTimerState.stopAtEndOfTrack && sleepTimerState.totalConfiguredMs > 0L) {
                            val ratio = (sleepTimerState.remainingMs.toFloat() / sleepTimerState.totalConfiguredMs.toFloat())
                                .coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }
            }

            // Preset Durations
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(5, 10, 15, 30, 45, 60, 90)) { mins ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onStartTimer(mins, sleepTimerState.fadeOutEnabled)
                            onDismiss()
                        },
                        label = { Text("${mins}m", fontWeight = FontWeight.Bold) }
                    )
                }
                item {
                    FilterChip(
                        selected = sleepTimerState.stopAtEndOfTrack,
                        onClick = {
                            onSetEndOfTrack()
                            onDismiss()
                        },
                        label = { Text("End of Track", fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom Duration", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${customMinutes.toInt()} min",
                            style = MaterialTheme.typography.titleSmall,
                            color = accent
                        )
                    }
                    CompactSlimSlider(
                        value = customMinutes,
                        onValueChange = { customMinutes = it },
                        valueRange = 1f..120f,
                        accentColor = accent
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(MikaIcons.Equalizer, null, tint = accent, modifier = Modifier.size(mikaScaledIcon(20.dp)))
                            Column {
                                Text("Gentle Fade-Out", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Smoothly lowers volume in final 10 seconds",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = sleepTimerState.fadeOutEnabled,
                            onCheckedChange = onToggleFadeOut
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onStartTimer(customMinutes.toInt(), sleepTimerState.fadeOutEnabled)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start ${customMinutes.toInt()} min Sleep Timer", fontWeight = FontWeight.Bold)
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SpeedAndPitchSheet(
    currentSpeed: Float,
    currentPitch: Float,
    onApply: (speed: Float, pitch: Float) -> Unit,
    onDismiss: () -> Unit
) {
    var speed by remember { mutableFloatStateOf(currentSpeed.coerceIn(0.25f, 2.5f)) }
    var pitch by remember { mutableFloatStateOf(currentPitch.coerceIn(0.5f, 2.0f)) }
    var linkPitchToSpeed by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary

    LaunchedEffect(currentSpeed, currentPitch) {
        speed = currentSpeed.coerceIn(0.25f, 2.5f)
        pitch = currentPitch.coerceIn(0.5f, 2.0f)
    }

    fun round2(value: Float): Float = kotlin.math.round(value * 100f) / 100f

    fun updateValues(newSpeed: Float, newPitch: Float) {
        val safeSpeed = round2(newSpeed.coerceIn(0.25f, 2.5f))
        val safePitch = round2(newPitch.coerceIn(0.5f, 2.0f))
        speed = safeSpeed
        pitch = safePitch
        onApply(safeSpeed, safePitch)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .testTag("speed_pitch_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = {
                                linkPitchToSpeed = false
                                updateValues(1.0f, 1.0f)
                            }
                        )
                        .testTag("speed_pitch_header_reset")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Speedometer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                    Column {
                        Text("Speed & Pitch", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = String.format("Speed %.2fx · Pitch %.2fx", speed, pitch),
                            style = MaterialTheme.typography.bodySmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                TextButton(
                    onClick = {
                        linkPitchToSpeed = false
                        updateValues(1.0f, 1.0f)
                    },
                    modifier = Modifier.testTag("speed_pitch_reset")
                ) {
                    Icon(MikaIcons.Refresh, contentDescription = null, modifier = Modifier.size(mikaScaledIcon(18.dp)))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            }

            // Compact Speed Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Playback Speed", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = String.format("%.2fx", speed),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MikaIconTooltip(description = "Decrease speed") {
                            FilledTonalIconButton(
                                onClick = {
                                    val nextSpeed = (speed - 0.05f).coerceIn(0.25f, 2.5f)
                                    val nextPitch = if (linkPitchToSpeed) nextSpeed.coerceIn(0.5f, 2.0f) else pitch
                                    updateValues(nextSpeed, nextPitch)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(MikaIcons.Remove, contentDescription = "Decrease speed", modifier = Modifier.size(mikaScaledIcon(18.dp)))
                            }
                        }

                        CompactSlimSlider(
                            value = speed,
                            onValueChange = { raw ->
                                val nextSpeed = round2(raw.coerceIn(0.25f, 2.5f))
                                val nextPitch = if (linkPitchToSpeed) nextSpeed.coerceIn(0.5f, 2.0f) else pitch
                                updateValues(nextSpeed, nextPitch)
                            },
                            valueRange = 0.25f..2.50f,
                            accentColor = accent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_speed_slider")
                        )

                        MikaIconTooltip(description = "Increase speed") {
                            FilledTonalIconButton(
                                onClick = {
                                    val nextSpeed = (speed + 0.05f).coerceIn(0.25f, 2.5f)
                                    val nextPitch = if (linkPitchToSpeed) nextSpeed.coerceIn(0.5f, 2.0f) else pitch
                                    updateValues(nextSpeed, nextPitch)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(MikaIcons.Add, contentDescription = "Increase speed", modifier = Modifier.size(mikaScaledIcon(18.dp)))
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(1.00f, 1.25f, 1.50f, 1.70f, 2.00f)) { quickSpeed ->
                            FilterChip(
                                selected = abs(speed - quickSpeed) < 0.015f,
                                onClick = {
                                    val nextPitch = if (linkPitchToSpeed) quickSpeed.coerceIn(0.5f, 2.0f) else pitch
                                    updateValues(quickSpeed, nextPitch)
                                },
                                label = { Text("${String.format("%.2gx", quickSpeed)}", fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }
            }

            // Compact Pitch Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Audio Pitch", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = String.format("%.2fx", pitch),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MikaIconTooltip(description = "Lower pitch") {
                            FilledTonalIconButton(
                                onClick = {
                                    linkPitchToSpeed = false
                                    updateValues(speed, pitch - 0.05f)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(MikaIcons.Remove, contentDescription = "Lower pitch", modifier = Modifier.size(mikaScaledIcon(18.dp)))
                            }
                        }

                        CompactSlimSlider(
                            value = pitch,
                            onValueChange = { raw ->
                                linkPitchToSpeed = false
                                updateValues(speed, raw)
                            },
                            valueRange = 0.50f..2.00f,
                            accentColor = accent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_pitch_slider")
                        )

                        MikaIconTooltip(description = "Raise pitch") {
                            FilledTonalIconButton(
                                onClick = {
                                    linkPitchToSpeed = false
                                    updateValues(speed, pitch + 0.05f)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(MikaIcons.Add, contentDescription = "Raise pitch", modifier = Modifier.size(mikaScaledIcon(18.dp)))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Link pitch to speed (tape effect)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = linkPitchToSpeed,
                            onCheckedChange = { checked ->
                                linkPitchToSpeed = checked
                                if (checked) {
                                    updateValues(speed, speed.coerceIn(0.5f, 2.0f))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactSlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    MikaSleekSlider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        accentColor = accentColor,
        secondaryColor = LocalMikaColors.current.accentSecondary,
        trackHeight = 4.5.dp,
        thumbRadius = 7.dp,
        touchHeight = 34.dp,
        modifier = modifier
    )
}

private data class QueueDragEntry(
    val song: Song,
    val originalIndex: Int,
    val stableKey: String
)

private fun buildQueueDragEntries(queue: List<Song>): List<QueueDragEntry> {
    if (queue.isEmpty()) return emptyList()
    val counts = HashMap<Long, Int>(queue.size)
    return queue.mapIndexed { index, song ->
        val occurrence = counts[song.id] ?: 0
        counts[song.id] = occurrence + 1
        QueueDragEntry(
            song = song,
            originalIndex = index,
            stableKey = "${song.id}_$occurrence"
        )
    }
}

private fun queueEntriesMatch(
    first: List<QueueDragEntry>,
    second: List<QueueDragEntry>
): Boolean {
    if (first.size != second.size) return false
    for (i in first.indices) {
        if (first[i].song != second[i].song || first[i].originalIndex != second[i].originalIndex) {
            return false
        }
    }
    return true
}

