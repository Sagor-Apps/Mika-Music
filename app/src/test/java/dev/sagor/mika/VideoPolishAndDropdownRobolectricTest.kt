package dev.sagor.mika

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.WidgetConfig
import dev.sagor.mika.ui.components.MediaInfoDialog
import dev.sagor.mika.ui.components.MediaInfoTarget
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.computeMikaDropdownMaxHeightDp
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.WidgetSettingsScreen
import dev.sagor.mika.ui.screens.computeBrightnessFromDrag
import dev.sagor.mika.ui.screens.computeVolumeFromDrag
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.util.MediaPathFormatter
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
@Config(sdk = [36])
class VideoPolishAndDropdownRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun mediaPathFormatterDecodesPercentEncodingSafAndPreservesPlus() {
        val safUri = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2FAnime%20OST%2FLove%20%2B%20Peace%2Ftrack%2001.flac"
        val decodedSaf = MediaPathFormatter.decodeMediaPath(safUri)
        assertEquals("/storage/emulated/0/Music/Anime OST/Love + Peace/track 01.flac", decodedSaf)
        assertFalse(decodedSaf.contains("%3A"))
        assertFalse(decodedSaf.contains("%2F"))

        val rawDoc = "content://com.android.externalstorage.documents/document/raw%3A%2Fstorage%2Femulated%2F0%2FMovies%2FDemo%20Clip.mp4"
        assertEquals("/storage/emulated/0/Movies/Demo Clip.mp4", MediaPathFormatter.decodeMediaPath(rawDoc))

        val fileUri = "file:///storage/emulated/0/Download/Mix%20%231.mp3"
        assertEquals("/storage/emulated/0/Download/Mix #1.mp3", MediaPathFormatter.decodeMediaPath(fileUri))

        // Invalid stray percent must not crash
        assertEquals("100% Real", MediaPathFormatter.decodeMediaPath("100% Real"))
    }

    @Test
    fun unifiedMediaInfoDialogRendersDecodedPathsForAudioAndVideo() {
        val song = Song(
            id = 42L,
            title = "Moonlight Sonata",
            artist = "Beethoven",
            album = "Classics",
            albumId = 1L,
            artistId = 1L,
            durationMs = 245_000L,
            contentUri = "content://media/external/audio/media/42",
            filePath = "content://com.android.externalstorage.documents/document/primary%3AMusic%2FClassics%2FMoonlight%20Sonata.flac",
            folderPath = "/storage/emulated/0/Music/Classics",
            folderName = "Classics",
            mimeType = "audio/flac",
            sizeBytes = 24_500_000L,
            dateAddedSec = 1_700_000_000L,
            dateModifiedSec = 1_700_000_000L
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MediaInfoDialog(
                    target = MediaInfoTarget.Audio(song),
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("song_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_info_copy_path_btn")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_info_file_path")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("/storage/emulated/0/Music/Classics/Moonlight Sonata.flac", substring = true)
    }

    @Test
    fun unifiedMediaInfoDialogRendersVideoDetailsWithVideoInfoTag() {
        val video = VideoItem(
            id = "v99",
            contentUri = "content://com.android.externalstorage.documents/document/primary%3AMovies%2FTrailers%2FTeaser%204K.mp4",
            title = "Teaser 4K",
            durationMs = 95_000L,
            width = 3840,
            height = 2160,
            sizeBytes = 120_000_000L,
            mimeType = "video/mp4",
            folderName = "Trailers",
            dateAddedSec = 1_700_000_000L
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MediaInfoDialog(
                    target = MediaInfoTarget.Video(video),
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_info_dialog").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("3840 × 2160").assertCountEquals(2)
        composeTestRule.onAllNodesWithText("3840 × 2160")[0].assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_info_file_path")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("/storage/emulated/0/Movies/Trailers/Teaser 4K.mp4", substring = true)
    }

    @Test
    fun brightnessAndVolumeDragDeltasStartFromCurrentValueWithoutJumping() {
        // Starting from 0.20f brightness: small upward drag (-50px on 1000px surface) increases smoothly from 0.20f
        val lowStartNext = computeBrightnessFromDrag(
            startBrightness = 0.20f,
            pointerDeltaY = -50f,
            surfaceHeightPx = 1000f
        )
        assertTrue(lowStartNext > 0.20f && lowStartNext < 0.35f)

        // Starting from 0.85f brightness: downward drag (+65px on 1000px surface) decreases by 0.10f to 0.75f
        val highStartDown = computeBrightnessFromDrag(
            startBrightness = 0.85f,
            pointerDeltaY = 65f,
            surfaceHeightPx = 1000f
        )
        assertEquals(0.75f, highStartDown, 0.001f)

        // Zero drag preserves exact start value
        assertEquals(0.18f, computeBrightnessFromDrag(0.18f, 0f, 1000f), 0.0001f)

        // Volume drag preserves start value and increases smoothly upward
        val volUp = computeVolumeFromDrag(
            startVolumeFloat = 3f,
            pointerDeltaY = -65f,
            surfaceHeightPx = 1000f,
            maxVolume = 15,
            allowBoost = false
        )
        assertEquals(4.5f, volUp, 0.01f)

        val volClampedBoost = computeVolumeFromDrag(
            startVolumeFloat = 14f,
            pointerDeltaY = -650f,
            surfaceHeightPx = 1000f,
            maxVolume = 15,
            allowBoost = true
        )
        assertEquals(22.5f, volClampedBoost, 0.01f)
    }

    @Test
    fun fullVideoTransportButtonsHaveWideSpacingAndRespondImmediately() {
        val video = VideoItem("v1", "content://video/1", "Transport Test", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        var playPauseClicks = 0
        var prevClicks = 0
        var nextClicks = 0
        var gapPx = 0f
        var minRequiredGapPx = 0f

        composeTestRule.setContent {
            val density = LocalDensity.current
            minRequiredGapPx = with(density) { 32.dp.toPx() }
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = video,
                        queue = listOf(video),
                        currentIndex = 0,
                        isPlaying = false,
                        isFullScreenOpen = true
                    ),
                    positionStateFlow = MutableStateFlow(
                        VideoPositionState(positionMs = 10_000L, durationMs = 120_000L)
                    ),
                    videoAspectRatio = 16f / 9f,
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = { playPauseClicks++ },
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = { nextClicks++ },
                    onSkipPrevious = { prevClicks++ },
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {},
                    onToggleLoop = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val prevBounds = composeTestRule.onNodeWithTag("video_full_prev").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val playBounds = composeTestRule.onNodeWithTag("video_full_play_pause").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val nextBounds = composeTestRule.onNodeWithTag("video_full_next").assertIsDisplayed().fetchSemanticsNode().boundsInWindow

        gapPx = playBounds.left - prevBounds.right
        val rightGapPx = nextBounds.left - playBounds.right
        assertTrue("Expected >= 32dp gap between Prev and Play/Pause, was $gapPx px", gapPx >= minRequiredGapPx)
        assertTrue("Expected >= 32dp gap between Play/Pause and Next, was $rightGapPx px", rightGapPx >= minRequiredGapPx)

        composeTestRule.onNodeWithTag("video_full_prev").performClick()
        composeTestRule.onNodeWithTag("video_full_play_pause").performClick()
        composeTestRule.onNodeWithTag("video_full_next").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, prevClicks)
        assertEquals(1, playPauseClicks)
        assertEquals(1, nextClicks)
    }

    @Test
    fun mikaDropdownMenuConstrainsHeightAndScrollsInShortViewport() {
        val compactMaxHeight = computeMikaDropdownMaxHeightDp(screenHeightDp = 360)
        assertTrue(compactMaxHeight <= 288.dp)

        var selectedItem = -1
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                var expanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxSize()) {
                    Button(
                        onClick = { expanded = true },
                        modifier = Modifier.testTag("open_long_dropdown")
                    ) {
                        Text("Open Menu")
                    }
                    MikaDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.testTag("long_dropdown_popup")
                    ) {
                        repeat(18) { index ->
                            MikaDropdownMenuItem(
                                text = { Text("Option Item #$index") },
                                onClick = {
                                    selectedItem = index
                                    expanded = false
                                },
                                modifier = Modifier.testTag("dropdown_option_$index")
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("open_long_dropdown").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("long_dropdown_popup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dropdown_option_0").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, selectedItem)
    }

    @Test
    fun widgetSettingsBottomBarShiftsUpWhenMiniPlayerInsetIsActive() {
        var topWithoutMini = 0f
        var topWithMini = 0f
        var showMiniInset by mutableStateOf(false)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                CompositionLocalProvider(
                    LocalMikaMiniPlayerBottomInset provides if (showMiniInset) 94.dp else 0.dp
                ) {
                    WidgetSettingsScreen(
                        initialConfig = WidgetConfig(),
                        currentSong = null,
                        isPlaying = false,
                        artworkAccentPair = null,
                        onSave = {},
                        onReset = {},
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        topWithoutMini = composeTestRule.onNodeWithTag("widget_save_button")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
            .top

        showMiniInset = true
        composeTestRule.waitForIdle()
        topWithMini = composeTestRule.onNodeWithTag("widget_save_button")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
            .top

        assertTrue(
            "Save button should shift upward when Mini Player inset is present (without=$topWithoutMini, with=$topWithMini)",
            topWithMini < topWithoutMini - 50f
        )
    }
}
