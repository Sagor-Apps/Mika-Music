package dev.sagor.mika.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.util.Formatters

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
    historyCount: Int = 0,
    recentlyAddedCount: Int,
    trashedCount: Int,
    videosCount: Int = 0,
    moodCount: Int = 0,
    ratingCount: Int = 0,
    sleepTimerState: SleepTimerState,
    onSelectTab: (MainTab) -> Unit,
    onOpenHome: () -> Unit = {},
    onOpenFolders: () -> Unit = {},
    onCloseDrawer: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenVideos: () -> Unit = {},
    onOpenRadio: () -> Unit = {},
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
    onOpenPlaylists: () -> Unit = {},
    isPlaylistsSelected: Boolean = false,
    onOpenQueues: () -> Unit = {},
    onOpenLibraryCategory: (LibraryCategoryMode) -> Unit = {},
    onOpenProfile: () -> Unit = {}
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
            .width(268.dp)
            .testTag("main_navigation_drawer")
    ) {
        val cornerDp = mikaColors.cornerRadiusDp.coerceIn(4, 28).dp
        Column(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(drawerScrollState)
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                Surface(
                    onClick = {
                        onCloseDrawer()
                        onOpenAbout()
                    },
                    shape = RoundedCornerShape(cornerDp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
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
                            val drawerIconRes = dev.sagor.mika.util.AppIconManager.previewDrawableRes(settings.appIconPreset)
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

                Spacer(Modifier.height(8.dp))
                Surface(
                    onClick = {
                        onCloseDrawer()
                        onOpenProfile()
                    },
                    shape = RoundedCornerShape(cornerDp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_profile_dashboard_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            if (settings.userProfileAvatarUri.isNotBlank()) {
                                coil.compose.AsyncImage(
                                    model = settings.userProfileAvatarUri,
                                    contentDescription = "User Profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = MikaIcons.User,
                                    contentDescription = "User Profile",
                                    tint = accent,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.userProfileName.ifBlank { "Music Lover" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Profile & Dashboard",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = MikaIcons.ArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_top_quick_grid")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DrawerQuickGridTile(
                            label = "Home",
                            icon = MikaIcons.HomeLinear,
                            badgeText = null,
                            accent = accent,
                            cornerDp = cornerDp,
                            onClick = {
                                onCloseDrawer()
                                onOpenHome()
                            },
                            testTag = "drawer_global_home_item",
                            modifier = Modifier.weight(1f)
                        )
                        DrawerQuickGridTile(
                            label = "Folders",
                            icon = MikaIcons.Folder,
                            badgeText = foldersCount.takeIf { it > 0 }?.toString(),
                            accent = accent,
                            cornerDp = cornerDp,
                            onClick = {
                                onCloseDrawer()
                                onOpenFolders()
                            },
                            testTag = "drawer_folders_item",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DrawerQuickGridTile(
                            label = "Videos",
                            icon = MikaIcons.VideoLinear,
                            badgeText = videosCount.takeIf { it > 0 }?.toString(),
                            accent = accent,
                            cornerDp = cornerDp,
                            onClick = {
                                onCloseDrawer()
                                onOpenVideos()
                            },
                            testTag = "drawer_videos_item",
                            modifier = Modifier.weight(1f)
                        )
                        DrawerQuickGridTile(
                            label = "Radio",
                            icon = dev.sagor.mika.ui.icons.RadioBrokenIcons.Radio,
                            badgeText = null,
                            accent = accent,
                            cornerDp = cornerDp,
                            onClick = {
                                onCloseDrawer()
                                onOpenRadio()
                            },
                            testTag = "drawer_radio_item",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                DrawerSectionLabel("LIBRARY")

                DrawerMenuRow(
                    label = "Tracks",
                    icon = MikaIcons.MusicNote,
                    selected = !isPlaylistsSelected && selectedTab == MainTab.SONGS,
                    badgeText = allSongsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onSelectTab(MainTab.SONGS)
                        onCloseDrawer()
                    },
                    testTag = "drawer_tab_songs"
                )
                DrawerMenuRow(
                    label = "Albums",
                    icon = MikaIcons.Disc,
                    selected = !isPlaylistsSelected && selectedTab == MainTab.ALBUMS,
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
                    selected = !isPlaylistsSelected && selectedTab == MainTab.ARTISTS,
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
                    selected = !isPlaylistsSelected && selectedTab == MainTab.GENRES && MainTab.GENRES in tabs,
                    badgeText = genresCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        if (MainTab.GENRES in tabs) onSelectTab(MainTab.GENRES) else onOpenGenres()
                    },
                    testTag = "drawer_genres_item"
                )
                DrawerMenuRow(
                    label = "Queues",
                    icon = MikaIcons.Queue,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenQueues()
                    },
                    testTag = "drawer_queues_item"
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                DrawerSectionLabel("COLLECTIONS")

                DrawerMenuRow(
                    label = "Playlists",
                    icon = MikaIcons.Playlist,
                    selected = isPlaylistsSelected,
                    badgeText = playlistsCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenPlaylists()
                    },
                    testTag = "drawer_tab_playlists"
                )

                DrawerMenuRow(
                    label = "Favourites",
                    icon = MikaIcons.HeartBold,
                    selected = false,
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
                    label = "History",
                    icon = MikaIcons.Changelog,
                    selected = false,
                    badgeText = historyCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenCollection(CollectionType.HISTORY)
                    },
                    testTag = "drawer_history_item"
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
                    label = "Moods",
                    icon = MikaIcons.Mood,
                    selected = false,
                    badgeText = moodCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenLibraryCategory(LibraryCategoryMode.MOODS)
                    },
                    testTag = "drawer_moods_item"
                )
                DrawerMenuRow(
                    label = "Tags",
                    icon = MikaIcons.TagEdit,
                    selected = false,
                    badgeText = null,
                    onClick = {
                        onCloseDrawer()
                        onOpenLibraryCategory(LibraryCategoryMode.TAGS)
                    },
                    testTag = "drawer_tags_item"
                )
                DrawerMenuRow(
                    label = "Rating",
                    icon = MikaIcons.Star,
                    selected = false,
                    badgeText = ratingCount.takeIf { it > 0 }?.toString(),
                    onClick = {
                        onCloseDrawer()
                        onOpenLibraryCategory(LibraryCategoryMode.RATING)
                    },
                    testTag = "drawer_rating_item"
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
                    shape = RoundedCornerShape(12.dp),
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
                    shape = RoundedCornerShape(12.dp),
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
        shape = RoundedCornerShape(12.dp),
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
private fun DrawerQuickGridTile(
    label: String,
    icon: ImageVector,
    badgeText: String?,
    accent: Color,
    cornerDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerDp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
            .height(74.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(25.dp)
                )
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            ),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

