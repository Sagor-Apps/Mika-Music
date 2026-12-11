package dev.sagor.mika

import android.content.Context
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ResumedVideoBanner
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.VideoTrackOption
import dev.sagor.mika.playback.VideoPlaybackController
import dev.sagor.mika.ui.components.FloatingVideoPipOverlay
import dev.sagor.mika.ui.components.MINI_PIP_SCALE_LARGE
import dev.sagor.mika.ui.components.MINI_PIP_SCALE_MEDIUM
import dev.sagor.mika.ui.components.MINI_PIP_SCALE_SMALL
import dev.sagor.mika.ui.components.MiniPipCorner
import dev.sagor.mika.ui.components.computeMiniVideoSizeDp
import dev.sagor.mika.ui.components.computeNearestCorner
import dev.sagor.mika.ui.components.nextDoubleTapPipScale
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoPipAndMiniPlayerRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun pipAspectRatioClampsAndRationalMatchesBounds() {
        assertEquals(0.42f, clampPipAspectRatio(0.1f), 0.001f)
        assertEquals(2.39f, clampPipAspectRatio(4.5f), 0.001f)
        assertEquals(16f / 9f, clampPipAspectRatio(Float.NaN), 0.001f)

        val portraitRational = computePipRational(9f / 16f)
        assertTrue(portraitRational.toFloat() in 0.42f..2.39f)
        assertEquals(9f / 16f, portraitRational.toFloat(), 0.002f)

        assertEquals(
            listOf(PipActionKind.PREVIOUS, PipActionKind.PLAY_PAUSE, PipActionKind.NEXT),
            selectPipActionKinds(hasVideo = true, maxActions = 3)
        )
        assertEquals(
            listOf(PipActionKind.PLAY_PAUSE),
            selectPipActionKinds(hasVideo = true, maxActions = 1)
        )
        assertEquals(emptyList<PipActionKind>(), selectPipActionKinds(hasVideo = false, maxActions = 3))
    }

    @Test
    fun miniPlayerSizeRespectsExactRatioAndPortraitCaps() {
        val portrait = computeMiniVideoSizeDp(
            aspectRatio = 9f / 16f,
            scaleFactor = MINI_PIP_SCALE_MEDIUM,
            containerWidthDp = 390f,
            containerHeightDp = 800f
        )
        assertEquals(200f, portrait.heightDp.value, 0.5f)
        assertEquals(200f * (9f / 16f), portrait.widthDp.value, 0.5f)
        assertEquals(9f / 16f, portrait.widthDp.value / portrait.heightDp.value, 0.002f)

        val portraitLarge = computeMiniVideoSizeDp(
            aspectRatio = 9f / 16f,
            scaleFactor = MINI_PIP_SCALE_LARGE,
            containerWidthDp = 390f,
            containerHeightDp = 800f
        )
        assertTrue(portraitLarge.heightDp.value <= 260.5f)
        assertTrue(portraitLarge.widthDp.value <= 390f * 0.70f + 0.5f)
        assertEquals(9f / 16f, portraitLarge.widthDp.value / portraitLarge.heightDp.value, 0.002f)

        val ultrawide = computeMiniVideoSizeDp(
            aspectRatio = 21f / 9f,
            scaleFactor = MINI_PIP_SCALE_MEDIUM,
            containerWidthDp = 390f,
            containerHeightDp = 800f
        )
        assertEquals(200f, ultrawide.widthDp.value, 0.5f)
        assertEquals(21f / 9f, ultrawide.widthDp.value / ultrawide.heightDp.value, 0.002f)

        val maxedPhoneWidth = computeMiniVideoSizeDp(
            aspectRatio = 16f / 9f,
            scaleFactor = 1.8f,
            containerWidthDp = 360f,
            containerHeightDp = 760f
        )
        assertTrue(maxedPhoneWidth.widthDp.value <= 360f * 0.70f + 0.5f)
        assertEquals(16f / 9f, maxedPhoneWidth.widthDp.value / maxedPhoneWidth.heightDp.value, 0.002f)
    }

    @Test
    fun doubleTapScaleCyclesAndCornerSnapUsesVelocity() {
        assertEquals(MINI_PIP_SCALE_LARGE, nextDoubleTapPipScale(MINI_PIP_SCALE_MEDIUM), 0.001f)
        assertEquals(MINI_PIP_SCALE_SMALL, nextDoubleTapPipScale(MINI_PIP_SCALE_LARGE), 0.001f)
        assertEquals(MINI_PIP_SCALE_MEDIUM, nextDoubleTapPipScale(MINI_PIP_SCALE_SMALL), 0.001f)

        assertEquals(
            MiniPipCorner.TOP_LEFT,
            computeNearestCorner(100f, 100f, 0f, 0f, minX = 14f, maxX = 240f, topY = 14f, bottomY = 500f)
        )
        assertEquals(
            MiniPipCorner.TOP_RIGHT,
            computeNearestCorner(100f, 300f, 1600f, -2500f, minX = 14f, maxX = 240f, topY = 14f, bottomY = 500f)
        )
        assertEquals(
            MiniPipCorner.BOTTOM_LEFT,
            computeNearestCorner(180f, 180f, -1500f, 2500f, minX = 14f, maxX = 240f, topY = 14f, bottomY = 500f)
        )
    }

    @Test
    fun controllerHandoverDoesNotDetachNewerOutput() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = VideoPlaybackController(context)
        val textureView = TextureView(context)
        val surfaceView = SurfaceView(context)

        controller.attachTextureView(textureView)
        // Handover to SurfaceView BEFORE old TextureView disposes
        controller.attachSurfaceView(surfaceView)
        controller.detachTextureView(textureView)
        // Detaching old view must not throw or break subsequent detach of new view
        controller.detachSurfaceView(surfaceView)
        controller.release()
    }

    @Test
    fun floatingMiniPlayerShowsAllControlsAndHandlesClicks() {
        val video = VideoItem(
            id = "v1",
            contentUri = "content://media/external/video/media/1",
            title = "Clip",
            durationMs = 120_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 10_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            dateAddedSec = 1000L
        )
        var expanded = false
        var dismissed = false
        var toggled = false
        var nextClicked = false
        var prevClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                Box(modifier = Modifier.size(400.dp, 800.dp)) {
                    FloatingVideoPipOverlay(
                        videoState = VideoPlaybackUiState(
                            currentVideo = video,
                            queue = listOf(video),
                            currentIndex = 0,
                            isPlaying = false
                        ),
                        positionStateFlow = MutableStateFlow(
                            VideoPositionState(positionMs = 30_000L, durationMs = 120_000L)
                        ),
                        videoAspectRatio = 16f / 9f,
                        bottomNavVisible = true,
                        onAttachTextureView = {},
                        onDetachTextureView = {},
                        onExpand = { expanded = true },
                        onTogglePlayPause = { toggled = true },
                        onSkipNext = { nextClicked = true },
                        onSkipPrevious = { prevClicked = true },
                        onSeekTo = {},
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_pip_window").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_pip_time").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_pip_seekbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_pip_prev").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_pip_play_pause").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_pip_next").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_pip_expand").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_pip_close").assertIsDisplayed().performClick()

        assertTrue(prevClicked)
        assertTrue(toggled)
        assertTrue(nextClicked)
        assertTrue(expanded)
        assertTrue(dismissed)
    }

    @Test
    fun videoSizeAspectRatioHandlesParAndUnappliedRotation() {
        assertNull(VideoPlaybackController.computeVideoAspectRatio(0, 1080))
        assertNull(VideoPlaybackController.computeVideoAspectRatio(1920, 0))
        assertEquals(16f / 9f, VideoPlaybackController.computeVideoAspectRatio(1920, 1080)!!, 0.001f)
        // 1920x1080 video with 90deg unapplied rotation becomes portrait 9:16
        assertEquals(9f / 16f, VideoPlaybackController.computeVideoAspectRatio(1920, 1080, 1f, 90)!!, 0.001f)
        assertEquals(9f / 16f, VideoPlaybackController.computeVideoAspectRatio(1920, 1080, 1f, 270)!!, 0.001f)
        // Non-square pixel aspect ratio (4:3 pixels in 720x480)
        assertEquals((720f * 1.2f) / 480f, VideoPlaybackController.computeVideoAspectRatio(720, 480, 1.2f, 0)!!, 0.001f)
    }

    @Test
    fun videoResumeLogicRespectsThresholdsAndPreference() {
        // <= 5s resets to 0
        assertEquals(0L, VideoPlaybackController.computeVideoPositionToPersist(4_500L, 120_000L))
        // Mid playback persists
        assertEquals(42_000L, VideoPlaybackController.computeVideoPositionToPersist(42_000L, 120_000L))
        // >= 95% resets to 0
        assertEquals(0L, VideoPlaybackController.computeVideoPositionToPersist(115_000L, 120_000L))

        // Restore respects threshold & preference
        assertEquals(42_000L, VideoPlaybackController.resolveEffectiveVideoResumePosition(42_000L, 120_000L, true))
        assertEquals(0L, VideoPlaybackController.resolveEffectiveVideoResumePosition(3_000L, 120_000L, true))
        assertEquals(0L, VideoPlaybackController.resolveEffectiveVideoResumePosition(116_000L, 120_000L, true))
        assertEquals(0L, VideoPlaybackController.resolveEffectiveVideoResumePosition(42_000L, 120_000L, false))
    }

    @Test
    fun subtitleMimeInferenceHandlesCommonFormats() {
        assertEquals(MimeTypes.APPLICATION_SUBRIP, VideoPlaybackController.inferSubtitleMimeType("movie.srt"))
        assertEquals(MimeTypes.TEXT_VTT, VideoPlaybackController.inferSubtitleMimeType("clip.VTT"))
        assertEquals(MimeTypes.TEXT_SSA, VideoPlaybackController.inferSubtitleMimeType("anime.ass"))
        assertEquals(MimeTypes.TEXT_SSA, VideoPlaybackController.inferSubtitleMimeType("show.ssa"))
        assertEquals(MimeTypes.APPLICATION_TTML, VideoPlaybackController.inferSubtitleMimeType("doc.ttml"))
    }

    @Test
    fun fullVideoPlayerShowsErrorOverlaySubtitleCuesResumePillAndTrackSheets() {
        val v1 = VideoItem("v1", "content://video/1", "First", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        val v2 = VideoItem("v2", "content://video/2", "Second", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 2L)
        val cuesFlow = MutableStateFlow(listOf(Cue.Builder().setText("Hello subtitles").build()))
        val errorState = MutableStateFlow<String?>("Decoder failed")
        var nextTapped = false
        var closedTapped = false

        composeTestRule.setContent {
            val activeError by errorState.collectAsState()
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = v1,
                        queue = listOf(v1, v2),
                        currentIndex = 0,
                        isPlaying = false,
                        isFullScreenOpen = true
                    ),
                    videoAspectRatio = 16f / 9f,
                    playbackError = activeError,
                    audioTracks = listOf(VideoTrackOption(0, 0, "English • Stereo", "English", 2, true)),
                    subtitleTracks = listOf(VideoTrackOption(1, 0, "English CC", "English", 0, true)),
                    subtitleCuesFlow = cuesFlow,
                    resumedBanner = ResumedVideoBanner(v1.contentUri, 65_000L, 1L),
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = { nextTapped = true },
                    onSkipPrevious = {},
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {},
                    onClearError = { errorState.value = null },
                    onCloseFromError = { closedTapped = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_error_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_error_next_button").assertIsDisplayed().performClick()
        assertTrue(nextTapped)

        // When error clears, subtitle cue & resume pill & More menu track options work cleanly
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_subtitle_cue").assertIsDisplayed().assertTextContains("Hello subtitles")
        composeTestRule.onNodeWithTag("video_resumed_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_audio_tracks_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_audio_tracks_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("English • Stereo").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_subtitles_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_subtitle_tracks_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_subtitle_off_option").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_load_subtitle_button").assertIsDisplayed()
        assertFalse(closedTapped)
    }
}
