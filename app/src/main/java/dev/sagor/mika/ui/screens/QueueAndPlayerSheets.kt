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
import androidx.compose.foundation.layout.heightIn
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
import dev.sagor.mika.ui.components.MikaSwitch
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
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
import dev.sagor.mika.ui.components.MikaReorderHandle
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.rememberMikaReorderableState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.ui.theme.LocalMikaActualArtworkInLists
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaPlayingHighlightStyle
import dev.sagor.mika.ui.theme.LocalMikaSongTileStyle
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
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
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
    onSaveQueueAsPlaylist: ((String) -> Unit)? = null,
    playHistory: List<dev.sagor.mika.data.db.PlayHistoryEntity> = emptyList(),
    onClearDuplicates: () -> Int = { 0 },
    onClearPrevious: () -> Int = { 0 },
    onClearNext: () -> Int = { 0 }
) {
    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = mikaColors.accentSecondary
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var headerDismissDragPx by remember { mutableFloatStateOf(0f) }
    val latestMoveItem by rememberUpdatedState(onMoveItem)
    val latestDismiss by rememberUpdatedState(onDismiss)

    var showFilter by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    val isFiltered = filterQuery.isNotBlank()
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddTracksMenu by remember { mutableStateOf(false) }
    var activeAddTrackMode by remember { mutableStateOf<dev.sagor.mika.ui.components.QueueAddTrackMode?>(null) }
    var showClearMenu by remember { mutableStateOf(false) }
    var showAddTracksDialog by remember { mutableStateOf(false) }
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var showClearQueueConfirm by remember { mutableStateOf(false) }
    var savePlaylistName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (playbackState.queue.isNotEmpty() && playbackState.currentIndex >= 0) {
            listState.scrollToItem((playbackState.currentIndex - 1).coerceIn(0, playbackState.queue.lastIndex))
        }
    }

    val canonicalEntries = remember(playbackState.queue) {
        buildQueueDragEntries(playbackState.queue)
    }
    val reorderState = rememberMikaReorderableState(
        items = canonicalEntries,
        keySelector = { it.stableKey },
        spacing = 4.dp,
        lazyListState = listState,
        onCommitOrder = { _, start, end ->
            latestMoveItem(start, end)
        }
    )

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
                        shape = RoundedCornerShape(12.dp),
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

    if (showClearQueueConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearQueueConfirm = false },
            title = { Text("Clear Queue?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Remove all ${playbackState.queue.size} ${if (playbackState.queue.size == 1) "track" else "tracks"} from the current playback queue and stop playback?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearQueueConfirm = false
                        onClearQueue()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("queue_clear_confirm_button")
                ) {
                    Text(
                        "Clear",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearQueueConfirm = false },
                    modifier = Modifier.testTag("queue_clear_cancel_button")
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            },
            modifier = Modifier.testTag("queue_clear_confirm_dialog")
        )
    }

    activeAddTrackMode?.let { mode ->
        val queuedIds = remember(playbackState.queue) { playbackState.queue.map { it.id }.toSet() }
        dev.sagor.mika.ui.components.QueueAddTracksMenuDialog(
            mode = mode,
            allSongs = allSongs,
            currentSong = playbackState.currentSong,
            playHistory = playHistory,
            queuedIds = queuedIds,
            onAddSongs = { songs, _ ->
                if (songs.isNotEmpty()) {
                    onAddSongsToQueue(songs)
                }
            },
            onDismiss = { activeAddTrackMode = null }
        )
    }

    BackHandler(enabled = !showAddTracksDialog && activeAddTrackMode == null && !showSavePlaylistDialog && !showClearQueueConfirm) {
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
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                    color = mikaColors.glassSurface,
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
                                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 4.dp)
                                ) {
                                    Text(
                                        text = "Queue",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$queuePos/$queueCount • ${Formatters.formatDurationNoSeconds(totalDurationMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy((-10).dp)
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
                                            modifier = Modifier.size(mikaScaledIcon(19.dp))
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
                                                modifier = Modifier.size(mikaScaledIcon(19.dp))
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
                                            modifier = Modifier.size(mikaScaledIcon(19.dp))
                                        )
                                    }
                                    Box {
                                        MikaTooltipIconButton(
                                            description = "Add Tracks",
                                            onClick = { showAddTracksMenu = true },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("queue_add_tracks_button")
                                        ) {
                                            Icon(
                                                MikaIcons.AddCircle,
                                                contentDescription = "Add Tracks",
                                                tint = accent,
                                                modifier = Modifier.size(mikaScaledIcon(19.dp))
                                            )
                                        }
                                        MikaDropdownMenu(
                                            expanded = showAddTracksMenu,
                                            onDismissRequest = { showAddTracksMenu = false },
                                            modifier = Modifier.testTag("queue_add_tracks_menu")
                                        ) {
                                            dev.sagor.mika.ui.components.QueueAddTrackMode.entries.forEach { mode ->
                                                val modeIcon = when (mode) {
                                                    dev.sagor.mika.ui.components.QueueAddTrackMode.RANDOM -> MikaIcons.Shuffle
                                                    dev.sagor.mika.ui.components.QueueAddTrackMode.TIME_RANGE -> MikaIcons.Clock
                                                    dev.sagor.mika.ui.components.QueueAddTrackMode.MOOD -> MikaIcons.Mood
                                                    dev.sagor.mika.ui.components.QueueAddTrackMode.RATINGS -> MikaIcons.Star
                                                    dev.sagor.mika.ui.components.QueueAddTrackMode.SIMILAR_TRACKS -> MikaIcons.MusicNote
                                                    dev.sagor.mika.ui.components.QueueAddTrackMode.RECOMMENDED -> MikaIcons.TrendUp
                                                }
                                                MikaDropdownMenuItem(
                                                    leadingIcon = { Icon(modeIcon, null, modifier = Modifier.size(18.dp)) },
                                                    text = { Text(mode.label) },
                                                    enabled = allSongs.isNotEmpty(),
                                                    onClick = {
                                                        showAddTracksMenu = false
                                                        activeAddTrackMode = mode
                                                    },
                                                    modifier = Modifier.testTag("queue_add_option_${mode.name.lowercase()}")
                                                )
                                            }
                                        }
                                    }
                                    Box {
                                        MikaTooltipIconButton(
                                            description = "Clear queue options",
                                            enabled = playbackState.queue.isNotEmpty(),
                                            onClick = { showClearMenu = true },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("queue_clear_button")
                                        ) {
                                            Icon(
                                                MikaIcons.Cleaning,
                                                contentDescription = "Clear queue",
                                                tint = if (playbackState.queue.isNotEmpty()) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                                },
                                                modifier = Modifier.size(mikaScaledIcon(19.dp))
                                            )
                                        }
                                        MikaDropdownMenu(
                                            expanded = showClearMenu,
                                            onDismissRequest = { showClearMenu = false },
                                            modifier = Modifier.testTag("queue_clear_menu")
                                        ) {
                                            val hasPrev = playbackState.currentIndex > 0
                                            val hasNext = playbackState.currentIndex in playbackState.queue.indices &&
                                                playbackState.currentIndex < playbackState.queue.lastIndex
                                            val hasDuplicates = remember(playbackState.queue) {
                                                playbackState.queue.size != playbackState.queue.map { it.id }.distinct().size
                                            }
                                            MikaDropdownMenuItem(
                                                leadingIcon = { Icon(MikaIcons.Filter, null, modifier = Modifier.size(18.dp)) },
                                                text = { Text(dev.sagor.mika.ui.components.QueueClearMode.DUPLICATED_TRACKS.label) },
                                                enabled = hasDuplicates,
                                                onClick = {
                                                    showClearMenu = false
                                                    onClearDuplicates()
                                                },
                                                modifier = Modifier.testTag("queue_clear_duplicates_option")
                                            )
                                            MikaDropdownMenuItem(
                                                leadingIcon = { Icon(MikaIcons.ArrowLeft, null, modifier = Modifier.size(18.dp)) },
                                                text = { Text(dev.sagor.mika.ui.components.QueueClearMode.PREVIOUS.label) },
                                                enabled = hasPrev,
                                                onClick = {
                                                    showClearMenu = false
                                                    onClearPrevious()
                                                },
                                                modifier = Modifier.testTag("queue_clear_previous_option")
                                            )
                                            MikaDropdownMenuItem(
                                                leadingIcon = { Icon(MikaIcons.ArrowRight, null, modifier = Modifier.size(18.dp)) },
                                                text = { Text(dev.sagor.mika.ui.components.QueueClearMode.NEXT.label) },
                                                enabled = hasNext,
                                                onClick = {
                                                    showClearMenu = false
                                                    onClearNext()
                                                },
                                                modifier = Modifier.testTag("queue_clear_next_option")
                                            )
                                            MikaDropdownMenuItem(
                                                leadingIcon = { Icon(MikaIcons.Cleaning, null, modifier = Modifier.size(18.dp)) },
                                                text = { Text(dev.sagor.mika.ui.components.QueueClearMode.ALL.label) },
                                                enabled = playbackState.queue.isNotEmpty(),
                                                onClick = {
                                                    showClearMenu = false
                                                    showClearQueueConfirm = true
                                                },
                                                modifier = Modifier.testTag("queue_clear_all_option")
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
                                            modifier = Modifier.size(mikaScaledIcon(21.dp))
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }

                        HorizontalDivider(color = mikaColors.glassBorder)

                        val visibleEntries = remember(reorderState.items.toList(), filterQuery) {
                            val q = filterQuery.trim()
                            if (q.isEmpty()) reorderState.items.toList()
                            else reorderState.items.filter { entry ->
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
                            val currentEntryKey = remember(canonicalEntries, playbackState.currentIndex) {
                                canonicalEntries.getOrNull(playbackState.currentIndex)?.stableKey
                            }
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = reorderState.draggingKey == null,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(
                                    items = visibleEntries,
                                    key = { _, entry -> entry.stableKey },
                                    contentType = { _, _ -> "queue_item" }
                                ) { visibleIdx, entry ->
                                    val song = entry.song
                                    val itemKey = entry.stableKey
                                    val queueIndex = entry.originalIndex
                                    val liveIndex = if (isFiltered) queueIndex else visibleIdx
                                    val isCurrent = itemKey == currentEntryKey
                                    val isDragging = reorderState.isDraggingKey(itemKey)
                                    val latestCurrentPos by rememberUpdatedState(liveIndex)
                                    val rowShape = RoundedCornerShape(12.dp)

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
                                            PlayingTrackHighlightStyle.FULL_RECTANGLE -> Modifier
                                                .background(
                                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (mikaColors.isDark) 0.72f else 0.88f),
                                                    RoundedCornerShape(0.dp)
                                                )
                                        }
                                        else -> Modifier
                                    }

                                    val swipeOffsetX = remember(itemKey) { Animatable(0f) }
                                    val swipeThresholdPx = with(density) { 76.dp.toPx() }
                                    val maxSwipePx = with(density) { 108.dp.toPx() }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDragging) 100f else if (isCurrent) 1f else 0f)
                                            .then(
                                                if (isDragging) {
                                                    Modifier
                                                } else {
                                                    Modifier.animateItem(
                                                        fadeInSpec = null,
                                                        fadeOutSpec = null,
                                                        placementSpec = spring(
                                                            stiffness = Spring.StiffnessMediumLow,
                                                            dampingRatio = Spring.DampingRatioNoBouncy
                                                        )
                                                    )
                                                }
                                            )
                                            .graphicsLayer {
                                                if (isDragging) {
                                                    translationY = reorderState.dragOffsetY
                                                    scaleX = 1.03f
                                                    scaleY = 1.03f
                                                    shadowElevation = with(density) { 18.dp.toPx() }
                                                    shape = rowShape
                                                    clip = true
                                                }
                                            }
                                            .then(if (!isDragging) Modifier.clip(rowShape) else Modifier)
                                    ) {
                                        val swipeFeatureEnabled = queueSwipeEnabled &&
                                            (queueSwipeLeftAction != TrackSwipeAction.NONE || queueSwipeRightAction != TrackSwipeAction.NONE)
                                        val latestCanSwipe by rememberUpdatedState(swipeFeatureEnabled && reorderState.draggingKey == null)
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

                                        val qTileStyle = LocalMikaSongTileStyle.current
                                        val qArtSize = when (qTileStyle) {
                                            SongTileStyle.COMPACT_DENSE -> 40.dp
                                            SongTileStyle.SHOWCASE_META -> 56.dp
                                            else -> 48.dp
                                        }
                                        val qArtCorner = when (qTileStyle) {
                                            SongTileStyle.COMPACT_DENSE -> 8.dp
                                            SongTileStyle.SHOWCASE_META -> 12.dp
                                            SongTileStyle.DIVIDER_FLAT -> 6.dp
                                            else -> 10.dp
                                        }
                                        val qRowBg = if (!isCurrent && !isDragging) {
                                            when (qTileStyle) {
                                                SongTileStyle.ELEVATED_CARD -> MaterialTheme.colorScheme.surfaceContainerLow
                                                SongTileStyle.GLASS_TILE -> LocalMikaColors.current.glassSurface.copy(alpha = if (LocalMikaColors.current.isDark) 0.54f else 0.72f)
                                                SongTileStyle.SHOWCASE_META -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (LocalMikaColors.current.isDark) 0.45f else 0.65f)
                                            }
                                        } else {
                                            Color.Transparent
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) }
                                                .onSizeChanged { size ->
                                                    if (size.height > 0) {
                                                        reorderState.itemHeights[itemKey] = size.height
                                                        reorderState.fallbackItemHeightPx = size.height.toFloat()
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
                                                .clickable {
                                                    val idx = if (isFiltered) {
                                                        queueIndex
                                                    } else {
                                                        reorderState.items.indexOfFirst { it.stableKey == itemKey }
                                                            .takeIf { it >= 0 } ?: queueIndex
                                                    }
                                                    onSelectIndex(idx)
                                                }
                                                .background(qRowBg, rowShape)
                                                .padding(
                                                    start = 8.dp,
                                                    end = 4.dp,
                                                    top = if (qTileStyle == SongTileStyle.COMPACT_DENSE) 4.dp else 7.dp,
                                                    bottom = if (qTileStyle == SongTileStyle.COMPACT_DENSE) 4.dp else 7.dp
                                                )
                                                .testTag("queue_item_${song.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TrackArtwork(
                                                song = song,
                                                cornerRadius = qArtCorner,
                                                isCurrentTrack = isCurrent,
                                                isPlaying = playbackState.isPlaying,
                                                preserveAspectRatio = LocalMikaActualArtworkInLists.current,
                                                modifier = Modifier.size(qArtSize)
                                            )
                                            Spacer(Modifier.width(if (qTileStyle == SongTileStyle.COMPACT_DENSE) 8.dp else 10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = song.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (qTileStyle == SongTileStyle.SHOWCASE_META && song.album.isNotBlank()) {
                                                        "${song.artist.ifBlank { "Unknown Artist" }} · ${song.album}"
                                                    } else {
                                                        song.artist.ifBlank { song.album.ifBlank { "Unknown Artist" } }
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!isFiltered) {
                                                MikaReorderHandle(
                                                    state = reorderState,
                                                    itemKey = itemKey,
                                                    contentDescription = "Drag to reorder",
                                                    accent = if (isDragging || isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    iconSize = 18.dp,
                                                    modifier = Modifier.testTag("queue_drag_handle_$liveIndex")
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val idx = if (isFiltered) {
                                                        queueIndex
                                                    } else {
                                                        reorderState.items.indexOfFirst { it.stableKey == itemKey }
                                                            .takeIf { it >= 0 } ?: queueIndex
                                                    }
                                                    onRemoveIndex(idx)
                                                },
                                                modifier = Modifier.size(48.dp)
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
    onDismiss: () -> Unit,
    onStartAfterTracks: (Int, Boolean) -> Unit = { _, _ -> }
) {
    var timerMode by remember(sleepTimerState.isActive, sleepTimerState.remainingTracks) {
        mutableStateOf(if (sleepTimerState.remainingTracks > 0) 1 else 0)
    }
    var customMinutes by remember { mutableFloatStateOf(25f) }
    var customSongs by remember { mutableFloatStateOf(3f) }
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
                        text = if (sleepTimerState.isActive) "Playback will pause automatically" else "Stop by time or number of songs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (sleepTimerState.isActive) {
                val isTrackCount = sleepTimerState.remainingTracks > 0
                Surface(
                    shape = RoundedCornerShape(12.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TIMER ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                                Text(
                                    text = when {
                                        sleepTimerState.stopAtEndOfTrack -> "Stops at end of current track"
                                        isTrackCount -> "${sleepTimerState.remainingTracks} ${if (sleepTimerState.remainingTracks == 1) "song" else "songs"} remaining"
                                        else -> Formatters.formatDuration(sleepTimerState.remainingMs)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!sleepTimerState.stopAtEndOfTrack) {
                                    FilledTonalButton(onClick = { onExtendTimer(5) }) {
                                        Text(if (isTrackCount) "+1" else "+5m", fontWeight = FontWeight.Bold)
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

                        if (!sleepTimerState.stopAtEndOfTrack) {
                            val ratio = if (isTrackCount && sleepTimerState.totalConfiguredTracks > 0) {
                                (sleepTimerState.remainingTracks.toFloat() / sleepTimerState.totalConfiguredTracks.toFloat())
                                    .coerceIn(0f, 1f)
                            } else if (sleepTimerState.totalConfiguredMs > 0L) {
                                (sleepTimerState.remainingMs.toFloat() / sleepTimerState.totalConfiguredMs.toFloat())
                                    .coerceIn(0f, 1f)
                            } else null
                            if (ratio != null) {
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
            }

            // Mode selector: Time vs Songs
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0 to "By Time", 1 to "By Songs").forEach { (idx, label) ->
                        val selected = timerMode == idx
                        Surface(
                            onClick = { timerMode = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(if (idx == 0) "sleep_mode_time" else "sleep_mode_songs")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (idx == 0) MikaIcons.Clock else MikaIcons.MusicNote,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (timerMode == 0) {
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
                    shape = RoundedCornerShape(12.dp),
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
                            MikaSwitch(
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sleep_start_time_button")
                ) {
                    Text("Start ${customMinutes.toInt()} min Sleep Timer", fontWeight = FontWeight.Bold)
                }
            } else {
                // Preset song counts
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(1, 2, 3, 5, 10, 15, 20)) { count ->
                        val selected = sleepTimerState.isActive && sleepTimerState.remainingTracks == count
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (count == 1) onSetEndOfTrack()
                                else onStartAfterTracks(count, sleepTimerState.fadeOutEnabled)
                                onDismiss()
                            },
                            label = {
                                Text(
                                    if (count == 1) "1 song" else "$count songs",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val songsInt = customSongs.toInt().coerceIn(1, 30)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Stop after songs", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (songsInt == 1) "1 song" else "$songsInt songs",
                                style = MaterialTheme.typography.titleSmall,
                                color = accent
                            )
                        }
                        CompactSlimSlider(
                            value = customSongs,
                            onValueChange = { customSongs = it },
                            valueRange = 1f..30f,
                            accentColor = accent
                        )
                        Text(
                            text = "Playback pauses automatically when the selected number of tracks finishes playing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val songsInt = customSongs.toInt().coerceIn(1, 30)
                Button(
                    onClick = {
                        onStartAfterTracks(songsInt, sleepTimerState.fadeOutEnabled)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sleep_start_songs_button")
                ) {
                    Text(
                        if (songsInt == 1) "Stop after 1 song" else "Stop after $songsInt songs",
                        fontWeight = FontWeight.Bold
                    )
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
        secondaryColor = accentColor,
        trackHeight = 3.dp,
        thumbRadius = 6.dp,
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

