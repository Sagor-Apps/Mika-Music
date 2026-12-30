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
class DatabaseAndMigrationsRobolectricTest {

    @Test
    fun `database migration 1 to 2 adds trash columns cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS songs (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        MikaDatabase.MIGRATION_1_2.migrate(db)
        db.execSQL("INSERT INTO songs (id, title, isTrashed, trashedAt) VALUES (42, 'Song', 1, 9999)")
        val cursor = db.query("SELECT isTrashed, trashedAt FROM songs WHERE id = 42")
        assertNotNull(cursor)
        assertTrue(cursor.moveToFirst())
        assertEquals(1, cursor.getInt(0))
        assertEquals(9999L, cursor.getLong(1))
        cursor.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `database migration 2 to 3 adds genre column while preserving rows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_2_3_test.db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS songs (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, isTrashed INTEGER NOT NULL DEFAULT 0, trashedAt INTEGER NOT NULL DEFAULT 0)")
                db.execSQL("INSERT INTO songs (id, title, isTrashed, trashedAt) VALUES (7, 'Ambient Drift', 0, 0)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        MikaDatabase.MIGRATION_2_3.migrate(db)
        db.execSQL("UPDATE songs SET genre = 'Electronic' WHERE id = 7")
        val cursor = db.query("SELECT title, genre FROM songs WHERE id = 7")
        assertNotNull(cursor)
        assertTrue(cursor.moveToFirst())
        assertEquals("Ambient Drift", cursor.getString(0))
        assertEquals("Electronic", cursor.getString(1))
        cursor.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `database migration 3 to 4 creates track_tag_overrides table and persists overrides`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_3_4_test.db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS songs (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        MikaDatabase.MIGRATION_3_4.migrate(db)
        db.execSQL(
            """
            INSERT INTO track_tag_overrides (songId, title, artist, album, genre, year, trackNumber, customArtworkPath, artworkCleared, updatedAtMs)
            VALUES (99, 'Custom Title', 'Custom Artist', 'Custom Album', 'Lo-Fi', 2025, 3, '/tmp/cover_99.jpg', 0, 123456)
            """.trimIndent()
        )
        val cursor = db.query("SELECT title, artist, genre, year, trackNumber, customArtworkPath FROM track_tag_overrides WHERE songId = 99")
        assertNotNull(cursor)
        assertTrue(cursor.moveToFirst())
        assertEquals("Custom Title", cursor.getString(0))
        assertEquals("Custom Artist", cursor.getString(1))
        assertEquals("Lo-Fi", cursor.getString(2))
        assertEquals(2025, cursor.getInt(3))
        assertEquals(3, cursor.getInt(4))
        assertEquals("/tmp/cover_99.jpg", cursor.getString(5))
        cursor.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `database migration 4 to 5 creates performance indices and passes Room schema validation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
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
                        `trackNumber` INTEGER NOT NULL,
                        `year` INTEGER NOT NULL,
                        `genre` TEXT NOT NULL,
                        `playCount` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `hasLyrics` INTEGER NOT NULL,
                        `isTrashed` INTEGER NOT NULL,
                        `trashedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_songs_contentUri` ON `songs` (`contentUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_albumId` ON `songs` (`albumId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artistId` ON `songs` (`artistId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_folderPath` ON `songs` (`folderPath`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_songs` (
                        `playlistId` INTEGER NOT NULL,
                        `songId` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `songId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `play_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `songId` INTEGER NOT NULL,
                        `playedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE TABLE IF NOT EXISTS `search_history` (`query` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL, PRIMARY KEY(`query`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `saved_queue` (`positionIndex` INTEGER NOT NULL, `songId` INTEGER NOT NULL, PRIMARY KEY(`positionIndex`))")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_tag_overrides` (
                        `songId` INTEGER NOT NULL,
                        `title` TEXT,
                        `artist` TEXT,
                        `album` TEXT,
                        `genre` TEXT,
                        `year` INTEGER,
                        `trackNumber` INTEGER,
                        `customArtworkPath` TEXT,
                        `artworkCleared` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val v4Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        v4Helper.writableDatabase
        v4Helper.close()

        val roomDb = androidx.room.Room.databaseBuilder(context, MikaDatabase::class.java, dbName)
            .addMigrations(
                MikaDatabase.MIGRATION_4_5,
                MikaDatabase.MIGRATION_5_6,
                MikaDatabase.MIGRATION_6_7,
                MikaDatabase.MIGRATION_7_8,
                MikaDatabase.MIGRATION_8_9,
                MikaDatabase.MIGRATION_9_10,
                MikaDatabase.MIGRATION_10_11,
                MikaDatabase.MIGRATION_11_12,
                MikaDatabase.MIGRATION_12_13,
                MikaDatabase.MIGRATION_13_14,
                MikaDatabase.MIGRATION_14_15,
                MikaDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.mikaDao()
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 55L,
                        title = "Indexed Track",
                        artist = "Mika",
                        album = "Vault",
                        albumId = 1L,
                        artistId = 1L,
                        durationMs = 120_000L,
                        contentUri = "content://media/external/audio/media/55",
                        filePath = "/music/indexed.mp3",
                        folderPath = "/music",
                        folderName = "music",
                        mimeType = "audio/mpeg",
                        sizeBytes = 1024L,
                        dateAddedSec = 100L,
                        dateModifiedSec = 100L,
                        isFavorite = true
                    )
                )
            )
            assertEquals(1, dao.getAllSongsOnce().size)

            val sqliteDb = roomDb.openHelper.writableDatabase
            val indexNames = mutableSetOf<String>()
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='index'").use { cursor ->
                while (cursor.moveToNext()) {
                    indexNames += cursor.getString(0)
                }
            }
            assertTrue(
                indexNames.containsAll(
                    listOf(
                        "index_songs_isTrashed",
                        "index_songs_isHidden",
                        "index_songs_isFavorite",
                        "index_songs_lastPlayedAt",
                        "index_songs_playCount",
                        "index_songs_dateAddedSec",
                        "index_play_history_playedAt"
                    )
                )
            )
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `loadSavedQueue preserves custom tag overrides`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val repo = MusicRepository(context, dao, SettingsDataStore(context))
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 202L,
                        title = "Raw Title",
                        artist = "Raw Artist",
                        album = "Raw Album",
                        albumId = 2L,
                        artistId = 3L,
                        durationMs = 210_000L,
                        contentUri = "content://media/external/audio/media/202",
                        filePath = "/music/track_202.mp3",
                        folderPath = "/music",
                        folderName = "music",
                        mimeType = "audio/mpeg",
                        sizeBytes = 2048L,
                        dateAddedSec = 500L,
                        dateModifiedSec = 500L
                    )
                )
            )
            dao.upsertTagOverrides(
                listOf(
                    TrackTagOverrideEntity(
                        songId = 202L,
                        title = "Edited Title",
                        artist = "Edited Artist",
                        album = "Edited Album",
                        updatedAtMs = 900_000L
                    )
                )
            )
            dao.saveQueue(listOf(202L))

            val restoredQueue = repo.loadSavedQueue()
            assertEquals(1, restoredQueue.size)
            assertEquals("Edited Title", restoredQueue.first().title)
            assertEquals("Edited Artist", restoredQueue.first().artist)
            assertEquals("Edited Album", restoredQueue.first().album)
        } finally {
            db.close()
        }
    }

    @Test
    fun `database migration 6 to 7 adds mood and rating columns cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(6) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS songs (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
                db.execSQL("INSERT INTO songs (id, title) VALUES (11, 'Evening Breeze')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        MikaDatabase.MIGRATION_6_7.migrate(db)
        db.execSQL("UPDATE songs SET mood = 'Chill', rating = 5 WHERE id = 11")
        val cursor = db.query("SELECT title, mood, rating FROM songs WHERE id = 11")
        assertNotNull(cursor)
        assertTrue(cursor.moveToFirst())
        assertEquals("Evening Breeze", cursor.getString(0))
        assertEquals("Chill", cursor.getString(1))
        assertEquals(5, cursor.getInt(2))
        cursor.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `repository detects duplicate tracks and persists mood and rating`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val repo = MusicRepository(context, dao, SettingsDataStore(context))
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 1L,
                        title = "Same Track",
                        artist = "Same Artist",
                        album = "Album",
                        albumId = 1L,
                        artistId = 1L,
                        durationMs = 200_000L,
                        contentUri = "content://media/external/audio/media/1",
                        filePath = "/music/a/same_track.mp3",
                        folderPath = "/music/a",
                        folderName = "a",
                        mimeType = "audio/mpeg",
                        sizeBytes = 5_000_000L,
                        dateAddedSec = 100L,
                        dateModifiedSec = 100L
                    ),
                    SongEntity(
                        id = 2L,
                        title = "Same Track",
                        artist = "Same Artist",
                        album = "Album",
                        albumId = 1L,
                        artistId = 1L,
                        durationMs = 200_200L,
                        contentUri = "content://media/external/audio/media/2",
                        filePath = "/music/b/same_track_copy.mp3",
                        folderPath = "/music/b",
                        folderName = "b",
                        mimeType = "audio/mpeg",
                        sizeBytes = 5_000_000L,
                        dateAddedSec = 200L,
                        dateModifiedSec = 200L
                    )
                )
            )
            repo.setSongMood(1L, "Late Night")
            repo.setSongRating(1L, 4)

            val updated = dao.getSongById(1L)
            assertNotNull(updated)
            assertEquals("Late Night", updated?.mood)
            assertEquals(4, updated?.rating)

            val duplicates = repo.findDuplicateGroups()
            assertEquals(1, duplicates.size)
            assertEquals(2, duplicates.first().songs.size)
            assertTrue(duplicates.first().reclaimableBytes >= 5_000_000L)
        } finally {
            db.close()
        }
    }

    @Test
    fun `database migration 7 to 8 adds lastPlaybackPositionMs and preserves rows`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(7) {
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
                        `trackNumber` INTEGER NOT NULL,
                        `year` INTEGER NOT NULL,
                        `genre` TEXT NOT NULL,
                        `playCount` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `hasLyrics` INTEGER NOT NULL,
                        `isTrashed` INTEGER NOT NULL,
                        `trashedAt` INTEGER NOT NULL,
                        `isHidden` INTEGER NOT NULL DEFAULT 0,
                        `mood` TEXT NOT NULL DEFAULT '',
                        `rating` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_songs_contentUri` ON `songs` (`contentUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_albumId` ON `songs` (`albumId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artistId` ON `songs` (`artistId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_folderPath` ON `songs` (`folderPath`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isTrashed` ON `songs` (`isTrashed`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isHidden` ON `songs` (`isHidden`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isFavorite` ON `songs` (`isFavorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_lastPlayedAt` ON `songs` (`lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_playCount` ON `songs` (`playCount`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_dateAddedSec` ON `songs` (`dateAddedSec`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_songs` (`playlistId` INTEGER NOT NULL, `songId` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `songId`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `play_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `songId` INTEGER NOT NULL, `playedAt` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_history_playedAt` ON `play_history` (`playedAt`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `search_history` (`query` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL, PRIMARY KEY(`query`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `saved_queue` (`positionIndex` INTEGER NOT NULL, `songId` INTEGER NOT NULL, PRIMARY KEY(`positionIndex`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `track_tag_overrides` (`songId` INTEGER NOT NULL, `title` TEXT, `artist` TEXT, `album` TEXT, `genre` TEXT, `year` INTEGER, `trackNumber` INTEGER, `customArtworkPath` TEXT, `artworkCleared` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`songId`))")
                db.execSQL(
                    """
                    INSERT INTO songs (
                        id, title, artist, album, albumId, artistId, durationMs, contentUri,
                        filePath, folderPath, folderName, mimeType, sizeBytes, dateAddedSec,
                        dateModifiedSec, trackNumber, year, genre, playCount, lastPlayedAt,
                        isFavorite, hasLyrics, isTrashed, trashedAt, isHidden, mood, rating
                    ) VALUES (
                        77, 'Long Mix', 'DJ Mika', 'Sessions', 1, 1, 900000,
                        'content://media/external/audio/media/77', '/music/mix.mp3', '/music',
                        'music', 'audio/mpeg', 2048, 100, 100, 1, 2025, 'Electronic',
                        3, 500, 1, 0, 0, 0, 0, 'Focus', 5
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val v7Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        v7Helper.writableDatabase
        v7Helper.close()

        val roomDb = androidx.room.Room.databaseBuilder(context, MikaDatabase::class.java, dbName)
            .addMigrations(
                MikaDatabase.MIGRATION_7_8,
                MikaDatabase.MIGRATION_8_9,
                MikaDatabase.MIGRATION_9_10,
                MikaDatabase.MIGRATION_10_11,
                MikaDatabase.MIGRATION_11_12,
                MikaDatabase.MIGRATION_12_13,
                MikaDatabase.MIGRATION_13_14,
                MikaDatabase.MIGRATION_14_15,
                MikaDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.mikaDao()
            val preserved = dao.getSongById(77L)
            assertNotNull(preserved)
            assertEquals("Long Mix", preserved?.title)
            assertEquals(0L, preserved?.lastPlaybackPositionMs)

            dao.updatePlaybackPosition(77L, 123_456L)
            assertEquals(123_456L, dao.getPlaybackPosition(77L))
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun `repository saves and retrieves per-song playback position`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 101L,
                        title = "Podcast Episode",
                        artist = "Host",
                        album = "Shows",
                        albumId = 10L,
                        artistId = 20L,
                        durationMs = 1_200_000L,
                        contentUri = "content://media/external/audio/media/101",
                        filePath = "/music/podcast.mp3",
                        folderPath = "/music",
                        folderName = "music",
                        mimeType = "audio/mpeg",
                        sizeBytes = 4096L,
                        dateAddedSec = 100L,
                        dateModifiedSec = 100L
                    )
                )
            )
            val repo = MusicRepository(context, dao, SettingsDataStore(context))
            repo.saveSongPlaybackPosition(101L, 456_789L)
            assertEquals(456_789L, repo.getSongPlaybackPosition(101L))
            repo.saveSongPlaybackPosition(101L, 0L)
            assertEquals(0L, repo.getSongPlaybackPosition(101L))
        } finally {
            db.close()
        }
    }

    @Test
    fun `repository tag clear increments tagRevision and renameSongFile renames real temp file`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.mikaDao()
        val repo = MusicRepository(context, dao, SettingsDataStore(context))

        val tempDir = File(context.cacheDir, "rename_test_${System.currentTimeMillis()}").apply { mkdirs() }
        val originalFile = File(tempDir, "old_track_name.mp3").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        dao.upsertSongs(
            listOf(
                SongEntity(
                    id = 901L,
                    title = "Old Title",
                    artist = "Old Artist",
                    album = "Old Album",
                    albumId = 10L,
                    artistId = 20L,
                    durationMs = 120_000L,
                    contentUri = originalFile.toURI().toString(),
                    filePath = originalFile.absolutePath,
                    folderPath = tempDir.absolutePath,
                    folderName = tempDir.name,
                    mimeType = "audio/mpeg",
                    sizeBytes = 4L,
                    dateAddedSec = 100L,
                    dateModifiedSec = 100L,
                    trackNumber = 3,
                    year = 2022,
                    genre = "Rock"
                )
            )
        )

        val updated = repo.updateSongTagsAndArtwork(
            songIds = listOf(901L),
            title = "New Title",
            artist = "New Artist",
            album = "New Album",
            genre = "",
            year = 0,
            trackNumber = 0
        )
        assertEquals(1, updated.size)
        val edited = updated.first()
        assertEquals("New Title", edited.title)
        assertEquals("", edited.genre)
        assertEquals(0, edited.year)
        assertEquals(0, edited.trackNumber)
        assertTrue(edited.tagRevision > 0L)

        val renameResult = repo.renameSongFile(edited, "fresh_renamed_song")
        assertTrue(renameResult is MusicRepository.RenameTrackResult.Renamed)
        val renamedSong = (renameResult as MusicRepository.RenameTrackResult.Renamed).song
        assertEquals("fresh_renamed_song.mp3", File(renamedSong.filePath).name)
        assertTrue(File(renamedSong.filePath).exists())
        assertFalse(originalFile.exists())

        tempDir.deleteRecursively()
        db.close()
    }

    @Test
    fun `database migration 8 to 9 creates composite song query indices without losing rows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "mika_migration_8_9_test.db"
        context.deleteDatabase(dbName)
        var openedHelper: SupportSQLiteOpenHelper? = null
        try {
            val callback = object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS songs (
                            id INTEGER NOT NULL PRIMARY KEY,
                            title TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            album TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            artistId INTEGER NOT NULL,
                            durationMs INTEGER NOT NULL,
                            contentUri TEXT NOT NULL,
                            filePath TEXT NOT NULL,
                            folderPath TEXT NOT NULL,
                            folderName TEXT NOT NULL,
                            mimeType TEXT NOT NULL,
                            sizeBytes INTEGER NOT NULL,
                            dateAddedSec INTEGER NOT NULL,
                            dateModifiedSec INTEGER NOT NULL,
                            trackNumber INTEGER NOT NULL DEFAULT 0,
                            year INTEGER NOT NULL DEFAULT 0,
                            genre TEXT NOT NULL DEFAULT '',
                            bitrateKbps INTEGER NOT NULL DEFAULT 0,
                            sampleRateHz INTEGER NOT NULL DEFAULT 0,
                            hasLyrics INTEGER NOT NULL DEFAULT 0,
                            playCount INTEGER NOT NULL DEFAULT 0,
                            lastPlayedAt INTEGER NOT NULL DEFAULT 0,
                            isFavorite INTEGER NOT NULL DEFAULT 0,
                            isHidden INTEGER NOT NULL DEFAULT 0,
                            mood TEXT NOT NULL DEFAULT '',
                            rating INTEGER NOT NULL DEFAULT 0,
                            isTrashed INTEGER NOT NULL DEFAULT 0,
                            trashedAt INTEGER NOT NULL DEFAULT 0,
                            tagRevision INTEGER NOT NULL DEFAULT 0,
                            lastPlaybackPositionMs INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO songs (id, title, artist, album, albumId, artistId, durationMs, contentUri, filePath, folderPath, folderName, mimeType, sizeBytes, dateAddedSec, dateModifiedSec, isFavorite) VALUES (42, 'Index Track', 'Artist', 'Album', 1, 2, 180000, 'content://media/42', '/music/42.mp3', '/music', 'music', 'audio/mpeg', 2048, 1000, 1000, 1)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(callback)
                    .build()
            )
            openedHelper = helper
            val db = helper.writableDatabase
            MikaDatabase.MIGRATION_8_9.migrate(db)

            val indexNames = mutableSetOf<String>()
            db.query("PRAGMA index_list('songs')").use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) {
                    indexNames.add(cursor.getString(nameCol))
                }
            }
            assertTrue(indexNames.contains("index_songs_isTrashed_isHidden_dateAddedSec"))
            assertTrue(indexNames.contains("index_songs_isTrashed_isHidden_lastPlayedAt"))
            assertTrue(indexNames.contains("index_songs_isTrashed_isHidden_playCount_lastPlayedAt"))
            assertTrue(indexNames.contains("index_songs_isTrashed_isHidden_isFavorite"))

            db.query("SELECT title, isFavorite FROM songs WHERE id = 42").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Index Track", c.getString(0))
                assertEquals(1, c.getInt(1))
            }
        } finally {
            openedHelper?.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `playlist totalDurationMs memoizes song durations accurately`() {
        val songs = listOf(
            sampleHomeSong(1L, "A", 1L, "Art", 1L, "Alb", 0, 0L, 1L, "", 0).copy(durationMs = 120_000L),
            sampleHomeSong(2L, "B", 1L, "Art", 1L, "Alb", 0, 0L, 2L, "", 0).copy(durationMs = 240_500L)
        )
        val playlist = dev.sagor.mika.model.Playlist(
            id = 10L,
            name = "Mix",
            songs = songs,
            createdAt = 1_000L,
            lastPlayedAt = 2_000L
        )
        assertEquals(360_500L, playlist.totalDurationMs)
        assertEquals(360_500L, playlist.totalDurationMs)
    }

    @Test
    fun `database migration 9 to 10 adds per-track cache columns and preserves rows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_9_10_test.db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(9) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS songs (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, artist TEXT NOT NULL DEFAULT '', album TEXT NOT NULL DEFAULT '')")
                db.execSQL("INSERT INTO songs (id, title, artist, album) VALUES (77, 'Midnight Cache', 'Mika', 'Vault')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val db = helper.writableDatabase
        MikaDatabase.MIGRATION_9_10.migrate(db)
        val cursor = db.query(
            "SELECT title, trackKey, albumArtist, bitrate, hasArtwork, artworkExtracted, extractedAt FROM songs WHERE id = 77"
        )
        assertTrue(cursor.moveToFirst())
        assertEquals("Midnight Cache", cursor.getString(0))
        assertEquals("", cursor.getString(1))
        assertEquals("", cursor.getString(2))
        assertEquals(0, cursor.getInt(3))
        assertEquals(0, cursor.getInt(4))
        assertEquals(0, cursor.getInt(5))
        assertEquals(0L, cursor.getLong(6))
        cursor.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migration 10 to 11 creates videos table and indices cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_10_11_test_${System.currentTimeMillis()}.db"
        val v10Db = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(10) {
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
                                `trackNumber` INTEGER NOT NULL,
                                `year` INTEGER NOT NULL,
                                `genre` TEXT NOT NULL,
                                `playCount` INTEGER NOT NULL,
                                `lastPlayedAt` INTEGER NOT NULL,
                                `isFavorite` INTEGER NOT NULL,
                                `hasLyrics` INTEGER NOT NULL,
                                `isTrashed` INTEGER NOT NULL,
                                `trashedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_songs_contentUri` ON `songs` (`contentUri`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_albumId` ON `songs` (`albumId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artistId` ON `songs` (`artistId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_folderPath` ON `songs` (`folderPath`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `playlists` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `lastPlayedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `playlist_songs` (
                                `playlistId` INTEGER NOT NULL,
                                `songId` INTEGER NOT NULL,
                                `sortOrder` INTEGER NOT NULL,
                                PRIMARY KEY(`playlistId`, `songId`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `play_history` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `songId` INTEGER NOT NULL,
                                `playedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE TABLE IF NOT EXISTS `search_history` (`query` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL, PRIMARY KEY(`query`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `saved_queue` (`positionIndex` INTEGER NOT NULL, `songId` INTEGER NOT NULL, PRIMARY KEY(`positionIndex`))")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `track_tag_overrides` (
                                `songId` INTEGER NOT NULL,
                                `title` TEXT,
                                `artist` TEXT,
                                `album` TEXT,
                                `genre` TEXT,
                                `year` INTEGER,
                                `trackNumber` INTEGER,
                                `customArtworkPath` TEXT,
                                `artworkCleared` INTEGER NOT NULL,
                                `updatedAtMs` INTEGER NOT NULL,
                                PRIMARY KEY(`songId`)
                            )
                            """.trimIndent()
                        )
                        MikaDatabase.MIGRATION_4_5.migrate(db)
                        MikaDatabase.MIGRATION_5_6.migrate(db)
                        MikaDatabase.MIGRATION_6_7.migrate(db)
                        MikaDatabase.MIGRATION_7_8.migrate(db)
                        MikaDatabase.MIGRATION_8_9.migrate(db)
                        MikaDatabase.MIGRATION_9_10.migrate(db)
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        v10Db.writableDatabase.close()
        v10Db.close()

        val roomDb = Room.databaseBuilder(context, MikaDatabase::class.java, dbName)
            .addMigrations(
                MikaDatabase.MIGRATION_10_11,
                MikaDatabase.MIGRATION_11_12,
                MikaDatabase.MIGRATION_12_13,
                MikaDatabase.MIGRATION_13_14,
                MikaDatabase.MIGRATION_14_15,
                MikaDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.mikaDao()
            val v = dev.sagor.mika.data.db.VideoEntity(
                id = "content://media/external/video/media/90",
                contentUri = "content://media/external/video/media/90",
                title = "Sunset",
                durationMs = 45_000L,
                width = 1920,
                height = 1080,
                sizeBytes = 5_000_000L,
                mimeType = "video/mp4",
                folderName = "Movies",
                dateAddedSec = 500L,
                dateModifiedSec = 510L,
                lastPositionMs = 12_500L,
                lastPlayedAt = 999L
            )
            dao.upsertVideos(listOf(v))
            val loaded = dao.getAllVideosOnce()
            assertEquals(1, loaded.size)
            assertEquals(12_500L, loaded.first().lastPositionMs)
            assertEquals(510L, loaded.first().dateModifiedSec)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `VideoLibrarySync incremental diff preserves resume state and removes vanished videos`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val v1 = dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord(
                item = dev.sagor.mika.model.VideoItem(
                    id = "content://media/external/video/media/1",
                    contentUri = "content://media/external/video/media/1",
                    title = "Clip One",
                    durationMs = 60_000L,
                    width = 1280,
                    height = 720,
                    sizeBytes = 1024L,
                    mimeType = "video/mp4",
                    folderName = "Movies",
                    dateAddedSec = 100L
                ),
                dateModifiedSec = 100L
            )
            val v2 = dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord(
                item = dev.sagor.mika.model.VideoItem(
                    id = "content://media/external/video/media/2",
                    contentUri = "content://media/external/video/media/2",
                    title = "Clip Two",
                    durationMs = 30_000L,
                    width = 1280,
                    height = 720,
                    sizeBytes = 2048L,
                    mimeType = "video/mp4",
                    folderName = "Camera",
                    dateAddedSec = 200L
                ),
                dateModifiedSec = 200L
            )
            val v3 = dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord(
                item = dev.sagor.mika.model.VideoItem(
                    id = "content://media/external/video/media/3",
                    contentUri = "content://media/external/video/media/3",
                    title = "Clip Three",
                    durationMs = 90_000L,
                    width = 1920,
                    height = 1080,
                    sizeBytes = 4096L,
                    mimeType = "video/mp4",
                    folderName = "Downloads",
                    dateAddedSec = 300L
                ),
                dateModifiedSec = 300L
            )

            var currentRecords = listOf(v1, v2)
            val provider = object : dev.sagor.mika.media.VideoLibrarySync.SyncSourceProvider {
                override suspend fun loadTrashedUris(context: Context) = emptySet<String>()
                override suspend fun queryMediaStoreRecords(context: Context) = currentRecords
                override suspend fun queryMediaStoreFileRecords(context: Context, alreadyCollectedUris: Set<String>) =
                    emptyList<dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord>()
                override fun getVideoTreeUris(context: Context, settings: dev.sagor.mika.model.AppSettings, deepScan: Boolean) =
                    emptySet<String>()
                override suspend fun collectSafCandidates(
                    context: Context,
                    treeUris: Set<String>,
                    obeyNoMedia: Boolean,
                    excludedFolderNames: Set<String>,
                    blacklist: Set<String>
                ) = emptyList<dev.sagor.mika.media.VideoScanner.SafCandidateRecord>()
                override suspend fun probeSafCandidate(context: Context, candidate: dev.sagor.mika.media.VideoScanner.SafCandidateRecord) =
                    error("Unused")
                override fun getPickedUris(context: Context) = emptySet<String>()
                override fun inspectPickedHeader(context: Context, uri: android.net.Uri) =
                    dev.sagor.mika.media.VideoScanner.PickedUriHeader(false, "", 0L, 0L)
                override suspend fun probePickedUri(
                    context: Context,
                    uri: android.net.Uri,
                    fallbackTitle: String?,
                    fallbackSize: Long,
                    fallbackDateSec: Long
                ) = null
                override fun removePersistedVideoUri(context: Context, uriStr: String) = Unit
                override suspend fun findPublicVideoFiles(
                    context: Context,
                    obeyNoMedia: Boolean,
                    excludedFolders: Set<String>,
                    blacklist: Set<String>
                ) = emptyList<File>()
                override suspend fun probeFileVideo(context: Context, file: File) = null
            }

            dev.sagor.mika.media.VideoLibrarySync.syncInternal(
                context = context,
                dao = dao,
                settingsProvider = { dev.sagor.mika.model.AppSettings() },
                deepScan = false,
                sourceProvider = provider
            )
            assertEquals(2, dao.getAllVideosOnce().size)

            dao.updateVideoPlaybackProgress(v1.item.contentUri, 42_000L, 8888L)

            // v1 updated (title/dateModified), v2 deleted, v3 added
            val v1Updated = v1.copy(
                item = v1.item.copy(title = "Clip One Edited"),
                dateModifiedSec = 500L
            )
            currentRecords = listOf(v1Updated, v3)
            dev.sagor.mika.media.VideoLibrarySync.syncInternal(
                context = context,
                dao = dao,
                settingsProvider = { dev.sagor.mika.model.AppSettings() },
                deepScan = false,
                sourceProvider = provider
            )

            val allAfter = dao.getAllVideosOnce().associateBy { it.contentUri }
            assertEquals(2, allAfter.size)
            assertFalse(v2.item.contentUri in allAfter)
            assertTrue(v3.item.contentUri in allAfter)
            assertEquals("Clip One Edited", allAfter[v1.item.contentUri]?.title)
            assertEquals(42_000L, allAfter[v1.item.contentUri]?.lastPositionMs)
            assertEquals(8888L, allAfter[v1.item.contentUri]?.lastPlayedAt)
        } finally {
            db.close()
        }
    }

    @Test
    fun `VideoLibrarySync coalesces overlapping triggers without cancelling running pass and rethrows CancellationException`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val firstPassGate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val firstPassEntered = kotlinx.coroutines.CompletableDeferred<Unit>()
            var passCount = 0
            val deepFlags = mutableListOf<Boolean>()

            val coalescingProvider = object : dev.sagor.mika.media.VideoLibrarySync.SyncSourceProvider {
                override suspend fun loadTrashedUris(context: Context) = emptySet<String>()
                override suspend fun queryMediaStoreRecords(context: Context): List<dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord> {
                    passCount++
                    if (passCount == 1) {
                        firstPassEntered.complete(Unit)
                        firstPassGate.await()
                    }
                    return emptyList()
                }
                override suspend fun queryMediaStoreFileRecords(context: Context, alreadyCollectedUris: Set<String>) =
                    emptyList<dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord>()
                override fun getVideoTreeUris(context: Context, settings: dev.sagor.mika.model.AppSettings, deepScan: Boolean): Set<String> {
                    deepFlags += deepScan
                    return emptySet()
                }
                override suspend fun collectSafCandidates(
                    context: Context,
                    treeUris: Set<String>,
                    obeyNoMedia: Boolean,
                    excludedFolderNames: Set<String>,
                    blacklist: Set<String>
                ) = emptyList<dev.sagor.mika.media.VideoScanner.SafCandidateRecord>()
                override suspend fun probeSafCandidate(context: Context, candidate: dev.sagor.mika.media.VideoScanner.SafCandidateRecord) =
                    error("Unused")
                override fun getPickedUris(context: Context) = emptySet<String>()
                override fun inspectPickedHeader(context: Context, uri: android.net.Uri) =
                    dev.sagor.mika.media.VideoScanner.PickedUriHeader(false, "", 0L, 0L)
                override suspend fun probePickedUri(
                    context: Context,
                    uri: android.net.Uri,
                    fallbackTitle: String?,
                    fallbackSize: Long,
                    fallbackDateSec: Long
                ) = null
                override fun removePersistedVideoUri(context: Context, uriStr: String) = Unit
                override suspend fun findPublicVideoFiles(
                    context: Context,
                    obeyNoMedia: Boolean,
                    excludedFolders: Set<String>,
                    blacklist: Set<String>
                ): List<File> = emptyList()
                override suspend fun probeFileVideo(context: Context, file: File) = null
            }

            val firstJob = async {
                dev.sagor.mika.media.VideoLibrarySync.syncInternal(
                    context = context,
                    dao = dao,
                    settingsProvider = { dev.sagor.mika.model.AppSettings() },
                    deepScan = false,
                    sourceProvider = coalescingProvider
                )
            }
            firstPassEntered.await()
            assertTrue(dev.sagor.mika.media.VideoLibrarySync.isSyncing.value)

            // Trigger twice while pass 1 is active: second promotes dirty flag to deepScan=true
            dev.sagor.mika.media.VideoLibrarySync.syncInternal(
                context = context,
                dao = dao,
                settingsProvider = { dev.sagor.mika.model.AppSettings() },
                deepScan = false,
                sourceProvider = coalescingProvider
            )
            dev.sagor.mika.media.VideoLibrarySync.syncInternal(
                context = context,
                dao = dao,
                settingsProvider = { dev.sagor.mika.model.AppSettings() },
                deepScan = true,
                sourceProvider = coalescingProvider
            )
            firstPassGate.complete(Unit)
            firstJob.await()

            assertFalse(firstJob.isCancelled)
            assertEquals(2, passCount)
            assertEquals(listOf(false, true), deepFlags)
            assertFalse(dev.sagor.mika.media.VideoLibrarySync.isSyncing.value)

            // CancellationException must propagate and reset isSyncing
            val cancellingProvider = object : dev.sagor.mika.media.VideoLibrarySync.SyncSourceProvider by coalescingProvider {
                override suspend fun queryMediaStoreRecords(context: Context): List<dev.sagor.mika.media.VideoScanner.MediaStoreVideoRecord> {
                    throw kotlinx.coroutines.CancellationException("cancelled")
                }
            }
            var threwCancellation = false
            try {
                dev.sagor.mika.media.VideoLibrarySync.syncInternal(
                    context = context,
                    dao = dao,
                    settingsProvider = { dev.sagor.mika.model.AppSettings() },
                    deepScan = false,
                    sourceProvider = cancellingProvider
                )
            } catch (_: kotlinx.coroutines.CancellationException) {
                threwCancellation = true
            }
            assertTrue(threwCancellation)
            assertFalse(dev.sagor.mika.media.VideoLibrarySync.isSyncing.value)
        } finally {
            db.close()
        }
    }

}
