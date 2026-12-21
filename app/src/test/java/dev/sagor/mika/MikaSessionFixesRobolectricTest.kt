package dev.sagor.mika

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.ui.components.DayHourMatrixHeatmap
import dev.sagor.mika.ui.components.ListeningClockRadialChart
import dev.sagor.mika.ui.components.MikaSeekBar
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.WeekdayBarChart
import dev.sagor.mika.ui.screens.FullPlayerScreen
import dev.sagor.mika.ui.theme.LocalMikaActualArtworkInLists
import dev.sagor.mika.ui.theme.LocalMikaActualArtworkRatio
import dev.sagor.mika.ui.theme.LocalMikaSongTileStyle
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class MikaSessionFixesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSong(id: Long = 101L): Song = Song(
        id = id,
        title = "Night Drive",
        artist = "Mika",
        album = "Horizon",
        albumId = 1L,
        artistId = 2L,
        durationMs = 210_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/night_drive.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 5_000_000L,
        dateAddedSec = 1700000000L,
        dateModifiedSec = 1700000000L
    )

    @Test
    fun seekBarStyleIncludesFlatCapsuleAlongsideExistingStyles() {
        assertEquals(6, SeekBarStyle.entries.size)
        assertTrue(SeekBarStyle.entries.contains(SeekBarStyle.FLAT_CAPSULE))
        assertTrue(SeekBarStyle.entries.contains(SeekBarStyle.SLEEK_CAPSULE))
        assertTrue(SeekBarStyle.entries.contains(SeekBarStyle.WAVEFORM_BARS))
        assertTrue(SeekBarStyle.entries.contains(SeekBarStyle.REAL_WAVEFORM))
        assertTrue(SeekBarStyle.entries.contains(SeekBarStyle.WAVY_PULSE))
        assertTrue(SeekBarStyle.entries.contains(SeekBarStyle.MINIMAL_GLOW))

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.DARK)) {
                MikaSeekBar(
                    value = 0.45f,
                    onValueChange = {},
                    seekBarStyle = SeekBarStyle.FLAT_CAPSULE
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun fullPlayerQuickActionRowAndFavoriteLongPressWork() {
        val song = sampleSong()
        var soundControlOpened = false
        var moodOpenedFromLongPress = false
        var favoriteToggled = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.DARK)) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FullPlayerScreen(
                        playbackState = PlaybackUiState(
                            currentSong = song,
                            queue = listOf(song),
                            currentIndex = 0,
                            isPlaying = false
                        ),
                        isFavorite = false,
                        progressFlow = MutableStateFlow(PlaybackProgressState(20_000L, 210_000L)),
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
                        onToggleFavorite = { favoriteToggled = true },
                        onRateAndMood = { moodOpenedFromLongPress = true },
                        onOpenSpeedPitch = {},
                        onOpenSoundControl = { soundControlOpened = true },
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

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("full_player_quick_speed").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_quick_mood").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_quick_sound_control").assertIsDisplayed().performClick()
        assertTrue(soundControlOpened)

        composeTestRule.onNodeWithTag("full_player_quick_lyrics_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("full_player_favorite").performTouchInput { longClick() }
        composeTestRule.waitForIdle()
        assertTrue(moodOpenedFromLongPress)

        composeTestRule.onNodeWithTag("full_player_favorite").performClick()
        composeTestRule.waitForIdle()
        assertTrue(favoriteToggled)
    }

    @Test
    fun listeningClockComponentsRenderReferenceLabels() {
        val hours = IntArray(24) { if (it == 21) 12 else if (it in 18..23) 7 else 2 }
        val weekdays = intArrayOf(3, 8, 10, 7, 5, 8, 6)
        val matrix = Array(7) { d -> IntArray(24) { h -> (d + h) % 5 } }

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.DARK)) {
                Column {
                    ListeningClockRadialChart(
                        hourCounts = hours,
                        peakHourLabel = "9 PM",
                        peakDayLabel = "Tue",
                        accent = Color(0xFF5D8AA8),
                        secondaryAccent = Color(0xFF4CA6B5),
                        progress = 1f
                    )
                    WeekdayBarChart(
                        weekdayCounts = weekdays,
                        accent = Color(0xFF5D8AA8),
                        secondaryAccent = Color(0xFF4CA6B5),
                        progress = 1f
                    )
                    DayHourMatrixHeatmap(
                        matrix = matrix,
                        accent = Color(0xFF5D8AA8)
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("listening_clock_radial_chart").assertIsDisplayed()
        composeTestRule.onNodeWithText("9 PM").assertIsDisplayed()
        composeTestRule.onNodeWithText("Top").assertIsDisplayed()
        composeTestRule.onNodeWithText("12 AM").assertIsDisplayed()
        composeTestRule.onNodeWithText("6 AM").assertIsDisplayed()
        composeTestRule.onNodeWithText("12 PM").assertIsDisplayed()
        composeTestRule.onNodeWithText("6 PM").assertIsDisplayed()
        composeTestRule.onNodeWithTag("listening_clock_weekday_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("listening_clock_heatmap").assertIsDisplayed()
    }

    @Test
    fun songRowRespectsGlobalTileStyleAndDecoupledArtworkFlags() {
        val song = sampleSong(id = 202L)
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.DARK, songTileStyle = SongTileStyle.ELEVATED_CARD)) {
                CompositionLocalProvider(
                    LocalMikaActualArtworkInLists provides false,
                    LocalMikaActualArtworkRatio provides true,
                    LocalMikaSongTileStyle provides SongTileStyle.ELEVATED_CARD
                ) {
                    SongRow(
                        song = song,
                        isCurrentTrack = false,
                        isPlaying = false,
                        isSelectionMode = false,
                        isSelected = false,
                        showLyricsBadge = false,
                        onClick = {},
                        onLongClick = {},
                        onMoreClick = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Night Drive").assertIsDisplayed()
    }
}
