package dev.sagor.mika

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.media.toArtworkRequest
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.playback.MikaPlaybackService
import dev.sagor.mika.playback.VideoPlaybackController
import dev.sagor.mika.ui.components.MikaReorderableState
import dev.sagor.mika.ui.screens.FullPlayerScreen
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.buildSettingsSearchCatalog
import dev.sagor.mika.ui.screens.computeZoomMiniMapViewportNormalized
import dev.sagor.mika.ui.screens.fuzzySearchSettings
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.viewmodel.MikaViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class MikaPolishAndVideoFixesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val noOpHaptic = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
    }

    private fun testSong(
        id: Long,
        title: String,
        albumId: Long = 42L,
        mimeType: String = "audio/mpeg",
        filePath: String = "/music/$id.mp3",
        contentUri: String = "content://media/external/audio/media/$id"
    ) = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Shared Album",
        albumId = albumId,
        artistId = 1L,
        durationMs = 150_000L,
        filePath = filePath,
        contentUri = contentUri,
        folderPath = "/music",
        folderName = "music",
        mimeType = mimeType,
        sizeBytes = 4_000_000L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L
    )

    @Test
    fun perTrackArtworkRequestsAreDistinctWhenGroupingOffAndCacheVersionUpgraded() {
        assertTrue(PerTrackArtworkCache.CURRENT_CACHE_VERSION >= 3)
        val songA = testSong(id = 10L, title = "Track A", albumId = 42L)
        val songB = testSong(id = 11L, title = "Track B", albumId = 42L)
        val reqA = songA.toArtworkRequest(groupByAlbum = false)
        val reqB = songB.toArtworkRequest(groupByAlbum = false)
        assertNotEquals(reqA.resolvedKey(), reqB.resolvedKey())
        assertFalse(reqA.groupByAlbum)
        assertFalse(reqB.groupByAlbum)
    }

    @Test
    fun unifiedReorderableStateSwapsItemsAndCommitsFinalOrder() {
        var committedOrder: List<String>? = null
        val state = MikaReorderableState(
            initialItems = listOf("alpha", "beta", "gamma"),
            keySelector = { it },
            haptic = noOpHaptic,
            spacingPx = 8f,
            onCommitOrder = { ordered, _, _ -> committedOrder = ordered }
        )
        assertTrue(state.startDrag("alpha"))
        state.updateDrag(140f)
        state.finishDrag()
        assertEquals(listOf("beta", "alpha", "gamma"), state.items.toList())
        assertEquals(listOf("beta", "alpha", "gamma"), committedOrder)
    }

    @Test
    fun strictSettingsSearchAvoidsWeakSubsequenceMatches() {
        val entries = buildSettingsSearchCatalog()
        val exactHits = fuzzySearchSettings("Remember Last Position", entries)
        assertTrue(exactHits.any { it.id == "remember_last_position" })
        val strictGarbage = fuzzySearchSettings("zzqxj", entries)
        assertTrue(strictGarbage.isEmpty())
        val shortNoise = fuzzySearchSettings("kpa", entries)
        assertFalse(shortNoise.any { it.id == "kill_player_dismiss" })
    }

    @Test
    fun mainPlayerHidesDoubleTapLabelShowsUtilityDockAndRemovesRepeatPresetChipsInLightAndDark() {
        val videoSong = testSong(
            id = -901L,
            title = "Neon Horizon",
            mimeType = "video/mp4",
            filePath = "/movies/neon.mp4",
            contentUri = "content://media/external/video/media/901"
        )
        var themeMode by mutableStateOf(ThemeMode.LIGHT)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = themeMode)) {
                FullPlayerScreen(
                    playbackState = PlaybackUiState(
                        queue = listOf(videoSong),
                        currentIndex = 0,
                        currentSong = videoSong,
                        isPlaying = false
                    ),
                    isFavorite = false,
                    progressFlow = MutableStateFlow(PlaybackProgressState(0L, 180_000L)),
                    lyrics = null,
                    artworkAccentPair = null,
                    sleepTimerState = SleepTimerState(),
                    skipIntervalSec = 10,
                    onMinimize = {},
                    onDragExpansionDelta = {},
                    onDragExpansionEnd = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onExpandVideoPlayer = {},
                    onToggleFavorite = {},
                    onOpenSpeedPitch = {},
                    onOpenEqualizer = {},
                    onOpenQueue = {},
                    onOpenSleepTimer = {},
                    onOpenFullLyrics = {},
                    onImportLyrics = {},
                    onEditTags = {},
                    onShowSongInfo = {},
                    onMoreClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("full_player_expand_video_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("Double-tap", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_bottom_utility_dock").assertIsDisplayed()

        themeMode = ThemeMode.DARK
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("full_player_bottom_utility_dock").assertIsDisplayed()

        composeTestRule.onNodeWithTag("full_player_play_mode").performTouchInput { longClick() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("repeat_popup_menu").assertIsDisplayed()
        composeTestRule.onNodeWithText("3×").assertDoesNotExist()
        composeTestRule.onNodeWithText("5×").assertDoesNotExist()
        composeTestRule.onNodeWithText("10×").assertDoesNotExist()
    }

    @Test
    fun expandLibraryVideoPreservesPausedStateFromMainPlayer() {
        val app = ApplicationProvider.getApplicationContext<MikaApplication>()
        Shadows.shadowOf(app).declareComponentUnbindable(
            ComponentName(app, MikaPlaybackService::class.java)
        )
        val vm = MikaViewModel(app)
        val videoSong = testSong(
            id = -77L,
            title = "Paused Clip",
            mimeType = "video/mp4",
            filePath = "/movies/paused.mp4",
            contentUri = "content://media/external/video/media/77"
        )
        assertFalse(vm.playbackState.value.isPlaying)
        vm.expandLibraryVideoToFullVideo(videoSong)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(vm.videoState.value.isFullScreenOpen)
        assertFalse(vm.videoState.value.isPlaying)
        vm.videoPlaybackController.release()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun landscapeOrientationStaysLockedWhenSwitchingVideoWithUnmeasuredDimensionsAndResetsOnExit() {
        val centeredViewport = computeZoomMiniMapViewportNormalized(
            scale = 2f,
            offsetX = 0f,
            offsetY = 0f,
            containerWidth = 1000f,
            containerHeight = 500f,
            contentWidth = 1000f,
            contentHeight = 500f
        )
        assertEquals(0.5f, centeredViewport.widthFrac, 0.01f)
        assertEquals(0.5f, centeredViewport.heightFrac, 0.01f)
        assertEquals(0.25f, centeredViewport.leftFrac, 0.01f)
        assertEquals(0.25f, centeredViewport.topFrac, 0.01f)

        val pannedLeftViewport = computeZoomMiniMapViewportNormalized(
            scale = 2f,
            offsetX = 500f,
            offsetY = 0f,
            containerWidth = 1000f,
            containerHeight = 500f,
            contentWidth = 1000f,
            contentHeight = 500f
        )
        assertTrue(pannedLeftViewport.leftFrac < centeredViewport.leftFrac)
        assertTrue(pannedLeftViewport.leftFrac >= 0f)

        val v1 = VideoItem("v1", "content://video/1", "First", 60_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        val v2 = VideoItem("v2", "content://video/2", "Second", 60_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 2L)
        var currentVideo by mutableStateOf(v1)
        var measured by mutableStateOf(true)
        var aspectRatio by mutableFloatStateOf(16f / 9f)
        var fullScreenOpen by mutableStateOf(true)
        var hostedActivity: Activity? = null

        composeTestRule.setContent {
            hostedActivity = LocalContext.current as? Activity
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = currentVideo,
                        queue = listOf(v1, v2),
                        currentIndex = if (currentVideo.id == "v1") 0 else 1,
                        isPlaying = true,
                        isFullScreenOpen = fullScreenOpen,
                        repeatMode = RepeatMode.ONE
                    ),
                    videoAspectRatio = aspectRatio,
                    hasMeasuredVideoAspectRatio = measured,
                    orientationMode = VideoOrientationMode.VIDEO,
                    autoRotateEnabled = true,
                    onMinimize = { fullScreenOpen = false },
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = {
                        measured = false
                        currentVideo = v2
                    },
                    onSkipPrevious = {},
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, hostedActivity?.requestedOrientation)

        // Switching to next video while new video dimensions are unmeasured (width/height = 0) must keep landscape lock
        composeTestRule.onNodeWithTag("video_full_next").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("v2", currentVideo.id)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, hostedActivity?.requestedOrientation)

        // Tapping Rotate button toggles orientation cleanly and does not break playback
        composeTestRule.onNodeWithTag("video_dock_rotate_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, hostedActivity?.requestedOrientation)

        // Exiting video player resets requestedOrientation to UNSPECIFIED
        composeTestRule.onNodeWithTag("video_minimize_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertFalse(fullScreenOpen)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, hostedActivity?.requestedOrientation)
    }

    @Test
    fun videoControllerSkipNextWorksDuringRepeatModeOne() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = VideoPlaybackController(context)
        val v1 = VideoItem("v1", "content://video/1", "First", 60_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        val v2 = VideoItem("v2", "content://video/2", "Second", 60_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 2L)
        controller.playVideo(v1, queue = listOf(v1, v2), openFullScreen = true, startPositionMs = 0L, autoPlay = false)
        controller.setRepeatMode(RepeatMode.ONE)
        assertEquals(RepeatMode.ONE, controller.state.value.repeatMode)
        controller.skipNext()
        assertEquals("v2", controller.state.value.currentVideo?.id)
        controller.release()
    }
}
