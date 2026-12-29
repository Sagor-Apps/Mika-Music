package dev.sagor.mika.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import androidx.compose.ui.input.nestedscroll.nestedScroll
import dev.sagor.mika.ui.components.HomeLibraryStatsSection
import dev.sagor.mika.ui.components.MikaAutoHideHeaderContainer
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaGlobalHeader
import dev.sagor.mika.ui.components.mikaFrostedBlur
import dev.sagor.mika.ui.components.mikaGlass
import dev.sagor.mika.ui.components.mikaGlassBorderBrush
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.rememberMikaAutoHideHeaderState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaRoundedShape
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import java.util.Calendar

private data class HomeMixDeck(
    val id: String,
    val title: String,
    val subtitle: String,
    val songs: List<Song>,
    val accent: Color
)

@Composable
fun HomeScreen(
    allSongs: List<Song>,
    recentlyPlayed: List<Song>,
    recentlyAdded: List<Song>,
    mostPlayed: List<Song>,
    favorites: List<Song>,
    recentPlaylists: List<Playlist>,
    playlistsCount: Int,
    trashedCount: Int,
    currentSong: Song?,
    isPlayingAudio: Boolean,
    currentVideo: VideoItem?,
    isPlayingVideo: Boolean,
    hasAudioPermission: Boolean,
    bottomNavVisible: Boolean,
    onRequestPermission: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onOpenFullAudioPlayer: () -> Unit,
    onShuffleAll: () -> Unit,
    onPlayFavorites: () -> Unit,
    onNavigateToLibrarySongs: () -> Unit,
    onNavigateToLibraryPlaylists: () -> Unit,
    onNavigateToLibraryFolders: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onImportAudio: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    videos: List<VideoItem> = emptyList(),
    onPlayVideo: (VideoItem) -> Unit = {},
    onToggleVideoPlayPause: () -> Unit = {},
    onExpandVideoPlayer: () -> Unit = {},
    onOpenVideos: () -> Unit = {},
    onToggleVideoFavorite: (VideoItem) -> Unit = {},
    onRateAndMoodVideo: ((VideoItem) -> Unit)? = null,
    onCopyVideo: (VideoItem) -> Unit = {},
    onMoveVideo: (VideoItem) -> Unit = {},
    onHideVideo: (VideoItem) -> Unit = {},
    onShareVideo: (VideoItem) -> Unit = {},
    onDeleteVideo: (VideoItem) -> Unit = {},
    playHistory: List<PlayHistoryEntity> = emptyList(),
    onRateAndMood: (Song) -> Unit = {},
    albums: List<Album> = emptyList(),
    artists: List<Artist> = emptyList(),
    onOpenAlbum: (Long) -> Unit = {},
    onOpenArtist: (Long) -> Unit = {},
    onOpenAlbumsTab: () -> Unit = onNavigateToLibrarySongs,
    onOpenArtistsTab: () -> Unit = onNavigateToLibrarySongs,
    isDrawerOpen: Boolean = false,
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
    onBulkShare: () -> Unit = {},
    onBulkHide: () -> Unit = {},
    onBulkMoveToTrash: () -> Unit = {},
    settings: AppSettings = AppSettings(),
    scrollToTopTrigger: Int = 0,
    onOpenQueue: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val secondary = mikaColors.accentSecondary
    val listState = dev.sagor.mika.ui.components.rememberPersistentLazyListState("home_screen")
    val nowMs = remember(allSongs.size, playHistory.size, recentlyPlayed.size) { System.currentTimeMillis() }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = !isDrawerOpen && isSelectionMode) { onClearSelection() }

    val mostPlayedDayWindows = remember { listOf<Int?>(null, 1, 3, 6, 9, 12) }
    var selectedMostPlayedDays by remember { mutableStateOf<Int?>(null) }
    var selectedMoodFilter by remember { mutableStateOf("All") }
    var selectedMinRating by remember { mutableIntStateOf(1) }
    var activeMixPopup by remember { mutableStateOf<HomeMixDeck?>(null) }
    var randomSeed by remember(allSongs.size) {
        mutableLongStateOf(allSongs.size.toLong() * 31L + (allSongs.firstOrNull()?.id ?: 7L))
    }

    val randomSongs = remember(allSongs, randomSeed) {
        computeRandomSongs(allSongs, seed = randomSeed, limit = 50)
    }

    val unplayedSongs = remember(allSongs) {
        computeUnplayedSongs(allSongs, limit = 50)
    }

    val mixes = remember(allSongs, favorites, mostPlayed, recentlyAdded, randomSongs, unplayedSongs, accent, secondary) {
        buildList {
            if (allSongs.isNotEmpty()) {
                val recSongs = (mostPlayed.take(20) + favorites.take(15) + randomSongs)
                    .distinctBy { it.id }
                    .take(50)
                add(
                    HomeMixDeck(
                        id = "recommended",
                        title = "Recommended",
                        subtitle = recSongs.take(3).joinToString(" · ") { it.title },
                        songs = recSongs,
                        accent = accent
                    )
                )
            }
            if (randomSongs.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "random_mix",
                        title = "Random Mix",
                        subtitle = randomSongs.take(3).joinToString(" · ") { it.title },
                        songs = randomSongs,
                        accent = Color(0xFF0EA5E9)
                    )
                )
            }
            if (favorites.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "favorites_mix",
                        title = "Favorites Mix",
                        subtitle = favorites.take(3).joinToString(" · ") { it.artist.ifBlank { it.title } },
                        songs = favorites.take(60),
                        accent = Color(0xFFF43F5E)
                    )
                )
            }
            if (unplayedSongs.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "unplayed_mix",
                        title = "Unplayed Mix",
                        subtitle = unplayedSongs.take(3).joinToString(" · ") { it.title },
                        songs = unplayedSongs,
                        accent = Color(0xFF8B5CF6)
                    )
                )
            }
            if (mostPlayed.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "heavy_rotation",
                        title = "On Repeat",
                        subtitle = mostPlayed.take(3).joinToString(" · ") { it.title },
                        songs = mostPlayed.take(50),
                        accent = secondary
                    )
                )
            }
            if (recentlyAdded.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "fresh_finds",
                        title = "Fresh Additions",
                        subtitle = recentlyAdded.take(3).joinToString(" · ") { it.title },
                        songs = recentlyAdded.take(50),
                        accent = Color(0xFF10B981)
                    )
                )
            }
        }
    }

    val mostPlayedWindowSongs = remember(allSongs, playHistory, mostPlayed, selectedMostPlayedDays, nowMs) {
        computeMostPlayedSongs(
            allSongs = allSongs,
            playHistory = playHistory,
            mostPlayedFallback = mostPlayed,
            dayWindow = selectedMostPlayedDays,
            nowMs = nowMs,
            limit = 18
        )
    }

    val topArtists = remember(artists, allSongs, playHistory) {
        computeTopArtists(artists = artists, allSongs = allSongs, playHistory = playHistory, limit = 15)
    }

    val topAlbums = remember(albums, allSongs, playHistory) {
        computeTopAlbums(albums = albums, allSongs = allSongs, playHistory = playHistory, limit = 15)
    }

    val moodTagsAvailable = remember(allSongs) {
        val explicitMoods = allSongs.mapNotNull { it.mood.trim().takeIf(String::isNotEmpty) }.distinct()
        listOf("All") + explicitMoods.take(10)
    }

    val moodSongs = remember(allSongs, selectedMoodFilter) {
        computeMoodSongs(allSongs = allSongs, selectedMood = selectedMoodFilter, limit = 18)
    }

    val allRatedAvailable = remember(allSongs) {
        computeRatedSongs(allSongs = allSongs, minRating = 1, limit = 18)
    }

    val ratedSongs = remember(allSongs, selectedMinRating) {
        computeRatedSongs(allSongs = allSongs, minRating = selectedMinRating, limit = 18)
    }

    val handleSongTap: (Song, List<Song>) -> Unit = { song, list ->
        if (isSelectionMode) {
            onToggleSongSelection(song.id)
        } else {
            onPlaySong(song, list)
        }
    }

    val handleSongLongPress: (Song) -> Unit = { song ->
        onToggleSongSelection(song.id)
    }

    val orderedHomeSections = remember(settings.homeSectionOrder, settings.hiddenHomeSections) {
        (settings.homeSectionOrder + HomeSectionId.entries)
            .distinct()
            .filter { it !in settings.hiddenHomeSections }
    }

    val bottomClearance = if (bottomNavVisible) 184.dp else 124.dp
    val headerState = rememberMikaAutoHideHeaderState()
    LaunchedEffect(isSelectionMode) {
        if (isSelectionMode) headerState.show()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        mikaColors.gradientStart.copy(alpha = if (mikaColors.isDark) 0.40f else 0.24f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .nestedScroll(headerState.nestedScrollConnection)
        ) {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(allSongs) },
                    onInvertSelection = { onInvertSelection(allSongs) },
                    onBulkFavorite = onBulkFavorite,
                    onBulkEditTags = onBulkEditTags,
                    onBulkAddToQueue = onBulkAddToQueue,
                    onBulkAddToPlaylist = onBulkAddToPlaylist,
                    onBulkCopyOrMove = onBulkCopyOrMove,
                    onBulkShare = onBulkShare,
                    onBulkHide = onBulkHide,
                    onBulkMoveToTrash = onBulkMoveToTrash,
                    showQuickActionsInTopBar = false,
                    applyStatusBarsPadding = false
                )
            } else {
                val isAtTop by remember {
                    derivedStateOf {
                        listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24
                    }
                }
                val greetingHour = remember(nowMs) {
                    Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
                }
                val greetingTitle = remember(greetingHour) {
                    when (greetingHour) {
                        in 5..11 -> "Good Morning"
                        in 12..16 -> "Good Afternoon"
                        in 17..20 -> "Good Evening"
                        else -> "Good Night"
                    }
                }
                val headerTitle = if (isAtTop && settings.showHomeGreeting) greetingTitle else "Mika Player"
                MikaAutoHideHeaderContainer(state = headerState) {
                    MikaGlobalHeader(
                        onOpenDrawer = onOpenDrawer,
                        onOpenSearch = onOpenSearch,
                        onOpenSettings = onOpenSettings,
                        drawerButtonTestTag = "home_drawer_button",
                        searchButtonTestTag = "home_search_button",
                        settingsButtonTestTag = "home_settings_button",
                        searchDescription = "Search media",
                        titleText = headerTitle
                    )
                }
            }

            val ambientTertiary = MaterialTheme.colorScheme.tertiary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Soft ambient radial backdrop orbs so frosted glass cards have luminous depth
                androidx.compose.foundation.Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .mikaFrostedBlur(radius = 28.dp)
                ) {
                    val orbAlpha = if (mikaColors.isDark) 0.22f else 0.16f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = orbAlpha), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.10f),
                            radius = size.minDimension * 0.62f
                        ),
                        radius = size.minDimension * 0.62f,
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.10f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = orbAlpha * 0.9f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height * 0.28f),
                            radius = size.minDimension * 0.56f
                        ),
                        radius = size.minDimension * 0.56f,
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height * 0.28f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ambientTertiary.copy(alpha = orbAlpha * 0.72f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.34f, size.height * 0.68f),
                            radius = size.minDimension * 0.58f
                        ),
                        radius = size.minDimension * 0.58f,
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.34f, size.height * 0.68f)
                    )
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val fourUpGap = 8.dp
                    val fourUpTileSize = ((maxWidth - 20.dp - fourUpGap * 3) / 4f).coerceIn(72.dp, 96.dp)
                    val listPageWidth = (maxWidth - 44.dp).coerceIn(260.dp, 420.dp)
                MikaVerticalFastScroller(
                    listState = listState,
                    totalItems = orderedHomeSections.size + 1,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_screen"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = bottomClearance),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {

                // Permission Prompt Banner (only when library empty & ungranted)
                if (!hasAudioPermission && allSongs.isEmpty()) {
                    item(key = "home_permission_card") {
                        val permissionContext = LocalContext.current
                        MikaGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            tintColor = accent,
                            tintStrength = 0.12f,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Unlock Your Offline Media",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Grant media access to auto-discover your local tracks, folders, and playlists.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onRequestPermission,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accent,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Allow Access", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onImportAudio,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Pick File", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", permissionContext.packageName, null)
                                            ).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            permissionContext.startActivity(intent)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_open_app_settings_button")
                                ) {
                                    Text(
                                        text = "Open App Settings",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Library Stats asymmetric 3-card summary section
                item(key = "home_library_stats_cards") {
                    val totalDurationMs = remember(allSongs) {
                        allSongs.sumOf { it.durationMs.coerceAtLeast(0L) }
                    }
                    val effectiveAlbumsCount = remember(albums, allSongs) {
                        if (albums.isNotEmpty()) albums.size
                        else allSongs.mapNotNull { it.album.trim().takeIf(String::isNotEmpty) }.distinct().size
                    }
                    val effectiveArtistsCount = remember(artists, allSongs) {
                        if (artists.isNotEmpty()) artists.size
                        else allSongs.mapNotNull { it.artist.trim().takeIf(String::isNotEmpty) }.distinct().size
                    }
                    HomeLibraryStatsSection(
                        songsCount = allSongs.size,
                        totalDurationMs = totalDurationMs,
                        albumsCount = effectiveAlbumsCount,
                        artistsCount = effectiveArtistsCount,
                        onSongsClick = onNavigateToLibrarySongs,
                        onShuffleAllClick = onShuffleAll,
                        onAlbumsClick = onOpenAlbumsTab,
                        onArtistsClick = onOpenArtistsTab,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }

                orderedHomeSections.forEach { sectionId ->
                    when (sectionId) {
                        HomeSectionId.QUICK_ACCESS -> {
                            item(key = "home_quick_access_grid") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp)
                                        .testTag("home_quick_grid"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HomeCompactQuickButton(
                                        title = "Queue",
                                        icon = MikaIcons.Queue,
                                        tint = accent,
                                        onClick = onOpenQueue,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_quick_queue")
                                    )
                                    HomeCompactQuickButton(
                                        title = "History",
                                        icon = MikaIcons.Clock,
                                        tint = secondary,
                                        onClick = { onOpenCollection(CollectionType.RECENTLY_PLAYED) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_quick_history")
                                    )
                                    HomeCompactQuickButton(
                                        title = "Favorites",
                                        icon = MikaIcons.HeartBold,
                                        tint = Color(0xFFF43F5E),
                                        onClick = { onOpenCollection(CollectionType.FAVORITES) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_quick_favorites")
                                    )
                                    HomeCompactQuickButton(
                                        title = "Playlists",
                                        icon = MikaIcons.Playlist,
                                        tint = Color(0xFF10B981),
                                        onClick = onNavigateToLibraryPlaylists,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_quick_playlists")
                                    )
                                }
                            }
                        }

                        HomeSectionId.MIXES -> {
                            if (mixes.isNotEmpty()) {
                                item(key = "home_mixes_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeIconSectionHeader(
                                title = "Mixes",
                                icon = MikaIcons.Radar,
                                actionIcon = MikaIcons.Refresh,
                                actionDescription = "Reshuffle random mix",
                                onActionClick = { randomSeed = System.nanoTime() }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.testTag("home_mixes_row")
                            ) {
                                items(mixes, key = { it.id }, contentType = { "home_mix_card" }) { mix ->
                                    val leadSong = mix.songs.firstOrNull()
                                    Surface(
                                        onClick = { activeMixPopup = mix },
                                        shape = RoundedCornerShape(22.dp),
                                        color = mix.accent.copy(alpha = if (mikaColors.isDark) 0.16f else 0.11f),
                                        border = null,
                                        modifier = Modifier
                                            .width(216.dp)
                                            .testTag("home_mix_${mix.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(122.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(mix.accent.copy(alpha = 0.22f))
                                        ) {
                                            if (leadSong != null) {
                                                TrackArtwork(
                                                    song = leadSong,
                                                    cornerRadius = 16.dp,
                                                    bitmapSizePx = 280,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(
                                                                Color.Transparent,
                                                                Color.Black.copy(alpha = 0.45f)
                                                            )
                                                        )
                                                    )
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color.Black.copy(alpha = 0.68f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = MikaIcons.PlayBold,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = "${mix.songs.size}",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = mix.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = mix.subtitle,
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
                        }

                        HomeSectionId.RECENT_LISTENS -> {
                            if (recentlyPlayed.isNotEmpty()) {
                                item(key = "home_recent_listens") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeIconSectionHeader(
                                title = "Recent Listens",
                                icon = MikaIcons.Clock,
                                actionIcon = MikaIcons.ArrowRight,
                                onActionClick = { onOpenCollection(CollectionType.RECENTLY_PLAYED) }
                            )
                            HomeThreeRowHorizontalList(
                                songs = recentlyPlayed.take(18),
                                pageWidth = listPageWidth,
                                currentSongId = currentSong?.id,
                                isPlayingAudio = isPlayingAudio,
                                isSelectionMode = isSelectionMode,
                                selectedSongIds = selectedSongIds,
                                badgeProvider = { song ->
                                    if (song.lastPlayedAt > 0L) formatRelativeBadge(nowMs - song.lastPlayedAt) else null
                                },
                                onSongClick = { song -> handleSongTap(song, recentlyPlayed) },
                                onSongLongClick = handleSongLongPress
                            )
                                    }
                                }
                            }
                        }

                        HomeSectionId.RECENTLY_ADDED -> {
                            if (recentlyAdded.isNotEmpty()) {
                                item(key = "home_recently_added") {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HomeIconSectionHeader(
                                            title = "Recently Added",
                                            icon = MikaIcons.AudioFile,
                                            actionIcon = MikaIcons.ArrowRight,
                                            onActionClick = { onOpenCollection(CollectionType.RECENTLY_ADDED) }
                                        )
                                        HomeThreeRowHorizontalList(
                                            songs = recentlyAdded.take(18),
                                            pageWidth = listPageWidth,
                                            currentSongId = currentSong?.id,
                                            isPlayingAudio = isPlayingAudio,
                                            isSelectionMode = isSelectionMode,
                                            selectedSongIds = selectedSongIds,
                                            badgeProvider = { song ->
                                                val addedAgoMs = (nowMs - song.dateAddedSec * 1000L).coerceAtLeast(0L)
                                                formatDaysAgoBadge(addedAgoMs)
                                            },
                                            onSongClick = { song -> handleSongTap(song, recentlyAdded) },
                                            onSongLongClick = handleSongLongPress
                                        )
                                    }
                                }
                            }
                        }

                        HomeSectionId.MOST_PLAYED -> {
                            if (mostPlayedWindowSongs.isNotEmpty()) {
                                item(key = "home_most_played") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HomeIconSectionHeader(
                                title = "Most Played",
                                icon = MikaIcons.Award,
                                actionIcon = MikaIcons.ArrowRight,
                                onActionClick = { onOpenCollection(CollectionType.MOST_PLAYED) }
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                mostPlayedDayWindows.forEach { days ->
                                    val selected = selectedMostPlayedDays == days
                                    val chipLabel = when (days) {
                                        null -> "All Time"
                                        1 -> "1 Day"
                                        else -> "$days Days"
                                    }
                                    Surface(
                                        onClick = { selectedMostPlayedDays = days },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) accent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(fourUpGap)
                            ) {
                                items(mostPlayedWindowSongs, key = { "mp_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                    HomeArtworkTileCard(
                                        song = song,
                                        tileSize = fourUpTileSize,
                                        isCurrent = song.id == currentSong?.id,
                                        isPlaying = isPlayingAudio,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = song.id in selectedSongIds,
                                        topCornerBadge = null,
                                        bottomCircleCount = song.playCount.takeIf { it > 0 },
                                        onClick = { handleSongTap(song, mostPlayedWindowSongs) },
                                        onLongClick = { handleSongLongPress(song) }
                                    )
                                }
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionId.TOP_ARTISTS -> {
                            if (topArtists.isNotEmpty()) {
                                item(key = "home_top_artists") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeIconSectionHeader(
                                title = "Top Artists",
                                icon = MikaIcons.User,
                                actionIcon = null,
                                onActionClick = null
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(fourUpGap)
                            ) {
                                items(topArtists, key = { "art_${it.id}_${it.name}" }, contentType = { "home_artist_circle" }) { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(fourUpTileSize)
                                            .clickable { onOpenArtist(artist.id) }
                                            .padding(vertical = 2.dp)
                                            .testTag("home_artist_${artist.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size((fourUpTileSize - 10.dp).coerceAtLeast(56.dp))
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (artist.representativeSong != null) {
                                                TrackArtwork(
                                                    song = artist.representativeSong,
                                                    cornerRadius = fourUpTileSize / 2f,
                                                    bitmapSizePx = 176,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = MikaIcons.User,
                                                    contentDescription = artist.name,
                                                    tint = accent,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artist.songCount} songs",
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

                        HomeSectionId.TOP_ALBUMS -> {
                            if (topAlbums.isNotEmpty()) {
                                item(key = "home_top_albums") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeIconSectionHeader(
                                title = "Top Albums",
                                icon = MikaIcons.Disc,
                                actionIcon = null,
                                onActionClick = null
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(fourUpGap)
                            ) {
                                items(topAlbums, key = { "alb_${it.id}_${it.name}" }, contentType = { "home_album_card" }) { album ->
                                    Column(
                                        modifier = Modifier
                                            .width(fourUpTileSize)
                                            .clickable { onOpenAlbum(album.id) }
                                            .padding(bottom = 2.dp)
                                            .testTag("home_album_${album.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(fourUpTileSize)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (album.representativeSong != null) {
                                                TrackArtwork(
                                                    song = album.representativeSong,
                                                    cornerRadius = 12.dp,
                                                    bitmapSizePx = 192,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = MikaIcons.Disc,
                                                    contentDescription = album.name,
                                                    tint = accent,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(topStart = 9.dp),
                                                color = Color.Black.copy(alpha = 0.72f),
                                                modifier = Modifier.align(Alignment.BottomEnd)
                                            ) {
                                                Text(
                                                    text = "${album.trackCount} trk",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = album.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = album.artist.ifBlank { "Unknown Artist" },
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

                        HomeSectionId.MOOD_MIXES -> {
                            if (moodSongs.isNotEmpty() || moodTagsAvailable.size > 1) {
                                item(key = "home_moods_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HomeIconSectionHeader(
                                title = "Moods",
                                icon = MikaIcons.Mood,
                                actionIcon = null,
                                onActionClick = null
                            )
                            if (moodTagsAvailable.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    moodTagsAvailable.forEach { mood ->
                                        val selected = selectedMoodFilter == mood
                                        Surface(
                                            onClick = { selectedMoodFilter = mood },
                                            shape = RoundedCornerShape(50),
                                            color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        ) {
                                            Text(
                                                text = mood,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (moodSongs.isNotEmpty()) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(fourUpGap)
                                ) {
                                    items(moodSongs, key = { "mood_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                        HomeArtworkTileCard(
                                            song = song,
                                            tileSize = fourUpTileSize,
                                            isCurrent = song.id == currentSong?.id,
                                            isPlaying = isPlayingAudio,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = song.id in selectedSongIds,
                                            topCornerBadge = song.mood.trim().takeIf { it.isNotEmpty() },
                                            bottomCircleCount = null,
                                            onClick = { handleSongTap(song, moodSongs) },
                                            onLongClick = { handleSongLongPress(song) }
                                        )
                                    }
                                }
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionId.RATED_TRACKS -> {
                            if (allRatedAvailable.isNotEmpty()) {
                                item(key = "home_rated_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HomeIconSectionHeader(
                                title = "Rated Tracks",
                                icon = MikaIcons.Star,
                                actionIcon = null,
                                onActionClick = null
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(1 to "All Rated", 5 to "5★", 4 to "4★+", 3 to "3★+").forEach { (minStars, label) ->
                                    val selected = selectedMinRating == minStars
                                    Surface(
                                        onClick = { selectedMinRating = minStars },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) Color(0xFFF59E0B) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            if (ratedSongs.isNotEmpty()) {
                                HomeThreeRowHorizontalList(
                                    songs = ratedSongs.take(18),
                                    pageWidth = listPageWidth,
                                    currentSongId = currentSong?.id,
                                    isPlayingAudio = isPlayingAudio,
                                    isSelectionMode = isSelectionMode,
                                    selectedSongIds = selectedSongIds,
                                    badgeProvider = { song -> "${song.rating}★" },
                                    onSongClick = { song -> handleSongTap(song, ratedSongs) },
                                    onSongLongClick = handleSongLongPress
                                )
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionId.PLAYLISTS -> {
                            if (recentPlaylists.isNotEmpty()) {
                                item(key = "home_playlists") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeIconSectionHeader(
                                title = "Playlists",
                                icon = MikaIcons.Playlist,
                                actionIcon = MikaIcons.ArrowRight,
                                onActionClick = onNavigateToLibraryPlaylists
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(fourUpGap)
                            ) {
                                items(recentPlaylists, key = { "pl_${it.id}" }, contentType = { "home_playlist_card" }) { playlist ->
                                    Column(
                                        modifier = Modifier
                                            .width(fourUpTileSize)
                                            .clickable { onOpenPlaylist(playlist.id) }
                                            .padding(bottom = 2.dp)
                                    ) {
                                        PlaylistCollageArtwork(
                                            songs = playlist.songs,
                                            cornerRadius = 12.dp,
                                            modifier = Modifier.size(fourUpTileSize)
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${playlist.songCount} tracks",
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

                    }
                }
                }
            }
        }
        }
        activeMixPopup?.let { mix ->
            HomeMixDetailDialog(
                mix = mix,
                currentSongId = currentSong?.id,
                isPlaying = isPlayingAudio,
                onDismiss = { activeMixPopup = null },
                onPlayTrack = { song ->
                    activeMixPopup = null
                    onPlaySong(song, mix.songs)
                },
                onShufflePlay = {
                    activeMixPopup = null
                    val shuffled = mix.songs.shuffled()
                    shuffled.firstOrNull()?.let { onPlaySong(it, shuffled) }
                }
            )
        }
    }
    }
}

@Composable
private fun HomeCompactQuickButton(
    title: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMikaColors.current.isDark
    MikaGlassSurface(
        shape = RoundedCornerShape(16.dp),
        tintColor = tint,
        tintStrength = if (isDark) 0.14f else 0.10f,
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(mikaScaledIcon(23.dp))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeIconSectionHeader(
    title: String,
    icon: ImageVector,
    actionIcon: ImageVector?,
    onActionClick: (() -> Unit)?,
    actionDescription: String = "View $title"
) {
    val isDark = LocalMikaColors.current.isDark
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .mikaGlass(
                        shape = RoundedCornerShape(13.dp),
                        tintColor = primary,
                        tintStrength = if (isDark) 0.26f else 0.18f,
                        borderWidth = 0.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.5.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionIcon != null && onActionClick != null) {
            IconButton(
                onClick = onActionClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeArtworkTileCard(
    song: Song,
    tileSize: Dp = 84.dp,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    topCornerBadge: String?,
    bottomCircleCount: Int?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .width(tileSize)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(bottom = 2.dp)
    ) {
        val tileShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .size(tileSize)
                .clip(tileShape)
                .border(
                    width = if (isSelected) 2.dp else 0.9.dp,
                    brush = if (isSelected) {
                        Brush.linearGradient(listOf(primary, primary))
                    } else {
                        mikaGlassBorderBrush(accentTint = if (isCurrent) primary else Color.White)
                    },
                    shape = tileShape
                )
        ) {
            TrackArtwork(
                song = song,
                cornerRadius = 14.dp,
                isCurrentTrack = isCurrent,
                isPlaying = isPlaying,
                bitmapSizePx = 192,
                modifier = Modifier.fillMaxSize()
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(primary.copy(alpha = 0.22f))
                )
            }
            if (isSelectionMode || isSelected) {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) primary else Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSelected) MikaIcons.TickCircle else MikaIcons.Check,
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            if (!topCornerBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(bottomStart = 8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = topCornerBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            if (bottomCircleCount != null && bottomCircleCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.74f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                ) {
                    Text(
                        text = "$bottomCircleCount",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = song.artist.ifBlank { "Unknown" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeThreeRowHorizontalList(
    songs: List<Song>,
    pageWidth: Dp,
    currentSongId: Long?,
    isPlayingAudio: Boolean,
    isSelectionMode: Boolean,
    selectedSongIds: Set<Long>,
    badgeProvider: (Song) -> String?,
    onSongClick: (Song) -> Unit,
    onSongLongClick: (Song) -> Unit
) {
    val pages = remember(songs) { songs.chunked(3) }
    val rowState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = rowState)
    val accent = MaterialTheme.colorScheme.primary
    LazyRow(
        state = rowState,
        flingBehavior = snapFling,
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        itemsIndexed(pages, key = { pageIdx, page -> "page_${pageIdx}_${page.firstOrNull()?.id ?: 0L}" }) { _, pageSongs ->
            Column(
                modifier = Modifier.width(pageWidth),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pageSongs.forEach { song ->
                    val isCurrent = song.id == currentSongId
                    val isSelected = song.id in selectedSongIds
                    val badge = badgeProvider(song)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isSelected -> accent.copy(alpha = 0.16f)
                            isCurrent -> accent.copy(alpha = 0.11f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = { onSongClick(song) },
                                onLongClick = { onSongLongClick(song) }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TrackArtwork(
                                song = song,
                                cornerRadius = 10.dp,
                                isCurrentTrack = isCurrent,
                                isPlaying = isPlayingAudio,
                                bitmapSizePx = 144,
                                modifier = Modifier.size(46.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist.ifBlank { "Unknown" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!badge.isNullOrBlank()) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent,
                                    maxLines = 1,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            } else if (isSelectionMode && isSelected) {
                                Icon(
                                    imageVector = MikaIcons.TickCircle,
                                    contentDescription = "Selected",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMixDetailDialog(
    mix: HomeMixDeck,
    currentSongId: Long?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onPlayTrack: (Song) -> Unit,
    onShufflePlay: () -> Unit
) {
    val leadSong = mix.songs.firstOrNull()
    val collageSongs = remember(mix.songs) { mix.songs.take(4) }
    val totalDurationMs = remember(mix.songs) { mix.songs.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val isDark = LocalMikaColors.current.isDark
    val dialogShape = mikaRoundedShape(1.4f)
    val rowShape = mikaRoundedShape(0.8f)
    val btnShape = mikaRoundedShape(0.9f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = dialogShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            shadowElevation = if (isDark) 16.dp else 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 24.dp)
                .heightIn(max = 660.dp)
                .testTag("home_mix_detail_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Hero banner with 2x2 mosaic collage & accent wash
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(228.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    mix.accent.copy(alpha = if (isDark) 0.55f else 0.42f),
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            )
                        )
                ) {
                    if (collageSongs.size >= 4) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                TrackArtwork(
                                    song = collageSongs[0],
                                    cornerRadius = 0.dp,
                                    bitmapSizePx = 320,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                TrackArtwork(
                                    song = collageSongs[1],
                                    cornerRadius = 0.dp,
                                    bitmapSizePx = 320,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                TrackArtwork(
                                    song = collageSongs[2],
                                    cornerRadius = 0.dp,
                                    bitmapSizePx = 320,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                                TrackArtwork(
                                    song = collageSongs[3],
                                    cornerRadius = 0.dp,
                                    bitmapSizePx = 320,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    } else if (leadSong != null) {
                        TrackArtwork(
                            song = leadSong,
                            cornerRadius = 0.dp,
                            bitmapSizePx = 512,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.22f),
                                        0.45f to mix.accent.copy(alpha = 0.20f),
                                        1.0f to Color.Black.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )
                    // Curated pill badge
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = mix.accent.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 14.dp, top = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.MusicNoteBold,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "SMART MIX",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    fontSize = 10.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(48.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.52f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = MikaIcons.Close,
                                    contentDescription = "Close mix",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mix.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "${mix.songs.size} tracks",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            if (totalDurationMs > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = Formatters.formatDuration(totalDurationMs),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White.copy(alpha = 0.94f),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        if (mix.subtitle.isNotBlank()) {
                            Text(
                                text = mix.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { leadSong?.let(onPlayTrack) },
                        enabled = leadSong != null,
                        shape = btnShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = mix.accent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(MikaIcons.PlayBold, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Play All", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onShufflePlay,
                        enabled = mix.songs.isNotEmpty(),
                        shape = btnShape,
                        border = BorderStroke(1.dp, mix.accent.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(
                            MikaIcons.Shuffle,
                            contentDescription = null,
                            tint = mix.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Shuffle", fontWeight = FontWeight.Bold, color = mix.accent)
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 14.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(mix.songs, key = { idx, song -> "mix_${mix.id}_${song.id}_$idx" }) { idx, song ->
                        val isCurrent = song.id == currentSongId
                        Surface(
                            shape = rowShape,
                            color = if (isCurrent) {
                                mix.accent.copy(alpha = if (isDark) 0.16f else 0.12f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .clickable { onPlayTrack(song) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = (idx + 1).toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    color = if (isCurrent) mix.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                    modifier = Modifier.width(20.dp)
                                )
                                TrackArtwork(
                                    song = song,
                                    cornerRadius = 8.dp,
                                    isCurrentTrack = isCurrent,
                                    isPlaying = isPlaying,
                                    bitmapSizePx = 128,
                                    modifier = Modifier.size(44.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (isCurrent) mix.accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist.ifBlank { "Unknown" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (song.durationMs > 0L) {
                                    Text(
                                        text = Formatters.formatDuration(song.durationMs),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (isCurrent) mix.accent else MaterialTheme.colorScheme.onSurfaceVariant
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


