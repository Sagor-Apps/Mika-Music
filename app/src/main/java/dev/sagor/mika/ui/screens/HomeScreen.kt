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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.LocalMikaColors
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
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val secondary = mikaColors.accentSecondary
    val listState = rememberLazyListState()
    val nowMs = remember(allSongs.size, playHistory.size, recentlyPlayed.size) { System.currentTimeMillis() }

    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = !isDrawerOpen && isSelectionMode) { onClearSelection() }

    val mostPlayedDayWindows = remember { listOf<Int?>(null, 1, 3, 6, 9, 12) }
    var selectedMostPlayedDays by remember { mutableStateOf<Int?>(null) }
    var selectedMoodFilter by remember { mutableStateOf("All") }
    var selectedMinRating by remember { mutableIntStateOf(1) }
    var randomSeed by remember(allSongs.size) {
        mutableLongStateOf(allSongs.size.toLong() * 31L + (allSongs.firstOrNull()?.id ?: 7L))
    }

    val randomSongs = remember(allSongs, randomSeed) {
        computeRandomSongs(allSongs, seed = randomSeed, limit = 18)
    }

    val unplayedSongs = remember(allSongs) {
        computeUnplayedSongs(allSongs, limit = 18)
    }

    val mixes = remember(allSongs, favorites, mostPlayed, recentlyAdded, randomSongs, accent, secondary) {
        buildList {
            if (allSongs.isNotEmpty()) {
                val recSongs = (mostPlayed.take(6) + favorites.take(4) + randomSongs)
                    .distinctBy { it.id }
                    .take(15)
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
            if (favorites.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "favorites_mix",
                        title = "Favorites Mix",
                        subtitle = favorites.take(3).joinToString(" · ") { it.artist },
                        songs = favorites.take(18),
                        accent = Color(0xFFF43F5E)
                    )
                )
            }
            if (mostPlayed.isNotEmpty()) {
                add(
                    HomeMixDeck(
                        id = "heavy_rotation",
                        title = "On Repeat",
                        subtitle = mostPlayed.take(3).joinToString(" · ") { it.title },
                        songs = mostPlayed.take(18),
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
                        songs = recentlyAdded.take(18),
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

    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    infoVideo?.let { target ->
        VideoInfoDialog(video = target, onDismiss = { infoVideo = null })
    }

    val bottomClearance = if (bottomNavVisible) 184.dp else 124.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        mikaColors.gradientStart.copy(alpha = if (mikaColors.isDark) 0.42f else 0.30f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = orderedHomeSections.size + 2,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_screen"),
                contentPadding = PaddingValues(top = 0.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Uniform top bar matching Library header (swaps to MikaSelectionTopBar when selecting)
                item(key = "global_home_header") {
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
                            applyStatusBarsPadding = true
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MikaTooltipIconButton(
                                description = "Open navigation menu",
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_drawer_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.DrawerMenu,
                                    contentDescription = "Open navigation menu",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                            Text(
                                text = "Mika Player",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = LocalMikaHeadingFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp)
                            )
                            MikaTooltipIconButton(
                                description = "Search media",
                                onClick = onOpenSearch,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_search_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Search,
                                    contentDescription = "Search media",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                            if (settings.showStatisticsFeature) {
                                MikaTooltipIconButton(
                                    description = "Statistics",
                                    onClick = onOpenStatistics,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("home_stats_button")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.Chart,
                                        contentDescription = "Statistics",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(mikaScaledIcon(24.dp))
                                    )
                                }
                            }
                            MikaTooltipIconButton(
                                description = "Settings",
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                        }
                    }
                }

                // Permission Prompt Banner (only when library empty & ungranted)
                if (!hasAudioPermission && allSongs.isEmpty()) {
                    item(key = "home_permission_card") {
                        val permissionContext = LocalContext.current
                        MikaGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            tintColor = accent,
                            tintStrength = 0.12f,
                            modifier = Modifier.padding(horizontal = 16.dp)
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

                // Time-Based Greeting Header
                if (settings.showHomeGreeting) {
                    item(key = "home_greeting_banner") {
                        val hour = remember(nowMs) {
                            Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
                        }
                        val (greetingTitle, greetingIcon, greetingTint) = when (hour) {
                            in 5..11 -> Triple("Good Morning", MikaIcons.Sun, Color(0xFFF59E0B))
                            in 12..16 -> Triple("Good Afternoon", MikaIcons.Sun, accent)
                            in 17..20 -> Triple("Good Evening", MikaIcons.Moon, secondary)
                            else -> Triple("Good Night", MikaIcons.Moon, Color(0xFF6366F1))
                        }
                        MikaGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            tintColor = greetingTint,
                            tintStrength = 0.09f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("home_greeting_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(greetingTint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = greetingIcon,
                                        contentDescription = null,
                                        tint = greetingTint,
                                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = greetingTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = LocalMikaHeadingFontFamily.current,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (allSongs.isNotEmpty()) "${allSongs.size} tracks ready to play" else "Ready for your music",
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

                orderedHomeSections.forEach { sectionId ->
                    when (sectionId) {
                        HomeSectionId.QUICK_ACCESS -> {
                            item(key = "home_quick_access_grid") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .testTag("home_quick_grid"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HomeQuickActionCard(
                                            title = "Playlists",
                                            subtitle = "$playlistsCount lists",
                                            icon = MikaIcons.Playlist,
                                            tint = accent,
                                            onClick = onNavigateToLibraryPlaylists,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("home_quick_playlists")
                                        )
                                        HomeQuickActionCard(
                                            title = "Favorites",
                                            subtitle = "${favorites.size} liked",
                                            icon = MikaIcons.HeartBold,
                                            tint = Color(0xFFF43F5E),
                                            onClick = { onOpenCollection(CollectionType.FAVORITES) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("home_quick_favorites")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HomeQuickActionCard(
                                            title = "Statistics",
                                            subtitle = "${allSongs.size} tracks",
                                            icon = MikaIcons.Chart,
                                            tint = secondary,
                                            onClick = onOpenStatistics,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("home_quick_statistics")
                                        )
                                        HomeQuickActionCard(
                                            title = "Folders",
                                            subtitle = "Browse storage",
                                            icon = MikaIcons.FolderBold,
                                            tint = Color(0xFF10B981),
                                            onClick = onNavigateToLibraryFolders,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("home_quick_folders")
                                        )
                                    }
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
                                actionIcon = null,
                                onActionClick = null
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(mixes, key = { it.id }, contentType = { "home_mix_card" }) { mix ->
                                    val leadSong = mix.songs.firstOrNull()
                                    Column(
                                        modifier = Modifier
                                            .width(184.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                leadSong?.let { onPlaySong(it, mix.songs) }
                                            }
                                            .testTag("home_mix_${mix.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(98.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(mix.accent.copy(alpha = 0.22f))
                                        ) {
                                            if (leadSong != null) {
                                                TrackArtwork(
                                                    song = leadSong,
                                                    cornerRadius = 14.dp,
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
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentlyPlayed.take(18), key = { "rl_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                    val badge = remember(song.lastPlayedAt, nowMs) {
                                        if (song.lastPlayedAt > 0L) formatRelativeBadge(nowMs - song.lastPlayedAt) else "recent"
                                    }
                                    HomeArtworkTileCard(
                                        song = song,
                                        isCurrent = song.id == currentSong?.id,
                                        isPlaying = isPlayingAudio,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = song.id in selectedSongIds,
                                        topCornerBadge = badge,
                                        bottomCircleCount = null,
                                        onClick = { handleSongTap(song, recentlyPlayed) },
                                        onLongClick = { handleSongLongPress(song) }
                                    )
                                }
                                        }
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
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(recentlyAdded.take(18), key = { "ra_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                                val addedAgoMs = (nowMs - song.dateAddedSec * 1000L).coerceAtLeast(0L)
                                                val badge = remember(addedAgoMs) { formatDaysAgoBadge(addedAgoMs) }
                                                HomeArtworkTileCard(
                                                    song = song,
                                                    isCurrent = song.id == currentSong?.id,
                                                    isPlaying = isPlayingAudio,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = song.id in selectedSongIds,
                                                    topCornerBadge = badge,
                                                    bottomCircleCount = null,
                                                    onClick = { handleSongTap(song, recentlyAdded) },
                                                    onLongClick = { handleSongLongPress(song) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionId.RANDOM_SONGS -> {
                            if (randomSongs.isNotEmpty()) {
                                item(key = "home_random_songs") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeIconSectionHeader(
                                title = "Random Songs",
                                icon = MikaIcons.Shuffle,
                                actionIcon = MikaIcons.Refresh,
                                actionDescription = "Reshuffle random songs",
                                onActionClick = { randomSeed = System.nanoTime() }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(randomSongs, key = { "rnd_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                    HomeArtworkTileCard(
                                        song = song,
                                        isCurrent = song.id == currentSong?.id,
                                        isPlaying = isPlayingAudio,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = song.id in selectedSongIds,
                                        topCornerBadge = null,
                                        bottomCircleCount = song.playCount.takeIf { it > 0 },
                                        onClick = { handleSongTap(song, randomSongs) },
                                        onLongClick = { handleSongLongPress(song) }
                                    )
                                }
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionId.UNPLAYED_SONGS -> {
                            if (unplayedSongs.isNotEmpty()) {
                                item(key = "home_unplayed_songs") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeIconSectionHeader(
                                title = "Unplayed Songs",
                                icon = MikaIcons.MusicNote,
                                actionIcon = MikaIcons.PlayBold,
                                actionDescription = "Play unplayed songs",
                                onActionClick = {
                                    unplayedSongs.firstOrNull()?.let { onPlaySong(it, unplayedSongs) }
                                }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(unplayedSongs, key = { "unp_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                    HomeArtworkTileCard(
                                        song = song,
                                        isCurrent = song.id == currentSong?.id,
                                        isPlaying = isPlayingAudio,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = song.id in selectedSongIds,
                                        topCornerBadge = "New",
                                        bottomCircleCount = null,
                                        onClick = { handleSongTap(song, unplayedSongs) },
                                        onLongClick = { handleSongLongPress(song) }
                                    )
                                }
                                        }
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
                                    .padding(horizontal = 16.dp),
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
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(mostPlayedWindowSongs, key = { "mp_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                    HomeArtworkTileCard(
                                        song = song,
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
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(topArtists, key = { "art_${it.id}_${it.name}" }, contentType = { "home_artist_circle" }) { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(82.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenArtist(artist.id) }
                                            .padding(4.dp)
                                            .testTag("home_artist_${artist.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(66.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (artist.representativeSong != null) {
                                                TrackArtwork(
                                                    song = artist.representativeSong,
                                                    cornerRadius = 33.dp,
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
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(topAlbums, key = { "alb_${it.id}_${it.name}" }, contentType = { "home_album_card" }) { album ->
                                    Column(
                                        modifier = Modifier
                                            .width(88.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenAlbum(album.id) }
                                            .padding(bottom = 4.dp)
                                            .testTag("home_album_${album.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(88.dp)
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
                                        .padding(horizontal = 16.dp),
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
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(moodSongs, key = { "mood_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                        HomeArtworkTileCard(
                                            song = song,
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
                                    .padding(horizontal = 16.dp),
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
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(ratedSongs, key = { "rat_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                        HomeArtworkTileCard(
                                            song = song,
                                            isCurrent = song.id == currentSong?.id,
                                            isPlaying = isPlayingAudio,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = song.id in selectedSongIds,
                                            topCornerBadge = "${song.rating}★",
                                            bottomCircleCount = null,
                                            onClick = { handleSongTap(song, ratedSongs) },
                                            onLongClick = { handleSongLongPress(song) }
                                        )
                                    }
                                }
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
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(recentPlaylists, key = { "pl_${it.id}" }, contentType = { "home_playlist_card" }) { playlist ->
                                    Column(
                                        modifier = Modifier
                                            .width(90.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenPlaylist(playlist.id) }
                                            .padding(bottom = 4.dp)
                                    ) {
                                        PlaylistCollageArtwork(
                                            songs = playlist.songs,
                                            cornerRadius = 12.dp,
                                            modifier = Modifier.size(90.dp)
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

                        HomeSectionId.FAVORITES -> {
                            if (favorites.isNotEmpty()) {
                                item(key = "home_favorites_audio") {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HomeIconSectionHeader(
                                            title = "Favorites",
                                            icon = MikaIcons.HeartBold,
                                            actionIcon = MikaIcons.ArrowRight,
                                            onActionClick = { onOpenCollection(CollectionType.FAVORITES) }
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(favorites.take(18), key = { "fav_${it.id}" }, contentType = { "home_artwork_tile" }) { song ->
                                                HomeArtworkTileCard(
                                                    song = song,
                                                    isCurrent = song.id == currentSong?.id,
                                                    isPlaying = isPlayingAudio,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = song.id in selectedSongIds,
                                                    topCornerBadge = null,
                                                    bottomCircleCount = null,
                                                    onClick = { handleSongTap(song, favorites) },
                                                    onLongClick = { handleSongLongPress(song) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HomeSectionId.VIDEOS -> {
                            if (videos.isNotEmpty()) {
                                item(key = "home_videos_section") {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HomeIconSectionHeader(
                                            title = "Videos",
                                            icon = MikaIcons.VideoLinear,
                                            actionIcon = MikaIcons.ArrowRight,
                                            onActionClick = onOpenVideos
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.testTag("home_videos_carousel")
                                        ) {
                                            items(videos.take(16), key = { "vid_${it.id}_${it.contentUri}" }, contentType = { "home_video_card" }) { video ->
                                                HomeVideoTileCard(
                                                    video = video,
                                                    isActive = currentVideo?.id == video.id,
                                                    onClick = { onPlayVideo(video) },
                                                    onToggleFavorite = { onToggleVideoFavorite(video) },
                                                    onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                                    onCopy = { onCopyVideo(video) },
                                                    onMove = { onMoveVideo(video) },
                                                    onHide = { onHideVideo(video) },
                                                    onShare = { onShareVideo(video) },
                                                    onInfo = { infoVideo = video },
                                                    onDelete = { onDeleteVideo(video) }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeVideoTileCard(
    video: VideoItem,
    isActive: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRateAndMood: (() -> Unit)?,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    var thumbBitmap by remember(video.contentUri) {
        mutableStateOf(VideoScanner.getCachedMemoryThumbnail(video.contentUri))
    }
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(video.contentUri) {
        if (thumbBitmap == null) {
            thumbBitmap = VideoScanner.getOrLoadThumbnail(context, video)
        }
    }
    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showMenu = true }
            )
            .testTag("home_video_${video.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(
                    if (isActive) {
                        Modifier.border(2.dp, accent, RoundedCornerShape(12.dp))
                    } else Modifier
                ),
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
                    contentDescription = video.title,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                        )
                    )
            )
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MikaIcons.PlayBold,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (video.rating > 0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                ) {
                    Text(
                        text = "★${video.rating}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = Color(0xFFF59E0B),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .testTag("home_video_like_${video.id}")
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (video.isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                            contentDescription = if (video.isFavorite) "Unlike video" else "Like video",
                            tint = if (video.isFavorite) Color(0xFFF43F5E) else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (video.durationMs > 0L) {
                Surface(
                    shape = RoundedCornerShape(topStart = 9.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Text(
                        text = Formatters.formatDuration(video.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) accent else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitleText = buildList {
                    add(video.folderName.ifBlank { "Video" })
                    if (video.mood.isNotBlank()) add(video.mood)
                }.joinToString(" · ")
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_video_more_${video.id}")
                ) {
                    Icon(
                        imageVector = MikaIcons.MoreVert,
                        contentDescription = "Video options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                VideoItemDropdownMenu(
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onPlay = onClick,
                    isFavorite = video.isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onRateAndMood = onRateAndMood,
                    onCopy = onCopy,
                    onMove = onMove,
                    onHide = onHide,
                    onShare = onShare,
                    onInfo = onInfo,
                    onRemove = onDelete
                )
            }
        }
    }
}

@Composable
private fun HomeQuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MikaGlassSurface(
        shape = RoundedCornerShape(16.dp),
        tintColor = tint,
        tintStrength = 0.11f,
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(mikaScaledIcon(18.dp))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionIcon != null && onActionClick != null) {
            IconButton(
                onClick = onActionClick,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeArtworkTileCard(
    song: Song,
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
            .width(86.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.dp,
                            color = primary,
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else Modifier
                )
        ) {
            TrackArtwork(
                song = song,
                cornerRadius = 12.dp,
                isCurrentTrack = isCurrent,
                isPlaying = isPlaying,
                bitmapSizePx = 192,
                modifier = Modifier.fillMaxSize()
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(primary.copy(alpha = 0.22f))
                )
            }
            if (isSelectionMode || isSelected) {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) primary else Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSelected) MikaIcons.TickCircle else MikaIcons.Check,
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (!topCornerBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(bottomStart = 10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = topCornerBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            if (bottomCircleCount != null && bottomCircleCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.74f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "$bottomCircleCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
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
}

private fun formatRelativeBadge(elapsedMs: Long): String {
    val sec = (elapsedMs / 1000L).coerceAtLeast(0L)
    return when {
        sec < 45L -> "a few seconds"
        sec < 90L -> "a minute"
        sec < 3600L -> "${sec / 60L} min"
        sec < 86_400L -> "${sec / 3600L} hours"
        else -> "${sec / 86_400L} days"
    }
}

private fun formatDaysAgoBadge(elapsedMs: Long): String {
    val days = (elapsedMs / 86_400_000L).coerceAtLeast(0L)
    return when {
        days == 0L -> "today"
        days == 1L -> "1 day"
        else -> "$days days"
    }
}

internal fun computeRandomSongs(
    allSongs: List<Song>,
    seed: Long,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    return allSongs.shuffled(kotlin.random.Random(seed)).take(limit)
}

internal fun computeUnplayedSongs(
    allSongs: List<Song>,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    return allSongs
        .filter { it.playCount <= 0 && it.lastPlayedAt <= 0L }
        .sortedByDescending { it.dateAddedSec }
        .take(limit)
}

internal fun computeMostPlayedSongs(
    allSongs: List<Song>,
    playHistory: List<PlayHistoryEntity>,
    mostPlayedFallback: List<Song>,
    dayWindow: Int?,
    nowMs: Long,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    if (dayWindow == null) {
        val ranked = allSongs
            .filter { it.playCount > 0 }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.lastPlayedAt })
        return ranked.ifEmpty { mostPlayedFallback }.take(limit)
    }
    val songMap = allSongs.associateBy { it.id }
    val cutoffMs = nowMs - dayWindow * 86_400_000L
    val fromHistory = playHistory
        .filter { it.playedAt >= cutoffMs }
        .groupBy { it.songId }
        .entries
        .mapNotNull { (id, entries) -> songMap[id]?.let { it to entries.size } }
        .sortedByDescending { it.second }
        .map { (song, cnt) -> song.copy(playCount = maxOf(song.playCount, cnt)) }

    if (fromHistory.isNotEmpty()) {
        return fromHistory.take(limit)
    }
    val playedInWindow = allSongs
        .filter { it.playCount > 0 && (it.lastPlayedAt == 0L || it.lastPlayedAt >= cutoffMs) }
        .sortedByDescending { it.playCount }
    return playedInWindow.ifEmpty { mostPlayedFallback }.take(limit)
}

internal fun computeTopArtists(
    artists: List<Artist>,
    allSongs: List<Song>,
    playHistory: List<PlayHistoryEntity>,
    limit: Int = 15
): List<Artist> {
    if (artists.isEmpty() || limit <= 0) return emptyList()
    val historyBySong = playHistory.groupingBy { it.songId }.eachCount()
    val playsByArtistId = HashMap<Long, Int>()
    allSongs.forEach { song ->
        val plays = maxOf(song.playCount, historyBySong[song.id] ?: 0)
        playsByArtistId[song.artistId] = (playsByArtistId[song.artistId] ?: 0) + plays
    }
    return artists
        .filter { it.songCount > 0 }
        .sortedWith(
            compareByDescending<Artist> { playsByArtistId[it.id] ?: 0 }
                .thenByDescending { it.songCount }
                .thenBy { it.name.lowercase() }
        )
        .take(limit)
}

internal fun computeTopAlbums(
    albums: List<Album>,
    allSongs: List<Song>,
    playHistory: List<PlayHistoryEntity>,
    limit: Int = 15
): List<Album> {
    if (albums.isEmpty() || limit <= 0) return emptyList()
    val historyBySong = playHistory.groupingBy { it.songId }.eachCount()
    val playsByAlbumId = HashMap<Long, Int>()
    allSongs.forEach { song ->
        val plays = maxOf(song.playCount, historyBySong[song.id] ?: 0)
        playsByAlbumId[song.albumId] = (playsByAlbumId[song.albumId] ?: 0) + plays
    }
    return albums
        .filter { it.trackCount > 0 }
        .sortedWith(
            compareByDescending<Album> { playsByAlbumId[it.id] ?: 0 }
                .thenByDescending { it.trackCount }
                .thenBy { it.name.lowercase() }
        )
        .take(limit)
}

internal fun computeMoodSongs(
    allSongs: List<Song>,
    selectedMood: String = "All",
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    val tagged = allSongs.filter { it.mood.isNotBlank() }
    val filtered = if (selectedMood.equals("All", ignoreCase = true)) {
        tagged.sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.rating })
    } else {
        tagged.filter { it.mood.trim().equals(selectedMood.trim(), ignoreCase = true) }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.rating })
    }
    return filtered.take(limit)
}

internal fun computeRatedSongs(
    allSongs: List<Song>,
    minRating: Int = 1,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    val threshold = minRating.coerceAtLeast(1)
    return allSongs
        .filter { it.rating >= threshold }
        .sortedWith(compareByDescending<Song> { it.rating }.thenByDescending { it.playCount })
        .take(limit)
}
