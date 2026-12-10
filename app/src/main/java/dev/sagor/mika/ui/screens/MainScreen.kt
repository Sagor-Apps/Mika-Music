package dev.sagor.mika.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.R
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.GenreItem
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.LibraryTabsCustomizationSheet
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionAction
import dev.sagor.mika.ui.components.MikaSelectionBottomBar
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaDragSelectVertical
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.viewmodel.FolderBrowserState
import dev.sagor.mika.util.Formatters
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MikaNavigationDrawerContent(
    tabs: List<MainTab>,
    selectedTab: MainTab,
    settings: AppSettings,
    isDrawerOpen: Boolean = false,
    allSongsCount: Int,
    playlistsCount: Int,
    foldersCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    genresCount: Int,
    favoritesCount: Int,
    lyricsCount: Int,
    mostPlayedCount: Int,
    recentlyPlayedCount: Int,
    recentlyAddedCount: Int,
    trashedCount: Int,
    sleepTimerState: SleepTimerState,
    onSelectTab: (MainTab) -> Unit,
    onOpenHome: () -> Unit = {},
    onOpenFolders: () -> Unit = {},
    onCloseDrawer: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenVideos: () -> Unit = {},
    onOpenGenres: () -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    hiddenCount: Int = 0,
    onOpenHidden: () -> Unit = {},
    onOpenMiniPlayerSettings: () -> Unit = {},
    onOpenPlayerSettings: () -> Unit = {},
    onOpenListeningAnalytics: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val drawerScrollState = rememberScrollState()
    LaunchedEffect(isDrawerOpen) {
        if (isDrawerOpen) {
            drawerScrollState.scrollTo(0)
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(248.dp)
            .testTag("main_navigation_drawer")
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(drawerScrollState)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Surface(
                    onClick = {
                        onCloseDrawer()
                        onOpenAbout()
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_about_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        accent.copy(alpha = 0.22f),
                                        mikaColors.accentSecondary.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(42.dp)
                        ) {
                            val drawerIconRes = when (settings.appIconPreset) {
                                AppIconPreset.BOY -> R.drawable.ic_app_preset_boy
                                AppIconPreset.GIRL -> R.drawable.ic_app_preset_girl
                                AppIconPreset.BLACK -> R.drawable.ic_app_preset_black
                                AppIconPreset.BLUE -> R.drawable.ic_app_preset_blue
                                AppIconPreset.MI -> R.drawable.ic_app_preset_mi
                                AppIconPreset.HEADPHONE_M -> R.drawable.ic_app_preset_headphone
                                AppIconPreset.CUSTOM -> R.drawable.ic_app_preset_boy
                            }
                            Image(
                                painter = painterResource(id = drawerIconRes),
                                contentDescription = "Mika Player Icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mika Player",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = LocalMikaHeadingFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = MikaIcons.ArrowRight,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                DrawerMenuRow(
                    label = "Home",
                    icon = MikaIcons.HomeLinear,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenHome()
                    },
                    testTag = "drawer_global_home_item"
                )
                DrawerMenuRow(
                    label = "Folders",
                    icon = MikaIcons.Folder,
                    selected = false,
                    badgeText = foldersCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenFolders()
                    },
                    testTag = "drawer_folders_item"
                )
                DrawerMenuRow(
                    label = "Videos",
                    icon = MikaIcons.VideoLinear,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenVideos()
                    },
                    testTag = "drawer_videos_item"
                )
                Spacer(Modifier.height(6.dp))
                DrawerSectionLabel("LIBRARY")

                DrawerMenuRow(
                    label = "Songs",
                    icon = MikaIcons.MusicNote,
                    selected = selectedTab == MainTab.SONGS,
                    badgeText = allSongsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onSelectTab(MainTab.SONGS)
                        onCloseDrawer()
                    },
                    testTag = "drawer_tab_songs"
                )
                DrawerMenuRow(
                    label = "Playlists",
                    icon = MikaIcons.Playlist,
                    selected = selectedTab == MainTab.PLAYLISTS,
                    badgeText = playlistsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onSelectTab(MainTab.PLAYLISTS)
                        onCloseDrawer()
                    },
                    testTag = "drawer_tab_playlists"
                )
                DrawerMenuRow(
                    label = "Albums",
                    icon = MikaIcons.Disc,
                    selected = selectedTab == MainTab.ALBUMS,
                    badgeText = albumsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onSelectTab(MainTab.ALBUMS)
                        onCloseDrawer()
                    },
                    testTag = "drawer_tab_albums"
                )
                DrawerMenuRow(
                    label = "Artists",
                    icon = MikaIcons.User,
                    selected = selectedTab == MainTab.ARTISTS,
                    badgeText = artistsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onSelectTab(MainTab.ARTISTS)
                        onCloseDrawer()
                    },
                    testTag = "drawer_tab_artists"
                )
                DrawerMenuRow(
                    label = "Genres",
                    icon = MikaIcons.Category,
                    selected = selectedTab == MainTab.GENRES && MainTab.GENRES in tabs,
                    badgeText = genresCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        if (MainTab.GENRES in tabs) onSelectTab(MainTab.GENRES) else onOpenGenres()
                    },
                    testTag = "drawer_genres_item"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                DrawerSectionLabel("COLLECTIONS")

                DrawerMenuRow(
                    label = "Favorites",
                    icon = MikaIcons.HeartBold,
                    selected = selectedTab == MainTab.FAVORITES && MainTab.FAVORITES in tabs,
                    badgeText = favoritesCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenCollection(CollectionType.FAVORITES)
                    },
                    testTag = "drawer_favorites_item"
                )
                DrawerMenuRow(
                    label = "Lyrics Tracks",
                    icon = MikaIcons.Lyrics,
                    selected = false,
                    badgeText = lyricsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenCollection(CollectionType.LYRICS)
                    },
                    testTag = "drawer_lyrics_item"
                )
                DrawerMenuRow(
                    label = "Recently Played",
                    icon = MikaIcons.Clock,
                    selected = false,
                    badgeText = recentlyPlayedCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenCollection(CollectionType.RECENTLY_PLAYED)
                    },
                    testTag = "drawer_recent_played_item"
                )
                DrawerMenuRow(
                    label = "Most Played",
                    icon = MikaIcons.Star,
                    selected = false,
                    badgeText = mostPlayedCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenCollection(CollectionType.MOST_PLAYED)
                    },
                    testTag = "drawer_most_played_item"
                )
                DrawerMenuRow(
                    label = "Recently Added",
                    icon = MikaIcons.AudioFile,
                    selected = false,
                    badgeText = recentlyAddedCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenCollection(CollectionType.RECENTLY_ADDED)
                    },
                    testTag = "drawer_recently_added_item"
                )

                DrawerMenuRow(
                    label = "Hidden Tracks",
                    icon = MikaIcons.EyeSlash,
                    selected = false,
                    badgeText = hiddenCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenHidden()
                    },
                    testTag = "drawer_hidden_item"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                DrawerSectionLabel("TOOLS & PREFERENCES")

                DrawerMenuRow(
                    label = "Statistics",
                    icon = MikaIcons.Chart,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenStatistics()
                    },
                    testTag = "drawer_stats_item"
                )
                DrawerMenuRow(
                    label = "Listening Analytics",
                    icon = MikaIcons.PresentionChart,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenListeningAnalytics()
                    },
                    testTag = "drawer_listening_analytics_item"
                )
                DrawerMenuRow(
                    label = "Equalizer",
                    icon = MikaIcons.Equalizer,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenEqualizer()
                    },
                    testTag = "drawer_eq_item"
                )
                DrawerMenuRow(
                    label = "Mini Player",
                    icon = MikaIcons.MusicPlay,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenMiniPlayerSettings()
                    },
                    testTag = "drawer_mini_player_item"
                )
                DrawerMenuRow(
                    label = "Player",
                    icon = MikaIcons.StyleTune,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenPlayerSettings()
                    },
                    testTag = "drawer_player_item"
                )
                DrawerMenuRow(
                    label = "Trash Bin",
                    icon = MikaIcons.Trash,
                    selected = false,
                    badgeText = trashedCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenTrash()
                    },
                    testTag = "drawer_trash_item"
                )
                DrawerMenuRow(
                    label = "Backup & Restore",
                    icon = MikaIcons.BackupUpload,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenBackup()
                    },
                    testTag = "drawer_backup_item"
                )
                DrawerMenuRow(
                    label = "Settings",
                    icon = MikaIcons.Settings,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenSettings()
                    },
                    testTag = "drawer_settings_item"
                )
                DrawerMenuRow(
                    label = "About Mika Player",
                    icon = MikaIcons.InfoCircle,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenAbout()
                    },
                    testTag = "drawer_about_item"
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val sleepLabel = when {
                    sleepTimerState.stopAtEndOfTrack -> "End of track"
                    sleepTimerState.isActive && sleepTimerState.remainingMs > 0L ->
                        Formatters.formatDuration(sleepTimerState.remainingMs)
                    else -> "Off"
                }
                Surface(
                    onClick = {
                        onCloseDrawer()
                        onOpenSleepTimer()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (sleepTimerState.isActive) {
                        accent.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    border = if (sleepTimerState.isActive) {
                        BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_sleep_timer_footer")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.SleepTimer,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepTimerState.isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sleep Timer",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = sleepLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (sleepTimerState.isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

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
                        val modeOptions = listOf(
                            Triple(ThemeMode.DARK, "Dark", MikaIcons.Moon),
                            Triple(ThemeMode.LIGHT, "Light", MikaIcons.Sun),
                            Triple(ThemeMode.SYSTEM, "Auto", MikaIcons.SystemTheme)
                        )
                        modeOptions.forEach { (mode, label, icon) ->
                            val selectedMode = settings.themeMode == mode
                            Surface(
                                onClick = { onSetThemeMode(mode) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedMode) accent else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("drawer_theme_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = mode.label,
                                        tint = if (selectedMode) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selectedMode) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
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
fun MainLibraryScreen(
    selectedTab: MainTab,
    visibleTabs: List<MainTab> = MainTab.entries,
    isDrawerOpen: Boolean,
    settings: AppSettings,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    allSongs: List<Song>,
    librarySongs: List<Song> = allSongs,
    recentlyPlayed: List<Song>,
    recentlyAdded: List<Song>,
    mostPlayed: List<Song>,
    favorites: List<Song>,
    lyricsSongs: List<Song>,
    playlists: List<Playlist>,
    recentPlaylists: List<Playlist>,
    trashedCount: Int,
    albums: List<Album>,
    artists: List<Artist>,
    genres: List<GenreItem>,
    genreSortField: GenreSortField,
    genreSortDirection: SortDirection,
    allFolders: List<FolderItem>,
    folderBrowserState: FolderBrowserState,
    folderSortField: SortField,
    folderSortDirection: SortDirection,
    playbackState: PlaybackUiState,
    selectedSongIds: Set<Long>,
    onOpenDrawer: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onRequestPermission: () -> Unit,
    onImportAudio: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSort: () -> Unit,
    onOpenPlaylistSort: () -> Unit,
    onOpenFolderListSort: () -> Unit,
    onOpenAlbumSort: () -> Unit,
    onOpenArtistSort: () -> Unit,
    onOpenGenreSort: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenGenres: () -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onPlayCollection: (CollectionType) -> Unit,
    onOpenAbout: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayFolderByPath: (String) -> Unit,
    onPlayAll: (List<Song>, Boolean) -> Unit,
    onOpenFullLyricsForSong: (Song) -> Unit,
    onToggleSongSelection: (Long) -> Unit,
    onSelectAllVisible: () -> Unit,
    onInvertSelection: () -> Unit = {},
    onClearSelection: () -> Unit,
    onBulkAddToQueue: () -> Unit,
    onBulkAddToPlaylist: () -> Unit,
    onBulkFavorite: () -> Unit,
    onBulkEditTags: () -> Unit,
    onBulkMoveToTrash: () -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    onNavigateFolder: (String?) -> Unit,
    onNavigateFolderUp: () -> Boolean,
    onUpdateFolderSort: (SortField, SortDirection) -> Unit,
    onRescanLibrary: () -> Unit,
    onUpdateFolderHierarchyOptions: (Boolean, Boolean) -> Unit = { _, _ -> },
    videos: List<VideoItem> = emptyList(),
    onPlayVideo: (VideoItem) -> Unit = {},
    onOpenVideos: () -> Unit = {},
    onOpenMiniPlayerSettings: () -> Unit = {},
    onOpenPlayerSettings: () -> Unit = {},
    onBulkHide: () -> Unit = {},
    onAddAudioFolder: (Uri) -> Unit = {},
    onAddVideoFolder: (Uri) -> Unit = {},
    onToggleTabEnabled: (MainTab) -> Unit = {},
    onMoveTab: (MainTab, Int) -> Unit = { _, _ -> },
    onSetDefaultTab: (MainTab) -> Unit = {},
    playHistorySongs: List<Song> = recentlyPlayed,
    onReorderEnabledTabs: (List<MainTab>) -> Unit = {},
    onSetTabActions: (TabTapAction?, TabLongPressAction?) -> Unit = { _, _ -> },
    onToggleFavorite: (Song) -> Unit = {},
    onExecuteSwipeAction: (Song, TrackSwipeAction) -> Unit = { _, _ -> },
    onRateAndMood: (Song) -> Unit = {},
    onBulkCopyOrMove: () -> Unit = {},
    onBulkShare: () -> Unit = {},
    onUpdateSongSelection: ((Set<Long>) -> Unit)? = null,
    externalTabRetapTrigger: Int = 0
) {
    val tabs = if (visibleTabs.isEmpty()) MainTab.entries else visibleTabs
    val resolvedDefaultTab = if (settings.defaultTab in tabs) settings.defaultTab else tabs.first()
    val coroutineScope = rememberCoroutineScope()
    var showLibraryTabCustomizer by remember { mutableStateOf(false) }
    var dragSelectActive by remember { mutableStateOf(false) }

    LaunchedEffect(selectedSongIds.isEmpty()) {
        if (selectedSongIds.isEmpty()) {
            dragSelectActive = false
        }
    }

    BackHandler(enabled = !isDrawerOpen && selectedSongIds.isNotEmpty()) {
        onClearSelection()
    }
    BackHandler(enabled = !isDrawerOpen && selectedSongIds.isEmpty() && selectedTab != resolvedDefaultTab) {
        onSelectTab(resolvedDefaultTab)
    }

    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { tabs.size }
    )
    val tabRowState = rememberLazyListState()
    var programmaticTargetIndex by remember { mutableStateOf<Int?>(null) }
    var scrollToTopCounts by remember { mutableStateOf<Map<MainTab, Int>>(emptyMap()) }

    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }
    var headerSnapJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(selectedSongIds.isNotEmpty()) {
        if (selectedSongIds.isNotEmpty()) {
            headerSnapJob?.cancel()
            headerOffsetPx = 0f
        }
    }

    LaunchedEffect(headerHeightPx) {
        if (headerHeightPx > 0f && headerOffsetPx < -headerHeightPx) {
            headerOffsetPx = -headerHeightPx
        }
    }

    val headerNestedScrollConnection = remember(isDrawerOpen) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (selectedSongIds.isNotEmpty() || isDrawerOpen || headerHeightPx <= 0f) {
                    return Offset.Zero
                }
                val delta = available.y
                if (delta != 0f) {
                    headerSnapJob?.cancel()
                    headerOffsetPx = (headerOffsetPx + delta).coerceIn(-headerHeightPx, 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (selectedSongIds.isNotEmpty() || isDrawerOpen || headerHeightPx <= 0f) {
                    return Velocity.Zero
                }
                if (headerOffsetPx < 0f && headerOffsetPx > -headerHeightPx) {
                    val target = when {
                        consumed.y < -160f -> -headerHeightPx
                        consumed.y > 160f -> 0f
                        headerOffsetPx < -headerHeightPx * 0.5f -> -headerHeightPx
                        else -> 0f
                    }
                    headerSnapJob?.cancel()
                    headerSnapJob = coroutineScope.launch {
                        animate(
                            initialValue = headerOffsetPx,
                            targetValue = target,
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                        ) { value, _ ->
                            headerOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(selectedTab, tabs) {
        val targetIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
        if (pagerState.currentPage != targetIndex) {
            programmaticTargetIndex = targetIndex
            try {
                if (abs(pagerState.currentPage - targetIndex) <= 1) {
                    pagerState.animateScrollToPage(
                        page = targetIndex,
                        animationSpec = tween(durationMillis = 145, easing = FastOutSlowInEasing)
                    )
                } else {
                    pagerState.scrollToPage(targetIndex)
                }
            } finally {
                programmaticTargetIndex = null
            }
        }
        tabRowState.animateScrollToItem(targetIndex)
    }

    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (programmaticTargetIndex == null) {
                    val tab = tabs.getOrNull(page)
                    if (tab != null && tab != selectedTab) {
                        onSelectTab(tab)
                    }
                }
            }
    }

    LaunchedEffect(externalTabRetapTrigger) {
        if (externalTabRetapTrigger > 0) {
            when (settings.tabTapAction) {
                TabTapAction.SHUFFLE_PLAY -> {
                    val listForTab = when (selectedTab) {
                        MainTab.SONGS -> librarySongs
                        MainTab.FAVORITES -> favorites
                        MainTab.MOST_PLAYED -> mostPlayed
                        MainTab.RECENTLY_PLAYED -> recentlyPlayed
                        MainTab.RECENTLY_ADDED -> recentlyAdded
                        MainTab.HISTORY -> playHistorySongs
                        MainTab.PLAYLISTS -> playlists.flatMap { it.songs }.distinctBy { it.id }.ifEmpty { allSongs }
                        else -> allSongs
                    }
                    if (listForTab.isNotEmpty()) onPlayAll(listForTab, true)
                }
                TabTapAction.SCROLL_TOP -> {
                    scrollToTopCounts = scrollToTopCounts + (selectedTab to ((scrollToTopCounts[selectedTab] ?: 0) + 1))
                    headerSnapJob?.cancel()
                    headerSnapJob = coroutineScope.launch {
                        animate(
                            initialValue = headerOffsetPx,
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                        ) { value, _ ->
                            headerOffsetPx = value
                        }
                    }
                }
                TabTapAction.OPEN_TAB -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(headerNestedScrollConnection)
    ) {
            // Solid opaque status bar shield + collapsible header + pinned tab bar on high zIndex
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .zIndex(2f)
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(MaterialTheme.colorScheme.background)
                )

                // Collapsible Top Header (collapses cleanly into solid status bar shield; expands on downward scroll)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val measuredH = placeable.height.toFloat()
                            if (headerHeightPx != measuredH) {
                                headerHeightPx = measuredH
                            }
                            val clampedOffset = headerOffsetPx.coerceIn(-placeable.height.toFloat(), 0f)
                            val visibleHeight = (placeable.height + clampedOffset)
                                .roundToInt()
                                .coerceIn(0, placeable.height)
                            layout(placeable.width, visibleHeight) {
                                placeable.placeRelative(0, clampedOffset.roundToInt())
                            }
                        }
                ) {
                    if (selectedSongIds.isNotEmpty()) {
                        MikaSelectionTopBar(
                            selectedCount = selectedSongIds.size,
                            onClearSelection = {
                                dragSelectActive = false
                                onClearSelection()
                            },
                            onSelectAllVisible = onSelectAllVisible,
                            onInvertSelection = onInvertSelection,
                            onBulkFavorite = onBulkFavorite,
                            onBulkEditTags = onBulkEditTags,
                            onBulkAddToQueue = onBulkAddToQueue,
                            onBulkAddToPlaylist = onBulkAddToPlaylist,
                            onBulkCopyOrMove = onBulkCopyOrMove,
                            onBulkShare = onBulkShare,
                            onBulkHide = onBulkHide,
                            onBulkMoveToTrash = onBulkMoveToTrash,
                            dragSelectActive = dragSelectActive,
                            onToggleDragSelect = if (onUpdateSongSelection != null) {
                                { dragSelectActive = !dragSelectActive }
                            } else null,
                            showQuickActionsInTopBar = false
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MikaTooltipIconButton(
                                description = "Open navigation menu",
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("drawer_menu_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.DrawerMenu,
                                    contentDescription = "Open navigation menu",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenAbout)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("top_about_title")
                            ) {
                                Text(
                                    text = "Mika Player",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = LocalMikaHeadingFontFamily.current,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            MikaTooltipIconButton(
                                description = "Search music",
                                onClick = onOpenSearch,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_search_button")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Search,
                                    contentDescription = "Search music",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                            if (settings.showStatisticsFeature) {
                                MikaTooltipIconButton(
                                    description = "Library statistics",
                                    onClick = onOpenStatistics,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("top_stats_button")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.Chart,
                                        contentDescription = "Library statistics",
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
                                    .testTag("top_settings_button")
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

                // Horizontally Scrollable Navigation Tabs with 5 selectable styles (can be hidden when using Bottom Library Tabs)
                if (!settings.hideTopLibraryTabs) {
                    val tabStyle = settings.libraryTabStyle
                    val accent = MaterialTheme.colorScheme.primary
                    val secondaryAccent = dev.sagor.mika.ui.theme.LocalMikaColors.current.accentSecondary
                    LazyRow(
                        state = tabRowState,
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                            vertical = if (tabStyle == LibraryTabStyle.UNDERLINE) 2.dp else 3.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(
                            when (tabStyle) {
                                LibraryTabStyle.SEGMENTED -> 4.dp
                                LibraryTabStyle.UNDERLINE -> 6.dp
                                else -> 8.dp
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("main_nav_tabs")
                    ) {
                        itemsIndexed(tabs, key = { _, tab -> tab.name }) { _, tab ->
                            val isSelected = selectedTab == tab
                            val containerColor by animateColorAsState(
                                targetValue = when (tabStyle) {
                                    LibraryTabStyle.PILLS -> if (isSelected) accent else MaterialTheme.colorScheme.surface
                                    LibraryTabStyle.UNDERLINE -> Color.Transparent
                                    LibraryTabStyle.GLASS_CHIPS -> if (isSelected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
                                    LibraryTabStyle.SEGMENTED -> if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                    LibraryTabStyle.OUTLINE_CHIPS -> if (isSelected) accent.copy(alpha = 0.10f) else Color.Transparent
                                },
                                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                label = "tab_pill_color"
                            )
                            val textColor by animateColorAsState(
                                targetValue = when (tabStyle) {
                                    LibraryTabStyle.PILLS -> if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    LibraryTabStyle.UNDERLINE -> if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                    LibraryTabStyle.GLASS_CHIPS -> if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                    LibraryTabStyle.SEGMENTED -> if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    LibraryTabStyle.OUTLINE_CHIPS -> if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                label = "tab_text_color"
                            )
                            val itemShape = when (tabStyle) {
                                LibraryTabStyle.PILLS,
                                LibraryTabStyle.OUTLINE_CHIPS -> RoundedCornerShape(50)
                                LibraryTabStyle.GLASS_CHIPS -> RoundedCornerShape(14.dp)
                                LibraryTabStyle.SEGMENTED -> RoundedCornerShape(12.dp)
                                LibraryTabStyle.UNDERLINE -> RoundedCornerShape(10.dp)
                            }
                            val borderStroke = when (tabStyle) {
                                LibraryTabStyle.GLASS_CHIPS -> BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                                )
                                LibraryTabStyle.SEGMENTED -> BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) accent.copy(alpha = 0.42f) else Color.Transparent
                                )
                                LibraryTabStyle.OUTLINE_CHIPS -> BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                                else -> null
                            }

                            Surface(
                                shape = itemShape,
                                color = containerColor,
                                border = borderStroke,
                                modifier = Modifier
                                    .clip(itemShape)
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelected) {
                                                when (settings.tabTapAction) {
                                                    TabTapAction.SHUFFLE_PLAY -> {
                                                        val listForTab = when (tab) {
                                                            MainTab.SONGS -> librarySongs
                                                            MainTab.FAVORITES -> favorites
                                                            MainTab.MOST_PLAYED -> mostPlayed
                                                            MainTab.RECENTLY_PLAYED -> recentlyPlayed
                                                            MainTab.RECENTLY_ADDED -> recentlyAdded
                                                            MainTab.HISTORY -> playHistorySongs
                                                            MainTab.PLAYLISTS -> playlists.flatMap { it.songs }.distinctBy { it.id }.ifEmpty { allSongs }
                                                            else -> allSongs
                                                        }
                                                        if (listForTab.isNotEmpty()) onPlayAll(listForTab, true)
                                                    }
                                                    TabTapAction.SCROLL_TOP -> {
                                                        scrollToTopCounts = scrollToTopCounts + (tab to ((scrollToTopCounts[tab] ?: 0) + 1))
                                                        headerSnapJob?.cancel()
                                                        headerSnapJob = coroutineScope.launch {
                                                            animate(
                                                                initialValue = headerOffsetPx,
                                                                targetValue = 0f,
                                                                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                                                            ) { value, _ ->
                                                                headerOffsetPx = value
                                                            }
                                                        }
                                                    }
                                                    TabTapAction.OPEN_TAB -> Unit
                                                }
                                            }
                                            onSelectTab(tab)
                                        },
                                        onLongClick = {
                                            when (settings.tabLongPressAction) {
                                                TabLongPressAction.CUSTOMIZE_TABS -> showLibraryTabCustomizer = true
                                                TabLongPressAction.SORT_MENU -> {
                                                    onSelectTab(tab)
                                                    when (tab) {
                                                        MainTab.SONGS -> onOpenSort()
                                                        MainTab.PLAYLISTS -> onOpenPlaylistSort()
                                                        MainTab.ALBUMS -> onOpenAlbumSort()
                                                        MainTab.ARTISTS -> onOpenArtistSort()
                                                        MainTab.GENRES -> onOpenGenreSort()
                                                        else -> showLibraryTabCustomizer = true
                                                    }
                                                }
                                                TabLongPressAction.SHUFFLE_PLAY -> {
                                                    val listForTab = when (tab) {
                                                        MainTab.FAVORITES -> favorites
                                                        MainTab.MOST_PLAYED -> mostPlayed
                                                        MainTab.RECENTLY_PLAYED -> recentlyPlayed
                                                        MainTab.RECENTLY_ADDED -> recentlyAdded
                                                        MainTab.HISTORY -> playHistorySongs
                                                        MainTab.PLAYLISTS -> playlists.flatMap { it.songs }.distinctBy { it.id }.ifEmpty { allSongs }
                                                        else -> allSongs
                                                    }
                                                    if (listForTab.isNotEmpty()) onPlayAll(listForTab, true)
                                                }
                                                TabLongPressAction.FILTER_INFO -> showLibraryTabCustomizer = true
                                            }
                                        }
                                    )
                                    .testTag("nav_tab_${tab.name.lowercase()}")
                            ) {
                                if (tabStyle == LibraryTabStyle.UNDERLINE) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = textColor,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(if (isSelected) 28.dp else 0.dp)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(Brush.horizontalGradient(listOf(accent, secondaryAccent)))
                                        )
                                    }
                                } else {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = textColor,
                                        maxLines = 1,
                                        modifier = Modifier.padding(
                                            horizontal = if (tabStyle == LibraryTabStyle.SEGMENTED) 14.dp else 16.dp,
                                            vertical = 7.dp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Unified Sub-Tab Action Strip matching visual reference: [Shuffle] [Play]  ( N Items )  ( SortField ^/v )
                if (hasAudioPermission || allSongs.isNotEmpty() || librarySongs.isNotEmpty()) {
                    val activeTracksForBar = when (selectedTab) {
                        MainTab.SONGS -> librarySongs
                        MainTab.FAVORITES -> favorites
                        MainTab.MOST_PLAYED -> mostPlayed
                        MainTab.RECENTLY_PLAYED -> recentlyPlayed
                        MainTab.RECENTLY_ADDED -> recentlyAdded
                        MainTab.HISTORY -> playHistorySongs
                        MainTab.PLAYLISTS -> playlists.flatMap { it.songs }.distinctBy { it.id }.ifEmpty { allSongs }
                        else -> allSongs
                    }
                    UnifiedSubTabActionBar(
                        selectedTab = selectedTab,
                        settings = settings,
                        genreSortField = genreSortField,
                        genreSortDirection = genreSortDirection,
                        songsCount = librarySongs.size,
                        playlistsCount = playlists.size,
                        albumsCount = albums.size,
                        artistsCount = artists.size,
                        genresCount = genres.size,
                        favoritesCount = favorites.size,
                        mostPlayedCount = mostPlayed.size,
                        recentlyPlayedCount = recentlyPlayed.size,
                        recentlyAddedCount = recentlyAdded.size,
                        historyCount = playHistorySongs.size,
                        onShuffle = {
                            if (activeTracksForBar.isNotEmpty()) onPlayAll(activeTracksForBar, true)
                        },
                        onPlay = {
                            if (activeTracksForBar.isNotEmpty()) onPlayAll(activeTracksForBar, false)
                        },
                        onOpenSort = {
                            when (selectedTab) {
                                MainTab.SONGS -> onOpenSort()
                                MainTab.PLAYLISTS -> onOpenPlaylistSort()
                                MainTab.ALBUMS -> onOpenAlbumSort()
                                MainTab.ARTISTS -> onOpenArtistSort()
                                MainTab.GENRES -> onOpenGenreSort()
                                else -> Unit
                            }
                        }
                    )
                }

                if (isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }
            }

            if (!hasAudioPermission && allSongs.isEmpty() && librarySongs.isEmpty()) {
                PermissionBanner(
                    onRequestPermission = onRequestPermission,
                    onImportAudio = onImportAudio,
                    modifier = Modifier.weight(1f)
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !settings.hideTopLibraryTabs,
                    beyondViewportPageCount = 1,
                    key = { page -> tabs.getOrElse(page) { MainTab.SONGS }.name },
                    modifier = Modifier.weight(1f)
                ) { page ->
                    val tabForPage = tabs.getOrNull(page) ?: MainTab.SONGS
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                    .absoluteValue
                                    .coerceIn(0f, 1f)
                                alpha = lerp(0.84f, 1f, 1f - pageOffset)
                            }
                    ) {
                        when (tabForPage) {
                            MainTab.SONGS -> SongsScreen(
                                songs = librarySongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                isRefreshing = isScanning,
                                selectedSongIds = selectedSongIds,
                                showLyricsBadges = settings.showLyricsBadges,
                                onSongClick = { song ->
                                    if (selectedSongIds.isNotEmpty()) {
                                        onToggleSongSelection(song.id)
                                    } else {
                                        onPlaySong(song, librarySongs)
                                    }
                                },
                                onSongLongClick = { song -> onToggleSongSelection(song.id) },
                                onSongMoreClick = onSongMoreClick,
                                onImportAudio = onImportAudio,
                                onRefresh = onRescanLibrary,
                                onLyricsBadgeLongClick = onOpenFullLyricsForSong,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.SONGS] ?: 0,
                                onUpdateSelection = onUpdateSongSelection,
                                dragSelectActive = dragSelectActive
                            )

                            MainTab.PLAYLISTS -> PlaylistsScreen(
                                playlists = playlists,
                                favoritesCount = favorites.size,
                                lyricsCount = lyricsSongs.size,
                                mostPlayedCount = mostPlayed.size,
                                recentlyPlayedCount = recentlyPlayed.size,
                                onCreatePlaylist = onCreatePlaylist,
                                onRenamePlaylist = onRenamePlaylist,
                                onDeletePlaylist = onDeletePlaylist,
                                onOpenPlaylist = onOpenPlaylist,
                                onOpenCollection = onOpenCollection,
                                onPlayCollection = onPlayCollection,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.PLAYLISTS] ?: 0
                            )

                            MainTab.ALBUMS -> AlbumsScreen(
                                albums = albums,
                                onAlbumClick = onOpenAlbum,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.ALBUMS] ?: 0
                            )

                            MainTab.ARTISTS -> ArtistsScreen(
                                artists = artists,
                                onArtistClick = onOpenArtist,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.ARTISTS] ?: 0
                            )

                            MainTab.GENRES -> EmbeddedGenresTab(
                                genres = genres,
                                onOpenGenre = onOpenGenre,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.GENRES] ?: 0
                            )

                            MainTab.FAVORITES -> EmbeddedCollectionTab(
                                title = "Favorites",
                                emptyHint = "Tap the heart button on any track to collect your favorites.",
                                emptyIcon = MikaIcons.HeartLinear,
                                songs = favorites,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                selectedSongIds = selectedSongIds,
                                showLyricsBadges = settings.showLyricsBadges,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onSongClick = { song ->
                                    if (selectedSongIds.isNotEmpty()) onToggleSongSelection(song.id)
                                    else onPlaySong(song, favorites)
                                },
                                onSongLongClick = { onToggleSongSelection(it.id) },
                                onSongMoreClick = onSongMoreClick,
                                onLyricsBadgeLongClick = onOpenFullLyricsForSong,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.FAVORITES] ?: 0,
                                onUpdateSelection = onUpdateSongSelection,
                                dragSelectActive = dragSelectActive
                            )

                            MainTab.MOST_PLAYED -> EmbeddedCollectionTab(
                                title = "Most Played",
                                emptyHint = "Play tracks to build your Most Played chart.",
                                emptyIcon = MikaIcons.Star,
                                songs = mostPlayed,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                selectedSongIds = selectedSongIds,
                                showLyricsBadges = settings.showLyricsBadges,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onSongClick = { song ->
                                    if (selectedSongIds.isNotEmpty()) onToggleSongSelection(song.id)
                                    else onPlaySong(song, mostPlayed)
                                },
                                onSongLongClick = { onToggleSongSelection(it.id) },
                                onSongMoreClick = onSongMoreClick,
                                onLyricsBadgeLongClick = onOpenFullLyricsForSong,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.MOST_PLAYED] ?: 0,
                                onUpdateSelection = onUpdateSongSelection,
                                dragSelectActive = dragSelectActive
                            )

                            MainTab.RECENTLY_PLAYED -> EmbeddedCollectionTab(
                                title = "Recently Played",
                                emptyHint = "Tracks you play appear here in chronological order.",
                                emptyIcon = MikaIcons.Clock,
                                songs = recentlyPlayed,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                selectedSongIds = selectedSongIds,
                                showLyricsBadges = settings.showLyricsBadges,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onSongClick = { song ->
                                    if (selectedSongIds.isNotEmpty()) onToggleSongSelection(song.id)
                                    else onPlaySong(song, recentlyPlayed)
                                },
                                onSongLongClick = { onToggleSongSelection(it.id) },
                                onSongMoreClick = onSongMoreClick,
                                onLyricsBadgeLongClick = onOpenFullLyricsForSong,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.RECENTLY_PLAYED] ?: 0,
                                onUpdateSelection = onUpdateSongSelection,
                                dragSelectActive = dragSelectActive
                            )

                            MainTab.RECENTLY_ADDED -> EmbeddedCollectionTab(
                                title = "Recently Added",
                                emptyHint = "Newly scanned or imported audio tracks appear here.",
                                emptyIcon = MikaIcons.AudioFile,
                                songs = recentlyAdded,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                selectedSongIds = selectedSongIds,
                                showLyricsBadges = settings.showLyricsBadges,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onSongClick = { song ->
                                    if (selectedSongIds.isNotEmpty()) onToggleSongSelection(song.id)
                                    else onPlaySong(song, recentlyAdded)
                                },
                                onSongLongClick = { onToggleSongSelection(it.id) },
                                onSongMoreClick = onSongMoreClick,
                                onLyricsBadgeLongClick = onOpenFullLyricsForSong,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.RECENTLY_ADDED] ?: 0,
                                onUpdateSelection = onUpdateSongSelection,
                                dragSelectActive = dragSelectActive
                            )

                            MainTab.HISTORY -> EmbeddedCollectionTab(
                                title = "History",
                                emptyHint = "Your listening log builds automatically as you play tracks.",
                                emptyIcon = MikaIcons.Changelog,
                                songs = playHistorySongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                selectedSongIds = selectedSongIds,
                                showLyricsBadges = settings.showLyricsBadges,
                                showLikeButton = settings.showLikeButtonInList,
                                swipeLeftAction = settings.swipeLeftAction,
                                swipeRightAction = settings.swipeRightAction,
                                onSongClick = { song ->
                                    if (selectedSongIds.isNotEmpty()) onToggleSongSelection(song.id)
                                    else onPlaySong(song, playHistorySongs)
                                },
                                onSongLongClick = { onToggleSongSelection(it.id) },
                                onSongMoreClick = onSongMoreClick,
                                onLyricsBadgeLongClick = onOpenFullLyricsForSong,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood,
                                scrollToTopTrigger = scrollToTopCounts[MainTab.HISTORY] ?: 0,
                                onUpdateSelection = onUpdateSongSelection,
                                dragSelectActive = dragSelectActive
                            )
                        }
                    }
                }
            }
        }

        if (showLibraryTabCustomizer) {
            LibraryTabsCustomizationSheet(
                settings = settings,
                onToggleTabEnabled = onToggleTabEnabled,
                onMoveTab = onMoveTab,
                onSetDefaultTab = onSetDefaultTab,
                onDismiss = { showLibraryTabCustomizer = false },
                onReorderEnabledTabs = onReorderEnabledTabs,
                onSetTabActions = onSetTabActions
            )
        }
}

private fun tabIcon(tab: MainTab): ImageVector = when (tab) {
    MainTab.SONGS -> MikaIcons.MusicNote
    MainTab.PLAYLISTS -> MikaIcons.Playlist
    MainTab.ALBUMS -> MikaIcons.Disc
    MainTab.ARTISTS -> MikaIcons.User
    MainTab.GENRES -> MikaIcons.Category
    MainTab.FAVORITES -> MikaIcons.HeartBold
    MainTab.MOST_PLAYED -> MikaIcons.Star
    MainTab.RECENTLY_PLAYED -> MikaIcons.Clock
    MainTab.RECENTLY_ADDED -> MikaIcons.AudioFile
    MainTab.HISTORY -> MikaIcons.Changelog
}

private fun tabBadge(
    tab: MainTab,
    songsCount: Int,
    playlistsCount: Int,
    foldersCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    genresCount: Int,
    favoritesCount: Int,
    mostPlayedCount: Int,
    recentCount: Int,
    addedCount: Int,
    historyCount: Int = recentCount
): String? = when (tab) {
    MainTab.SONGS -> songsCount.takeIf { it > 0 }?.toString()
    MainTab.PLAYLISTS -> playlistsCount.takeIf { it > 0 }?.toString()
    MainTab.ALBUMS -> albumsCount.takeIf { it > 0 }?.toString()
    MainTab.ARTISTS -> artistsCount.takeIf { it > 0 }?.toString()
    MainTab.GENRES -> genresCount.takeIf { it > 0 }?.toString()
    MainTab.FAVORITES -> favoritesCount.takeIf { it > 0 }?.toString()
    MainTab.MOST_PLAYED -> mostPlayedCount.takeIf { it > 0 }?.toString()
    MainTab.RECENTLY_PLAYED -> recentCount.takeIf { it > 0 }?.toString()
    MainTab.RECENTLY_ADDED -> addedCount.takeIf { it > 0 }?.toString()
    MainTab.HISTORY -> historyCount.takeIf { it > 0 }?.toString()
}

@Composable
private fun UnifiedSubTabActionBar(
    selectedTab: MainTab,
    settings: AppSettings,
    genreSortField: GenreSortField,
    genreSortDirection: SortDirection,
    songsCount: Int,
    playlistsCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    genresCount: Int,
    favoritesCount: Int,
    mostPlayedCount: Int,
    recentlyPlayedCount: Int,
    recentlyAddedCount: Int,
    historyCount: Int = recentlyPlayedCount,
    onShuffle: () -> Unit,
    onPlay: () -> Unit,
    onOpenSort: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val countLabel = when (selectedTab) {
        MainTab.SONGS -> "$songsCount Tracks"
        MainTab.PLAYLISTS -> "$playlistsCount Playlists"
        MainTab.ALBUMS -> "$albumsCount Albums"
        MainTab.ARTISTS -> "$artistsCount Artists"
        MainTab.GENRES -> "$genresCount Genres"
        MainTab.FAVORITES -> "$favoritesCount Tracks"
        MainTab.MOST_PLAYED -> "$mostPlayedCount Tracks"
        MainTab.RECENTLY_PLAYED -> "$recentlyPlayedCount Tracks"
        MainTab.RECENTLY_ADDED -> "$recentlyAddedCount Tracks"
        MainTab.HISTORY -> "$historyCount Plays"
    }

    val sortMeta: Pair<String, SortDirection>? = when (selectedTab) {
        MainTab.SONGS -> settings.sortField.label to settings.sortDirection
        MainTab.PLAYLISTS -> settings.playlistSortField.label to settings.playlistSortDirection
        MainTab.ALBUMS -> settings.albumSortField.label to settings.albumSortDirection
        MainTab.ARTISTS -> settings.artistSortField.label to settings.artistSortDirection
        MainTab.GENRES -> genreSortField.label to genreSortDirection
        else -> null
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 0.dp)
                .testTag("unified_sub_tab_bar"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            MikaTooltipIconButton(
                description = "Shuffle tracks",
                onClick = onShuffle,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("unified_shuffle_button")
            ) {
                Icon(
                    imageVector = MikaIcons.Shuffle,
                    contentDescription = "Shuffle",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(19.dp))
                )
            }

            MikaTooltipIconButton(
                description = "Play all",
                onClick = onPlay,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("unified_play_button")
            ) {
                Icon(
                    imageVector = MikaIcons.PlayLinear,
                    contentDescription = "Play all",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(19.dp))
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.testTag("unified_count_pill")
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (sortMeta != null) {
                val (sortLabel, sortDir) = sortMeta
                Surface(
                    onClick = onOpenSort,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                    modifier = Modifier.testTag("unified_sort_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = sortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (sortDir == SortDirection.ASCENDING) {
                                MikaIcons.ArrowUp
                            } else {
                                MikaIcons.ArrowDown
                            },
                            contentDescription = if (sortDir == SortDirection.ASCENDING) "Ascending" else "Descending",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(mikaScaledIcon(15.dp))
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            accent.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun EmbeddedGenresTab(
    genres: List<GenreItem>,
    onOpenGenre: (String) -> Unit,
    scrollToTopTrigger: Int = 0
) {
    if (genres.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
        val listState = rememberLazyListState()
        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > 0) {
                listState.animateScrollToItem(0)
            }
        }
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = genres.size,
            sectionLabelProvider = { idx -> genres.getOrNull(idx)?.name?.trim()?.firstOrNull()?.uppercase() },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tab_genres_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 172.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(genres, key = { it.name }) { genre ->
                    Surface(
                        onClick = { onOpenGenre(genre.name) },
                        shape = RoundedCornerShape(16.dp),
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
                                cornerRadius = 14.dp,
                                bitmapSizePx = 140,
                                modifier = Modifier.size(54.dp)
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
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmbeddedCollectionTab(
    title: String,
    emptyHint: String,
    emptyIcon: ImageVector,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    selectedSongIds: Set<Long>,
    showLyricsBadges: Boolean,
    onSongClick: (Song) -> Unit,
    onSongLongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onLyricsBadgeLongClick: (Song) -> Unit,
    showLikeButton: Boolean = false,
    swipeLeftAction: TrackSwipeAction = TrackSwipeAction.NONE,
    swipeRightAction: TrackSwipeAction = TrackSwipeAction.NONE,
    onToggleFavorite: (Song) -> Unit = {},
    onExecuteSwipeAction: (Song, TrackSwipeAction) -> Unit = { _, _ -> },
    onRateAndMood: (Song) -> Unit = {},
    scrollToTopTrigger: Int = 0,
    onUpdateSelection: ((Set<Long>) -> Unit)? = null,
    dragSelectActive: Boolean = false
) {
    val isSelectionMode = selectedSongIds.isNotEmpty()
    val orderedIds = remember(songs) { songs.map { it.id } }
    if (songs.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = emptyIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(60.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "No $title Yet",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = emptyHint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        val listState = rememberLazyListState()
        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > 0) {
                listState.animateScrollToItem(0)
            }
        }
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = songs.size,
            sectionLabelProvider = { idx -> songs.getOrNull(idx)?.title?.trim()?.firstOrNull()?.uppercase() },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (onUpdateSelection != null) {
                            Modifier.mikaDragSelectVertical(
                                listState = listState,
                                orderedKeys = orderedIds,
                                selectedKeys = selectedSongIds,
                                isSelectionMode = isSelectionMode,
                                dragSelectModeEnabled = dragSelectActive,
                                onSelectionChange = onUpdateSelection
                            )
                        } else Modifier
                    )
                    .testTag("tab_${title.lowercase().replace(' ', '_')}_list"),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 172.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(songs, key = { it.id }, contentType = { "song_row" }) { song ->
                    SongRow(
                        song = song,
                        isCurrentTrack = song.id == currentSongId,
                        isPlaying = isPlaying,
                        isSelectionMode = isSelectionMode,
                        isSelected = song.id in selectedSongIds,
                        showLyricsBadge = showLyricsBadges,
                        onClick = { onSongClick(song) },
                        onLongClick = { onSongLongClick(song) },
                        onMoreClick = { onSongMoreClick(song) },
                        onLyricsBadgeLongClick = { onLyricsBadgeLongClick(song) },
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

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.0.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    )
}

@Composable
private fun DrawerMenuRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeText: String?,
    onClick: () -> Unit,
    testTag: String
) {
    NavigationDrawerItem(
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
        },
        badge = badgeText?.let { count ->
            {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = count,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(vertical = 1.dp)
            .testTag(testTag)
    )
}

@Composable
private fun PermissionBanner(
    onRequestPermission: () -> Unit,
    onImportAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MikaIcons.Folder,
                contentDescription = "Audio library permission",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Access Your Local Music",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Allow access to play your local music offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onRequestPermission,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grant_audio_permission_button")
        ) {
            Text("Allow Audio Access")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onImportAudio,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(MikaIcons.AudioFile, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Or Pick Audio File Directly")
        }
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_app_settings_button")
        ) {
            Icon(MikaIcons.Settings, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open App Settings")
        }
    }
}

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
                // Privacy info card + All / Audio / Videos filter tabs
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
                                .clip(RoundedCornerShape(24.dp))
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
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 156.dp),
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
                                            shape = RoundedCornerShape(18.dp),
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
                                                        modifier = Modifier.padding(end = 2.dp)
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
                                                        DropdownMenu(
                                                            expanded = menuExpanded,
                                                            onDismissRequest = { menuExpanded = false }
                                                        ) {
                                                            DropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Play", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onPlaySong(song, hiddenSongs)
                                                                }
                                                            )
                                                            DropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.Eye, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Unhide", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onUnhideSong(song.id)
                                                                }
                                                            )
                                                            DropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.InfoCircle, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Track Info", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onShowSongInfo(song)
                                                                }
                                                            )
                                                            DropdownMenuItem(
                                                                leadingIcon = {
                                                                    Icon(
                                                                        MikaIcons.Trash,
                                                                        null,
                                                                        tint = MaterialTheme.colorScheme.error,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                },
                                                                text = {
                                                                    Text(
                                                                        "Move to Trash",
                                                                        color = MaterialTheme.colorScheme.error,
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
                                            shape = RoundedCornerShape(18.dp),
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
                                                            imageVector = MikaIcons.VideoBold,
                                                            contentDescription = null,
                                                            tint = accent,
                                                            modifier = Modifier.size(24.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.55f),
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = if (active && isPlayingVideo) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        }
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
                                                        DropdownMenu(
                                                            expanded = menuExpanded,
                                                            onDismissRequest = { menuExpanded = false }
                                                        ) {
                                                            DropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Play", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onPlayHiddenVideo(video, hiddenVideos)
                                                                }
                                                            )
                                                            DropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.Eye, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Unhide", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onUnhideVideos(setOf(video.contentUri))
                                                                }
                                                            )
                                                            DropdownMenuItem(
                                                                leadingIcon = { Icon(MikaIcons.InfoCircle, null, modifier = Modifier.size(18.dp)) },
                                                                text = { Text("Video Info", fontWeight = FontWeight.Bold) },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    infoVideo = video
                                                                }
                                                            )
                                                            DropdownMenuItem(
                                                                leadingIcon = {
                                                                    Icon(
                                                                        MikaIcons.Trash,
                                                                        null,
                                                                        tint = MaterialTheme.colorScheme.error,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                },
                                                                text = {
                                                                    Text(
                                                                        "Move to Trash",
                                                                        color = MaterialTheme.colorScheme.error,
                                                                        fontWeight = FontWeight.Bold
                                                                    )
                                                                },
                                                                onClick = {
                                                                    menuExpanded = false
                                                                    onMoveHiddenVideosToTrash(listOf(video))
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
                        id = "unhide",
                        label = "Unhide",
                        icon = MikaIcons.Eye,
                        onClick = unhideSelected
                    ),
                    MikaSelectionAction(
                        id = "trash",
                        label = "Trash",
                        icon = MikaIcons.Trash,
                        isDestructive = true,
                        onClick = trashSelected
                    )
                ),
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
