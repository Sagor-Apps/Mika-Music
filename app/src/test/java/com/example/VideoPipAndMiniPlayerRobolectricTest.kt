package com.example

import android.content.Context
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppSettings
import com.example.model.VideoItem
import com.example.model.VideoPlaybackUiState
import com.example.playback.VideoPlaybackController
import com.example.ui.components.FloatingVideoPipOverlay
import com.example.ui.components.MINI_PIP_SCALE_LARGE
import com.example.ui.components.MINI_PIP_SCALE_MEDIUM
import com.example.ui.components.MINI_PIP_SCALE_SMALL
import com.example.ui.components.MiniPipCorner
import com.example.ui.components.computeMiniVideoSizeDp
import com.example.ui.components.computeNearestCorner
import com.example.ui.components.nextDoubleTapPipScale
import com.example.ui.theme.MikaTheme
import org.junit.Assert.assertEquals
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
                            isPlaying = false,
                            positionMs = 30_000L,
                            durationMs = 120_000L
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
}
