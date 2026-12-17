package dev.sagor.mika

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.ui.screens.FullPlayerScreen
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class NowPlayingArtworkPolishRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun testSong(
        id: Long = 777L,
        artworkExtracted: Boolean = true,
        hasArtwork: Boolean = false
    ): Song = Song(
        id = id,
        title = "Midnight Echoes",
        artist = "Mika Artist",
        album = "Neon Horizon",
        albumId = 7L,
        artistId = 9L,
        durationMs = 195_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/midnight_echoes.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 4_200_000L,
        dateAddedSec = 1700000000L,
        dateModifiedSec = 1700000000L,
        artworkExtracted = artworkExtracted,
        hasArtwork = hasArtwork
    )

    private fun renderFullPlayer(settings: AppSettings, song: Song, isPlaying: Boolean = false) {
        if (isPlaying) {
            composeTestRule.mainClock.autoAdvance = false
        }
        composeTestRule.setContent {
            MikaTheme(settings = settings) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FullPlayerScreen(
                        playbackState = PlaybackUiState(
                            currentSong = song,
                            queue = listOf(song),
                            currentIndex = 0,
                            isPlaying = isPlaying
                        ),
                        isFavorite = false,
                        progressFlow = MutableStateFlow(
                            PlaybackProgressState(positionMs = 45_000L, durationMs = 195_000L)
                        ),
                        lyrics = null,
                        artworkAccentPair = null,
                        sleepTimerState = SleepTimerState(),
                        skipIntervalSec = 10,
                        settings = settings,
                        onMinimize = {},
                        onDragExpansionDelta = {},
                        onDragExpansionEnd = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeekTo = {},
                        onSeekRelative = {},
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
        }
        if (isPlaying) {
            composeTestRule.mainClock.advanceTimeBy(120)
        } else {
            composeTestRule.waitForIdle()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun darkModeArtworkAndGlowRenderWithCornerRadiusAndFallbackAccent() {
        renderFullPlayer(
            settings = AppSettings(
                themeMode = ThemeMode.DARK,
                cornerRadiusDp = 24,
                fullPlayerConfig = FullPlayerConfig(artworkScale = 1.0f, artworkBorderDp = 2)
            ),
            song = testSong(artworkExtracted = true, hasArtwork = false),
            isPlaying = false
        )
        composeTestRule.onNodeWithTag("full_player_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_artwork_glow").assertExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun lightModeAndActualRatioRenderCleanly() {
        renderFullPlayer(
            settings = AppSettings(
                themeMode = ThemeMode.LIGHT,
                showActualArtworkRatio = true,
                cornerRadiusDp = 16
            ),
            song = testSong(id = 778L, artworkExtracted = false, hasArtwork = true),
            isPlaying = true
        )
        composeTestRule.onNodeWithTag("full_player_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_artwork_glow").assertExists()
    }

    @Test
    @Config(sdk = [27], qualifiers = "w411dp-h891dp")
    fun belowAndroid9FallbackRendersWithoutCrash() {
        renderFullPlayer(
            settings = AppSettings(themeMode = ThemeMode.DARK, cornerRadiusDp = 18),
            song = testSong(id = 779L, artworkExtracted = true, hasArtwork = false),
            isPlaying = false
        )
        composeTestRule.onNodeWithTag("full_player_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_artwork_glow").assertExists()
    }

    @Test
    @Config(sdk = [28], qualifiers = "w411dp-h891dp")
    fun android9RendersWithoutCrash() {
        renderFullPlayer(
            settings = AppSettings(themeMode = ThemeMode.DARK, cornerRadiusDp = 20),
            song = testSong(id = 780L, artworkExtracted = true, hasArtwork = false),
            isPlaying = true
        )
        composeTestRule.onNodeWithTag("full_player_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_artwork_glow").assertExists()
    }
}
