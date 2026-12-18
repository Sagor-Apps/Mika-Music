package dev.sagor.mika

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.DESKTOP_LEFT_PANE_WEIGHT
import dev.sagor.mika.ui.components.DESKTOP_RIGHT_PANE_WEIGHT
import dev.sagor.mika.ui.components.DesktopNowPlayingPane
import dev.sagor.mika.ui.components.MikaDesktopNavigationRail
import dev.sagor.mika.ui.components.isDesktopModeActive
import dev.sagor.mika.ui.components.resolveEffectiveWidthSizeClass
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1200dp-h800dp")
class DesktopModeAdaptiveRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSong(id: Long = 101L, title: String = "Starlight Resonance"): Song = Song(
        id = id,
        title = title,
        artist = "Mika Ensemble",
        album = "Horizon Sessions",
        albumId = 10L,
        artistId = 20L,
        durationMs = 210_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/$title.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 5_000_000L,
        dateAddedSec = 1_700_000L,
        dateModifiedSec = 1_700_000L
    )

    @Test
    fun widthSizeClassClassificationAndPipRulesMatchWindowWidthThresholds() {
        assertEquals(WindowWidthSizeClass.Compact, resolveEffectiveWidthSizeClass(null, 360.dp))
        assertEquals(WindowWidthSizeClass.Compact, resolveEffectiveWidthSizeClass(null, 599.dp))
        assertEquals(WindowWidthSizeClass.Medium, resolveEffectiveWidthSizeClass(null, 600.dp))
        assertEquals(WindowWidthSizeClass.Medium, resolveEffectiveWidthSizeClass(null, 839.dp))
        assertEquals(WindowWidthSizeClass.Expanded, resolveEffectiveWidthSizeClass(null, 840.dp))
        assertEquals(WindowWidthSizeClass.Expanded, resolveEffectiveWidthSizeClass(null, 1280.dp))

        // Explicit class overrides width fallback
        assertEquals(
            WindowWidthSizeClass.Medium,
            resolveEffectiveWidthSizeClass(WindowWidthSizeClass.Medium, 390.dp)
        )

        assertFalse(isDesktopModeActive(WindowWidthSizeClass.Compact, isInPipMode = false))
        assertTrue(isDesktopModeActive(WindowWidthSizeClass.Medium, isInPipMode = false))
        assertTrue(isDesktopModeActive(WindowWidthSizeClass.Expanded, isInPipMode = false))

        // System PiP disables Desktop split layout regardless of WindowSizeClass
        assertFalse(isDesktopModeActive(WindowWidthSizeClass.Medium, isInPipMode = true))
        assertFalse(isDesktopModeActive(WindowWidthSizeClass.Expanded, isInPipMode = true))
    }

    @Test
    fun desktopNavigationRailShowsVisibleDestinationsHandlesClicksAndLongPressOnShortLandscape() {
        var selectedDest by mutableStateOf(BottomNavDest.HOME)
        var customizerOpened = false
        val settings = AppSettings(
            bottomNavOrder = listOf(
                BottomNavDest.YOUTUBE,
                BottomNavDest.HOME,
                BottomNavDest.FOLDERS,
                BottomNavDest.LIBRARY,
                BottomNavDest.PLAYLISTS,
                BottomNavDest.VIDEOS
            ),
            hiddenBottomNavItems = setOf(BottomNavDest.YOUTUBE)
        )

        composeTestRule.setContent {
            MikaTheme(settings = settings) {
                Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                    MikaDesktopNavigationRail(
                        settings = settings,
                        widthSizeClass = WindowWidthSizeClass.Medium,
                        selectedTab = MainTab.SONGS,
                        isOnHomeRoute = selectedDest == BottomNavDest.HOME,
                        isOnFoldersRoute = selectedDest == BottomNavDest.FOLDERS,
                        isOnLibraryRoute = selectedDest == BottomNavDest.LIBRARY,
                        isOnPlaylistsRoute = selectedDest == BottomNavDest.PLAYLISTS,
                        isOnVideosRoute = selectedDest == BottomNavDest.VIDEOS,
                        isOnYouTubeRoute = selectedDest == BottomNavDest.YOUTUBE,
                        onSelectDest = { selectedDest = it },
                        onSelectLibraryTab = {},
                        onOpenCustomizer = { customizerOpened = true }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_rail_youtube").assertDoesNotExist()
        composeTestRule.onNodeWithTag("desktop_rail_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_rail_folders").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(BottomNavDest.FOLDERS, selectedDest)

        composeTestRule.onNodeWithTag("desktop_rail_playlists").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(BottomNavDest.PLAYLISTS, selectedDest)

        composeTestRule.onNodeWithTag("desktop_rail_library").performTouchInput { longClick() }
        composeTestRule.waitForIdle()
        assertTrue(customizerOpened)
    }

    @Test
    fun desktopNavigationRailSupportsLibraryTabsMode() {
        var activeTab by mutableStateOf(MainTab.SONGS)
        val settings = AppSettings(
            bottomNavMode = BottomNavMode.LIBRARY_TABS,
            enabledTabs = listOf(MainTab.SONGS, MainTab.ALBUMS, MainTab.ARTISTS)
        )

        composeTestRule.setContent {
            MikaTheme(settings = settings) {
                Box(modifier = Modifier.size(width = 900.dp, height = 600.dp)) {
                    MikaDesktopNavigationRail(
                        settings = settings,
                        widthSizeClass = WindowWidthSizeClass.Expanded,
                        selectedTab = activeTab,
                        isOnHomeRoute = false,
                        isOnFoldersRoute = false,
                        isOnLibraryRoute = true,
                        isOnPlaylistsRoute = false,
                        isOnVideosRoute = false,
                        isOnYouTubeRoute = false,
                        onSelectDest = {},
                        onSelectLibraryTab = { activeTab = it },
                        onOpenCustomizer = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_rail_tab_songs").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_rail_tab_albums").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(MainTab.ALBUMS, activeTab)
    }

    @Test
    fun desktopNowPlayingPaneShowsEmptyStateAndShuffleAllWhenIdle() {
        var shuffleClicked = false
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    DesktopNowPlayingPane(
                        playbackState = PlaybackUiState(currentSong = null),
                        isFavorite = false,
                        isEqualizerEnabled = false,
                        progressFlow = MutableStateFlow(PlaybackProgressState()),
                        lyrics = null,
                        artworkAccentPair = null,
                        sleepTimerState = SleepTimerState(),
                        skipIntervalSec = 10,
                        trackWaveform = FloatArray(0),
                        settings = AppSettings(),
                        hasLibrarySongs = true,
                        attachVideoSurface = true,
                        onShuffleAll = { shuffleClicked = true },
                        onExpandToFullScreen = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeekTo = {},
                        onSeekRelative = {},
                        onSeekRelativeHoldTick = {},
                        onFlushSeekPosition = {},
                        onCyclePlayMode = { PlayMode.REPEAT_ALL_QUEUE },
                        onSetRepeatStopOnLastTrack = {},
                        onSetRepeatCurrentTrack = {},
                        onSetRepeatForMoreTimes = {},
                        onSetRepeatAllQueue = {},
                        onBeginHoldFastForward = {},
                        onEndHoldFastForward = {},
                        onBeginHoldRewind = {},
                        onStepHoldRewind = {},
                        onEndHoldRewind = {},
                        onToggleFavorite = {},
                        onRateAndMood = {},
                        onSaveArtwork = {},
                        onInspectArtworkDetails = { null },
                        onOpenSpeedPitch = {},
                        onResetSpeedPitch = {},
                        onOpenEqualizer = {},
                        onResetEqualizer = {},
                        onOpenQueue = {},
                        onOpenSleepTimer = {},
                        onCancelSleepTimer = {},
                        onOpenFullLyrics = {},
                        onImportLyrics = {},
                        onEditTags = {},
                        onShowSongInfo = {},
                        onMoreClick = {},
                        onOpenPlayerBackground = {},
                        onShareSong = {},
                        onOpenSoundControl = {},
                        onUpdateFullPlayerConfig = {},
                        playbackVideoAspectRatio = 16f / 9f,
                        onAttachVideoSurface = {},
                        onDetachVideoSurface = {},
                        onExpandVideoPlayer = {},
                        onCopyOrMoveTrack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_now_playing_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_now_playing_empty").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nothing Playing").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_now_playing_shuffle_all").assertIsDisplayed().performClick()
        assertTrue(shuffleClicked)
    }

    @Test
    fun desktopNowPlayingPaneRendersMikaFullPlayerReplicaAndHandlesControlsOnTightMediumLandscape() {
        val song = sampleSong()
        var isPlaying by mutableStateOf(false)
        var isFavorite by mutableStateOf(false)
        var expandedClicked = false
        var soundControlClicked = false
        var nextClicked = false
        var prevClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                // Tight Medium landscape pane equivalent (~38% of 564dp = 214dp wide, 360dp tall)
                Box(modifier = Modifier.size(width = 214.dp, height = 360.dp)) {
                    DesktopNowPlayingPane(
                        playbackState = PlaybackUiState(
                            currentSong = song,
                            queue = listOf(song),
                            currentIndex = 0,
                            isPlaying = isPlaying
                        ),
                        isFavorite = isFavorite,
                        isEqualizerEnabled = false,
                        progressFlow = MutableStateFlow(
                            PlaybackProgressState(positionMs = 65_000L, durationMs = 210_000L)
                        ),
                        lyrics = null,
                        artworkAccentPair = null,
                        sleepTimerState = SleepTimerState(),
                        skipIntervalSec = 10,
                        trackWaveform = FloatArray(0),
                        settings = AppSettings(),
                        hasLibrarySongs = true,
                        attachVideoSurface = true,
                        onShuffleAll = {},
                        onExpandToFullScreen = { expandedClicked = true },
                        onTogglePlayPause = { isPlaying = !isPlaying },
                        onSkipNext = { nextClicked = true },
                        onSkipPrevious = { prevClicked = true },
                        onSeekTo = {},
                        onSeekRelative = {},
                        onSeekRelativeHoldTick = {},
                        onFlushSeekPosition = {},
                        onCyclePlayMode = { PlayMode.REPEAT_ALL_QUEUE },
                        onSetRepeatStopOnLastTrack = {},
                        onSetRepeatCurrentTrack = {},
                        onSetRepeatForMoreTimes = {},
                        onSetRepeatAllQueue = {},
                        onBeginHoldFastForward = {},
                        onEndHoldFastForward = {},
                        onBeginHoldRewind = {},
                        onStepHoldRewind = {},
                        onEndHoldRewind = {},
                        onToggleFavorite = { isFavorite = !isFavorite },
                        onRateAndMood = {},
                        onSaveArtwork = {},
                        onInspectArtworkDetails = { null },
                        onOpenSpeedPitch = {},
                        onResetSpeedPitch = {},
                        onOpenEqualizer = {},
                        onResetEqualizer = {},
                        onOpenQueue = {},
                        onOpenSleepTimer = {},
                        onCancelSleepTimer = {},
                        onOpenFullLyrics = {},
                        onImportLyrics = {},
                        onEditTags = {},
                        onShowSongInfo = {},
                        onMoreClick = {},
                        onOpenPlayerBackground = {},
                        onShareSong = {},
                        onOpenSoundControl = { soundControlClicked = true },
                        onUpdateFullPlayerConfig = {},
                        playbackVideoAspectRatio = 16f / 9f,
                        onAttachVideoSurface = {},
                        onDetachVideoSurface = {},
                        onExpandVideoPlayer = {},
                        onCopyOrMoveTrack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_now_playing_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_player_expand").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithText("Starlight Resonance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_quick_actions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_slider").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_transport_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_next").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("full_player_prev").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("full_player_favorite").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("full_player_sound_control").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("desktop_player_expand").performClick()

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("full_player_play_pause").assertIsDisplayed().performClick()
        composeTestRule.mainClock.advanceTimeBy(100)
        assertTrue(isPlaying)
        composeTestRule.onNodeWithTag("full_player_play_pause").performClick()
        composeTestRule.mainClock.advanceTimeBy(100)
        assertFalse(isPlaying)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertTrue(isFavorite)
        assertTrue(nextClicked)
        assertTrue(prevClicked)
        assertTrue(soundControlClicked)
        assertTrue(expandedClicked)
    }

    @Test
    fun desktopNowPlayingPaneShowsDurationSkipTimestampsOnTabletPane() {
        val song = sampleSong(id = 202L, title = "Tablet Symphony")
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                Box(modifier = Modifier.size(width = 360.dp, height = 700.dp)) {
                    DesktopNowPlayingPane(
                        playbackState = PlaybackUiState(
                            currentSong = song,
                            queue = listOf(song),
                            currentIndex = 0,
                            isPlaying = false
                        ),
                        isFavorite = false,
                        isEqualizerEnabled = false,
                        progressFlow = MutableStateFlow(
                            PlaybackProgressState(positionMs = 65_000L, durationMs = 210_000L)
                        ),
                        lyrics = null,
                        artworkAccentPair = null,
                        sleepTimerState = SleepTimerState(),
                        skipIntervalSec = 10,
                        trackWaveform = FloatArray(0),
                        settings = AppSettings(),
                        hasLibrarySongs = true,
                        attachVideoSurface = true,
                        onShuffleAll = {},
                        onExpandToFullScreen = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeekTo = {},
                        onSeekRelative = {},
                        onSeekRelativeHoldTick = {},
                        onFlushSeekPosition = {},
                        onCyclePlayMode = { PlayMode.REPEAT_ALL_QUEUE },
                        onSetRepeatStopOnLastTrack = {},
                        onSetRepeatCurrentTrack = {},
                        onSetRepeatForMoreTimes = {},
                        onSetRepeatAllQueue = {},
                        onBeginHoldFastForward = {},
                        onEndHoldFastForward = {},
                        onBeginHoldRewind = {},
                        onStepHoldRewind = {},
                        onEndHoldRewind = {},
                        onToggleFavorite = {},
                        onRateAndMood = {},
                        onSaveArtwork = {},
                        onInspectArtworkDetails = { null },
                        onOpenSpeedPitch = {},
                        onResetSpeedPitch = {},
                        onOpenEqualizer = {},
                        onResetEqualizer = {},
                        onOpenQueue = {},
                        onOpenSleepTimer = {},
                        onCancelSleepTimer = {},
                        onOpenFullLyrics = {},
                        onImportLyrics = {},
                        onEditTags = {},
                        onShowSongInfo = {},
                        onMoreClick = {},
                        onOpenPlayerBackground = {},
                        onShareSong = {},
                        onOpenSoundControl = {},
                        onUpdateFullPlayerConfig = {},
                        playbackVideoAspectRatio = 16f / 9f,
                        onAttachVideoSurface = {},
                        onDetachVideoSurface = {},
                        onExpandVideoPlayer = {},
                        onCopyOrMoveTrack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_now_playing_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithText("1:05").assertIsDisplayed()
        composeTestRule.onNodeWithText("3:30").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_visualizer_pill").assertIsDisplayed()
    }

    @Test
    fun adaptiveLayoutSwitchesBetweenCompactAndDesktopPreservingNavigationAndPlaybackState() {
        var containerWidthDp by mutableStateOf(390.dp)
        var containerHeightDp by mutableStateOf(800.dp)
        var selectedDest by mutableStateOf(BottomNavDest.LIBRARY)
        val song = sampleSong(id = 77L, title = "Adaptive Continuity")
        var isPlaying by mutableStateOf(false)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                BoxWithConstraints(
                    modifier = Modifier.size(width = containerWidthDp, height = containerHeightDp)
                ) {
                    val widthClass = resolveEffectiveWidthSizeClass(null, maxWidth)
                    val isDesktop = isDesktopModeActive(widthClass, isInPipMode = false)
                    val rememberedCounter = remember { mutableIntStateOf(42) }

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isDesktop) {
                            MikaDesktopNavigationRail(
                                settings = AppSettings(),
                                widthSizeClass = widthClass,
                                selectedTab = MainTab.SONGS,
                                isOnHomeRoute = selectedDest == BottomNavDest.HOME,
                                isOnFoldersRoute = selectedDest == BottomNavDest.FOLDERS,
                                isOnLibraryRoute = selectedDest == BottomNavDest.LIBRARY,
                                isOnPlaylistsRoute = selectedDest == BottomNavDest.PLAYLISTS,
                                isOnVideosRoute = selectedDest == BottomNavDest.VIDEOS,
                                isOnYouTubeRoute = selectedDest == BottomNavDest.YOUTUBE,
                                onSelectDest = { selectedDest = it },
                                onSelectLibraryTab = {},
                                onOpenCustomizer = {}
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(if (isDesktop) DESKTOP_LEFT_PANE_WEIGHT else 1f)
                                .fillMaxHeight()
                                .testTag(if (isDesktop) "desktop_content_pane" else "compact_content_pane")
                        ) {
                            Text(
                                text = "Dest:${selectedDest.name}:Counter:${rememberedCounter.intValue}",
                                modifier = Modifier.testTag("persistent_content_state")
                            )
                        }
                        if (isDesktop) {
                            DesktopNowPlayingPane(
                                playbackState = PlaybackUiState(
                                    currentSong = song,
                                    queue = listOf(song),
                                    currentIndex = 0,
                                    isPlaying = isPlaying
                                ),
                                isFavorite = false,
                                isEqualizerEnabled = false,
                                progressFlow = MutableStateFlow(PlaybackProgressState(12_000L, 180_000L)),
                                lyrics = null,
                                artworkAccentPair = null,
                                sleepTimerState = SleepTimerState(),
                                skipIntervalSec = 10,
                                trackWaveform = FloatArray(0),
                                settings = AppSettings(),
                                hasLibrarySongs = true,
                                attachVideoSurface = true,
                                onShuffleAll = {},
                                onExpandToFullScreen = {},
                                onTogglePlayPause = { isPlaying = !isPlaying },
                                onSkipNext = {},
                                onSkipPrevious = {},
                                onSeekTo = {},
                                onSeekRelative = {},
                                onSeekRelativeHoldTick = {},
                                onFlushSeekPosition = {},
                                onCyclePlayMode = { PlayMode.REPEAT_ALL_QUEUE },
                                onSetRepeatStopOnLastTrack = {},
                                onSetRepeatCurrentTrack = {},
                                onSetRepeatForMoreTimes = {},
                                onSetRepeatAllQueue = {},
                                onBeginHoldFastForward = {},
                                onEndHoldFastForward = {},
                                onBeginHoldRewind = {},
                                onStepHoldRewind = {},
                                onEndHoldRewind = {},
                                onToggleFavorite = {},
                                onRateAndMood = {},
                                onSaveArtwork = {},
                                onInspectArtworkDetails = { null },
                                onOpenSpeedPitch = {},
                                onResetSpeedPitch = {},
                                onOpenEqualizer = {},
                                onResetEqualizer = {},
                                onOpenQueue = {},
                                onOpenSleepTimer = {},
                                onCancelSleepTimer = {},
                                onOpenFullLyrics = {},
                                onImportLyrics = {},
                                onEditTags = {},
                                onShowSongInfo = {},
                                onMoreClick = {},
                                onOpenPlayerBackground = {},
                                onShareSong = {},
                                onOpenSoundControl = {},
                                onUpdateFullPlayerConfig = {},
                                playbackVideoAspectRatio = 16f / 9f,
                                onAttachVideoSurface = {},
                                onDetachVideoSurface = {},
                                onExpandVideoPlayer = {},
                                onCopyOrMoveTrack = {},
                                modifier = Modifier
                                    .weight(DESKTOP_RIGHT_PANE_WEIGHT)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }

        // 1. Compact portrait (< 600dp)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("compact_content_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_navigation_rail").assertDoesNotExist()
        composeTestRule.onNodeWithTag("desktop_now_playing_pane").assertDoesNotExist()
        composeTestRule.onNodeWithText("Dest:LIBRARY:Counter:42").assertIsDisplayed()

        // 2. Unfold / rotate to Medium (640 x 400) -> Desktop Mode activates, state preserved
        containerWidthDp = 640.dp
        containerHeightDp = 400.dp
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_content_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_now_playing_pane").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dest:LIBRARY:Counter:42").assertIsDisplayed()

        // Switch route via rail and toggle playback on docked player
        composeTestRule.onNodeWithTag("desktop_rail_folders").performClick()
        composeTestRule.waitForIdle()
        assertEquals(BottomNavDest.FOLDERS, selectedDest)

        // Control infinite playback animation clock explicitly after toggling play -> true
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("full_player_play_pause").performClick()
        composeTestRule.mainClock.advanceTimeBy(100)
        assertTrue(isPlaying)
        // Pause again before re-enabling autoAdvance so waitForIdle settles
        composeTestRule.onNodeWithTag("full_player_play_pause").performClick()
        composeTestRule.mainClock.advanceTimeBy(100)
        assertFalse(isPlaying)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        // 3. Resize to Expanded tablet (1100 x 720) -> Desktop Mode remains active cleanly
        containerWidthDp = 1100.dp
        containerHeightDp = 720.dp
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("desktop_navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_now_playing_pane").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dest:FOLDERS:Counter:42").assertIsDisplayed()

        // 4. Fold / rotate back to Compact (390 x 800) -> Compact returns, state still preserved
        containerWidthDp = 390.dp
        containerHeightDp = 800.dp
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("compact_content_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("desktop_navigation_rail").assertDoesNotExist()
        composeTestRule.onNodeWithTag("desktop_now_playing_pane").assertDoesNotExist()
        composeTestRule.onNodeWithText("Dest:FOLDERS:Counter:42").assertIsDisplayed()
    }
}
