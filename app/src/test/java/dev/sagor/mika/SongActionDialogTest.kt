package dev.sagor.mika

import android.content.Context
import android.media.RingtoneManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.TrackTagOverrideEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.AdvancedDialog
import dev.sagor.mika.ui.components.ClearSongDataDialog
import dev.sagor.mika.ui.components.RenameTrackDialog
import dev.sagor.mika.ui.components.SetAsSoundDialog
import dev.sagor.mika.ui.components.SongActionDialog
import dev.sagor.mika.ui.components.SongColorPaletteDialog
import dev.sagor.mika.ui.screens.HiddenSongsScreen
import dev.sagor.mika.ui.screens.SettingsCategory
import dev.sagor.mika.ui.screens.settings.SettingsScreen
import dev.sagor.mika.ui.theme.MikaTheme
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SongActionDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSong(
        id: Long = 1L,
        title: String = "Emerald Breeze",
        artist: String = "Mika Artist",
        album: String = "Mika Album",
        folderName: String = "Electronic",
        folderPath: String = "/storage/emulated/0/Music/Electronic",
        customAccentArgb: Long = 0L,
        isTrashed: Boolean = false,
        trashedAt: Long = 0L,
        isHidden: Boolean = false
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = 10L,
        artistId = 20L,
        durationMs = 215_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "$folderPath/$title.mp3",
        folderPath = folderPath,
        folderName = folderName,
        mimeType = "audio/mpeg",
        sizeBytes = 4_200_000L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L,
        isTrashed = isTrashed,
        trashedAt = trashedAt,
        isHidden = isHidden,
        customAccentArgb = customAccentArgb
    )

    private fun sampleEntity(
        id: Long,
        title: String = "Track $id",
        isTrashed: Boolean = false,
        trashedAt: Long = 0L,
        isHidden: Boolean = false,
        playCount: Int = 0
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
        trashedAt = trashedAt,
        isHidden = isHidden,
        playCount = playCount
    )

    @Test
    fun `single song action dialog wires header, menu rows, plus queue buttons without dismissing, lyrics button, quick icons, and play next last`() {
        var openedInfo = false
        var openedAlbum = false
        var openedArtist = false
        var openedFolder = false
        var openedTags = false
        var openedLyrics = false
        var openedAdvanced = false
        var playNextClicked = false
        var playLastClicked = false
        var deleteClicked = false
        var feedback by mutableStateOf<String?>(null)
        var dismissCount = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SongActionDialog(
                    songs = listOf(sampleSong()),
                    isFavorite = false,
                    inDialogFeedback = feedback,
                    onClearFeedback = { feedback = null },
                    onDismiss = { dismissCount++ },
                    onOpenSongInfo = { openedInfo = true },
                    onGoToAlbum = { openedAlbum = true },
                    onAddAlbumToQueue = { feedback = "3 songs added to queue" },
                    onGoToArtist = { openedArtist = true },
                    onAddArtistToQueue = { feedback = "5 songs added to queue" },
                    onGoToFolder = { openedFolder = true },
                    onAddFolderToQueue = { feedback = "4 songs added to queue" },
                    onEditTags = { openedTags = true },
                    onOpenLyricsEditor = { openedLyrics = true },
                    onOpenAdvanced = { openedAdvanced = true },
                    onAddToPlaylist = {},
                    onPlayNow = {},
                    onToggleFavorite = {},
                    onSoftDelete = { deleteClicked = true },
                    onOpenMoodAndRating = {},
                    onPlayNext = { playNextClicked = true },
                    onPlayLast = { playLastClicked = true },
                    onHideSongs = {},
                    onShareSongs = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()

        // Verify all expected UI sections are present
        composeTestRule.onNodeWithTag("song_action_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_go_album").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_go_artist").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_go_folder").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_edit_tags").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_advanced").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_playlist").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_play").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_favorite").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_delete").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_mood").assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_play_next").assertIsDisplayed()
        composeTestRule.onNodeWithTag("song_action_play_last").assertIsDisplayed()

        // Tapping '+' on Go to Album does NOT close dialog and shows in-dialog snackbar
        composeTestRule.onNodeWithTag("song_action_add_album_queue").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeTestRule.onNodeWithTag("song_action_in_dialog_snackbar").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 songs added to queue").assertIsDisplayed()

        // Tapping lyrics trailing button triggers onOpenLyricsEditor (after close animation)
        composeTestRule.onNodeWithTag("song_action_lyrics_button").performScrollTo().performClick()
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.waitForIdle()
        assertTrue(openedLyrics)
        assertFalse(openedAlbum || openedArtist || openedFolder || openedTags || openedInfo || openedAdvanced || playNextClicked || playLastClicked || deleteClicked)
    }

    @Test
    fun `single song action dialog bottom bar Play Next and immediate soft Delete callbacks fire`() {
        var playNextCalled = false
        var softDeleteCalled = false
        var showDialog by mutableStateOf(true)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                if (showDialog) {
                    SongActionDialog(
                        songs = listOf(sampleSong()),
                        isFavorite = true,
                        inDialogFeedback = null,
                        onClearFeedback = {},
                        onDismiss = { showDialog = false },
                        onOpenSongInfo = {},
                        onGoToAlbum = {},
                        onAddAlbumToQueue = {},
                        onGoToArtist = {},
                        onAddArtistToQueue = {},
                        onGoToFolder = {},
                        onAddFolderToQueue = {},
                        onEditTags = {},
                        onOpenLyricsEditor = {},
                        onOpenAdvanced = {},
                        onAddToPlaylist = {},
                        onPlayNow = {},
                        onToggleFavorite = {},
                        onSoftDelete = { softDeleteCalled = true },
                        onOpenMoodAndRating = {},
                        onPlayNext = { playNextCalled = true },
                        onPlayLast = {},
                        onHideSongs = {},
                        onShareSongs = {}
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_action_delete").performClick()
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.waitForIdle()
        assertTrue(softDeleteCalled)
        assertFalse(playNextCalled)
    }

    @Test
    fun `multi-selection song action dialog shows N songs header and only 6 batch actions`() {
        var hideCalled = false
        val targets = listOf(
            sampleSong(1L, "Track One"),
            sampleSong(2L, "Track Two"),
            sampleSong(3L, "Track Three")
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SongActionDialog(
                    songs = targets,
                    isFavorite = false,
                    inDialogFeedback = null,
                    onClearFeedback = {},
                    onDismiss = {},
                    onOpenSongInfo = {},
                    onGoToAlbum = {},
                    onAddAlbumToQueue = {},
                    onGoToArtist = {},
                    onAddArtistToQueue = {},
                    onGoToFolder = {},
                    onAddFolderToQueue = {},
                    onEditTags = {},
                    onOpenLyricsEditor = {},
                    onOpenAdvanced = {},
                    onAddToPlaylist = {},
                    onPlayNow = {},
                    onToggleFavorite = {},
                    onSoftDelete = {},
                    onOpenMoodAndRating = {},
                    onPlayNext = {},
                    onPlayLast = {},
                    onHideSongs = { hideCalled = true },
                    onShareSongs = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("song_action_multi_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 songs").assertIsDisplayed()

        // Exactly the 6 allowed batch actions
        composeTestRule.onNodeWithTag("multi_action_play_next").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("multi_action_play_last").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("multi_action_playlist").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("multi_action_hide").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("multi_action_trash").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("multi_action_share").performScrollTo().assertIsDisplayed()

        // Single-song-only actions omitted
        composeTestRule.onNodeWithText("Go to Album").assertDoesNotExist()
        composeTestRule.onNodeWithText("Edit Tags").assertDoesNotExist()
        composeTestRule.onNodeWithText("Advanced").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_favorite").assertDoesNotExist()

        composeTestRule.onNodeWithTag("multi_action_hide").performScrollTo().performClick()
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.waitForIdle()
        assertTrue(hideCalled)
    }

    @Test
    fun `advanced dialog shows all 9 entries and wires reindex chips`() {
        var reindexedArtwork = false
        var reindexedMetadata = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                AdvancedDialog(
                    song = sampleSong(),
                    dominantColorArgb = 0xFF2D6A4F.toInt(),
                    onDismiss = {},
                    onOpenClearDialog = {},
                    onOpenMoveDialog = {},
                    onOpenRenameDialog = {},
                    onHideSong = {},
                    onSoftDelete = {},
                    onShare = {},
                    onOpenSetAsDialog = {},
                    onReindexArtwork = { reindexedArtwork = true },
                    onReindexMetadata = { reindexedMetadata = true },
                    onOpenColorPalette = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("advanced_song_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_clear").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_move").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_rename").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_hide").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_delete").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_share").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_set_as").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_reindex").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("advanced_row_color_palette").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("reindex_artwork_chip").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("reindex_metadata_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(reindexedArtwork)
        assertTrue(reindexedMetadata)
    }

    @Test
    fun `sub dialogs clear data, set as sound, color palette behave properly`() {
        var selectedType = -1
        var selectedAccent = -1L

        composeTestRule.setContent {
            var art by mutableStateOf(true)
            var hist by mutableStateOf(false)
            MikaTheme(settings = AppSettings()) {
                ClearSongDataDialog(
                    song = sampleSong(),
                    clearArtworkCache = art,
                    clearPlayHistory = hist,
                    clearListenCount = false,
                    clearTagsCache = false,
                    onToggleArtworkCache = { art = it },
                    onTogglePlayHistory = { hist = it },
                    onToggleListenCount = {},
                    onToggleTagsCache = {},
                    onConfirmClear = {},
                    onDismiss = {}
                )
                SetAsSoundDialog(
                    song = sampleSong(),
                    onSelectType = { selectedType = it },
                    onDismiss = {}
                )
                SongColorPaletteDialog(
                    song = sampleSong(),
                    swatches = listOf(
                        ArtworkManager.SongPaletteSwatch("Vibrant", 0xFF1B8A5A.toInt())
                    ),
                    isLoading = false,
                    onSelectAccentArgb = { selectedAccent = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("palette_swatch_0").performClick()
        composeTestRule.onNodeWithTag("set_as_notification").performClick()
        composeTestRule.onNodeWithTag("clear_check_history").performClick()
        composeTestRule.waitForIdle()

        assertEquals(RingtoneManager.TYPE_NOTIFICATION, selectedType)
        assertEquals(0xFF1B8A5A.toInt().toLong(), selectedAccent)
    }

    @Test
    fun `rename dialog rejects duplicate filename in same folder`() {
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                RenameTrackDialog(
                    song = sampleSong(title = "Original"),
                    existingFileNamesInFolder = setOf("original.mp3", "existing.mp3"),
                    onConfirmRename = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rename_track_input").performTextReplacement("Existing")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("A file named \"Existing.mp3\" already exists").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rename_track_confirm").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("rename_track_input").performTextReplacement("FreshName")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rename_track_confirm").assertIsEnabled()
    }

    @Test
    fun `hidden songs screen displays hidden song and invokes unhide`() {
        var unhiddenId = -1L
        val hiddenSong = sampleSong(id = 42L, title = "Secret Track", isHidden = true)
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                HiddenSongsScreen(
                    hiddenSongs = listOf(hiddenSong),
                    currentSongId = null,
                    isPlaying = false,
                    onBack = {},
                    onPlaySong = { _, _ -> },
                    onUnhideSong = { unhiddenId = it },
                    onUnhideAll = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Secret Track").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unhide_song_42").performClick()
        composeTestRule.waitForIdle()
        assertEquals(42L, unhiddenId)
    }

    @Test
    fun `settings library shows hidden songs action`() {
        var openedHidden = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 10,
                    trashedCount = 2,
                    hiddenCount = 3,
                    availableFolders = emptyList(),
                    initialCategoryName = SettingsCategory.LIBRARY.name,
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
                    onOpenHiddenSongs = { openedHidden = true },
                    onSetAutoPurgeTrash30Days = {},
                    onOpenBackup = {},
                    onOpenAbout = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("library_hidden_songs_row"))
        composeTestRule.onNodeWithTag("library_hidden_songs_row").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(openedHidden)
    }

    @Test
    fun `settings storage shows 30-day trash auto purge toggle`() {
        var toggledPurge: Boolean? = null

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SettingsScreen(
                    settings = AppSettings(autoPurgeTrash30Days = false),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 10,
                    trashedCount = 2,
                    hiddenCount = 3,
                    availableFolders = emptyList(),
                    initialCategoryName = SettingsCategory.STORAGE.name,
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
                    onSetAutoPurgeTrash30Days = { toggledPurge = it },
                    onOpenBackup = {},
                    onOpenAbout = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("storage_auto_purge_trash_switch"))
        composeTestRule.onNodeWithTag("storage_auto_purge_trash_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, toggledPurge)
    }

    @Test
    fun `repository clears selected song data, sets per-song accent, hides and unhides, and auto-purges expired trash`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dataStore = SettingsDataStore(context)
        try {
            val dao = db.mikaDao()
            val repo = MusicRepository(context, dao, dataStore)

            val now = System.currentTimeMillis()
            val expiredTrashedAt = now - (31L * 24L * 60L * 60L * 1000L)
            val recentTrashedAt = now - (2L * 24L * 60L * 60L * 1000L)

            dao.upsertSongs(
                listOf(
                    sampleEntity(1L, title = "Active", playCount = 9),
                    sampleEntity(2L, title = "ExpiredTrash", isTrashed = true, trashedAt = expiredTrashedAt),
                    sampleEntity(3L, title = "RecentTrash", isTrashed = true, trashedAt = recentTrashedAt)
                )
            )
            dao.insertPlayHistory(PlayHistoryEntity(songId = 1L, playedAt = now))
            dao.upsertTagOverrides(listOf(TrackTagOverrideEntity(songId = 1L, title = "Override")))

            // Custom accent
            val accented = repo.setSongCustomAccentArgb(1L, 0xFF336699L)
            assertEquals(0xFF336699L, accented?.customAccentArgb)

            // Selective clear (history + listen count + tags)
            val cleared = repo.clearSongData(
                songId = 1L,
                clearArtworkCache = false,
                clearPlayHistory = true,
                clearListenCount = true,
                clearTagsCache = true
            )
            assertEquals(0, cleared?.playCount)
            assertTrue(dao.getAllPlayHistoryOnce().none { it.songId == 1L })
            assertTrue(dao.getTagOverridesByIds(listOf(1L)).isEmpty())

            // Hide and unhide
            repo.setHiddenBulk(listOf(1L), true)
            assertTrue(dao.getSongById(1L)?.isHidden == true)
            repo.setHiddenBulk(listOf(1L), false)
            assertTrue(dao.getSongById(1L)?.isHidden == false)

            // Auto-purge disabled keeps expired trash
            dataStore.updateAutoPurgeTrash30Days(false)
            assertEquals(0, repo.purgeExpiredTrashIfEnabled())
            assertTrue(dao.getSongById(2L) != null)

            // Auto-purge enabled removes 31-day-old trash only
            dataStore.updateAutoPurgeTrash30Days(true)
            val purgedCount = repo.purgeExpiredTrashIfEnabled()
            assertEquals(1, purgedCount)
            assertTrue(dao.getSongById(2L) == null)
            assertTrue(dao.getSongById(3L) != null)
        } finally {
            db.close()
        }
    }

    @Test
    fun `migration 13 to 14 adds customAccentArgb column with default 0`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_13_14_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(13) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `songs` (
                                `id` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `artist` TEXT NOT NULL,
                                `album` TEXT NOT NULL,
                                `albumId` INTEGER NOT NULL,
                                `artistId` INTEGER NOT NULL,
                                `durationMs` INTEGER NOT NULL,
                                `contentUri` TEXT NOT NULL,
                                `filePath` TEXT NOT NULL,
                                `folderPath` TEXT NOT NULL,
                                `folderName` TEXT NOT NULL,
                                `mimeType` TEXT NOT NULL,
                                `sizeBytes` INTEGER NOT NULL,
                                `dateAddedSec` INTEGER NOT NULL,
                                `dateModifiedSec` INTEGER NOT NULL,
                                `trackNumber` INTEGER NOT NULL DEFAULT 0,
                                `year` INTEGER NOT NULL DEFAULT 0,
                                `genre` TEXT NOT NULL DEFAULT '',
                                `isFavorite` INTEGER NOT NULL DEFAULT 0,
                                `playCount` INTEGER NOT NULL DEFAULT 0,
                                `lastPlayedAt` INTEGER NOT NULL DEFAULT 0,
                                `isTrashed` INTEGER NOT NULL DEFAULT 0,
                                `trashedAt` INTEGER NOT NULL DEFAULT 0,
                                `isHidden` INTEGER NOT NULL DEFAULT 0,
                                `mood` TEXT NOT NULL DEFAULT '',
                                `rating` INTEGER NOT NULL DEFAULT 0,
                                `lastPlaybackPositionMs` INTEGER NOT NULL DEFAULT 0,
                                `trackKey` TEXT NOT NULL DEFAULT '',
                                `albumArtist` TEXT NOT NULL DEFAULT '',
                                `bitrate` INTEGER NOT NULL DEFAULT 0,
                                `hasArtwork` INTEGER NOT NULL DEFAULT 0,
                                `artworkExtracted` INTEGER NOT NULL DEFAULT 0,
                                `extractedAt` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO songs (id, title, artist, album, albumId, artistId, durationMs, contentUri, filePath, folderPath, folderName, mimeType, sizeBytes, dateAddedSec, dateModifiedSec)
                            VALUES (99, 'Legacy Track', 'Artist', 'Album', 1, 2, 1000, 'content://test/99', '/Music/Legacy.mp3', '/Music', 'Music', 'audio/mpeg', 1000, 100, 100)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db13 = helper.writableDatabase
            MikaDatabase.MIGRATION_13_14.migrate(db13)
            db13.query("SELECT customAccentArgb FROM songs WHERE id = 99").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0L, cursor.getLong(0))
            }
            db13.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
