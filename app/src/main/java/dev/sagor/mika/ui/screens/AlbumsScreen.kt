package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.MikaVerticalGridFastScroller
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.SubpageHeader
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaSubpageHeaderStyles

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    onAlbumClick: (Long) -> Unit,
    scrollToTopTrigger: Int = 0,
    modifier: Modifier = Modifier,
    resumeUiEnabled: Boolean = false,
    lastPlayedAlbumId: Long = -1L,
    onResumeAlbum: ((Album) -> Unit)? = null
) {
    if (albums.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = MikaIcons.Disc,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text("No albums discovered yet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("albums_screen")) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        val gridState = rememberLazyGridState()
        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > 0) {
                gridState.animateScrollToItem(0)
            }
        }
        val resumeAlbum = if (resumeUiEnabled && lastPlayedAlbumId > 0L) {
            albums.firstOrNull { it.id == lastPlayedAlbumId }
        } else null
        val accent = MaterialTheme.colorScheme.primary
        MikaVerticalGridFastScroller(
            gridState = gridState,
            totalItems = albums.size + if (resumeAlbum != null) 1 else 0,
            columns = columns,
            sectionLabelProvider = { idx ->
                val adjusted = (idx - if (resumeAlbum != null) 1 else 0).coerceAtLeast(0)
                albums.getOrNull(adjusted)?.name?.trim()?.firstOrNull()?.uppercase()
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (resumeAlbum != null) {
                    item(
                        key = "albums_resume_banner",
                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                    ) {
                        dev.sagor.mika.ui.components.MikaGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            tintColor = accent,
                            tintStrength = 0.14f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("albums_resume_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TrackArtwork(
                                    song = resumeAlbum.representativeSong,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.size(48.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "LAST PLAYED ALBUM",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = accent
                                    )
                                    Text(
                                        text = resumeAlbum.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = resumeAlbum.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (onResumeAlbum != null) onResumeAlbum(resumeAlbum)
                                        else onAlbumClick(resumeAlbum.id)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("albums_resume_button")
                                ) {
                                    Icon(MikaIcons.PlayBold, contentDescription = "Resume album", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Resume", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                items(albums, key = { "${it.id}_${it.name}" }, contentType = { "album_grid_card" }) { album ->
                    val isLastPlayed = resumeUiEnabled && lastPlayedAlbumId > 0L && album.id == lastPlayedAlbumId
                    Surface(
                        onClick = { onAlbumClick(album.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isLastPlayed) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                        border = if (isLastPlayed) BorderStroke(1.8.dp, accent) else null,
                        modifier = if (isLastPlayed) Modifier.testTag("album_card_last_played_${album.id}") else Modifier
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                TrackArtwork(
                                    song = album.representativeSong,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                if (isLastPlayed) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "LAST PLAYED",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 9.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isLastPlayed) accent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${album.artist} · ${album.trackCount} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    album: Album?,
    albumSongs: List<Song>,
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
    androidx.compose.runtime.LaunchedEffect(album == null) {
        if (album == null) onBack()
    }
    if (album == null) return

    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(albumSongs) },
                    onInvertSelection = { onInvertSelection(albumSongs) },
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
                    title = album.name,
                    onNavigationClick = onBack
                )
            }
        }
    ) { padding ->
        val listState = rememberLazyListState()
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = albumSongs.size + 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "album_header", contentType = "album_header") {
                    SubpageHeader(
                        style = LocalMikaSubpageHeaderStyles.current.album,
                        title = album.name,
                        subtitle = "${album.artist} · ${albumSongs.size} tracks",
                        backdropSong = album.representativeSong,
                        onPlayAll = { onPlayAll(albumSongs, false) },
                        onShuffle = { onPlayAll(albumSongs, true) },
                        primaryActionLabel = "Play Album",
                        artworkContent = { artModifier, radius ->
                            TrackArtwork(
                                song = album.representativeSong,
                                cornerRadius = radius,
                                modifier = artModifier
                            )
                        }
                    )
                }

                items(albumSongs, key = { it.id }, contentType = { "song_row" }) { song ->
                    SongRow(
                        song = song,
                        isCurrentTrack = song.id == currentSongId,
                        isPlaying = isPlaying,
                        isSelectionMode = isSelectionMode,
                        isSelected = song.id in selectedSongIds,
                        showLyricsBadge = showLyricsBadges,
                        onClick = {
                            if (isSelectionMode) onToggleSongSelection(song.id)
                            else onPlaySong(song, albumSongs)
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
