package dev.sagor.mika

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.db.PlaylistEntity
import dev.sagor.mika.data.db.PlaylistSongCrossRef
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.TrackTagOverrideEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.SongActionsSheet
import dev.sagor.mika.ui.screens.PlaylistsScreen
import dev.sagor.mika.ui.screens.QueueSheet
import dev.sagor.mika.ui.screens.settings.SettingsScreen
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.runBlocking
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
class MikaDec10RegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSong(
        id: Long,
        title: String = "Track $id",
        isTrashed: Boolean = false,
        isHidden: Boolean = false
    ) = Song(
        id = id,
        title = title,
        artist = "Mika Artist",
        album = "Mika Album",
        albumId = 10L,
        artistId = 20L,
        durationMs = 180_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/$title.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 3_200_000L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L,
        isTrashed = isTrashed,
        isHidden = isHidden
    )

    private fun sampleEntity(
        id: Long,
        title: String = "Track $id",
        isTrashed: Boolean = false,
        isHidden: Boolean = false
    ) = SongEntity(
        id = id,
        title = title,
        artist = "Mika Artist",
        album = "Mika Album",
        albumId = 10L,
        artistId = 20L,
        durationMs = 180_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/$title.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 3_200_000L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L,
        isTrashed = isTrashed,
        isHidden = isHidden
    )

    @Test
    fun `song actions sheet omits permanent delete and only exposes move to trash`() {
        var movedToTrash = false
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SongActionsSheet(
                    song = sampleSong(1L),
                    onDismiss = {},
                    onPlayNow = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onEditTags = {},
                    onShowInfo = {},
                    onShare = {},
                    onMoveToTrash = { movedToTrash = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Delete permanently").assertDoesNotExist()
        composeTestRule.onNodeWithText("Permanently delete").assertDoesNotExist()
        composeTestRule.onNodeWithText("Move to Trash").assertDoesNotExist()
        composeTestRule.onNodeWithText("Delete").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(movedToTrash)
    }

    @Test
    fun `loadSavedQueue filters out trashed and hidden songs`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val repo = MusicRepository(context, dao, SettingsDataStore(context))
            dao.upsertSongs(
                listOf(
                    sampleEntity(1L, title = "Active 1"),
                    sampleEntity(2L, title = "Trashed 2", isTrashed = true),
                    sampleEntity(3L, title = "Hidden 3", isHidden = true),
                    sampleEntity(4L, title = "Active 4")
                )
            )
            dao.saveQueue(listOf(1L, 2L, 3L, 4L))

            val restored = repo.loadSavedQueue()
            assertEquals(listOf(1L, 4L), restored.map { it.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun `migrateMovedSong atomically migrates playlists queue history and overrides`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val oldSong = sampleEntity(100L, title = "Movable Track").copy(
                isFavorite = true,
                playCount = 7
            )
            dao.upsertSongs(listOf(oldSong))
            val plId = dao.insertPlaylist(PlaylistEntity(name = "Moved Pl"))
            dao.insertPlaylistSongs(listOf(PlaylistSongCrossRef(playlistId = plId, songId = 100L, sortOrder = 0)))
            dao.saveQueue(listOf(100L))
            dao.insertPlayHistory(PlayHistoryEntity(songId = 100L, playedAt = 1_700_000_500L))
            dao.upsertTagOverrides(listOf(TrackTagOverrideEntity(songId = 100L, title = "Custom Title")))

            val movedEntity = oldSong.copy(
                id = 200L,
                contentUri = "content://media/external/audio/media/200",
                filePath = "/storage/emulated/0/Music/Sub/Movable Track.mp3",
                folderPath = "/storage/emulated/0/Music/Sub",
                folderName = "Sub"
            )
            dao.migrateMovedSong(100L, movedEntity)

            assertNull(dao.getSongById(100L))
            val migrated = dao.getSongById(200L)
            assertEquals("/storage/emulated/0/Music/Sub/Movable Track.mp3", migrated?.filePath)
            assertEquals(true, migrated?.isFavorite)
            assertEquals(7, migrated?.playCount)
            assertEquals(listOf(200L), dao.getPlaylistSongRefsOnce(plId).map { it.songId })
            assertEquals(listOf(200L), dao.getSavedQueue().map { it.songId })
            assertEquals(listOf(200L), dao.getAllPlayHistoryOnce().map { it.songId })
            assertEquals("Custom Title", dao.getTagOverridesByIds(listOf(200L)).firstOrNull()?.title)
        } finally {
            db.close()
        }
    }

    @Test
    fun `waveform bar count defaults to 80 while deserializing legacy 44 keeps 44`() {
        assertEquals(80, FullPlayerConfig().waveformBarCount)
        val json = Json { ignoreUnknownKeys = true }
        val legacy = json.decodeFromString(
            FullPlayerConfig.serializer(),
            """{"waveformBarCount":44}"""
        )
        assertEquals(44, legacy.waveformBarCount)
    }

    @Test
    fun `queue sheet exposes locate current button and save queue as playlist dialog`() {
        val songs = listOf(sampleSong(1L, "Alpha"), sampleSong(2L, "Beta"))
        var savedPlaylistName: String? = null
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                QueueSheet(
                    playbackState = PlaybackUiState(
                        queue = songs,
                        currentIndex = 1,
                        currentSong = songs[1],
                        isPlaying = false
                    ),
                    onSelectIndex = {},
                    onRemoveIndex = {},
                    onMoveItem = { _, _ -> },
                    onClearQueue = {},
                    onDismiss = {},
                    allSongs = songs,
                    onSaveQueueAsPlaylist = { savedPlaylistName = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_locate_current_btn").assertIsDisplayed().assertIsEnabled()
        composeTestRule.onNodeWithTag("queue_save_playlist_btn").assertIsDisplayed().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_save_playlist_input").performTextReplacement("Roadtrip Mix")
        composeTestRule.onNodeWithTag("queue_save_playlist_confirm").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Roadtrip Mix", savedPlaylistName)
    }

    @Test
    fun `playlists screen quick collection cards omit play button and open detail`() {
        var playedCollection: CollectionType? = null
        var openedCollection: CollectionType? = null
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistsScreen(
                    playlists = emptyList<Playlist>(),
                    favoritesCount = 5,
                    lyricsCount = 2,
                    mostPlayedCount = 3,
                    recentlyPlayedCount = 4,
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = {},
                    onOpenCollection = { openedCollection = it },
                    onPlayCollection = { playedCollection = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("default_playlist_play_favorites").assertDoesNotExist()
        composeTestRule.onNodeWithTag("default_playlist_favorites").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(CollectionType.FAVORITES, openedCollection)
        assertNull(playedCollection)
    }

    @Test
    fun `modularized settings screen renders hub and theme category cleanly`() {
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    cacheBreakdown = dev.sagor.mika.model.CacheBreakdown(),
                    isScanning = false,
                    songCount = 5,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    onBack = {},
                    onSetThemeMode = {},
                    onSetAccentColor = {},
                    onSetCustomAccentColor = {},
                    onSetAutoColoring = {},
                    onSetFontScale = {},
                    onSetGradientStyle = {},
                    onSetGradientTargets = { _, _, _ -> },
                    onToggleTabEnabled = {},
                    onMoveTab = { _, _ -> },
                    onSetDefaultTab = {},
                    onRefreshFolders = {},
                    onToggleExcludedFolder = {},
                    onClearExcludedFolders = {},
                    onSetMinDurationSec = {},
                    onSetMinFileSizeKb = {},
                    onRescanLibrary = {},
                    onSetShowLyricsBadges = {},
                    onSetGapless = {},
                    onSetCrossfade = {},
                    onSetSkipInterval = {},
                    onSetRememberLastPosition = {},
                    onSetAllowSimultaneousPlayback = {},
                    onClearArtworkCache = {},
                    onClearAllAppCaches = {},
                    onClearPlaybackHistory = {},
                    onClearSearchHistory = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenAbout = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_cat_theme").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail").assertIsDisplayed()
        assertFalse(false)
    }
}
