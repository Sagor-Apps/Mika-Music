package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.viewmodel.SearchResultsState
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.youtube.ui.screens.YouTubeSearchTabContent
import dev.sagor.mika.youtube.viewmodel.YouTubeSearchViewModel

private enum class SearchSourceTab(val label: String) {
    LOCAL("Local"),
    YOUTUBE("YouTube")
}

private enum class SearchScopeFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUM_ARTISTS("Album Artists"),
    ALBUMS("Albums"),
    GENRES("Genres"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
    VIDEOS("Videos")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    query: String,
    results: SearchResultsState,
    history: List<String>,
    currentSongId: Long?,
    isPlaying: Boolean,
    showLyricsBadges: Boolean,
    onQueryChange: (String) -> Unit,
    onCommitQuery: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenSmartPlaylist: (String) -> Unit = {},
    onOpenFolder: (String) -> Unit,
    onOpenGenre: (String) -> Unit = {},
    onPlayVideo: (VideoItem) -> Unit = {},
    onToggleVideoFavorite: (VideoItem) -> Unit = {},
    onRateAndMoodVideo: ((VideoItem) -> Unit)? = null,
    onCopyVideo: (VideoItem) -> Unit = {},
    onMoveVideo: (VideoItem) -> Unit = {},
    onHideVideo: (VideoItem) -> Unit = {},
    onShareVideo: (VideoItem) -> Unit = {},
    onDeleteVideo: (VideoItem) -> Unit = {},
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
    onBulkMoveToTrash: () -> Unit = {},
    onShuffleSongs: ((List<Song>) -> Unit)? = null,
    onAddAllToQueue: ((List<Song>) -> Unit)? = null,
    initialSearchTab: String? = null,
    youTubeViewModel: YouTubeSearchViewModel? = null,
    onOpenYouTubeWatch: (String) -> Unit = {},
    onOpenYouTubeChannel: (String) -> Unit = {},
    onOpenYouTubePlaylist: (String) -> Unit = {},
    onBrowseSongs: () -> Unit = {},
    onBrowseAlbums: () -> Unit = {},
    onBrowseArtists: () -> Unit = {},
    onBrowseGenres: () -> Unit = {},
    onBrowseFolders: () -> Unit = {},
    onBrowsePlaylists: () -> Unit = {},
    onBrowseComposers: () -> Unit = {},
    onBrowseYears: () -> Unit = {}
) {
    var selectedSourceTab by rememberSaveable(initialSearchTab) {
        mutableStateOf(
            if (initialSearchTab.equals("YOUTUBE", ignoreCase = true)) {
                SearchSourceTab.YOUTUBE
            } else {
                SearchSourceTab.LOCAL
            }
        )
    }
    val ytQueryState = youTubeViewModel?.query?.collectAsStateWithLifecycle()
    val ytQuery = ytQueryState?.value.orEmpty()

    val isSelectionMode = selectedSongIds.isNotEmpty() && selectedSourceTab == SearchSourceTab.LOCAL
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    var confirmClearHistory by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(SearchScopeFilter.ALL) }
    var showSearchActionsMenu by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    infoVideo?.let { target ->
        VideoInfoDialog(video = target, onDismiss = { infoVideo = null })
    }

    LaunchedEffect(query, results) {
        val currentCount = when (activeFilter) {
            SearchScopeFilter.ALL -> Int.MAX_VALUE
            SearchScopeFilter.SONGS -> results.songs.size
            SearchScopeFilter.ARTISTS -> results.artists.size
            SearchScopeFilter.ALBUM_ARTISTS -> results.albumArtists.size
            SearchScopeFilter.ALBUMS -> results.albums.size
            SearchScopeFilter.GENRES -> results.genres.size
            SearchScopeFilter.PLAYLISTS -> results.playlists.size + results.smartPlaylists.size
            SearchScopeFilter.FOLDERS -> results.folders.size
            SearchScopeFilter.VIDEOS -> results.videos.size
        }
        if (currentCount == 0) {
            activeFilter = SearchScopeFilter.ALL
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear Search History?", fontWeight = FontWeight.Bold) },
            text = { Text("All saved search queries will be cleared.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        onClearHistory()
                    }
                ) {
                    Text("Clear", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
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
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(results.songs) },
                    onInvertSelection = { onInvertSelection(results.songs) },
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MikaTooltipIconButton(description = "Back", onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(MikaIcons.ArrowLeft, contentDescription = "Back", modifier = Modifier.size(mikaScaledIcon(24.dp)))
                        }

                        val searchFocusRequester = remember { FocusRequester() }
                        val keyboardController = LocalSoftwareKeyboardController.current
                        LaunchedEffect(Unit) {
                            runCatching { searchFocusRequester.requestFocus() }
                            keyboardController?.show()
                        }
                        val activeQueryText = if (selectedSourceTab == SearchSourceTab.YOUTUBE) ytQuery else query
                        OutlinedTextField(
                            value = activeQueryText,
                            onValueChange = { text ->
                                if (selectedSourceTab == SearchSourceTab.YOUTUBE) {
                                    youTubeViewModel?.onQueryChanged(text)
                                } else {
                                    onQueryChange(text)
                                }
                            },
                            placeholder = {
                                Text(
                                    text = if (selectedSourceTab == SearchSourceTab.YOUTUBE) "Search YouTube" else "Search Anything",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            leadingIcon = { Icon(MikaIcons.Search, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            trailingIcon = {
                                if (activeQueryText.isNotEmpty()) {
                                    MikaTooltipIconButton(
                                        description = "Clear search",
                                        onClick = {
                                            if (selectedSourceTab == SearchSourceTab.YOUTUBE) {
                                                youTubeViewModel?.onQueryChanged("")
                                            } else {
                                                onQueryChange("")
                                            }
                                        }
                                    ) {
                                        Icon(MikaIcons.Close, contentDescription = "Clear search", modifier = Modifier.size(20.dp))
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (selectedSourceTab == SearchSourceTab.YOUTUBE) {
                                        youTubeViewModel?.submitQuery()
                                    } else {
                                        onCommitQuery(query)
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .focusRequester(searchFocusRequester)
                                .testTag("search_input")
                        )
                    }

                    SecondaryTabRow(
                        selectedTabIndex = selectedSourceTab.ordinal,
                        containerColor = Color.Transparent
                    ) {
                        SearchSourceTab.entries.forEach { tab ->
                            Tab(
                                selected = selectedSourceTab == tab,
                                onClick = { selectedSourceTab = tab },
                                text = { Text(tab.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("search_source_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                if (selectedSourceTab == SearchSourceTab.LOCAL && query.isNotBlank() && !results.isEmpty) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchScopeFilter.entries.forEach { scope ->
                            val count = when (scope) {
                                SearchScopeFilter.ALL -> results.songs.size + results.artists.size + results.albumArtists.size +
                                    results.albums.size + results.genres.size + results.playlists.size + results.smartPlaylists.size + results.folders.size + results.videos.size
                                SearchScopeFilter.SONGS -> results.songs.size
                                SearchScopeFilter.ARTISTS -> results.artists.size
                                SearchScopeFilter.ALBUM_ARTISTS -> results.albumArtists.size
                                SearchScopeFilter.ALBUMS -> results.albums.size
                                SearchScopeFilter.GENRES -> results.genres.size
                                SearchScopeFilter.PLAYLISTS -> results.playlists.size + results.smartPlaylists.size
                                SearchScopeFilter.FOLDERS -> results.folders.size
                                SearchScopeFilter.VIDEOS -> results.videos.size
                            }
                            if (scope == SearchScopeFilter.ALL || count > 0) {
                                FilterChip(
                                    selected = activeFilter == scope,
                                    onClick = { activeFilter = scope },
                                    label = {
                                        Text(
                                            text = if (scope == SearchScopeFilter.ALL) "All" else "${scope.label} ($count)",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                )
                            }
                        }
                    }
                    if (results.songs.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.SONGS)) {
                        val outlineStroke = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("search_results_action_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    onCommitQuery(query)
                                    val cb = onShuffleSongs
                                    if (cb != null) {
                                        cb(results.songs)
                                    } else {
                                        val shuffled = results.songs.shuffled()
                                        shuffled.firstOrNull()?.let { onPlaySong(it, shuffled) }
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                border = outlineStroke,
                                modifier = Modifier
                                    .height(38.dp)
                                    .width(56.dp)
                                    .testTag("search_shuffle_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MikaIcons.Shuffle,
                                        contentDescription = "Shuffle results",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    onCommitQuery(query)
                                    results.songs.firstOrNull()?.let { onPlaySong(it, results.songs) }
                                },
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                border = outlineStroke,
                                modifier = Modifier
                                    .height(38.dp)
                                    .width(56.dp)
                                    .testTag("search_play_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MikaIcons.PlayBold,
                                        contentDescription = "Play results",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { onSelectAllVisible(results.songs) },
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                border = outlineStroke,
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("search_select_btn")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                ) {
                                    Text(
                                        text = "Select",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            Box {
                                Surface(
                                    onClick = { showSearchActionsMenu = true },
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = outlineStroke,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("search_more_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = MikaIcons.MoreVert,
                                            contentDescription = "More search actions",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                MikaDropdownMenu(
                                    expanded = showSearchActionsMenu,
                                    onDismissRequest = { showSearchActionsMenu = false }
                                ) {
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Play All", fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            showSearchActionsMenu = false
                                            onCommitQuery(query)
                                            results.songs.firstOrNull()?.let { onPlaySong(it, results.songs) }
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Shuffle All", fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            showSearchActionsMenu = false
                                            onCommitQuery(query)
                                            val cb = onShuffleSongs
                                            if (cb != null) cb(results.songs)
                                            else {
                                                val shuffled = results.songs.shuffled()
                                                shuffled.firstOrNull()?.let { onPlaySong(it, shuffled) }
                                            }
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.Queue, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Add All to Queue", fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            showSearchActionsMenu = false
                                            val qCb = onAddAllToQueue
                                            if (qCb != null) {
                                                qCb(results.songs)
                                            } else {
                                                onSelectAllVisible(results.songs)
                                                onBulkAddToQueue()
                                            }
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.SelectAll, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Select All (${results.songs.size})", fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            showSearchActionsMenu = false
                                            onSelectAllVisible(results.songs)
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
    ) { padding ->
        if (selectedSourceTab == SearchSourceTab.YOUTUBE) {
            if (youTubeViewModel != null) {
                YouTubeSearchTabContent(
                    viewModel = youTubeViewModel,
                    onOpenWatch = onOpenYouTubeWatch,
                    onOpenChannel = onOpenYouTubeChannel,
                    onOpenPlaylist = onOpenYouTubePlaylist,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "YouTube search is unavailable.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (query.isBlank()) {
            val miniInset = LocalMikaMiniPlayerBottomInset.current
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp + miniInset),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (history.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { confirmClearHistory = true }) {
                                Text("Clear all")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            history.forEach { item ->
                                InputChip(
                                    selected = false,
                                    onClick = { onQueryChange(item) },
                                    label = { Text(item) },
                                    leadingIcon = {
                                        Icon(MikaIcons.Clock, null, modifier = Modifier.size(16.dp))
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = MikaIcons.Close,
                                            contentDescription = "Remove $item",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onRemoveHistoryItem(item) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Local-only Browse category grid (hidden on YouTube tab & during active search)
                SearchLocalBrowseGrid(
                    onBrowseSongs = onBrowseSongs,
                    onBrowseAlbums = onBrowseAlbums,
                    onBrowseArtists = onBrowseArtists,
                    onBrowseGenres = onBrowseGenres,
                    onBrowseFolders = onBrowseFolders,
                    onBrowsePlaylists = onBrowsePlaylists,
                    onBrowseComposers = onBrowseComposers,
                    onBrowseYears = onBrowseYears
                )
            }
        } else if (results.isEmpty) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No matches for \"$query\"", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Try a different title, artist, genre, mood or video name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (results.songs.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.SONGS)) {
                    item { GroupTitle("Songs (${results.songs.size})") }
                    items(results.songs, key = { "s_${it.id}" }, contentType = { "song_row" }) { song ->
                        SongRow(
                            song = song,
                            isCurrentTrack = song.id == currentSongId,
                            isPlaying = isPlaying,
                            isSelectionMode = isSelectionMode,
                            isSelected = song.id in selectedSongIds,
                            showLyricsBadge = showLyricsBadges,
                            onClick = {
                                if (isSelectionMode) {
                                    onToggleSongSelection(song.id)
                                } else {
                                    onCommitQuery(query)
                                    onPlaySong(song, results.songs)
                                }
                            },
                            onLongClick = { onToggleSongSelection(song.id) },
                            onMoreClick = { onSongMoreClick(song) },
                            showLikeButton = showLikeButton,
                            swipeLeftAction = swipeLeftAction,
                            swipeRightAction = swipeRightAction,
                            onToggleFavorite = onToggleFavorite,
                            onExecuteSwipeAction = onExecuteSwipeAction,
                            onRateAndMood = onRateAndMood
                        )
                    }
                }

                if (results.artists.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.ARTISTS)) {
                    item { GroupTitle("Artists (${results.artists.size})") }
                    items(results.artists, key = { "ar_${it.id}_${it.name}" }, contentType = { "artist_row" }) { artist ->
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenArtist(artist.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(MikaIcons.User, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(artist.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        "${artist.songCount} songs · ${artist.albumCount} albums",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.albumArtists.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.ALBUM_ARTISTS)) {
                    item { GroupTitle("Album Artists (${results.albumArtists.size})") }
                    items(results.albumArtists, key = { "aa_${it.id}_${it.name}" }, contentType = { "album_artist_row" }) { albumArtist ->
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenArtist(albumArtist.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (albumArtist.representativeSong != null) {
                                    TrackArtwork(song = albumArtist.representativeSong, modifier = Modifier.size(42.dp))
                                } else {
                                    Icon(MikaIcons.User, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(albumArtist.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${albumArtist.albumCount} albums · ${albumArtist.songCount} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.albums.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.ALBUMS)) {
                    item { GroupTitle("Albums (${results.albums.size})") }
                    items(results.albums, key = { "al_${it.id}_${it.name}" }, contentType = { "album_row" }) { album ->
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenAlbum(album.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArtwork(song = album.representativeSong, modifier = Modifier.size(46.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${album.artist} · ${album.trackCount} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (results.genres.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.GENRES)) {
                    item { GroupTitle("Genres (${results.genres.size})") }
                    items(results.genres, key = { "gn_${it.name}" }, contentType = { "genre_row" }) { genre ->
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenGenre(genre.name)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(MikaIcons.Category, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(genre.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        "${genre.songCount} tracks · ${Formatters.formatDuration(genre.totalDurationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if ((results.playlists.isNotEmpty() || results.smartPlaylists.isNotEmpty()) && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.PLAYLISTS)) {
                    item { GroupTitle("Playlists (${results.playlists.size + results.smartPlaylists.size})") }
                    items(results.smartPlaylists, key = { "spl_${it.smartPlaylist.id}" }, contentType = { "smart_playlist_row" }) { item ->
                        val spl = item.smartPlaylist
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenSmartPlaylist(spl.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlaylistCollageArtwork(songs = item.songs, modifier = Modifier.size(46.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = spl.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.smart_playlist_badge),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text("${item.matchingCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(
                                    imageVector = MikaIcons.MagicPen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    items(results.playlists, key = { "pl_${it.id}" }, contentType = { "playlist_row" }) { pl ->
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenPlaylist(pl.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlaylistCollageArtwork(songs = pl.songs, modifier = Modifier.size(46.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${pl.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                if (results.folders.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.FOLDERS)) {
                    item { GroupTitle("Folders (${results.folders.size})") }
                    items(results.folders, key = { "fd_${it.path}" }, contentType = { "folder_row" }) { folder ->
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onOpenFolder(folder.path)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(MikaIcons.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(folder.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(folder.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (results.videos.isNotEmpty() && (activeFilter == SearchScopeFilter.ALL || activeFilter == SearchScopeFilter.VIDEOS)) {
                    item { GroupTitle("Videos (${results.videos.size})") }
                    items(results.videos, key = { "vd_${it.id}_${it.contentUri}" }, contentType = { "video_row" }) { video ->
                        var showVideoMenu by remember(video.contentUri) { mutableStateOf(false) }
                        Surface(
                            onClick = {
                                onCommitQuery(query)
                                onPlayVideo(video)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(MikaIcons.VideoLinear, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(video.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val meta = buildList {
                                        if (video.rating > 0) add("★${video.rating}")
                                        if (video.mood.isNotBlank()) add(video.mood)
                                        if (video.folderName.isNotBlank()) add(video.folderName)
                                        if (video.durationMs > 0L) add(Formatters.formatDuration(video.durationMs))
                                    }.joinToString(" · ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleVideoFavorite(video) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("search_video_like_${video.id}")
                                ) {
                                    Icon(
                                        imageVector = if (video.isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                        contentDescription = if (video.isFavorite) "Unlike video" else "Like video",
                                        tint = if (video.isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { showVideoMenu = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("search_video_more_${video.id}")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.MoreVert,
                                            contentDescription = "Video options",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    VideoItemDropdownMenu(
                                        expanded = showVideoMenu,
                                        onDismiss = { showVideoMenu = false },
                                        onPlay = {
                                            onCommitQuery(query)
                                            onPlayVideo(video)
                                        },
                                        isFavorite = video.isFavorite,
                                        onToggleFavorite = { onToggleVideoFavorite(video) },
                                        onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                        onCopy = { onCopyVideo(video) },
                                        onMove = { onMoveVideo(video) },
                                        onHide = { onHideVideo(video) },
                                        onShare = { onShareVideo(video) },
                                        onInfo = { infoVideo = video },
                                        onRemove = { onDeleteVideo(video) }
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

@Composable
private fun GroupTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
    )
}

private data class BrowseCategorySpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
private fun SearchLocalBrowseGrid(
    onBrowseSongs: () -> Unit,
    onBrowseAlbums: () -> Unit,
    onBrowseArtists: () -> Unit,
    onBrowseGenres: () -> Unit,
    onBrowseFolders: () -> Unit,
    onBrowsePlaylists: () -> Unit,
    onBrowseComposers: () -> Unit,
    onBrowseYears: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = mikaColors.accentSecondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val categories = remember(
        primary, secondary, tertiary,
        onBrowseSongs, onBrowseAlbums, onBrowseArtists, onBrowseGenres,
        onBrowseFolders, onBrowsePlaylists, onBrowseComposers, onBrowseYears
    ) {
        listOf(
            BrowseCategorySpec("songs", "Songs", MikaIcons.MusicNote, primary, onBrowseSongs),
            BrowseCategorySpec("albums", "Albums", MikaIcons.Disc, lerp(primary, tertiary, 0.55f), onBrowseAlbums),
            BrowseCategorySpec("artists", "Artists", MikaIcons.User, lerp(secondary, Color(0xFFEC4899), 0.35f), onBrowseArtists),
            BrowseCategorySpec("genres", "Genres", MikaIcons.Category, tertiary, onBrowseGenres),
            BrowseCategorySpec("folders", "Folders", MikaIcons.Folder, lerp(tertiary, Color(0xFF10B981), 0.50f), onBrowseFolders),
            BrowseCategorySpec("playlists", "Playlists", MikaIcons.Playlist, lerp(secondary, Color(0xFFF59E0B), 0.35f), onBrowsePlaylists),
            BrowseCategorySpec("composers", "Composers", MikaIcons.Edit, lerp(primary, secondary, 0.50f), onBrowseComposers),
            BrowseCategorySpec("years", "Years", MikaIcons.Calendar, lerp(primary, Color(0xFFEF4444), 0.42f), onBrowseYears)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_browse_grid"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Browse",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        )

        categories.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { spec ->
                    SearchBrowseCard(
                        spec = spec,
                        isDark = mikaColors.isDark,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SearchBrowseCard(
    spec: BrowseCategorySpec,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)
    val base = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    val gradStart = lerp(base, spec.tint, if (isDark) 0.12f else 0.06f)
    val gradEnd = lerp(base, spec.tint, if (isDark) 0.28f else 0.20f)
    val borderStroke = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.40f else 0.48f)
    )

    Surface(
        shape = cardShape,
        color = Color.Transparent,
        border = borderStroke,
        modifier = modifier
            .height(98.dp)
            .clip(cardShape)
            .clickable(onClick = spec.onClick)
            .testTag("search_browse_card_${spec.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = (if (isDark) Color.White else spec.tint).copy(alpha = if (isDark) 0.16f else 0.22f),
                modifier = Modifier
                    .size(66.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 10.dp)
            )
            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
    }
}

