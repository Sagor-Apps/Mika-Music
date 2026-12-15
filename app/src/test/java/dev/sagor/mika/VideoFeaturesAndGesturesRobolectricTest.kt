package dev.sagor.mika

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.backup.BackupSettingsDto
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.VideosScreen
import dev.sagor.mika.ui.screens.settings.sections.PlaybackAudioAndQueueExtras
import dev.sagor.mika.ui.screens.buildSettingsSearchCatalog
import dev.sagor.mika.ui.screens.fuzzySearchSettings
import dev.sagor.mika.ui.screens.resolveTargetVideoOrientation
import dev.sagor.mika.ui.screens.settings.sections.settingsVideoCategoryItems
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoFeaturesAndGesturesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun settingsDataStoreAndBackupRoundTripAllVideoAndPlaybackFlags() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)

        try {
            dataStore.updateAutoPlayOnNextPrevious(false)
            dataStore.updateVideoDoubleTapToSeek(false)
            dataStore.updateVideoLongPress2xSpeed(false)
            dataStore.updateVideoDoubleTapToPause(false)
            dataStore.updateVideoHorizontalSwipeSeek(false)
            dataStore.updateVideoRightSwipeVolume(false)
            dataStore.updateVideoLeftSwipeBrightness(false)
            dataStore.updateAutoPlayNextVideo(false)
            dataStore.updateEnablePipOnMinimize(false)
            dataStore.updateVideoOrientationMode(VideoOrientationMode.LANDSCAPE)

            val saved = dataStore.settingsFlow.first()
            assertFalse(saved.autoPlayOnNextPrevious)
            assertFalse(saved.videoDoubleTapToSeek)
            assertFalse(saved.videoLongPress2xSpeed)
            assertFalse(saved.videoDoubleTapToPause)
            assertFalse(saved.videoHorizontalSwipeSeek)
            assertFalse(saved.videoRightSwipeVolume)
            assertFalse(saved.videoLeftSwipeBrightness)
            assertFalse(saved.autoPlayNextVideo)
            assertFalse(saved.enablePipOnMinimize)
            assertEquals(VideoOrientationMode.LANDSCAPE, saved.videoOrientationMode)

            val dto = BackupSettingsDto(
                autoPlayOnNextPrevious = saved.autoPlayOnNextPrevious,
                videoDoubleTapToSeek = saved.videoDoubleTapToSeek,
                videoLongPress2xSpeed = saved.videoLongPress2xSpeed,
                videoDoubleTapToPause = saved.videoDoubleTapToPause,
                videoHorizontalSwipeSeek = saved.videoHorizontalSwipeSeek,
                videoRightSwipeVolume = saved.videoRightSwipeVolume,
                videoLeftSwipeBrightness = saved.videoLeftSwipeBrightness,
                autoPlayNextVideo = saved.autoPlayNextVideo,
                enablePipOnMinimize = saved.enablePipOnMinimize,
                videoOrientationMode = saved.videoOrientationMode.name
            )
            val encoded = Json.encodeToString(dto)
            val decoded = Json.decodeFromString<BackupSettingsDto>(encoded)
            assertFalse(decoded.autoPlayOnNextPrevious)
            assertFalse(decoded.videoDoubleTapToSeek)
            assertFalse(decoded.videoLongPress2xSpeed)
            assertFalse(decoded.videoDoubleTapToPause)
            assertFalse(decoded.videoHorizontalSwipeSeek)
            assertFalse(decoded.videoRightSwipeVolume)
            assertFalse(decoded.videoLeftSwipeBrightness)
            assertFalse(decoded.autoPlayNextVideo)
            assertFalse(decoded.enablePipOnMinimize)
            assertEquals(VideoOrientationMode.LANDSCAPE.name, decoded.videoOrientationMode)
        } finally {
            dataStore.restoreSettings(AppSettings())
        }
    }

    @Test
    fun resolveTargetVideoOrientationHonorsAllModesAndOverrides() {
        // Explicit Landscape / Portrait / System modes
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolveTargetVideoOrientation(
                isFullScreenOpen = true,
                isInPipMode = false,
                manualLandscapeOverride = null,
                orientationMode = VideoOrientationMode.LANDSCAPE,
                autoRotateEnabled = false,
                hasMeasuredVideoAspectRatio = true,
                videoAspectRatio = 9f / 16f
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
            resolveTargetVideoOrientation(
                isFullScreenOpen = true,
                isInPipMode = false,
                manualLandscapeOverride = null,
                orientationMode = VideoOrientationMode.PORTRAIT,
                autoRotateEnabled = true,
                hasMeasuredVideoAspectRatio = true,
                videoAspectRatio = 16f / 9f
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolveTargetVideoOrientation(
                isFullScreenOpen = true,
                isInPipMode = false,
                manualLandscapeOverride = null,
                orientationMode = VideoOrientationMode.SYSTEM,
                autoRotateEnabled = true,
                hasMeasuredVideoAspectRatio = true,
                videoAspectRatio = 16f / 9f
            )
        )
        // Video mode adapts to measured ratio when auto-rotate is enabled
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolveTargetVideoOrientation(
                isFullScreenOpen = true,
                isInPipMode = false,
                manualLandscapeOverride = null,
                orientationMode = VideoOrientationMode.VIDEO,
                autoRotateEnabled = true,
                hasMeasuredVideoAspectRatio = true,
                videoAspectRatio = 16f / 9f
            )
        )
        // PiP or closed resets to UNSPECIFIED
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolveTargetVideoOrientation(
                isFullScreenOpen = true,
                isInPipMode = true,
                manualLandscapeOverride = true,
                orientationMode = VideoOrientationMode.LANDSCAPE,
                autoRotateEnabled = true,
                hasMeasuredVideoAspectRatio = true,
                videoAspectRatio = 16f / 9f
            )
        )
    }

    @Test
    fun videoSettingsUiRendersAndTogglesGesturesPlaybackPipAndOrientation() {
        var autoPlayNextToggled: Boolean? = null
        var doubleTapSeekToggled: Boolean? = null
        var skipDurationSelected: Int? = null
        var longPress2xToggled: Boolean? = null
        var doubleTapPauseToggled: Boolean? = null
        var horizSeekToggled: Boolean? = null
        var rightVolumeToggled: Boolean? = null
        var leftBrightnessToggled: Boolean? = null
        var pipMinimizeToggled: Boolean? = null
        var orientationSelected: VideoOrientationMode? = null

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                LazyColumn(modifier = Modifier.testTag("video_settings_list")) {
                    settingsVideoCategoryItems(
                        settings = AppSettings(),
                        accent = Color(0xFF6366F1),
                        activeHighlightKey = null,
                        videoCount = 5,
                        onSetAutoScanVideo = {},
                        onSetIncludeVideosInLibrary = {},
                        onSetVideoGridView = {},
                        onSetRememberVideoPosition = {},
                        onSetAutoRotateVideo = {},
                        onSetDefaultVideoSpeed = {},
                        onSetVideoSeekStepSec = { skipDurationSelected = it },
                        onRescanVideos = {},
                        onSetAutoPlayNextVideo = { autoPlayNextToggled = it },
                        onSetVideoDoubleTapToSeek = { doubleTapSeekToggled = it },
                        onSetVideoLongPress2xSpeed = { longPress2xToggled = it },
                        onSetVideoDoubleTapToPause = { doubleTapPauseToggled = it },
                        onSetVideoHorizontalSwipeSeek = { horizSeekToggled = it },
                        onSetVideoRightSwipeVolume = { rightVolumeToggled = it },
                        onSetVideoLeftSwipeBrightness = { leftBrightnessToggled = it },
                        onSetEnablePipOnMinimize = { pipMinimizeToggled = it },
                        onSetVideoOrientationMode = { orientationSelected = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("auto_play_next_video_switch"))
        composeTestRule.onNodeWithTag("auto_play_next_video_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_double_tap_seek_switch"))
        composeTestRule.onNodeWithTag("video_double_tap_seek_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_skip_duration_dropdown"))
        composeTestRule.onNodeWithTag("video_skip_duration_dropdown").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_skip_duration_option_15").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_long_press_2x_switch"))
        composeTestRule.onNodeWithTag("video_long_press_2x_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_double_tap_pause_switch"))
        composeTestRule.onNodeWithTag("video_double_tap_pause_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_horizontal_swipe_seek_switch"))
        composeTestRule.onNodeWithTag("video_horizontal_swipe_seek_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_right_swipe_volume_switch"))
        composeTestRule.onNodeWithTag("video_right_swipe_volume_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_left_swipe_brightness_switch"))
        composeTestRule.onNodeWithTag("video_left_swipe_brightness_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_pip_on_minimize_switch"))
        composeTestRule.onNodeWithTag("video_pip_on_minimize_switch").assertIsDisplayed().performClick()

        composeTestRule.onNodeWithTag("video_settings_list")
            .performScrollToNode(hasTestTag("video_orientation_mode_dropdown"))
        composeTestRule.onNodeWithTag("video_orientation_mode_dropdown").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_orientation_mode_portrait").assertIsDisplayed().performClick()

        assertEquals(false, autoPlayNextToggled)
        assertEquals(false, doubleTapSeekToggled)
        assertEquals(15, skipDurationSelected)
        assertEquals(false, longPress2xToggled)
        assertEquals(false, doubleTapPauseToggled)
        assertEquals(false, horizSeekToggled)
        assertEquals(false, rightVolumeToggled)
        assertEquals(false, leftBrightnessToggled)
        assertEquals(false, pipMinimizeToggled)
        assertEquals(VideoOrientationMode.PORTRAIT, orientationSelected)
    }

    @Test
    fun playbackExtrasShowsAndTogglesAutoPlayOnNextPrevious() {
        var autoPlayToggle: Boolean? = null

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    PlaybackAudioAndQueueExtras(
                        settings = AppSettings(),
                        onToggleSkipSilence = {},
                        onToggleGapless = {},
                        onToggleCrossfadeEnabled = {},
                        onCrossfadeDurationMs = {},
                        onCrossfadeTriggerSec = {},
                        onCrossfadeStyle = {},
                        onTogglePlayPauseFade = {},
                        onPlayFadeDurationMs = {},
                        onPauseFadeDurationMs = {},
                        onToggleJumpToFirst = {},
                        onTogglePreviousReplays = {},
                        onSkipIntervalSec = {},
                        onRestoreMinDurationMin = {},
                        onToggleAutoPlayOnNextPrevious = { autoPlayToggle = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Auto Play on Next/Previous").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auto_play_on_next_previous_switch").performScrollTo().performClick()
        assertEquals(false, autoPlayToggle)
    }

    @Test
    fun fullVideoPlayerDisabledGesturesIgnoreDoubleTapLongPressAndHorizontalSwipe() {
        val v1 = VideoItem("v1", "content://video/1", "Clip", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        var togglePauseCalls = 0
        var relativeSeekCalls = 0
        var seekToCalls = 0
        var setSpeedCalls = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = v1,
                        queue = listOf(v1),
                        currentIndex = 0,
                        isPlaying = true,
                        isFullScreenOpen = true,
                        playbackSpeed = 1.0f
                    ),
                    videoAspectRatio = 16f / 9f,
                    doubleTapToSeekEnabled = false,
                    longPress2xSpeedEnabled = false,
                    doubleTapToPauseEnabled = false,
                    horizontalSwipeSeekEnabled = false,
                    rightSwipeVolumeEnabled = false,
                    leftSwipeBrightnessEnabled = false,
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = { togglePauseCalls++ },
                    onSeekTo = { seekToCalls++ },
                    onSeekRelative = { relativeSeekCalls++ },
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSetSpeed = { setSpeedCalls++ },
                    onCycleResizeMode = {},
                    onToggleLock = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        val surface = composeTestRule.onNodeWithTag("video_gesture_surface")
        // Wait for overlay controls to auto-hide so the surface is unobstructed
        composeTestRule.mainClock.advanceTimeBy(3_600L)
        composeTestRule.waitForIdle()

        // Double-tap left (seek), center horizontal zone (pause), right (seek)
        surface.performTouchInput {
            doubleClick(Offset(width * 0.2f, height * 0.5f))
            doubleClick(Offset(width * 0.5f, height * 0.25f))
            doubleClick(Offset(width * 0.8f, height * 0.5f))
            swipeLeft()
            longClick(Offset(width * 0.5f, height * 0.25f))
        }
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()

        assertEquals(0, relativeSeekCalls)
        assertEquals(0, togglePauseCalls)
        assertEquals(0, seekToCalls)
        assertEquals(0, setSpeedCalls)
    }

    @Test
    fun settingsSearchIndexMatchesNewVideoAndPlaybackSettings() {
        val entries = buildSettingsSearchCatalog()
        assertTrue(fuzzySearchSettings("Touch Gestures", entries).any { it.id == "video_touch_gestures" })
        assertTrue(fuzzySearchSettings("Swipe Gestures", entries).any { it.id == "video_swipe_gestures" })
        assertTrue(fuzzySearchSettings("Picture-in-Picture", entries).any { it.id == "video_other" })
        assertTrue(fuzzySearchSettings("Orientation", entries).any { it.id == "video_other" })
        assertTrue(fuzzySearchSettings("Auto-Play Next", entries).any { it.id == "video_playback" })
        // Subtitle-only terms should not match entries whose title lacks them
        assertFalse(fuzzySearchSettings("brightness", entries).any { it.id == "video_swipe_gestures" })
    }

    @Test
    fun videoSortPreferenceAndFolderPathCachePersistAcrossSessions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)

        try {
            dataStore.updateVideoSort(VideoSortField.DURATION, SortDirection.ASCENDING)
            val updated = dataStore.settingsFlow.first()
            assertEquals(VideoSortField.DURATION, updated.videoSortField)
            assertEquals(SortDirection.ASCENDING, updated.videoSortDirection)

            val uri = "content://media/external/video/media/7788"
            VideoScanner.recordVideoFolderPath(uri, "Movies/Action/2025/")
            VideoScanner.flushFolderPathCache(context)
            assertEquals("Movies/Action/2025", VideoScanner.resolveFolderPath(context, uri, "2025"))
        } finally {
            dataStore.restoreSettings(AppSettings())
        }
    }

    @Test
    fun videosScreenDisplaysTabsCountsWatchProgressSortOptionsAndPermissionState() {
        val watchedVideo = VideoItem(
            id = "v_watched",
            contentUri = "content://media/external/video/media/101",
            title = "Watched Clip",
            durationMs = 100_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 8_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            folderPath = "Movies/Action",
            dateAddedSec = 200L,
            lastPositionMs = 45_000L
        )
        val unwatchedVideo = VideoItem(
            id = "v_fresh",
            contentUri = "content://media/external/video/media/102",
            title = "Fresh Clip",
            durationMs = 60_000L,
            width = 1280,
            height = 720,
            sizeBytes = 4_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            folderPath = "Movies/Action",
            dateAddedSec = 100L,
            lastPositionMs = 0L
        )
        var grantedClicks = 0
        var currentVideos by mutableStateOf(listOf(watchedVideo, unwatchedVideo))
        var hasPerm by mutableStateOf(true)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                VideosScreen(
                    videos = currentVideos,
                    currentVideoId = null,
                    isPlaying = false,
                    isLoading = false,
                    sortField = VideoSortField.DATE_ADDED,
                    sortDirection = SortDirection.DESCENDING,
                    bottomNavVisible = true,
                    onPlayVideo = {},
                    onRemoveVideo = {},
                    onSetSort = { _, _ -> },
                    onRefresh = {},
                    onOpenDrawer = {},
                    onOpenSettings = {},
                    hasStoragePermission = hasPerm,
                    onRequestStoragePermission = { grantedClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("videos_tab_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("videos_tab_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("videos_tab_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("videos_count_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_progress_v_watched").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_progress_v_fresh").assertDoesNotExist()

        // Sort sheet shows the 4 video sort options
        composeTestRule.onNodeWithTag("videos_sort_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Name").assertIsDisplayed()
        composeTestRule.onNodeWithText("Date added").assertIsDisplayed()
        composeTestRule.onNodeWithText("Size").assertIsDisplayed()
        composeTestRule.onNodeWithText("Duration").assertIsDisplayed()
        composeTestRule.onNodeWithText("Name").performClick()
        composeTestRule.waitForIdle()

        // Permission missing state
        currentVideos = emptyList()
        hasPerm = false
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("videos_permission_button")[0].assertIsDisplayed().performClick()
        assertEquals(1, grantedClicks)
    }
}
