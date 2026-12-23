package dev.sagor.mika

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.normalizeFolderPath
import dev.sagor.mika.ui.components.QueueAddTrackMode
import dev.sagor.mika.ui.components.QueueClearMode
import dev.sagor.mika.ui.components.QueueSmartGenerator
import dev.sagor.mika.ui.screens.FoldersScreen
import dev.sagor.mika.ui.screens.PlayerSettingsScreen
import dev.sagor.mika.ui.screens.QueueSheet
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.viewmodel.FolderBrowserState
import dev.sagor.mika.ui.viewmodel.formatPartialMoveDeleteMessage
import dev.sagor.mika.youtube.data.newpipe.BotGuardChallengeParser
import dev.sagor.mika.youtube.data.newpipe.BotGuardPoTokenProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class MikaEightItemFixesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong(
        id: Long,
        title: String = "Song $id",
        artist: String = "Artist A",
        album: String = "Album A",
        genre: String = "Pop",
        mood: String = "",
        rating: Int = 0,
        lastPlayedAt: Long = 0L,
        playCount: Int = 0
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = id,
        artistId = id,
        durationMs = 180_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Download/song_$id.mp3",
        folderName = "Download",
        folderPath = "/storage/emulated/0/Download",
        mimeType = "audio/mpeg",
        sizeBytes = 3_000_000L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L,
        genre = genre,
        mood = mood,
        rating = rating,
        lastPlayedAt = lastPlayedAt,
        playCount = playCount
    )

    @Test
    fun botGuardParser_extractsHomepageChallengeAndEventId_andInjectsBeforeVmStart() {
        val html = """
            <html><head><script>
            ytcfg.set({"VISITOR_DATA":"Cgt1234567890","EVENT_ID":"AbCdEfGh_1234","bgChallenge":{"interpreterUrl":{"privateDoNotAccessOrElseTrustedResourceUrlWrappedValue":"\/\/www.google.com\/js\/th\/abc.js"},"program":"PROG_BLOB","globalName":"_yt_bg"}});
            </script></head></html>
        """.trimIndent()

        val challenge = BotGuardChallengeParser.parseHomepageHtml(html)
        assertNotNull(challenge)
        requireNotNull(challenge)
        assertEquals("AbCdEfGh_1234", challenge.eventId)
        assertEquals("Cgt1234567890", challenge.visitorData)
        assertEquals("https://www.google.com/js/th/abc.js", challenge.interpreterUrl)
        assertEquals("PROG_BLOB", challenge.program)
        assertEquals("_yt_bg", challenge.globalName)

        val runtimeHtml = BotGuardPoTokenProvider.buildBotGuardRuntimeHtml(challenge)
        val eventAssignIdx = runtimeHtml.indexOf("window.yt.config_.EVENT_ID = \"AbCdEfGh_1234\";")
        val vmStartIdx = runtimeHtml.indexOf("vm.a(")
        assertTrue("EVENT_ID must be assigned", eventAssignIdx >= 0)
        assertTrue("vm.a must exist", vmStartIdx > eventAssignIdx)
    }

    @Test
    fun botGuardParser_failsClosedWhenEventIdOrChallengeMissing() {
        val missingEventId = """
            <script>ytcfg.set({"VISITOR_DATA":"Cgt123","bgChallenge":{"interpreterUrl":"https://www.google.com/js/th/a.js","program":"P","globalName":"_bg"}});</script>
        """.trimIndent()
        assertNull(BotGuardChallengeParser.parseHomepageHtml(missingEventId))

        val missingChallenge = """
            <script>ytcfg.set({"VISITOR_DATA":"Cgt123","EVENT_ID":"Evt_9999"});</script>
        """.trimIndent()
        assertNull(BotGuardChallengeParser.parseHomepageHtml(missingChallenge))
    }

    @Test
    fun partialMoveDeleteMessage_formatsAllPartialAndDeniedCases() {
        assertEquals(
            "Moved 3 of 5 — 2 originals kept (permission denied)",
            formatPartialMoveDeleteMessage(totalMoved = 5, deletedOriginals = 3, keptOriginals = 2)
        )
        assertEquals(
            "Original source file(s) removed after move",
            formatPartialMoveDeleteMessage(totalMoved = 5, deletedOriginals = 5, keptOriginals = 0)
        )
        assertEquals(
            "Moved 2 — 2 originals kept (permission denied)",
            formatPartialMoveDeleteMessage(totalMoved = 2, deletedOriginals = 0, keptOriginals = 2)
        )
    }

    @Test
    fun normalizeFolderPath_collapsesStorageAliases() {
        val expected = "/storage/emulated/0/Download"
        assertEquals(expected, normalizeFolderPath("/sdcard/Download/"))
        assertEquals(expected, normalizeFolderPath("/storage/self/primary/Download"))
        assertEquals(expected, normalizeFolderPath("/storage/emulated/0/Download/"))
    }

    @Test
    fun foldersScreen_mergesDuplicateAudioAndVideoFoldersAcrossFilters() {
        val audioFolder = FolderItem(
            name = "Download",
            path = "/sdcard/Download",
            songCount = 2,
            subfolderCount = 0,
            representativeSong = sampleSong(1),
            videoCount = 0
        )
        val videoFolder = FolderItem(
            name = "Download",
            path = "/storage/emulated/0/Download",
            songCount = 0,
            subfolderCount = 0,
            representativeSong = null,
            videoCount = 1
        )
        val video = VideoItem(
            id = "99",
            title = "Clip",
            durationMs = 30_000L,
            sizeBytes = 1024L,
            width = 1920,
            height = 1080,
            mimeType = "video/mp4",
            contentUri = "content://media/external/video/media/99",
            folderName = "Download",
            folderPath = "/storage/self/primary/Download",
            dateAddedSec = 1_700_000_000L
        )

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FoldersScreen(
                    browserState = FolderBrowserState(),
                    allFolders = listOf(audioFolder, videoFolder),
                    currentSongId = null,
                    isPlaying = false,
                    showLyricsBadges = false,
                    sortField = SortField.TITLE,
                    sortDirection = SortDirection.ASCENDING,
                    folderSortField = FolderSortField.NAME,
                    folderSortDirection = SortDirection.ASCENDING,
                    onNavigateFolder = {},
                    onNavigateUp = { false },
                    onUpdateFolderSort = { _, _ -> },
                    onPlaySong = { _, _ -> },
                    onPlayFolder = {},
                    onPlayFolderByPath = {},
                    onSongMoreClick = {},
                    videos = listOf(video)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Download").assertCountEquals(1)
    }

    @Test
    fun queueSmartGenerator_coversAllSixModes() {
        val now = 10_000_000L
        val s1 = sampleSong(1, artist = "Alpha", album = "X", genre = "Rock", mood = "Chill", rating = 5, lastPlayedAt = now - 1000L)
        val s2 = sampleSong(2, artist = "Alpha", album = "X", genre = "Rock", mood = "Chill", rating = 4, lastPlayedAt = now - 2000L)
        val s3 = sampleSong(3, artist = "Beta", album = "Y", genre = "Jazz", mood = "Focus", rating = 5, lastPlayedAt = now - 999_999_999L)
        val all = listOf(s1, s2, s3)
        val history = listOf(
            PlayHistoryEntity(songId = 1, playedAt = now - 5_000L),
            PlayHistoryEntity(songId = 3, playedAt = now - 10_000L)
        )

        assertEquals(2, QueueSmartGenerator.pickRandomTracks(all, queuedIds = setOf(1L), count = 5).size)
        assertEquals(listOf(1L, 3L), QueueSmartGenerator.pickTracksByTimeRange(all, history, now - 60_000L).map { it.id })
        assertEquals(listOf(3L), QueueSmartGenerator.pickTracksByMood(all, "Focus").map { it.id })
        assertEquals(listOf(1L, 3L), QueueSmartGenerator.pickTracksByRating(all, 5).map { it.id })
        assertEquals(2L, QueueSmartGenerator.pickSimilarTracks(all, s1, emptySet()).first().id)
        assertEquals(3L, QueueSmartGenerator.pickRecommendedTracks(all, s1, history, emptySet()).first().id)
        assertEquals(6, QueueAddTrackMode.entries.size)
        assertEquals(
            listOf("Duplicated Tracks", "Previous", "Next", "All"),
            QueueClearMode.entries.map { it.label }
        )
    }

    @Test
    fun queueSheet_displaysSixAddOptionsAndExactFourClearOptions() {
        val songs = listOf(sampleSong(1), sampleSong(2), sampleSong(1), sampleSong(3))
        val playback = PlaybackUiState(
            queue = songs,
            currentIndex = 1,
            currentSong = songs[1]
        )

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                QueueSheet(
                    playbackState = playback,
                    onSelectIndex = {},
                    onRemoveIndex = {},
                    onMoveItem = { _, _ -> },
                    onClearQueue = {},
                    onDismiss = {},
                    allSongs = songs.distinctBy { it.id }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("queue_add_tracks_button").performClick()
        composeRule.waitForIdle()
        QueueAddTrackMode.entries.forEach { mode ->
            composeRule.onNodeWithText(mode.label).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Random").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("queue_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Duplicated Tracks").assertIsDisplayed()
        composeRule.onNodeWithText("Previous").assertIsDisplayed()
        composeRule.onNodeWithText("Next").assertIsDisplayed()
        composeRule.onNodeWithText("All").assertIsDisplayed()
    }

    @Test
    fun visualEffectsAndStatusBar_cleanTitlesAndNoPerformanceCaveats_defaultsOff() {
        val defaults = AppSettings()
        assertFalse(defaults.enableBlurEffect)
        assertFalse(defaults.enableGlowEffect)
        assertFalse(defaults.enableParallaxEffect)
        assertFalse(defaults.hideStatusBar)

        composeRule.setContent {
            MikaTheme(settings = defaults) {
                PlayerSettingsScreen(
                    settings = defaults,
                    onBack = {},
                    onUpdateFullPlayerConfig = {},
                    onResetFullPlayerConfig = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Blur Effect"))
        composeRule.onNodeWithText("Blur Effect").assertIsDisplayed()
        composeRule.onNodeWithText("Glow Effect").assertIsDisplayed()
        composeRule.onNodeWithText("Parallax Effect").assertIsDisplayed()
        composeRule.onNodeWithText("Hide Status Bar").assertIsDisplayed()
        composeRule.onAllNodesWithText("Might affect performance", substring = true).assertCountEquals(0)
    }

    @Test
    fun settingsDataStore_bottomNavModeEnforcesMutualExclusivity() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)

        dataStore.updateBottomNavMode(BottomNavMode.LIBRARY_TABS)
        val libraryState = dataStore.settingsFlow.first()
        assertEquals(BottomNavMode.LIBRARY_TABS, libraryState.bottomNavMode)
        assertFalse(libraryState.hideTopLibraryTabs)

        dataStore.updateBottomNavMode(BottomNavMode.DESTINATIONS)
        val destinationsState = dataStore.settingsFlow.first()
        assertEquals(BottomNavMode.DESTINATIONS, destinationsState.bottomNavMode)
        assertTrue(destinationsState.hideTopLibraryTabs)
    }
}
