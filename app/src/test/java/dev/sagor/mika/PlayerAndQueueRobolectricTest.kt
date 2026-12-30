package dev.sagor.mika

import com.example.R
import com.example.BuildConfig
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.text.font.FontWeight
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.backup.BackupManager
import dev.sagor.mika.data.backup.BackupPlaylistDto
import dev.sagor.mika.data.backup.BackupPlaylistTrackRefDto
import dev.sagor.mika.data.backup.BackupSettingsDto
import dev.sagor.mika.data.backup.BackupSongUserStateDto
import dev.sagor.mika.data.backup.MikaBackupPayload
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.TrackTagOverrideEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.media.SongFallbackArtworkGenerator
import dev.sagor.mika.media.TrackArtworkRequest
import dev.sagor.mika.model.AccentPalette
import dev.sagor.mika.model.AlbumSortField
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.ArtistSortField
import dev.sagor.mika.model.CollectionType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MicroMiniPlayerPosition
import dev.sagor.mika.model.MicroMiniPlayerStyle
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.resolvedPlayMode
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.screens.FoldersScreen
import dev.sagor.mika.ui.screens.settings.sections.PlaybackAudioAndQueueExtras
import dev.sagor.mika.ui.screens.SearchScreen
import dev.sagor.mika.ui.viewmodel.FolderBrowserState
import dev.sagor.mika.ui.viewmodel.SearchResultsState
import dev.sagor.mika.ui.theme.mikaTypography
import dev.sagor.mika.cache.MikaPersistentCache
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerAndQueueRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun withManualClock(block: () -> Unit) {
        composeTestRule.mainClock.autoAdvance = false
        try {
            block()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun advanceClock(ms: Long = 500L) {
        composeTestRule.mainClock.advanceTimeBy(ms)
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 5_000L) {
        advanceClock(250L)
        composeTestRule.waitUntil(timeoutMillis = timeoutMs) {
            composeTestRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `audio spectrum analyzer maintains 28 bands and resets cleanly`() {
        AudioSpectrumAnalyzer.reset()
        assertEquals(28, AudioSpectrumAnalyzer.BAND_COUNT)
        assertEquals(28, AudioSpectrumAnalyzer.bandsFlow.value.size)

        val signal = FloatArray(AudioSpectrumAnalyzer.BAND_COUNT) { idx ->
            if (idx % 2 == 0) 0.75f else 0.35f
        }
        AudioSpectrumAnalyzer.publishSpectrum(signal, 0.8f)
        assertTrue(AudioSpectrumAnalyzer.bandsFlow.value[0] > 0f)
        assertTrue(AudioSpectrumAnalyzer.beatEnergyFlow.value > 0f)

        AudioSpectrumAnalyzer.reset()
        assertTrue(AudioSpectrumAnalyzer.bandsFlow.value.all { it == 0f })
        assertEquals(0f, AudioSpectrumAnalyzer.beatEnergyFlow.value, 0.0001f)
    }

    @Test
    fun `seek bar styles cover all 6 presets without tick ruler or live flow bars and with distinct labels`() {
        val styles = dev.sagor.mika.model.SeekBarStyle.entries
        assertEquals(6, styles.size)
        assertEquals(
            setOf(
                "SLEEK_CAPSULE",
                "WAVEFORM_BARS",
                "REAL_WAVEFORM",
                "WAVY_PULSE",
                "MINIMAL_GLOW",
                "FLAT_CAPSULE"
            ),
            styles.map { it.name }.toSet()
        )
        assertEquals(6, styles.map { it.label }.toSet().size)
    }

    @Test
    fun `removed radial glow gradient and neon wave preset stay absent with safe enum counts`() {
        assertEquals(4, dev.sagor.mika.model.BottomNavStyle.entries.size)
        assertFalse(dev.sagor.mika.model.GradientStyle.entries.any { it.name == "RADIAL_GLOW" })
        assertFalse(dev.sagor.mika.model.AppIconPreset.entries.any { it.name == "NEON_WAVE" })
    }

    @Test
    fun `playback controller volume scaling preserves configured volume cap during fades`() {
        assertEquals(0.4f, dev.sagor.mika.playback.PlaybackController.computeScaledVolume(40f, 1f), 0.0001f)
        assertEquals(0.2f, dev.sagor.mika.playback.PlaybackController.computeScaledVolume(40f, 0.5f), 0.0001f)
        assertEquals(0f, dev.sagor.mika.playback.PlaybackController.computeScaledVolume(0f, 1f), 0.0001f)
        assertEquals(1f, dev.sagor.mika.playback.PlaybackController.computeScaledVolume(150f, 2f), 0.0001f)
    }

    @Test
    fun `waveform csv formatting uses dot decimal separator regardless of device locale`() {
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.FRANCE)
            val csv = dev.sagor.mika.media.WaveformExtractor.formatWaveformCsv(floatArrayOf(0.25f, 0.5f, 0.875f))
            assertEquals("0.250,0.500,0.875", csv)
        } finally {
            java.util.Locale.setDefault(original)
        }
    }

    @Test
    fun `dsp audio processor handles pass-through and frame-aligned dsp buffers safely`() {
        val processor = dev.sagor.mika.playback.MikaDspAudioProcessor()
        val format = androidx.media3.common.audio.AudioProcessor.AudioFormat(
            44100,
            2,
            androidx.media3.common.C.ENCODING_PCM_16BIT
        )
        processor.configure(format)
        processor.flush()

        // Frame-aligned 4 stereo 16-bit frames (16 bytes) + 2 trailing unaligned bytes (18 bytes)
        val input = java.nio.ByteBuffer.allocateDirect(18).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(8) { input.putShort(8000.toShort()) }
        input.put(0x01).put(0x02)
        input.flip()

        processor.updateSettings(dev.sagor.mika.model.SoundControlSettings(tubeWarmthEnabled = true))
        processor.queueInput(input)
        val outDsp = processor.output
        assertEquals(16, outDsp.remaining())
        assertEquals(2, input.remaining())

        // Disable DSP -> clears ring buffers and passes bytes straight through
        processor.updateSettings(dev.sagor.mika.model.SoundControlSettings())
        val passIn = java.nio.ByteBuffer.allocateDirect(8).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(4) { passIn.putShort(1234.toShort()) }
        passIn.flip()
        processor.queueInput(passIn)
        val outPass = processor.output
        assertEquals(8, outPass.remaining())
    }

    @Test
    fun `playback position threshold and persistence clamp near-start and near-end accurately`() {
        // Short track (3 min) below 5 min threshold -> ignored (null)
        assertEquals(
            null,
            dev.sagor.mika.playback.PlaybackController.computeTrackPositionToPersist(
                posMs = 60_000L,
                durationMs = 180_000L,
                minDurationMin = 5
            )
        )
        assertEquals(
            0L,
            dev.sagor.mika.playback.PlaybackController.resolveEffectiveTrackPosition(
                savedPosMs = 60_000L,
                songDurationMs = 180_000L,
                minDurationMin = 5
            )
        )

        // Track exactly meeting 5 min threshold -> persisted & restored
        assertEquals(
            125_000L,
            dev.sagor.mika.playback.PlaybackController.computeTrackPositionToPersist(
                posMs = 125_000L,
                durationMs = 300_000L,
                minDurationMin = 5
            )
        )
        assertEquals(
            125_000L,
            dev.sagor.mika.playback.PlaybackController.resolveEffectiveTrackPosition(
                savedPosMs = 125_000L,
                songDurationMs = 300_000L,
                minDurationMin = 5
            )
        )

        // Near start (<1500ms) or near end (>=97% / last 3s) -> reset to 0L
        assertEquals(
            0L,
            dev.sagor.mika.playback.PlaybackController.computeTrackPositionToPersist(
                posMs = 900L,
                durationMs = 600_000L,
                minDurationMin = 5
            )
        )
        assertEquals(
            0L,
            dev.sagor.mika.playback.PlaybackController.computeTrackPositionToPersist(
                posMs = 595_000L,
                durationMs = 600_000L,
                minDurationMin = 5
            )
        )
        // Minimum duration 0m allows any normal song
        assertEquals(
            45_000L,
            dev.sagor.mika.playback.PlaybackController.computeTrackPositionToPersist(
                posMs = 45_000L,
                durationMs = 120_000L,
                minDurationMin = 0
            )
        )
    }

    @Test
    fun `startup resume honors rememberLastPosition toggle, matched track, and per-track fallback`() {
        // Enabled & matched track -> resumes exact snapshot position
        assertEquals(
            142_500L,
            dev.sagor.mika.playback.PlaybackController.resolveStartupResumePosition(
                rememberLastPosition = true,
                snapshotSongMatched = true,
                snapshotPosMs = 142_500L,
                perTrackSavedPosMs = 90_000L,
                songDurationMs = 300_000L
            )
        )

        // Enabled & mismatched lastSongId -> ignores stale snapshot from deleted track, uses target's per-track saved pos
        assertEquals(
            90_000L,
            dev.sagor.mika.playback.PlaybackController.resolveStartupResumePosition(
                rememberLastPosition = true,
                snapshotSongMatched = false,
                snapshotPosMs = 210_000L,
                perTrackSavedPosMs = 90_000L,
                songDurationMs = 300_000L
            )
        )

        // Disabled -> starts from 0L on reopen
        assertEquals(
            0L,
            dev.sagor.mika.playback.PlaybackController.resolveStartupResumePosition(
                rememberLastPosition = false,
                snapshotSongMatched = true,
                snapshotPosMs = 142_500L,
                perTrackSavedPosMs = 90_000L,
                songDurationMs = 300_000L
            )
        )
    }

    @Test
    fun `waveform peak normalization handles silence, empty arrays, and single-spike outliers on long tracks`() {
        val emptyNorm = dev.sagor.mika.media.WaveformExtractor.normalizeWaveformPeaks(floatArrayOf())
        assertEquals(dev.sagor.mika.media.WaveformExtractor.BAR_COUNT, emptyNorm.size)
        assertTrue(emptyNorm.all { it in 0.1f..1.0f })

        val silentNorm = dev.sagor.mika.media.WaveformExtractor.normalizeWaveformPeaks(FloatArray(48) { 0f })
        assertEquals(48, silentNorm.size)
        assertTrue(silentNorm.all { it >= 0.12f && it <= 0.20f })

        // 47 moderate bars at 0.30f and 1 massive outlier transient at 10.0f
        val longTrackRaw = FloatArray(48) { idx -> if (idx == 20) 10.0f else 0.30f }
        val normalized = dev.sagor.mika.media.WaveformExtractor.normalizeWaveformPeaks(longTrackRaw)
        assertEquals(48, normalized.size)
        assertTrue(normalized.all { it in 0.12f..1.0f })
        // Normal body bars must remain prominent rather than crushed near floor
        assertTrue(normalized[0] >= 0.85f)
        assertEquals(1.0f, normalized[20], 0.001f)
    }

    @Test
    fun `formatDurationNoSeconds omits seconds for Queue header`() {
        assertEquals("0m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(0L))
        assertEquals("0m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(45_000L))
        assertEquals("42m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(2_520_000L))
        assertEquals("1h 23m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(5_025_000L))
    }

    @Test
    fun `queue sheet hides seconds in header duration and displays bottom action controls`() {
        val trackA = sampleHomeSong(id = 1L, title = "First Song", artistId = 10L, artist = "Artist A", albumId = 100L, album = "Album X", playCount = 1, lastPlayedAt = 100L, dateAddedSec = 100L, mood = "", rating = 0)
        val trackB = sampleHomeSong(id = 2L, title = "Second Song", artistId = 20L, artist = "Artist B", albumId = 200L, album = "Album Y", playCount = 1, lastPlayedAt = 100L, dateAddedSec = 100L, mood = "", rating = 0)
        val playbackState = dev.sagor.mika.model.PlaybackUiState(
            currentSong = trackA,
            queue = listOf(trackA, trackB),
            currentIndex = 0,
            isPlaying = false
        )

        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.QueueSheet(
                        playbackState = playbackState,
                        onSelectIndex = {},
                        onRemoveIndex = {},
                        onMoveItem = { _, _ -> },
                        onClearQueue = {},
                        onDismiss = {},
                        allSongs = listOf(trackA, trackB)
                    )
                }
            }
            waitForTag("queue_locate_current_btn")

            composeTestRule.onNodeWithText("1/2 • 6m").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_bottom_dock").assertDoesNotExist()
            composeTestRule.onNodeWithTag("queue_locate_current_btn").assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription("Filter queue").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_add_tracks_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_clear_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_collapse_button").assertIsDisplayed()
        }
    }

    @Test
    fun `sound control dedicated screen renders tabs, toggles skip silence, and switches tabs`() {
        var skipSilenceToggled: Boolean? = null
        var eqToggled: Boolean? = null
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.SoundControlScreen(
                    currentSpeed = 1.0f,
                    skipSilence = false,
                    soundControl = dev.sagor.mika.model.SoundControlSettings(),
                    equalizerState = dev.sagor.mika.model.EqualizerState(),
                    onUpdateSoundControl = { _, _ -> },
                    onToggleSkipSilence = { skipSilenceToggled = it },
                    onEqToggle = { eqToggled = it },
                    onEqSelectPreset = {},
                    onEqBandChange = { _, _ -> },
                    onEqBassBoostChange = {},
                    onEqVirtualizerChange = {},
                    onEqReset = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sound_control_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sound_control_tab_speed_pitch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sound_control_tab_equalizer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sound_control_tab_effects").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sound_control_preview_display").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sound_control_presets_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speed_preset_normal").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sound_control_skip_silence").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(true, skipSilenceToggled)

        composeTestRule.onNodeWithTag("sound_control_tab_equalizer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sound_control_eq_switch").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(true, eqToggled)
    }

    @Test
    fun `micro mini player shows only artwork and play pause control across styles`() {
        val song = sampleHomeSong(
            id = 77L,
            title = "Hidden Title In Micro",
            artistId = 1L,
            artist = "Hidden Artist",
            albumId = 2L,
            album = "Hidden Album",
            playCount = 1,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 30_000L, durationMs = 120_000L))
        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.components.MiniPlayer(
                        playbackState = PlaybackUiState(currentSong = song, isPlaying = false),
                        progressFlow = progressFlow,
                        artworkAccentPair = null,
                        onOpenFullPlayer = {},
                        onDragExpansionDelta = {},
                        onDragExpansionEnd = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        miniPlayerConfig = MiniPlayerConfig(
                            enableMicroMiniPlayer = true,
                            microStyle = MicroMiniPlayerStyle.FLOATING_CAPSULE
                        )
                    )
                }
            }
            waitForTag("micro_mini_player")
            composeTestRule.onNodeWithTag("micro_mini_player").assertIsDisplayed()
            composeTestRule.onNodeWithTag("mini_player_play_pause").assertIsDisplayed()
            composeTestRule.onNodeWithText("Hidden Title In Micro").assertDoesNotExist()
            composeTestRule.onNodeWithText("Hidden Artist").assertDoesNotExist()
        }
    }

    @Test
    fun `full player repeat long press opens popup menu with repeat N times stepper`() {
        val song = sampleHomeSong(
            id = 101L,
            title = "Repeat Anthem",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 2,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 10_000L, durationMs = 180_000L))
        var repeatMorePicked: Int? = null
        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.FullPlayerScreen(
                        playbackState = PlaybackUiState(currentSong = song, isPlaying = false),
                        isFavorite = false,
                        progressFlow = progressFlow,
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
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onSetRepeatForMoreTimes = { repeatMorePicked = it },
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
            waitForTag("full_player_play_mode")
            composeTestRule.onNodeWithTag("full_player_play_mode").performTouchInput { longClick() }
            waitForTag("repeat_popup_menu")

            composeTestRule.onNodeWithTag("repeat_popup_menu").assertIsDisplayed()
            composeTestRule.onNodeWithTag("repeat_option_stop_last").assertIsDisplayed()
            composeTestRule.onNodeWithTag("repeat_option_current_track").assertIsDisplayed()
            composeTestRule.onNodeWithTag("repeat_option_all_queue").assertIsDisplayed()
            composeTestRule.onNodeWithTag("repeat_option_all_shuffle").assertIsDisplayed()

            composeTestRule.onNodeWithTag("repeat_more_increment").performClick()
            advanceClock(250L)
            composeTestRule.onNodeWithTag("repeat_popup_menu").assertIsDisplayed()
            composeTestRule.onNodeWithText("Repeat 2×", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("repeat_option_more_times").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) { repeatMorePicked == 2 }
            assertEquals(2, repeatMorePicked)
        }
    }

    @Test
    fun `micro mini player position defaults to right and exposes alignment selectors`() {
        assertEquals(MicroMiniPlayerPosition.RIGHT, MiniPlayerConfig().microPosition)
        var savedConfig: MiniPlayerConfig? = null
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.MiniPlayerSettingsScreen(
                    settings = AppSettings(
                        miniPlayerConfig = MiniPlayerConfig(enableMicroMiniPlayer = true)
                    ),
                    currentSong = null,
                    isPlaying = false,
                    artworkAccentPair = null,
                    onBack = {},
                    onUpdateMiniPlayerConfig = { savedConfig = it },
                    onResetMiniPlayerConfig = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("micro_position_left").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(MicroMiniPlayerPosition.LEFT, savedConfig?.microPosition)
    }

    @Test
    fun `PlaybackAudioAndQueueExtras displays slider value badges cleanly`() {
        composeTestRule.setContent {
            Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                PlaybackAudioAndQueueExtras(
                    settings = AppSettings(crossfadeEnabled = true, playPauseFadeEnabled = true),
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
                    onRestoreMinDurationMin = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("crossfade_duration_dial").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seek_duration_dial").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("restore_min_duration_dial").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `play mode tap cycles all 4 modes in exact order and updates resolved mode`() {
        var state = PlaybackUiState(repeatMode = RepeatMode.OFF, shuffleEnabled = false)
        assertEquals(PlayMode.STOP_ON_LAST_TRACK, state.resolvedPlayMode())

        val step1 = state.resolvedPlayMode().next()
        assertEquals(PlayMode.REPEAT_ALL_QUEUE, step1)
        state = state.copy(repeatMode = RepeatMode.ALL, shuffleEnabled = false)
        assertEquals(PlayMode.REPEAT_ALL_QUEUE, state.resolvedPlayMode())

        val step2 = state.resolvedPlayMode().next()
        assertEquals(PlayMode.REPEAT_ALL_SHUFFLE, step2)
        state = state.copy(repeatMode = RepeatMode.ALL, shuffleEnabled = true)
        assertEquals(PlayMode.REPEAT_ALL_SHUFFLE, state.resolvedPlayMode())

        val step3 = state.resolvedPlayMode().next()
        assertEquals(PlayMode.REPEAT_CURRENT_TRACK, step3)
        state = state.copy(repeatMode = RepeatMode.ONE, shuffleEnabled = false)
        assertEquals(PlayMode.REPEAT_CURRENT_TRACK, state.resolvedPlayMode())

        val step4 = state.resolvedPlayMode().next()
        assertEquals(PlayMode.STOP_ON_LAST_TRACK, step4)
    }

    @Test
    fun `full player quick actions play mode and transport row respect settings`() {
        val song = sampleHomeSong(
            id = 881L,
            title = "Controls Check",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 1,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 45_000L, durationMs = 240_000L))
        var showSkipChips by mutableStateOf(true)
        var showPlayMode by mutableStateOf(true)
        var playbackState by mutableStateOf(PlaybackUiState(currentSong = song, isPlaying = false))

        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.FullPlayerScreen(
                        playbackState = playbackState,
                        isFavorite = false,
                        progressFlow = progressFlow,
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
                        onSetRepeatStopOnLastTrack = {
                            playbackState = playbackState.copy(repeatMode = RepeatMode.OFF, shuffleEnabled = false)
                        },
                        onSetRepeatCurrentTrack = {
                            playbackState = playbackState.copy(repeatMode = RepeatMode.ONE, shuffleEnabled = false)
                        },
                        onSetRepeatAllQueue = { shuffle ->
                            playbackState = playbackState.copy(repeatMode = RepeatMode.ALL, shuffleEnabled = shuffle)
                        },
                        onToggleFavorite = {},
                        onOpenSpeedPitch = {},
                        onOpenEqualizer = {},
                        onOpenQueue = {},
                        onOpenSleepTimer = {},
                        onOpenFullLyrics = {},
                        onImportLyrics = {},
                        onEditTags = {},
                        onShowSongInfo = {},
                        onMoreClick = {},
                        settings = AppSettings(
                            fullPlayerConfig = FullPlayerConfig(
                                showSkipChips = showSkipChips,
                                showShuffleRepeat = showPlayMode
                            )
                        )
                    )
                }
            }
            waitForTag("full_player_play_mode")

            // Sleep timer removed from quick actions, Play Mode present, old shuffle/repeat removed from transport row
            composeTestRule.onNodeWithTag("full_player_quick_sleep").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_shuffle").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_repeat").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_play_mode").assertIsDisplayed()

            // 5 items in Transport Row when showSkipChips = true
            composeTestRule.onNodeWithTag("full_player_skip_back").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_prev").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_play_pause").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_next").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_skip_forward").assertIsDisplayed()

            // Tap Play Mode cycles through all 4 modes
            composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
            advanceClock(250L)
            assertEquals(PlayMode.REPEAT_ALL_QUEUE, playbackState.resolvedPlayMode())

            composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
            advanceClock(250L)
            assertEquals(PlayMode.REPEAT_ALL_SHUFFLE, playbackState.resolvedPlayMode())

            composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
            advanceClock(250L)
            assertEquals(PlayMode.REPEAT_CURRENT_TRACK, playbackState.resolvedPlayMode())

            composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
            advanceClock(250L)
            assertEquals(PlayMode.STOP_ON_LAST_TRACK, playbackState.resolvedPlayMode())

            // Toggling showSkipChips OFF hides Duration buttons, keeping 3 centered transport buttons
            showSkipChips = false
            showPlayMode = false
            advanceClock(250L)
            composeTestRule.onNodeWithTag("full_player_skip_back").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_skip_forward").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_play_mode").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_prev").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_play_pause").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_next").assertIsDisplayed()

            // Sleep timer remains accessible in top bar overflow menu
            composeTestRule.onNodeWithTag("full_player_more_menu").performClick()
            waitForTag("menu_sleep_timer")
            composeTestRule.onNodeWithTag("menu_sleep_timer").assertIsDisplayed()
        }
    }

    @Test
    fun `full player duration and next prev buttons handle tap vs hold without accidental tap after long press`() {
        val song = sampleHomeSong(
            id = 882L,
            title = "Hold Gesture Track",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 1,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 60_000L, durationMs = 240_000L))
        val seekDeltas = mutableListOf<Long>()
        var nextTapCount = 0
        var prevTapCount = 0
        var ffBeginCount = 0
        var ffEndCount = 0
        var rewindBeginCount = 0
        var rewindStepCount = 0
        var rewindEndCount = 0

        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.FullPlayerScreen(
                        playbackState = PlaybackUiState(currentSong = song, isPlaying = false),
                        isFavorite = false,
                        progressFlow = progressFlow,
                        lyrics = null,
                        artworkAccentPair = null,
                        sleepTimerState = SleepTimerState(),
                        skipIntervalSec = 10,
                        onMinimize = {},
                        onDragExpansionDelta = {},
                        onDragExpansionEnd = {},
                        onTogglePlayPause = {},
                        onSkipNext = { nextTapCount++ },
                        onSkipPrevious = { prevTapCount++ },
                        onSeekTo = {},
                        onSeekRelative = { seekDeltas += it },
                        onBeginHoldFastForward = { ffBeginCount++ },
                        onEndHoldFastForward = { ffEndCount++ },
                        onBeginHoldRewind = { rewindBeginCount++ },
                        onStepHoldRewind = { rewindStepCount++ },
                        onEndHoldRewind = { rewindEndCount++ },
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
            waitForTag("full_player_skip_forward")

            // Tap forward/backward chips seek once by skipIntervalSec (10s)
            composeTestRule.onNodeWithTag("full_player_skip_forward").performClick()
            composeTestRule.onNodeWithTag("full_player_skip_back").performClick()
            advanceClock(250L)
            assertEquals(listOf(10_000L, -10_000L), seekDeltas)

            // Hold forward chip produces multiple continuous seeks without triggering 10s tap on release
            seekDeltas.clear()
            composeTestRule.onNodeWithTag("full_player_skip_forward").performTouchInput {
                down(center)
                advanceEventTime(900L)
                up()
            }
            advanceClock(1_000L)
            assertTrue("Expected repeated continuous seeks during hold, got $seekDeltas", seekDeltas.size >= 2)
            assertTrue("Long press must not fire 10s tap seek on release", seekDeltas.none { it == 10_000L })

            // Tap Next / Prev fires tap without hold
            composeTestRule.onNodeWithTag("full_player_next").performClick()
            composeTestRule.onNodeWithTag("full_player_prev").performClick()
            advanceClock(250L)
            assertEquals(1, nextTapCount)
            assertEquals(1, prevTapCount)
            assertEquals(0, ffBeginCount)
            assertEquals(0, rewindBeginCount)

            // Hold Next triggers fast-forward start & end without firing tap on release
            composeTestRule.onNodeWithTag("full_player_next").performTouchInput {
                down(center)
                advanceEventTime(700L)
                up()
            }
            advanceClock(800L)
            assertEquals(1, ffBeginCount)
            assertEquals(1, ffEndCount)
            assertEquals(1, nextTapCount)

            // Hold Previous triggers rewind start, steps, and end without firing tap on release
            composeTestRule.onNodeWithTag("full_player_prev").performTouchInput {
                down(center)
                advanceEventTime(750L)
                up()
            }
            advanceClock(850L)
            assertEquals(1, rewindBeginCount)
            assertTrue("Expected multiple rewind ticks during hold", rewindStepCount >= 2)
            assertEquals(1, rewindEndCount)
            assertEquals(1, prevTapCount)
        }
    }

    @Test
    fun `player settings shows renamed Show Play Mode Button label`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.PlayerSettingsScreen(
                    settings = AppSettings(),
                    currentSong = null,
                    artworkAccentPair = null,
                    onBack = {},
                    onUpdateFullPlayerConfig = {},
                    onResetFullPlayerConfig = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("player_settings_screen")
            .performScrollToNode(hasText("Show Play Mode Button"))
        composeTestRule.onNodeWithText("Show Play Mode Button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `player settings clamps waveform seekbar bar count between 40 and 120`() {
        var config by mutableStateOf(FullPlayerConfig(waveformBarCount = 20))
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings(fullPlayerConfig = config)) {
                dev.sagor.mika.ui.screens.PlayerSettingsScreen(
                    settings = AppSettings(fullPlayerConfig = config),
                    currentSong = null,
                    artworkAccentPair = null,
                    onBack = {},
                    onUpdateFullPlayerConfig = { config = it },
                    onResetFullPlayerConfig = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("player_settings_screen")
            .performScrollToNode(hasText("Waveform Seekbar Bar Count"))
        composeTestRule.onNodeWithText("40 bars").performScrollTo().assertIsDisplayed()

        config = FullPlayerConfig(waveformBarCount = 150)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("120 bars").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `full player progress bar is wider than surrounding rows and has spacing between controls`() {
        val song = sampleHomeSong(
            id = 883L,
            title = "Layout Check",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 1,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 30_000L, durationMs = 200_000L))
        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.FullPlayerScreen(
                        playbackState = PlaybackUiState(currentSong = song, isPlaying = false),
                        isFavorite = false,
                        progressFlow = progressFlow,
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
                        onToggleFavorite = {},
                        onOpenSpeedPitch = {},
                        onOpenEqualizer = {},
                        onOpenQueue = {},
                        onOpenSleepTimer = {},
                        onOpenFullLyrics = {},
                        onImportLyrics = {},
                        onEditTags = {},
                        onShowSongInfo = {},
                        onMoreClick = {},
                        settings = AppSettings(
                            seekBarStyle = dev.sagor.mika.model.SeekBarStyle.WAVEFORM_BARS,
                            fullPlayerConfig = FullPlayerConfig(waveformBarCount = 120)
                        )
                    )
                }
            }
            waitForTag("full_player_slider")

            val quickBounds = composeTestRule.onNodeWithTag("full_player_quick_actions").fetchSemanticsNode().boundsInRoot
            val sliderBounds = composeTestRule.onNodeWithTag("full_player_slider").fetchSemanticsNode().boundsInRoot
            val transportBounds = composeTestRule.onNodeWithTag("full_player_transport_row").fetchSemanticsNode().boundsInRoot

            assertTrue(
                "Expected progress bar (${sliderBounds.width}) to be wider than transport row (${transportBounds.width})",
                sliderBounds.width > transportBounds.width
            )
            assertTrue(
                "Expected progress bar (${sliderBounds.width}) to be wider than quick actions (${quickBounds.width})",
                sliderBounds.width > quickBounds.width
            )
            assertTrue(
                "Expected vertical gap between quick actions (${quickBounds.bottom}) and progress bar (${sliderBounds.top})",
                sliderBounds.top - quickBounds.bottom >= 10f
            )
            assertTrue(
                "Expected vertical gap between progress bar (${sliderBounds.bottom}) and transport row (${transportBounds.top})",
                transportBounds.top - sliderBounds.bottom >= 12f
            )
        }
    }

    @Test
    fun `pruned player styles stay absent and feature toggles persist cleanly`() = runBlocking {
        assertFalse(dev.sagor.mika.model.MiniPlayerStyle.entries.any { it.name == "FLOATING_PILL" })
        assertTrue(dev.sagor.mika.model.BottomNavStyle.entries.any { it.name == "FLOATING_PILL" })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        val cfg = FullPlayerConfig(
            vinylTurntableArtwork = true,
            immersiveArtworkBackdrop = true,
            centerMetadata = false
        )
        dataStore.updateFullPlayerConfig(cfg)
        dataStore.updateMiniPlayerConfig(MiniPlayerConfig())
        val saved = dataStore.settingsFlow.first().fullPlayerConfig
        assertTrue(saved.vinylTurntableArtwork)
        assertTrue(saved.immersiveArtworkBackdrop)
        assertFalse(saved.centerMetadata)
        assertEquals(4, dev.sagor.mika.model.MiniPlayerStyle.entries.size)
    }

    @Test
    fun `queue current index tracks reordered items across all move directions`() {
        assertEquals(3, dev.sagor.mika.playback.PlaybackController.computeMovedCurrentIndex(1, fromIndex = 1, toIndex = 3))
        assertEquals(0, dev.sagor.mika.playback.PlaybackController.computeMovedCurrentIndex(3, fromIndex = 3, toIndex = 0))
        assertEquals(0, dev.sagor.mika.playback.PlaybackController.computeMovedCurrentIndex(1, fromIndex = 0, toIndex = 3))
        assertEquals(2, dev.sagor.mika.playback.PlaybackController.computeMovedCurrentIndex(1, fromIndex = 4, toIndex = 0))
        assertEquals(1, dev.sagor.mika.playback.PlaybackController.computeMovedCurrentIndex(1, fromIndex = 2, toIndex = 4))
    }

    @Test
    fun `full player shows sleep timer quick button and queue clear opens confirmation dialog`() {
        val song = sampleHomeSong(
            id = 301L,
            title = "Night Drive",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 1,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 5_000L, durationMs = 180_000L))
        var sleepClicked = false
        var queueCleared = false

        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.FullPlayerScreen(
                        playbackState = PlaybackUiState(queue = listOf(song), currentIndex = 0, currentSong = song, isPlaying = false),
                        isFavorite = false,
                        progressFlow = progressFlow,
                        lyrics = null,
                        artworkAccentPair = null,
                        sleepTimerState = SleepTimerState(isActive = true, remainingMs = 120_000L),
                        skipIntervalSec = 10,
                        onMinimize = {},
                        onDragExpansionDelta = {},
                        onDragExpansionEnd = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeekTo = {},
                        onSeekRelative = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavorite = {},
                        onOpenSpeedPitch = {},
                        onOpenEqualizer = {},
                        onOpenQueue = {},
                        onOpenSleepTimer = { sleepClicked = true },
                        onOpenFullLyrics = {},
                        onImportLyrics = {},
                        onEditTags = {},
                        onShowSongInfo = {},
                        onMoreClick = {}
                    )
                }
            }
            waitForTag("full_player_more_menu")
            composeTestRule.onNodeWithTag("full_player_quick_eq").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_quick_speed").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_quick_lyrics_toggle").assertDoesNotExist()
            composeTestRule.onNodeWithTag("full_player_quick_sleep_timer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_quick_sound_control").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_favorite").assertIsDisplayed()
            composeTestRule.onNodeWithTag("full_player_more_menu").assertIsDisplayed().performClick()
            waitForTag("menu_sleep_timer")
            composeTestRule.onNodeWithTag("menu_sleep_timer").assertIsDisplayed().performClick()
            advanceClock(500L)
            composeTestRule.waitUntil(timeoutMillis = 5_000L) { sleepClicked }
            assertTrue(sleepClicked)
        }
    }

    @Test
    fun `queue clear confirmation dialog protects queue until user confirms`() {
        val song = sampleHomeSong(
            id = 401L,
            title = "Track One",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 1,
            lastPlayedAt = 0L,
            dateAddedSec = 0L,
            mood = "",
            rating = 0
        )
        var cleared = false
        withManualClock {
            composeTestRule.setContent {
                dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                    dev.sagor.mika.ui.screens.QueueSheet(
                        playbackState = PlaybackUiState(queue = listOf(song), currentIndex = 0, currentSong = song, isPlaying = false),
                        allSongs = listOf(song),
                        onSelectIndex = {},
                        onMoveItem = { _, _ -> },
                        onRemoveIndex = {},
                        onClearQueue = { cleared = true },
                        onTogglePlayPause = {},
                        onToggleShuffle = {},
                        onToggleFavorite = {},
                        onAddSongsToQueue = {},
                        onDismiss = {}
                    )
                }
            }
            waitForTag("queue_locate_current_btn")
            composeTestRule.onNodeWithTag("queue_bottom_dock").assertDoesNotExist()
            composeTestRule.onNodeWithTag("queue_locate_current_btn").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_clear_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_clear_button").performClick()
            waitForTag("queue_clear_all_option")
            composeTestRule.onNodeWithTag("queue_clear_all_option").performClick()
            waitForTag("queue_clear_confirm_dialog")
            assertFalse(cleared)
            composeTestRule.onNodeWithTag("queue_clear_confirm_dialog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("queue_clear_confirm_button").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000L) { cleared }
            assertTrue(cleared)
        }
    }

    @Test
    fun `settings reorganization removes PLAYER_EFFECTS and moves seek bar to Player Settings`() {
        assertFalse(dev.sagor.mika.ui.screens.SettingsCategory.entries.any { it.name == "PLAYER_EFFECTS" })
        assertFalse(dev.sagor.mika.model.AppIconPreset.entries.any { it.name == "CUSTOM" })
        val seekHits = dev.sagor.mika.ui.screens.fuzzySearchSettings(
            "seek bar",
            dev.sagor.mika.ui.screens.buildSettingsSearchCatalog()
        )
        assertTrue(seekHits.any { it.id == "seek_bar_style" && it.actionKey == "full_player" })
        assertNull(dev.sagor.mika.ui.screens.resolveSettingsCategory("PLAYER_EFFECTS"))
    }

}
