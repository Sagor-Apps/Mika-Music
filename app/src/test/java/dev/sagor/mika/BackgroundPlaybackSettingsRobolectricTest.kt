package dev.sagor.mika

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.backup.BackupSettingsDto
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.DEFAULT_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.MAX_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.MIN_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.clampAutoKillIdleMinutes
import dev.sagor.mika.playback.MikaPlaybackService
import dev.sagor.mika.ui.components.FloatingNotificationMiniPlayerOverlay
import dev.sagor.mika.ui.components.MiniPlayer
import dev.sagor.mika.ui.components.shouldDismissMiniplayerOnRelease
import dev.sagor.mika.ui.screens.buildSettingsSearchCatalog
import dev.sagor.mika.ui.screens.fuzzySearchSettings
import dev.sagor.mika.ui.screens.settings.SettingsBackgroundPlaybackCard
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
class BackgroundPlaybackSettingsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSong() = Song(
        id = 1L,
        title = "Midnight Echoes",
        artist = "Mika Artist",
        album = "Neon Nights",
        albumId = 10L,
        artistId = 20L,
        durationMs = 210_000L,
        contentUri = "content://media/external/audio/media/1",
        filePath = "/storage/emulated/0/Music/midnight.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 5_000_000L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L
    )

    @Test
    fun settingsDataStoreDefaultsAndPersistenceWorkForBackgroundPlayback() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)

        val defaults = dataStore.settingsFlow.first()
        assertEquals(KillPlayerOnDismissMode.IF_NOT_PLAYING, defaults.killPlayerOnDismiss)
        assertEquals(NotificationTapAction.OPEN_MINIPLAYER, defaults.onNotificationTap)
        assertTrue(defaults.dismissibleMiniplayer)
        assertTrue(defaults.autoPlayOnNextPrevious)
        assertEquals(DEFAULT_AUTO_KILL_IDLE_MINUTES, defaults.autoKillIdleMinutes)

        try {
            dataStore.updateKillPlayerOnDismiss(KillPlayerOnDismissMode.ALWAYS)
            dataStore.updateOnNotificationTap(NotificationTapAction.OPEN_QUEUE)
            dataStore.updateDismissibleMiniplayer(false)
            dataStore.updateAutoPlayOnNextPrevious(false)
            dataStore.updateAutoKillIdleMinutes(150)

            val updated = dataStore.settingsFlow.first()
            assertEquals(KillPlayerOnDismissMode.ALWAYS, updated.killPlayerOnDismiss)
            assertEquals(NotificationTapAction.OPEN_QUEUE, updated.onNotificationTap)
            assertFalse(updated.dismissibleMiniplayer)
            assertFalse(updated.autoPlayOnNextPrevious)
            assertEquals(MAX_AUTO_KILL_IDLE_MINUTES, updated.autoKillIdleMinutes)

            dataStore.updateAutoKillIdleMinutes(0)
            assertEquals(0, dataStore.settingsFlow.first().autoKillIdleMinutes)

            assertEquals(0, clampAutoKillIdleMinutes(-5))
            assertEquals(MIN_AUTO_KILL_IDLE_MINUTES, clampAutoKillIdleMinutes(1))
            assertEquals(MAX_AUTO_KILL_IDLE_MINUTES, clampAutoKillIdleMinutes(999))
        } finally {
            dataStore.restoreSettings(AppSettings())
        }
    }

    @Test
    fun backupSettingsDtoRoundTripsBackgroundPlaybackFields() {
        val dto = BackupSettingsDto(
            killPlayerOnDismiss = KillPlayerOnDismissMode.NEVER.name,
            onNotificationTap = NotificationTapAction.OPEN_APP.name,
            dismissibleMiniplayer = false,
            autoPlayOnNextPrevious = false,
            autoKillIdleMinutes = 45
        )
        val encoded = Json.encodeToString(dto)
        val decoded = Json.decodeFromString<BackupSettingsDto>(encoded)
        assertEquals(KillPlayerOnDismissMode.NEVER.name, decoded.killPlayerOnDismiss)
        assertEquals(NotificationTapAction.OPEN_APP.name, decoded.onNotificationTap)
        assertFalse(decoded.dismissibleMiniplayer)
        assertFalse(decoded.autoPlayOnNextPrevious)
        assertEquals(45, decoded.autoKillIdleMinutes)
    }

    @Test
    fun serviceKillOnDismissAndNotificationIntentAndIdleTimerHelpersBehaveAccurately() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Kill player on task removed
        assertTrue(MikaPlaybackService.shouldKillServiceOnTaskRemoved(KillPlayerOnDismissMode.ALWAYS, isPlaying = true, hasMedia = true))
        assertTrue(MikaPlaybackService.shouldKillServiceOnTaskRemoved(KillPlayerOnDismissMode.ALWAYS, isPlaying = false, hasMedia = false))
        assertFalse(MikaPlaybackService.shouldKillServiceOnTaskRemoved(KillPlayerOnDismissMode.IF_NOT_PLAYING, isPlaying = true, hasMedia = true))
        assertTrue(MikaPlaybackService.shouldKillServiceOnTaskRemoved(KillPlayerOnDismissMode.IF_NOT_PLAYING, isPlaying = false, hasMedia = true))
        assertFalse(MikaPlaybackService.shouldKillServiceOnTaskRemoved(KillPlayerOnDismissMode.NEVER, isPlaying = false, hasMedia = false))

        // Notification tap intent round-trip
        NotificationTapAction.entries.forEach { action ->
            val intent = MikaPlaybackService.buildNotificationTapIntent(context, action)
            assertEquals(action, MikaPlaybackService.parseNotificationTapAction(intent))
        }

        // Idle timer computation
        assertNull(
            MikaPlaybackService.computeIdleRemainingMs(
                autoKillMinutes = 0,
                isAudioPlaying = false,
                isVideoPlaying = false,
                lastActivityElapsedMs = 0L,
                nowElapsedMs = 1_000_000L
            )
        )
        assertNull(
            MikaPlaybackService.computeIdleRemainingMs(
                autoKillMinutes = 30,
                isAudioPlaying = true,
                isVideoPlaying = false,
                lastActivityElapsedMs = 0L,
                nowElapsedMs = 1_000_000L
            )
        )
        assertNull(
            MikaPlaybackService.computeIdleRemainingMs(
                autoKillMinutes = 30,
                isAudioPlaying = false,
                isVideoPlaying = true,
                lastActivityElapsedMs = 0L,
                nowElapsedMs = 1_000_000L
            )
        )
        assertEquals(
            1_200_000L,
            MikaPlaybackService.computeIdleRemainingMs(
                autoKillMinutes = 30,
                isAudioPlaying = false,
                isVideoPlaying = false,
                lastActivityElapsedMs = 100_000L,
                nowElapsedMs = 700_000L
            )
        )
        assertEquals(
            0L,
            MikaPlaybackService.computeIdleRemainingMs(
                autoKillMinutes = 1,
                isAudioPlaying = false,
                isVideoPlaying = false,
                lastActivityElapsedMs = 10_000L,
                nowElapsedMs = 90_000L
            )
        )
    }

    @Test
    fun miniPlayerSwipeDownDismissesWhenDismissibleIsEnabled() {
        assertFalse(shouldDismissMiniplayerOnRelease(dismissible = false, dragOffsetPx = 200f, thresholdPx = 50f, velocityY = 1200f))
        assertTrue(shouldDismissMiniplayerOnRelease(dismissible = true, dragOffsetPx = 60f, thresholdPx = 50f, velocityY = 0f))
        assertTrue(shouldDismissMiniplayerOnRelease(dismissible = true, dragOffsetPx = 20f, thresholdPx = 50f, velocityY = 400f))
        assertFalse(shouldDismissMiniplayerOnRelease(dismissible = true, dragOffsetPx = 10f, thresholdPx = 50f, velocityY = 100f))

        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 10_000L, durationMs = 200_000L))
        var dismissCount = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MiniPlayer(
                    playbackState = PlaybackUiState(currentSong = sampleSong(), isPlaying = true),
                    progressFlow = progressFlow,
                    artworkAccentPair = null,
                    onOpenFullPlayer = {},
                    onDragExpansionDelta = {},
                    onDragExpansionEnd = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    dismissibleMiniplayer = true,
                    onDismissMiniplayer = { dismissCount++ },
                    modifier = Modifier.testTag("test_miniplayer")
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_miniplayer").performTouchInput { swipeDown() }
        composeTestRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun miniPlayerSwipeDownDoesNotDismissWhenDisabled() {
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 10_000L, durationMs = 200_000L))
        var dismissCount = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MiniPlayer(
                    playbackState = PlaybackUiState(currentSong = sampleSong(), isPlaying = true),
                    progressFlow = progressFlow,
                    artworkAccentPair = null,
                    onOpenFullPlayer = {},
                    onDragExpansionDelta = {},
                    onDragExpansionEnd = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    dismissibleMiniplayer = false,
                    onDismissMiniplayer = { dismissCount++ },
                    modifier = Modifier.testTag("test_miniplayer_locked")
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_miniplayer_locked").performTouchInput { swipeDown() }
        composeTestRule.waitForIdle()
        assertEquals(0, dismissCount)
    }

    @Test
    fun floatingNotificationMiniPlayerOverlayRendersControlsAndHandlesActions() {
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 30_000L, durationMs = 180_000L))
        var expanded = false
        var openedQueue = false
        var closed = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FloatingNotificationMiniPlayerOverlay(
                    playbackState = PlaybackUiState(currentSong = sampleSong(), isPlaying = true),
                    progressFlow = progressFlow,
                    isFavorite = false,
                    dismissibleMiniplayer = true,
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onToggleFavorite = {},
                    onExpandFullPlayer = { expanded = true },
                    onOpenQueue = { openedQueue = true },
                    onCloseOverlay = { closed = true },
                    onDismissMiniplayer = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("floating_notification_miniplayer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("floating_miniplayer_queue").performClick()
        composeTestRule.onNodeWithTag("floating_miniplayer_expand").performClick()
        composeTestRule.onNodeWithTag("floating_miniplayer_close").performClick()

        assertTrue(openedQueue)
        assertTrue(expanded)
        assertTrue(closed)
    }

    @Test
    fun settingsBackgroundPlaybackCardSupportsAllPopupsSwitchesAndIdleTimer() {
        val settingsState = androidx.compose.runtime.mutableStateOf(AppSettings())

        composeTestRule.setContent {
            val current = settingsState.value
            MikaTheme(settings = current) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SettingsBackgroundPlaybackCard(
                        settings = current,
                        highlighted = false,
                        onSetKillPlayerOnDismiss = { settingsState.value = current.copy(killPlayerOnDismiss = it) },
                        onSetOnNotificationTap = { settingsState.value = current.copy(onNotificationTap = it) },
                        onSetDismissibleMiniplayer = { settingsState.value = current.copy(dismissibleMiniplayer = it) },
                        onSetAutoPlayOnNextPrevious = { settingsState.value = current.copy(autoPlayOnNextPrevious = it) },
                        onSetAutoKillIdleMinutes = { settingsState.value = current.copy(autoKillIdleMinutes = it) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Anchored popup 1: Kill player after dismissing app
        composeTestRule.onNodeWithTag("kill_player_dismiss_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kill_player_dismiss_popup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kill_player_dismiss_option_always").performClick()
        assertEquals(KillPlayerOnDismissMode.ALWAYS, settingsState.value.killPlayerOnDismiss)

        // Anchored popup 2: On Notification Tap
        composeTestRule.onNodeWithTag("notification_tap_row").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notification_tap_popup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_tap_option_open_queue").performClick()
        assertEquals(NotificationTapAction.OPEN_QUEUE, settingsState.value.onNotificationTap)

        // Switches
        composeTestRule.onNodeWithTag("dismissible_miniplayer_switch").performScrollTo().performClick()
        assertFalse(settingsState.value.dismissibleMiniplayer)

        composeTestRule.onNodeWithTag("background_auto_play_on_next_previous_switch").performScrollTo().performClick()
        assertFalse(settingsState.value.autoPlayOnNextPrevious)

        // Idle timer stepper & input
        composeTestRule.onNodeWithText("30 min").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auto_kill_idle_plus").performScrollTo().performClick()
        assertEquals(31, settingsState.value.autoKillIdleMinutes)

        composeTestRule.onNodeWithTag("auto_kill_idle_minus").performScrollTo().performClick()
        assertEquals(30, settingsState.value.autoKillIdleMinutes)

        composeTestRule.onNodeWithTag("auto_kill_idle_input").performScrollTo().performTextReplacement("45")
        assertEquals(45, settingsState.value.autoKillIdleMinutes)

        composeTestRule.onNodeWithTag("auto_kill_idle_switch").performScrollTo().performClick()
        assertEquals(0, settingsState.value.autoKillIdleMinutes)
    }

    @Test
    fun settingsSearchIndexFindsBackgroundPlaybackOptions() {
        val entries = buildSettingsSearchCatalog()
        assertTrue(fuzzySearchSettings("Kill player", entries).any { it.id == "kill_player_dismiss" })
        assertTrue(fuzzySearchSettings("Notification Tap", entries).any { it.id == "notification_tap" })
        assertTrue(fuzzySearchSettings("Dismissible Miniplayer", entries).any { it.id == "dismissible_miniplayer" })
        assertTrue(fuzzySearchSettings("Auto-kill when idle", entries).any { it.id == "auto_kill_idle" })
    }
}
