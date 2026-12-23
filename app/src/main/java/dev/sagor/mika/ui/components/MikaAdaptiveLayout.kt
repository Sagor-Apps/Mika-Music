package dev.sagor.mika.ui.components

import android.view.SurfaceView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.media.ArtworkDetails
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.FullPlayerScreen
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlinx.coroutines.flow.StateFlow

internal const val DESKTOP_LEFT_PANE_WEIGHT = 0.62f
internal const val DESKTOP_RIGHT_PANE_WEIGHT = 0.38f

fun resolveEffectiveWidthSizeClass(
    explicitWidthSizeClass: WindowWidthSizeClass?,
    availableWidth: Dp
): WindowWidthSizeClass = explicitWidthSizeClass ?: when {
    availableWidth < 600.dp -> WindowWidthSizeClass.Compact
    availableWidth < 840.dp -> WindowWidthSizeClass.Medium
    else -> WindowWidthSizeClass.Expanded
}

fun isDesktopModeActive(
    widthSizeClass: WindowWidthSizeClass,
    isInPipMode: Boolean
): Boolean = !isInPipMode && widthSizeClass != WindowWidthSizeClass.Compact

@Composable
fun MikaDesktopNavigationRail(
    settings: AppSettings,
    widthSizeClass: WindowWidthSizeClass,
    selectedTab: MainTab,
    isOnHomeRoute: Boolean,
    isOnFoldersRoute: Boolean,
    isOnLibraryRoute: Boolean,
    isOnPlaylistsRoute: Boolean,
    isOnVideosRoute: Boolean,
    isOnYouTubeRoute: Boolean,
    onSelectDest: (BottomNavDest) -> Unit,
    onSelectLibraryTab: (MainTab) -> Unit,
    onOpenCustomizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleBottomDests = remember(settings.bottomNavOrder, settings.hiddenBottomNavItems) {
        (settings.bottomNavOrder + BottomNavDest.entries)
            .distinct()
            .filter { it !in settings.hiddenBottomNavItems }
            .take(dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS)
            .ifEmpty { listOf(BottomNavDest.HOME) }
    }
    val visibleLibraryTabs = remember(settings.enabledTabs) {
        settings.enabledTabs.ifEmpty { listOf(MainTab.SONGS) }
    }

    val navStyle = settings.bottomNavStyle
    val containerColor = when (navStyle) {
        BottomNavStyle.CAPSULE_DOCK -> MaterialTheme.colorScheme.surfaceContainerLow
        BottomNavStyle.FLOATING_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
        BottomNavStyle.CLASSIC_BAR -> MaterialTheme.colorScheme.surfaceContainer
        BottomNavStyle.MINIMAL_LINE -> MaterialTheme.colorScheme.surface
    }
    val railWidth = if (widthSizeClass == WindowWidthSizeClass.Expanded) 84.dp else 76.dp
    val accentColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .fillMaxHeight()
            .testTag("desktop_navigation_rail")
    ) {
        NavigationRail(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            windowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Start + WindowInsetsSides.Vertical
            ),
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
            ) {
                if (settings.bottomNavMode == BottomNavMode.LIBRARY_TABS) {
                    visibleLibraryTabs.forEach { tab ->
                        val isSelected = isOnLibraryRoute && selectedTab == tab
                        val iconVector = when (tab) {
                            MainTab.SONGS -> if (isSelected) MikaIcons.MusicNoteBold else MikaIcons.MusicNote
                            MainTab.ALBUMS -> MikaIcons.Disc
                            MainTab.ARTISTS -> MikaIcons.User
                            MainTab.GENRES -> MikaIcons.Category
                        }
                        DesktopRailItem(
                            label = tab.label,
                            icon = iconVector,
                            isSelected = isSelected,
                            navStyle = navStyle,
                            accentColor = accentColor,
                            onClick = { onSelectLibraryTab(tab) },
                            onLongClick = onOpenCustomizer,
                            testTag = "desktop_rail_tab_${tab.name.lowercase()}"
                        )
                    }
                } else {
                    visibleBottomDests.forEach { dest ->
                        val isSelected = when (dest) {
                            BottomNavDest.HOME -> isOnHomeRoute
                            BottomNavDest.FOLDERS -> isOnFoldersRoute
                            BottomNavDest.LIBRARY -> isOnLibraryRoute && selectedTab == MainTab.SONGS
                            BottomNavDest.PLAYLISTS -> isOnPlaylistsRoute
                            BottomNavDest.VIDEOS -> isOnVideosRoute
                            BottomNavDest.YOUTUBE -> isOnYouTubeRoute
                            BottomNavDest.ALBUMS -> isOnLibraryRoute && selectedTab == MainTab.ALBUMS
                            BottomNavDest.ARTISTS -> isOnLibraryRoute && selectedTab == MainTab.ARTISTS
                            BottomNavDest.GENRES -> isOnLibraryRoute && selectedTab == MainTab.GENRES
                            BottomNavDest.QUEUES,
                            BottomNavDest.FAVOURITES,
                            BottomNavDest.HISTORY,
                            BottomNavDest.MOST_PLAYED,
                            BottomNavDest.MOODS,
                            BottomNavDest.TAGS,
                            BottomNavDest.RATING,
                            BottomNavDest.STATISTICS -> false
                        }
                        val iconVector = when (dest) {
                            BottomNavDest.HOME -> if (isSelected) MikaIcons.HomeBold else MikaIcons.HomeLinear
                            BottomNavDest.FOLDERS -> if (isSelected) MikaIcons.FolderBold else MikaIcons.Folder
                            BottomNavDest.LIBRARY -> if (isSelected) MikaIcons.MusicNoteBold else MikaIcons.MusicNote
                            BottomNavDest.PLAYLISTS -> if (isSelected) MikaIcons.PlaylistBold else MikaIcons.Playlist
                            BottomNavDest.VIDEOS -> if (isSelected) MikaIcons.VideoBold else MikaIcons.VideoLinear
                            BottomNavDest.YOUTUBE -> if (isSelected) MikaIcons.YoutubeBold else MikaIcons.Youtube
                            BottomNavDest.ALBUMS -> MikaIcons.Disc
                            BottomNavDest.ARTISTS -> MikaIcons.User
                            BottomNavDest.GENRES -> MikaIcons.Category
                            BottomNavDest.QUEUES -> MikaIcons.Queue
                            BottomNavDest.FAVOURITES -> if (isSelected) MikaIcons.HeartBold else MikaIcons.HeartLinear
                            BottomNavDest.HISTORY -> MikaIcons.Clock
                            BottomNavDest.MOST_PLAYED -> MikaIcons.TrendUp
                            BottomNavDest.MOODS -> MikaIcons.Mood
                            BottomNavDest.TAGS -> MikaIcons.TagEdit
                            BottomNavDest.RATING -> if (isSelected) MikaIcons.StarFilled else MikaIcons.Star
                            BottomNavDest.STATISTICS -> MikaIcons.Chart
                        }
                        DesktopRailItem(
                            label = dest.label,
                            icon = iconVector,
                            isSelected = isSelected,
                            navStyle = navStyle,
                            accentColor = accentColor,
                            onClick = { onSelectDest(dest) },
                            onLongClick = onOpenCustomizer,
                            testTag = "desktop_rail_${dest.name.lowercase()}"
                        )
                    }
                }
            }
        }

        VerticalDivider(
            thickness = 0.85.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
            modifier = Modifier.fillMaxHeight()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopRailItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    navStyle: BottomNavStyle,
    accentColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTag: String
) {
    val itemTint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
    val itemBg = when (navStyle) {
        BottomNavStyle.CAPSULE_DOCK,
        BottomNavStyle.FLOATING_PILL -> if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent
        BottomNavStyle.CLASSIC_BAR -> if (isSelected) accentColor.copy(alpha = 0.12f) else Color.Transparent
        BottomNavStyle.MINIMAL_LINE -> Color.Transparent
    }
    val itemShape = RoundedCornerShape(14.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(itemShape)
            .background(itemBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        if (navStyle == BottomNavStyle.MINIMAL_LINE && isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = itemTint,
                modifier = Modifier.size(mikaScaledIcon(22.dp))
            )
            androidx.compose.animation.AnimatedVisibility(visible = isSelected) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = itemTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun DesktopNowPlayingPane(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    isEqualizerEnabled: Boolean,
    progressFlow: StateFlow<PlaybackProgressState>,
    lyrics: LyricsData?,
    artworkAccentPair: Pair<Color, Color>?,
    sleepTimerState: SleepTimerState,
    skipIntervalSec: Int,
    trackWaveform: FloatArray,
    liveWaveformHistoryFlow: StateFlow<FloatArray> = AudioSpectrumAnalyzer.waveformHistoryFlow,
    settings: AppSettings,
    hasLibrarySongs: Boolean,
    attachVideoSurface: Boolean,
    onShuffleAll: () -> Unit,
    onExpandToFullScreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSeekRelativeHoldTick: (Long) -> Unit,
    onFlushSeekPosition: () -> Unit,
    onCyclePlayMode: () -> PlayMode,
    onSetRepeatStopOnLastTrack: () -> Unit,
    onSetRepeatCurrentTrack: () -> Unit,
    onSetRepeatForMoreTimes: (Int) -> Unit,
    onSetRepeatAllQueue: (Boolean) -> Unit,
    onBeginHoldFastForward: () -> Unit,
    onEndHoldFastForward: () -> Unit,
    onBeginHoldRewind: () -> Unit,
    onStepHoldRewind: (Long) -> Unit,
    onEndHoldRewind: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onRateAndMood: (Song) -> Unit,
    onSaveArtwork: (Song) -> Unit,
    onInspectArtworkDetails: suspend (Song) -> ArtworkDetails?,
    onOpenSpeedPitch: () -> Unit,
    onResetSpeedPitch: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onResetEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    onEditTags: (Song) -> Unit,
    onShowSongInfo: (Song) -> Unit,
    onMoreClick: (Song) -> Unit,
    onOpenPlayerBackground: () -> Unit,
    onShareSong: (Song) -> Unit,
    onOpenSoundControl: () -> Unit,
    onResetSoundControl: (() -> Unit)? = null,
    onUpdateFullPlayerConfig: (FullPlayerConfig) -> Unit,
    playbackVideoAspectRatio: Float,
    onAttachVideoSurface: (SurfaceView) -> Unit,
    onDetachVideoSurface: (SurfaceView) -> Unit,
    onExpandVideoPlayer: (Song) -> Unit,
    onCopyOrMoveTrack: (Song) -> Unit,
    onOpenPlayerEditing: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .testTag("desktop_now_playing_pane")
    ) {
        VerticalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
            modifier = Modifier.fillMaxHeight()
        )
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (playbackState.currentSong != null) {
                FullPlayerScreen(
                    playbackState = playbackState,
                    isFavorite = isFavorite,
                    isEqualizerEnabled = isEqualizerEnabled,
                    progressFlow = progressFlow,
                    lyrics = lyrics,
                    artworkAccentPair = artworkAccentPair,
                    sleepTimerState = sleepTimerState,
                    skipIntervalSec = skipIntervalSec,
                    trackWaveform = trackWaveform,
                    liveWaveformHistoryFlow = liveWaveformHistoryFlow,
                    onMinimize = onExpandToFullScreen,
                    onDragExpansionDelta = {},
                    onDragExpansionEnd = {},
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeekTo = onSeekTo,
                    onSeekRelative = onSeekRelative,
                    onSeekRelativeHoldTick = onSeekRelativeHoldTick,
                    onFlushSeekPosition = onFlushSeekPosition,
                    onCyclePlayMode = onCyclePlayMode,
                    onSetRepeatStopOnLastTrack = onSetRepeatStopOnLastTrack,
                    onSetRepeatCurrentTrack = onSetRepeatCurrentTrack,
                    onSetRepeatForMoreTimes = onSetRepeatForMoreTimes,
                    onSetRepeatAllQueue = onSetRepeatAllQueue,
                    onBeginHoldFastForward = onBeginHoldFastForward,
                    onEndHoldFastForward = onEndHoldFastForward,
                    onBeginHoldRewind = onBeginHoldRewind,
                    onStepHoldRewind = onStepHoldRewind,
                    onEndHoldRewind = onEndHoldRewind,
                    onToggleFavorite = onToggleFavorite,
                    onRateAndMood = onRateAndMood,
                    onSaveArtwork = onSaveArtwork,
                    onInspectArtworkDetails = onInspectArtworkDetails,
                    onOpenSpeedPitch = onOpenSpeedPitch,
                    onResetSpeedPitch = onResetSpeedPitch,
                    onOpenEqualizer = onOpenEqualizer,
                    onResetEqualizer = onResetEqualizer,
                    onOpenQueue = onOpenQueue,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onCancelSleepTimer = onCancelSleepTimer,
                    onOpenFullLyrics = onOpenFullLyrics,
                    onImportLyrics = onImportLyrics,
                    onEditTags = onEditTags,
                    onShowSongInfo = onShowSongInfo,
                    onMoreClick = onMoreClick,
                    settings = settings,
                    onOpenPlayerBackground = onOpenPlayerBackground,
                    onOpenPlayerEditing = onOpenPlayerEditing,
                    onShareSong = onShareSong,
                    onOpenSoundControl = onOpenSoundControl,
                    onResetSoundControl = onResetSoundControl,
                    onUpdateFullPlayerConfig = onUpdateFullPlayerConfig,
                    playbackVideoAspectRatio = playbackVideoAspectRatio,
                    onAttachVideoSurface = onAttachVideoSurface,
                    onDetachVideoSurface = onDetachVideoSurface,
                    onExpandVideoPlayer = onExpandVideoPlayer,
                    onCopyOrMoveTrack = onCopyOrMoveTrack,
                    isDesktopPane = true,
                    onExpandToFullScreen = onExpandToFullScreen,
                    attachVideoSurfaceWhenDesktopPane = attachVideoSurface,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                DesktopNowPlayingEmptyCard(
                    hasLibrarySongs = hasLibrarySongs,
                    onShuffleAll = onShuffleAll
                )
            }
        }
    }
}

@Composable
private fun DesktopNowPlayingEmptyCard(
    hasLibrarySongs: Boolean,
    onShuffleAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val accent = mikaColors.playerAccent
    val baseDark = if (mikaColors.isDark) Color(0xFF0A0C10) else MaterialTheme.colorScheme.background
    val bgBrush = if (mikaColors.applyGradientToFullPlayer) {
        Brush.verticalGradient(
            colors = listOf(
                lerp(baseDark, mikaColors.gradientStart, if (mikaColors.isDark) 0.52f else 0.20f),
                lerp(baseDark, mikaColors.gradientEnd, if (mikaColors.isDark) 0.30f else 0.12f),
                baseDark
            )
        )
    } else {
        Brush.verticalGradient(listOf(baseDark, baseDark))
    }
    val fgPrimary = if (mikaColors.isDark) Color.White else MaterialTheme.colorScheme.onBackground
    val fgSecondary = if (mikaColors.isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End
                )
            )
            .padding(20.dp)
            .testTag("desktop_now_playing_empty")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.42f)),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MikaIcons.MusicNoteBold,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Nothing Playing",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = fgPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Pick any track from your library to see it here.",
                style = MaterialTheme.typography.bodyMedium,
                color = fgSecondary,
                textAlign = TextAlign.Center
            )
            if (hasLibrarySongs) {
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onShuffleAll,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("desktop_now_playing_shuffle_all")
                ) {
                    Icon(
                        imageVector = MikaIcons.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Shuffle All",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
