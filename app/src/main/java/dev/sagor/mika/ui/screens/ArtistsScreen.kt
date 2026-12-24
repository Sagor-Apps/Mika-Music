package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.SubpageHeader
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaSubpageHeaderStyles

@Composable
fun ArtistsScreen(
    artists: List<Artist>,
    onArtistClick: (Long) -> Unit,
    scrollToTopTrigger: Int = 0,
    resumeUiEnabled: Boolean = false,
    lastPlayedArtistId: Long = -1L,
    onResumeArtist: ((Artist) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (artists.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = MikaIcons.User,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text("No artists discovered yet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }
    val resumeArtist = if (resumeUiEnabled && lastPlayedArtistId > 0L) {
        artists.firstOrNull { it.id == lastPlayedArtistId }
    } else null
    val accent = MaterialTheme.colorScheme.primary
    MikaVerticalFastScroller(
        listState = listState,
        totalItems = artists.size + if (resumeArtist != null) 1 else 0,
        sectionLabelProvider = { idx ->
            val adjusted = (idx - if (resumeArtist != null) 1 else 0).coerceAtLeast(0)
            artists.getOrNull(adjusted)?.name?.trim()?.firstOrNull()?.uppercase()
        },
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("artists_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (resumeArtist != null) {
                item(key = "artists_resume_banner") {
                    dev.sagor.mika.ui.components.MikaGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = accent,
                        tintStrength = 0.14f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("artists_resume_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TrackArtwork(
                                song = resumeArtist.representativeSong,
                                cornerRadius = 24.dp,
                                modifier = Modifier.size(48.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "LAST PLAYED ARTIST",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = accent
                                )
                                Text(
                                    text = resumeArtist.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${resumeArtist.songCount} songs · ${resumeArtist.albumCount} albums",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    if (onResumeArtist != null) onResumeArtist(resumeArtist)
                                    else onArtistClick(resumeArtist.id)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("artists_resume_button")
                            ) {
                                Icon(MikaIcons.PlayBold, contentDescription = "Resume artist", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Resume", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            items(artists, key = { "${it.id}_${it.name}" }, contentType = { "artist_row" }) { artist ->
                val isLastPlayed = resumeUiEnabled && lastPlayedArtistId > 0L && artist.id == lastPlayedArtistId
                Surface(
                    onClick = { onArtistClick(artist.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isLastPlayed) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                    border = if (isLastPlayed) BorderStroke(1.8.dp, accent) else null,
                    modifier = if (isLastPlayed) Modifier.testTag("artist_row_last_played_${artist.id}") else Modifier
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            song = artist.representativeSong,
                            cornerRadius = 28.dp,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${artist.songCount} songs · ${artist.albumCount} albums",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    artist: Artist?,
    artistAlbums: List<Album>,
    artistSongs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    showLyricsBadges: Boolean,
    onBack: () -> Unit,
    onAlbumClick: (Long) -> Unit,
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
    androidx.compose.runtime.LaunchedEffect(artist == null) {
        if (artist == null) onBack()
    }
    if (artist == null) return

    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(artistSongs) },
                    onInvertSelection = { onInvertSelection(artistSongs) },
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
                    title = artist.name,
                    onNavigationClick = onBack
                )
            }
        }
    ) { padding ->
        val listState = rememberLazyListState()
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = artistSongs.size + 3,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    SubpageHeader(
                        style = LocalMikaSubpageHeaderStyles.current.artist,
                        title = artist.name,
                        subtitle = "${artist.songCount} songs · ${artist.albumCount} albums",
                        backdropSong = artist.representativeSong,
                        onPlayAll = { onPlayAll(artistSongs, false) },
                        onShuffle = { onPlayAll(artistSongs, true) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                        artworkContent = { artModifier, _ ->
                            TrackArtwork(
                                song = artist.representativeSong,
                                cornerRadius = 999.dp,
                                modifier = artModifier
                            )
                        }
                    )
                }

                if (artistAlbums.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Albums",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(artistAlbums, key = { "${it.id}_${it.name}" }, contentType = { "artist_album_card" }) { album ->
                                    Surface(
                                        onClick = { onAlbumClick(album.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.width(128.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            TrackArtwork(
                                                song = album.representativeSong,
                                                cornerRadius = 10.dp,
                                                modifier = Modifier.size(112.dp)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = album.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${album.trackCount} tracks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Songs",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                items(artistSongs, key = { it.id }, contentType = { "song_row" }) { song ->
                    SongRow(
                        song = song,
                        isCurrentTrack = song.id == currentSongId,
                        isPlaying = isPlaying,
                        isSelectionMode = isSelectionMode,
                        isSelected = song.id in selectedSongIds,
                        showLyricsBadge = showLyricsBadges,
                        onClick = {
                            if (isSelectionMode) onToggleSongSelection(song.id)
                            else onPlaySong(song, artistSongs)
                        },
                        onLongClick = { onToggleSongSelection(song.id) },
                        onMoreClick = { onSongMoreClick(song) },
                        onLyricsBadgeLongClick = onLyricsBadgeLongClick?.let { cb -> { cb(song) } },
                        showLikeButton = showLikeButton,
                        swipeLeftAction = swipeLeftAction,
                        swipeRightAction = swipeRightAction,
                        onToggleFavorite = onToggleFavorite,
                        onExecuteSwipeAction = onExecuteSwipeAction,
                        onRateAndMood = onRateAndMood,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}
