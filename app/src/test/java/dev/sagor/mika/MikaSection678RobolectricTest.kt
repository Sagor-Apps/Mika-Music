package dev.sagor.mika

import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.VideoEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.screens.CacheViewerScreen
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.SettingsCategory
import dev.sagor.mika.ui.screens.VIDEO_2X_INDICATOR_HIDE_DELAY_MS
import dev.sagor.mika.ui.screens.computeCentroidZoomPan
import dev.sagor.mika.ui.screens.settings.settingsVideoCategoryItems
import dev.sagor.mika.ui.theme.MikaTheme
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
class MikaSection678RobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun songRowPositionsFavoriteDirectlyNextToMoreButton() {
        val song = Song(
            id = 42L,
            title = "Midnight Echo",
            artist = "Nova",
            album = "Afterglow",
            albumId = 10L,
            artistId = 20L,
            durationMs = 210_000L,
            contentUri = "content://media/external/audio/media/42",
            filePath = "/storage/emulated/0/Music/Midnight.mp3",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 4_200_000L,
            dateAddedSec = 1_700_000L,
            dateModifiedSec = 1_700_000L
        )
        var favToggled = false
        var moreClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SongRow(
                    song = song,
                    isCurrentTrack = false,
                    isPlaying = false,
                    isSelectionMode = false,
                    isSelected = false,
                    showLyricsBadge = false,
                    onClick = {},
                    onLongClick = {},
                    onMoreClick = { moreClicked = true },
                    showLikeButton = true,
                    onToggleFavorite = { favToggled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        val favBounds = composeTestRule.onNodeWithTag("song_like_42")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        val moreBounds = composeTestRule.onNodeWithTag("song_more_42")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow

        // Heart sits directly to the left of the More button with minimal gap
        assertTrue(favBounds.right <= moreBounds.left + 2f)
        assertTrue(moreBounds.left - favBounds.right < 24f)

        composeTestRule.onNodeWithTag("song_like_42").performClick()
        composeTestRule.onNodeWithTag("song_more_42").performClick()
        assertTrue(favToggled)
        assertTrue(moreClicked)
    }

    @Test
    fun daoPersistsVideoFavoriteRatingAndMood() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val uri = "content://media/external/video/media/701"
            dao.upsertVideos(
                listOf(
                    VideoEntity(
                        id = "701",
                        contentUri = uri,
                        title = "Concert Clip",
                        durationMs = 95_000L,
                        width = 1920,
                        height = 1080,
                        sizeBytes = 25_000_000L,
                        mimeType = "video/mp4",
                        folderName = "Movies",
                        dateAddedSec = 1_700_000_000L
                    )
                )
            )
            dao.setVideoFavorite(uri, true)
            dao.setVideoRating(uri, 5)
            dao.setVideoMood(uri, "Energetic")

            val loaded = dao.getAllVideosOnce().single()
            assertTrue(loaded.isFavorite)
            assertEquals(5, loaded.rating)
            assertEquals("Energetic", loaded.mood)
        } finally {
            db.close()
        }
    }

    @Test
    fun cacheViewerScreenShowsAllSixCachesAndClearsAndRefreshes() {
        var breakdown by mutableStateOf(
            CacheBreakdown(
                artworkBytes = 1_048_576L,
                videoThumbBytes = 2_097_152L,
                waveformBytes = 524_288L,
                lyricsBytes = 262_144L,
                metadataBytes = 786_432L,
                coilDiskBytes = 1_572_864L
            )
        )
        var refreshCalls = 0
        var clearCalls = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                CacheViewerScreen(
                    cacheSizeBytes = breakdown.totalBytes,
                    cacheBreakdown = breakdown,
                    onBack = {},
                    onRefreshCacheBreakdown = { refreshCalls++ },
                    onClearAllAppCaches = {
                        clearCalls++
                        breakdown = CacheBreakdown()
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cache_viewer_screen_total").assertIsDisplayed()
        listOf(
            "cache_viewer_item_artwork",
            "cache_viewer_item_video_thumbs",
            "cache_viewer_item_waveforms",
            "cache_viewer_item_lyrics",
            "cache_viewer_item_metadata",
            "cache_viewer_item_coil_disk"
        ).forEach { tag ->
            composeTestRule.onNodeWithTag("cache_viewer_screen").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        val initialRefreshes = refreshCalls
        composeTestRule.onNodeWithTag("cache_viewer_screen_clear_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cache_viewer_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_clear_cache_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, clearCalls)
        assertTrue(refreshCalls > initialRefreshes)
        composeTestRule.onNodeWithTag("cache_viewer_screen").performScrollToNode(hasTestTag("cache_viewer_screen_total"))
        composeTestRule.onNodeWithTag("cache_viewer_screen_total").assertTextContains("0 B")
    }

    @Test
    fun videoSettingsCategoryAndDataStorePersistVideoPreferences() = runBlocking {
        assertTrue(SettingsCategory.VIDEO.title == "Video")

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateRememberVideoPosition(false)
        dataStore.updateAutoRotateVideo(false)
        dataStore.updateDefaultVideoSpeed(1.5f)
        dataStore.updateVideoSeekStepSec(15)

        val saved = dataStore.settingsFlow.first()
        assertFalse(saved.rememberVideoPosition)
        assertFalse(saved.autoRotateVideo)
        assertEquals(1.5f, saved.defaultVideoSpeed, 0.01f)
        assertEquals(15, saved.videoSeekStepSec)

        var rememberToggled = false
        var speedChosen = 0f
        composeTestRule.setContent {
            MikaTheme(settings = saved) {
                LazyColumn(modifier = Modifier.testTag("video_settings_lazy_column")) {
                    settingsVideoCategoryItems(
                        settings = saved,
                        accent = androidx.compose.ui.graphics.Color(0xFF6366F1),
                        activeHighlightKey = null,
                        videoCount = 12,
                        onSetAutoScanVideo = {},
                        onSetIncludeVideosInLibrary = {},
                        onSetVideoGridView = {},
                        onSetRememberVideoPosition = { rememberToggled = true },
                        onSetAutoRotateVideo = {},
                        onSetDefaultVideoSpeed = { speedChosen = it },
                        onSetVideoSeekStepSec = {},
                        onRescanVideos = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auto_scan_video_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("include_videos_in_library_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_settings_lazy_column")
            .performScrollToNode(hasTestTag("remember_video_position_switch"))
        composeTestRule.onNodeWithTag("remember_video_position_switch").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_settings_lazy_column")
            .performScrollToNode(hasTestTag("video_speed_chip_1.25"))
        composeTestRule.onNodeWithTag("video_speed_chip_1.25").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_settings_lazy_column")
            .performScrollToNode(hasTestTag("video_seek_step_chip_30"))
        composeTestRule.onNodeWithTag("video_seek_step_chip_30").assertIsDisplayed()

        assertTrue(rememberToggled)
        assertEquals(1.25f, speedChosen, 0.01f)
    }

    @Test
    fun centroidZoomFollowsPinchFocalPointAndAllowsAnyDirectionPan() {
        // Pinch around right-bottom quadrant (750, 450) in a 1000x600 container
        val zoomed = computeCentroidZoomPan(
            currentScale = 1f,
            currentOffsetX = 0f,
            currentOffsetY = 0f,
            zoomDelta = 2f,
            panDeltaX = 0f,
            panDeltaY = 0f,
            centroidX = 750f,
            centroidY = 450f,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        assertEquals(2f, zoomed.scale, 0.001f)
        // Focal point was +250 horizontally and +150 vertically from center, so offset shifts by -250, -150
        assertEquals(-250f, zoomed.offsetX, 0.5f)
        assertEquals(-150f, zoomed.offsetY, 0.5f)

        // Pan diagonally in positive X and negative Y while zoomed (clamped within bounds)
        val panned = computeCentroidZoomPan(
            currentScale = zoomed.scale,
            currentOffsetX = zoomed.offsetX,
            currentOffsetY = zoomed.offsetY,
            zoomDelta = 1f,
            panDeltaX = 80f,
            panDeltaY = -60f,
            centroidX = 500f,
            centroidY = 300f,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        assertEquals(-170f, panned.offsetX, 0.5f)
        assertEquals(-210f, panned.offsetY, 0.5f)

        // Even a narrow portrait video in FIT mode allows panning horizontally when zoomed
        val portraitPan = computeCentroidZoomPan(
            currentScale = 2f,
            currentOffsetX = 0f,
            currentOffsetY = 0f,
            zoomDelta = 1f,
            panDeltaX = 120f,
            panDeltaY = 90f,
            centroidX = 500f,
            centroidY = 300f,
            containerWidth = 1000f,
            containerHeight = 600f,
            contentWidth = 340f,
            contentHeight = 600f
        )
        assertEquals(120f, portraitPan.offsetX, 0.5f)
        assertEquals(90f, portraitPan.offsetY, 0.5f)

        // Zooming back to <= 1.01 snaps cleanly back to center
        val reset = computeCentroidZoomPan(
            currentScale = 1.1f,
            currentOffsetX = 40f,
            currentOffsetY = -30f,
            zoomDelta = 0.85f,
            panDeltaX = 0f,
            panDeltaY = 0f,
            centroidX = 500f,
            centroidY = 300f,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        assertEquals(1f, reset.scale, 0.001f)
        assertEquals(0f, reset.offsetX, 0.001f)
        assertEquals(0f, reset.offsetY, 0.001f)
    }

    @Test
    fun fullVideoPlayerUsesMinimalTopBarControlsAboveSeekbarAndQueuePanel() {
        assertEquals(2_000L, VIDEO_2X_INDICATOR_HIDE_DELAY_MS)

        val video = VideoItem("v1", "content://video/1", "Scene One", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        val audioSong = Song(
            id = 99L,
            title = "Soundtrack",
            artist = "Composer",
            album = "OST",
            albumId = 1L,
            artistId = 1L,
            durationMs = 180_000L,
            contentUri = "content://audio/99",
            filePath = "",
            folderPath = "/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 3_000_000L,
            dateAddedSec = 1L,
            dateModifiedSec = 1L
        )
        val videoSong = Song(
            id = -900L,
            title = "Scene One",
            artist = "Movies",
            album = "Videos",
            albumId = -900L,
            artistId = -900L,
            durationMs = 120_000L,
            contentUri = "content://video/1",
            filePath = "",
            folderPath = "/Videos/Movies",
            folderName = "Movies",
            mimeType = "video/mp4",
            sizeBytes = 1000L,
            dateAddedSec = 1L,
            dateModifiedSec = 1L
        )

        var selectedQueueIdx = -1
        var floatingPipEnabled = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = video,
                        queue = listOf(video),
                        currentIndex = 0,
                        isPlaying = false,
                        isFullScreenOpen = true
                    ),
                    videoAspectRatio = 16f / 9f,
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {},
                    sharedQueue = listOf(audioSong, videoSong),
                    sharedQueueIndex = 1,
                    onSelectSharedQueueIndex = { selectedQueueIdx = it },
                    onEnableFloatingMiniPlayer = { floatingPipEnabled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Forward/backward 10s buttons removed
        composeTestRule.onNodeWithContentDescription("Rewind 10s").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Forward 10s").assertDoesNotExist()

        // Only Queue & More at top right; playback controls sit ABOVE the seekbar
        composeTestRule.onNodeWithTag("video_queue_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed()

        val transportBounds = composeTestRule.onNodeWithTag("video_transport_row")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        val seekbarBounds = composeTestRule.onNodeWithTag("video_full_seekbar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        assertTrue(transportBounds.bottom <= seekbarBounds.top + 4f)

        composeTestRule.onNodeWithTag("video_full_prev").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_full_play_pause").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_full_next").assertIsDisplayed()

        // Queue button opens side panel showing the shared queue
        composeTestRule.onNodeWithTag("video_queue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_queue_side_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_queue_item_0").assertIsDisplayed().performClick()
        assertEquals(0, selectedQueueIdx)
        composeTestRule.onNodeWithTag("video_queue_close_button").performClick()
        composeTestRule.waitForIdle()

        // More menu includes Floating Mini Player
        composeTestRule.onNodeWithTag("video_more_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_more_floating_mini_player").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(floatingPipEnabled)
    }
}
