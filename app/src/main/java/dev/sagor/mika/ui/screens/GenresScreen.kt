package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.GenreItem
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.MikaSortDropdownMenu
import dev.sagor.mika.ui.components.SubpageHeader
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaSubpageHeaderStyles
import dev.sagor.mika.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenresScreen(
    genres: List<GenreItem>,
    sortField: GenreSortField,
    sortDirection: SortDirection,
    onUpdateSort: (GenreSortField, SortDirection) -> Unit,
    onBack: () -> Unit,
    onGenreClick: (String) -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Genres",
                onNavigationClick = onBack,
                actions = {
                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("genres_sort_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Sort,
                                contentDescription = "Sort genres (${sortField.label})",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        MikaSortDropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            fields = GenreSortField.entries,
                            currentField = sortField,
                            currentDirection = sortDirection,
                            labelProvider = { it.label },
                            iconProvider = { field ->
                                when (field) {
                                    GenreSortField.NAME -> MikaIcons.Category
                                    GenreSortField.TRACK_COUNT -> MikaIcons.MusicNote
                                    GenreSortField.DURATION -> MikaIcons.Clock
                                    GenreSortField.MOST_PLAYED -> MikaIcons.StatusUp
                                    GenreSortField.AVERAGE_DURATION -> MikaIcons.SliderHorizontal
                                }
                            },
                            onSelect = onUpdateSort
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (genres.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = MikaIcons.Category,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(60.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("No genres indexed yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        } else {
            val listState = dev.sagor.mika.ui.components.rememberPersistentLazyListState("genres_screen_list")
            MikaVerticalFastScroller(
                listState = listState,
                totalItems = genres.size,
                sectionLabelProvider = { idx -> genres.getOrNull(idx)?.name?.trim()?.firstOrNull()?.uppercase() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("genres_screen"),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                items(genres, key = { it.name }, contentType = { "genre_row" }) { genre ->
                    Surface(
                        onClick = { onGenreClick(genre.name) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                song = genre.representativeSong,
                                cornerRadius = 12.dp,
                                bitmapSizePx = 150,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = genre.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${genre.songCount} tracks · ${Formatters.formatDuration(genre.totalDurationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = MikaIcons.ArrowRight,
                                contentDescription = null,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreDetailScreen(
    genreName: String,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    showLyricsBadges: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>, Boolean) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onLyricsBadgeLongClick: ((Song) -> Unit)? = null,
    showLikeButton: Boolean = false,
    swipeLeftAction: TrackSwipeAction = TrackSwipeAction.NONE,
    swipeRightAction: TrackSwipeAction = TrackSwipeAction.NONE,
    onToggleFavorite: (Song) -> Unit = {},
    onExecuteSwipeAction: (Song, TrackSwipeAction) -> Unit = { _, _ -> },
    onRateAndMood: (Song) -> Unit = {},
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
    onBulkMoveToTrash: () -> Unit = {}
) {
    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(songs) },
                    onInvertSelection = { onInvertSelection(songs) },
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
                    title = genreName,
                    onNavigationClick = onBack
                )
            }
        }
    ) { padding ->
        val listState = rememberLazyListState()
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = songs.size + 1,
            sectionLabelProvider = { idx ->
                songs.getOrNull((idx - 1).coerceAtLeast(0))?.title?.trim()?.firstOrNull()?.uppercase()
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
            if (songs.isNotEmpty()) {
                item(key = "genre_header", contentType = "genre_header") {
                    val representative = songs.firstOrNull { it.hasArtwork } ?: songs.firstOrNull()
                    SubpageHeader(
                        style = LocalMikaSubpageHeaderStyles.current.genre,
                        title = genreName,
                        subtitle = "${songs.size} ${if (songs.size == 1) "track" else "tracks"}",
                        backdropSong = representative,
                        onPlayAll = { onPlayAll(songs, false) },
                        onShuffle = { onPlayAll(songs, true) },
                        artworkContent = { artModifier, radius ->
                            TrackArtwork(
                                song = representative,
                                cornerRadius = radius,
                                modifier = artModifier
                            )
                        }
                    )
                }
            }

            items(songs, key = { it.id }, contentType = { "song_row" }) { song ->
                SongRow(
                    song = song,
                    isCurrentTrack = song.id == currentSongId,
                    isPlaying = isPlaying,
                    isSelectionMode = isSelectionMode,
                    isSelected = song.id in selectedSongIds,
                    showLyricsBadge = showLyricsBadges,
                    onClick = {
                        if (isSelectionMode) onToggleSongSelection(song.id)
                        else onPlaySong(song, songs)
                    },
                    onLongClick = { onToggleSongSelection(song.id) },
                    onMoreClick = { onSongMoreClick(song) },
                    onLyricsBadgeLongClick = onLyricsBadgeLongClick?.let { cb -> { cb(song) } },
                    showLikeButton = showLikeButton,
                    swipeLeftAction = swipeLeftAction,
                    swipeRightAction = swipeRightAction,
                    onToggleFavorite = onToggleFavorite,
                    onExecuteSwipeAction = onExecuteSwipeAction,
                    onRateAndMood = onRateAndMood
                )
            }
        }
        }
    }
}
