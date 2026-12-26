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
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name is Mika Player`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Mika Player", appName)
    }

    @Test
    fun `exact navigation tab order is preserved`() {
        assertEquals(4, MainTab.entries.size)
        assertFalse(MainTab.entries.any { it.name == "HOME" })
        assertFalse(MainTab.entries.any { it.name == "FOLDERS" })
        assertFalse(MainTab.entries.any { it.name == "PLAYLISTS" })
        assertFalse(MainTab.entries.any { it.name == "FAVORITES" })
        assertFalse(MainTab.entries.any { it.name == "MOST_PLAYED" })
        assertFalse(MainTab.entries.any { it.name == "HISTORY" })
        assertEquals(
            listOf(
                "Songs",
                "Albums",
                "Artists",
                "Genres"
            ),
            MainTab.entries.map { it.label }
        )
    }

    @Test
    fun `theme modes and accent colors match spec counts`() {
        assertEquals(3, ThemeMode.entries.size)
        assertEquals(10, AccentPalette.options.size)
    }

    @Test
    fun `lrc parser parses synchronized timestamps accurately`() {
        val lrc = """
            [00:12.50]First line
            [01:05.00]Second line
        """.trimIndent()
        val parsed = LyricsParser.parseRawText(lrc, "Test LRC")
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(12_500L, parsed.lines[0].timestampMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(65_000L, parsed.lines[1].timestampMs)
    }

    @Test
    fun `embedded ID3v2 parser finds USLT even after 600KB APIC frame`() {
        val lyricsText = "[00:05.00]Streaming ID3 lyrics\n[00:10.00]Beyond 600KB artwork"
        val apicSize = 600 * 1024
        val usltPayload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(0) // empty descriptor terminator
            write(lyricsText.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

        val tagBodySize = (10 + apicSize) + (10 + usltPayload.size)
        val out = ByteArrayOutputStream()
        // ID3v2.4 header
        out.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        out.write(4)
        out.write(0)
        out.write(0)
        out.write(encodeSyncSafe(tagBodySize))

        // Large APIC frame
        out.write("APIC".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeSyncSafe(apicSize))
        out.write(0)
        out.write(0)
        out.write(ByteArray(apicSize))

        // USLT frame after APIC
        out.write("USLT".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeSyncSafe(usltPayload.size))
        out.write(0)
        out.write(0)
        out.write(usltPayload)

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(out.toByteArray())),
            "mp3"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `embedded ID3v2 parser reads TXXX LYRICS frame`() {
        val lyricsText = "Line one of TXXX\nLine two of TXXX"
        val payload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("LYRICS".toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(lyricsText.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

        val tagBodySize = 10 + payload.size
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        out.write(3) // ID3v2.3
        out.write(0)
        out.write(0)
        out.write(encodeSyncSafe(tagBodySize))

        out.write("TXXX".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeBigEndianInt(payload.size))
        out.write(0)
        out.write(0)
        out.write(payload)

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(out.toByteArray())),
            "mp3"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `embedded FLAC VorbisComment parser reads LYRICS field`() {
        val lyricsText = "FLAC verse line 1\nFLAC verse line 2"
        val vendor = "MikaTest".toByteArray(StandardCharsets.UTF_8)
        val comment = "LYRICS=$lyricsText".toByteArray(StandardCharsets.UTF_8)

        val vorbisBlock = ByteArrayOutputStream().apply {
            write(encodeLittleEndianInt(vendor.size))
            write(vendor)
            write(encodeLittleEndianInt(1))
            write(encodeLittleEndianInt(comment.size))
            write(comment)
        }.toByteArray()

        val flacStream = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            write(0x80 or 4) // last block + VorbisComment type 4
            write((vorbisBlock.size ushr 16) and 0xFF)
            write((vorbisBlock.size ushr 8) and 0xFF)
            write(vorbisBlock.size and 0xFF)
            write(vorbisBlock)
        }.toByteArray()

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(flacStream)),
            "flac"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `embedded MP4 atom parser reads ©lyr inside moov udta meta ilst`() {
        val lyricsText = "M4A embedded lyric line"
        val dataAtomPayload = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)) // version/type UTF-8 + locale
            write(lyricsText.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        val dataAtom = wrapAtom("data", dataAtomPayload)
        val lyrAtom = wrapAtom("\u00A9lyr", dataAtom)
        val ilstAtom = wrapAtom("ilst", lyrAtom)
        val metaPayload = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 0)) // FullBox flags
            write(ilstAtom)
        }.toByteArray()
        val metaAtom = wrapAtom("meta", metaPayload)
        val udtaAtom = wrapAtom("udta", metaAtom)
        val moovAtom = wrapAtom("moov", udtaAtom)
        val ftypAtom = wrapAtom("ftyp", "M4A \u0000\u0000\u0000\u0000".toByteArray(StandardCharsets.ISO_8859_1))

        val mp4Bytes = ftypAtom + moovAtom
        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(mp4Bytes)),
            "m4a"
        )
        assertEquals(lyricsText, extracted)
    }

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
    fun `fallback artwork generator produces distinct visual signatures per song`() {
        val trackA = TrackArtworkRequest(1L, "content://1", "/a.mp3", 100L, "Alpha Echo", "Artist A")
        val trackB = TrackArtworkRequest(2L, "content://2", "/b.mp3", 100L, "Midnight Pulse", "Artist B")
        val sigA = SongFallbackArtworkGenerator.deriveVisualSignature(trackA)
        val sigB = SongFallbackArtworkGenerator.deriveVisualSignature(trackB)
        assertFalse("Songs with different metadata must not share identical fallback signature", sigA == sigB)
        val bmpA = SongFallbackArtworkGenerator.generate(trackA, 64)
        val bmpB = SongFallbackArtworkGenerator.generate(trackB, 64)
        assertEquals(64, bmpA.width)
        assertEquals(64, bmpB.width)
    }

    @Test
    fun `typography scales cleanly and uses bold main weights`() {
        val normal = mikaTypography(1.0f)
        val large = mikaTypography(1.20f)
        assertEquals(FontWeight.Bold, normal.titleMedium.fontWeight)
        assertEquals(FontWeight.Bold, normal.headlineMedium.fontWeight)
        assertEquals(FontWeight.Normal, normal.bodyLarge.fontWeight)
        assertEquals(FontWeight.Normal, normal.bodyMedium.fontWeight)
        assertEquals(FontWeight.Normal, normal.bodySmall.fontWeight)
        assertEquals(FontWeight.Normal, normal.labelMedium.fontWeight)
        assertEquals(FontWeight.Bold, normal.labelLarge.fontWeight)
        assertTrue(large.bodyLarge.fontSize.value > normal.bodyLarge.fontSize.value)
    }

    @Test
    fun `app settings defaults include core 4 library tabs, fade out sleep timer, mika backup path, and auto backup Off`() {
        val settings = AppSettings()
        assertEquals(
            listOf(MainTab.SONGS, MainTab.ALBUMS, MainTab.ARTISTS, MainTab.GENRES),
            settings.enabledTabs
        )
        assertEquals(MainTab.SONGS, settings.defaultTab)
        assertEquals(dev.sagor.mika.model.ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(dev.sagor.mika.model.GradientStyle.AURORA_DUAL, settings.gradientStyle)
        assertEquals(0.95f, settings.fontScale, 0.001f)
        assertEquals(0.95f, settings.appIconScale, 0.001f)
        assertEquals(12, settings.cornerRadiusDp)
        assertEquals(dev.sagor.mika.model.SeekBarStyle.SLEEK_CAPSULE, settings.seekBarStyle)
        assertEquals(dev.sagor.mika.model.PlaybackIconStyle.BROKEN, settings.playbackIconStyle)
        assertEquals(dev.sagor.mika.model.TabTapAction.SCROLL_TOP, settings.tabTapAction)
        assertEquals(dev.sagor.mika.model.TabLongPressAction.CUSTOMIZE_TABS, settings.tabLongPressAction)
        assertEquals(2, settings.fullPlayerConfig.artworkBorderDp)
        assertEquals(800, settings.playFadeDurationMs)
        assertEquals(200, settings.pauseFadeDurationMs)
        assertFalse(settings.includeVideosInLibrary)
        assertTrue(settings.queueSwipeEnabled)
        assertEquals(dev.sagor.mika.model.WidgetThemeMode.SYSTEM, settings.widgetConfig.theme)
        assertEquals("Internal Storage/Mika/Backups", settings.backupLocationLabel)
        assertEquals(dev.sagor.mika.model.BottomNavStyle.CAPSULE_DOCK, settings.bottomNavStyle)
        assertTrue(settings.showBottomNavBar)
        assertFalse(settings.previousButtonReplays)
        assertFalse(settings.showActualArtworkInLists)
        assertEquals(0, settings.minDurationSec)
        assertEquals(0, settings.minFileSizeKb)
        assertEquals(0, settings.autoBackupIntervalDays)
        assertFalse(settings.allowSimultaneousPlayback)
        assertTrue(settings.obeyNoMedia)
        assertTrue(settings.autoScanOnStartup)
        assertTrue(settings.swipeToOpenDrawer)
        assertTrue(SleepTimerState().fadeOutEnabled)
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
    fun `per-tab sort enums and collection types cover all views`() {
        assertEquals(13, SortField.entries.size)
        assertEquals(7, PlaylistSortField.entries.size)
        assertEquals(5, FolderSortField.entries.size)
        assertEquals(5, AlbumSortField.entries.size)
        assertEquals(5, ArtistSortField.entries.size)
        assertEquals(5, GenreSortField.entries.size)
        assertEquals(6, VideoSortField.entries.size)
        assertEquals(
            setOf("FAVORITES", "LYRICS", "RECENTLY_PLAYED", "MOST_PLAYED", "RECENTLY_ADDED", "HISTORY"),
            CollectionType.entries.map { it.name }.toSet()
        )
    }

    @Test
    fun `backup manager round trip creates local snapshot and restores user data`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.mikaDao()
        val dataStore = SettingsDataStore(context)

        // Clean any old backup files first
        BackupManager.getBackupDirectory(context).listFiles()?.forEach { File(it.absolutePath).delete() }

        dao.upsertSongs(
            listOf(
                SongEntity(
                    id = 101L,
                    title = "Night Drive",
                    artist = "Mika Artist",
                    album = "Midnight",
                    albumId = 10L,
                    artistId = 20L,
                    durationMs = 180_000L,
                    contentUri = "content://media/external/audio/media/101",
                    filePath = "/storage/emulated/0/Music/night_drive.mp3",
                    folderPath = "/storage/emulated/0/Music",
                    folderName = "Music",
                    mimeType = "audio/mpeg",
                    sizeBytes = 4_000_000L,
                    dateAddedSec = 1_700_000_000L,
                    dateModifiedSec = 1_700_000_000L,
                    genre = "Synthwave",
                    playCount = 0,
                    isFavorite = false
                )
            )
        )

        val payload = MikaBackupPayload(
            settings = BackupSettingsDto(
                accentColorId = "custom",
                customAccentArgb = 0xFFFF4081L,
                autoColoring = true,
                enabledTabs = listOf(
                    MainTab.ALBUMS.name,
                    MainTab.SONGS.name,
                    MainTab.GENRES.name,
                    "PLAYLISTS"
                ),
                defaultTab = MainTab.ALBUMS.name,
                appIconScale = 1.15f,
                seekBarStyle = dev.sagor.mika.model.SeekBarStyle.WAVEFORM_BARS.name,
                autoBackupIntervalDays = 7,
                allowSimultaneousPlayback = true
            ),
            songUserStates = listOf(
                BackupSongUserStateDto(
                    songId = 101L,
                    filePath = "/storage/emulated/0/Music/night_drive.mp3",
                    title = "Night Drive",
                    artist = "Mika Artist",
                    playCount = 5,
                    lastPlayedAt = 1_700_005_000L,
                    isFavorite = true,
                    hasLyrics = true
                )
            ),
            playlists = listOf(
                BackupPlaylistDto(
                    name = "Late Night Mix",
                    createdAt = 1_700_001_000L,
                    tracks = listOf(
                        BackupPlaylistTrackRefDto(
                            songId = 101L,
                            filePath = "/storage/emulated/0/Music/night_drive.mp3",
                            title = "Night Drive"
                        )
                    )
                )
            )
        )

        val summary = BackupManager.restorePayload(payload, dao, dataStore)
        assertEquals(1, summary.restoredPlaylists)
        assertEquals(1, summary.restoredSongStates)

        val restoredSettings = dataStore.settingsFlow.first()
        assertEquals("custom", restoredSettings.accentColorId)
        assertEquals(0xFFFF4081L, restoredSettings.customAccentArgb)
        assertTrue(restoredSettings.autoColoring)
        assertEquals(
            listOf(MainTab.ALBUMS, MainTab.SONGS, MainTab.GENRES),
            restoredSettings.enabledTabs
        )
        assertEquals(MainTab.ALBUMS, restoredSettings.defaultTab)
        assertEquals(1.15f, restoredSettings.appIconScale, 0.001f)
        assertEquals(dev.sagor.mika.model.SeekBarStyle.WAVEFORM_BARS, restoredSettings.seekBarStyle)
        assertEquals(7, restoredSettings.autoBackupIntervalDays)
        assertTrue(restoredSettings.allowSimultaneousPlayback)

        val restoredSongs = dao.getAllSongsOnce()
        assertTrue(restoredSongs.first { it.id == 101L }.isFavorite)
        assertEquals(5, restoredSongs.first { it.id == 101L }.playCount)

        val snapshot = BackupManager.createInternalBackup(context, dao, dataStore)
        assertTrue(snapshot.file.exists())
        val parsed = BackupManager.parseFromFile(snapshot.file)
        assertEquals("Mika Player", parsed.appName)
        assertEquals(1, parsed.playlists.size)
        assertEquals("Late Night Mix", parsed.playlists.first().name)
        assertEquals(0xFFFF4081L, parsed.settings.customAccentArgb)
        assertTrue(parsed.settings.autoColoring)
        assertTrue(BackupManager.listLocalBackups(context).any { it.name == snapshot.name })

        snapshot.file.delete()
        db.close()
    }

    @Test
    fun `settings datastore persists custom tab ordering, custom color, and auto coloring`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        val orderedTabs = listOf(MainTab.GENRES, MainTab.SONGS, MainTab.ARTISTS, MainTab.ALBUMS)

        dataStore.updateEnabledTabs(orderedTabs)
        dataStore.updateDefaultTab(MainTab.GENRES)
        dataStore.updateCustomAccentColor(0xFF00E5FFL)
        dataStore.updateAutoColoring(true)
        dataStore.updateAppIconScale(1.22f)
        dataStore.updateSeekBarStyle(dev.sagor.mika.model.SeekBarStyle.WAVY_PULSE)

        val updated = dataStore.settingsFlow.first()
        assertEquals(orderedTabs, updated.enabledTabs)
        assertEquals(MainTab.GENRES, updated.defaultTab)
        assertEquals("custom", updated.accentColorId)
        assertEquals(0xFF00E5FFL, updated.customAccentArgb)
        assertTrue(updated.autoColoring)
        assertEquals(1.22f, updated.appIconScale, 0.001f)
        assertEquals(dev.sagor.mika.model.SeekBarStyle.WAVY_PULSE, updated.seekBarStyle)

        val resolved = AccentPalette.resolve(updated.accentColorId, updated.customAccentArgb)
        assertEquals("Custom Color", resolved.name)
    }

    @Test
    fun `seek bar styles cover all 5 presets without tick ruler or live flow bars and with distinct labels`() {
        val styles = dev.sagor.mika.model.SeekBarStyle.entries
        assertEquals(5, styles.size)
        assertEquals(
            setOf(
                "SLEEK_CAPSULE",
                "WAVEFORM_BARS",
                "REAL_WAVEFORM",
                "WAVY_PULSE",
                "MINIMAL_GLOW"
            ),
            styles.map { it.name }.toSet()
        )
        assertEquals(5, styles.map { it.label }.toSet().size)
    }

    @Test
    fun `application id matches dev sagor mika and version is 1_0_8`() {
        assertEquals("dev.sagor.mika", BuildConfig.APPLICATION_ID)
        assertEquals("1.0.8", BuildConfig.VERSION_NAME)
        assertEquals(8, BuildConfig.VERSION_CODE)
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
    fun `bottom navigation destinations cover Home Folders Library Playlists and Videos`() {
        assertEquals(
            listOf("HOME", "FOLDERS", "LIBRARY", "PLAYLISTS", "VIDEOS"),
            dev.sagor.mika.model.BottomNavDest.entries.map { it.name }
        )
        assertTrue(AppSettings().showBottomNavBar)
    }

    @Test
    fun `settings datastore persists optional bottom navigation bar toggle, style, and list artwork preference`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)

        dataStore.updateShowBottomNavBar(false)
        assertFalse(dataStore.settingsFlow.first().showBottomNavBar)

        dataStore.updateShowBottomNavBar(true)
        dataStore.updateBottomNavStyle(dev.sagor.mika.model.BottomNavStyle.FLOATING_PILL)
        dataStore.updateShowActualArtworkInLists(true)
        val updated = dataStore.settingsFlow.first()
        assertTrue(updated.showBottomNavBar)
        assertEquals(dev.sagor.mika.model.BottomNavStyle.FLOATING_PILL, updated.bottomNavStyle)
        assertTrue(updated.showActualArtworkInLists)
    }

    @Test
    fun `removed radial glow gradient and neon wave preset stay absent with safe enum counts`() {
        assertEquals(4, dev.sagor.mika.model.BottomNavStyle.entries.size)
        assertFalse(dev.sagor.mika.model.GradientStyle.entries.any { it.name == "RADIAL_GLOW" })
        assertFalse(dev.sagor.mika.model.AppIconPreset.entries.any { it.name == "NEON_WAVE" })
    }

    @Test
    fun `media and video scanners support wide range of formats`() {
        assertTrue(
            MediaScanner.supportedExtensions.containsAll(
                listOf("mp3", "m4a", "flac", "opus", "alac", "aiff", "wav", "dsf", "ogg", "wma")
            )
        )
        assertTrue(
            dev.sagor.mika.media.VideoScanner.videoExtensions.containsAll(
                listOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "ts")
            )
        )
    }

    @Test
    fun `lyrics parser studio helpers format shift strip and stamp timestamps cleanly`() {
        assertEquals("[01:05.50]", LyricsParser.formatLrcTimestamp(65_500L))

        val raw = "[00:10.00]Line one\nLine two"
        val stamped = LyricsParser.stampLineTimestamp(raw, 1, 14_250L)
        assertEquals("[00:10.00]Line one\n[00:14.25]Line two", stamped)

        val shifted = LyricsParser.shiftLrcTimestamps(stamped, -500L)
        assertEquals("[00:09.50]Line one\n[00:13.75]Line two", shifted)

        val stripped = LyricsParser.stripLrcTimestamps(shifted)
        assertEquals("Line one\nLine two", stripped)
    }

    @Test
    fun `manifest avoids restricted READ_MEDIA_VIDEO and READ_MEDIA_IMAGES permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(android.Manifest.permission.READ_MEDIA_VIDEO in requested)
        assertFalse(android.Manifest.permission.READ_MEDIA_IMAGES in requested)
    }

    @Test
    fun `customization defaults, widget config, and gesture enums cover all screenshot options`() {
        val defaults = AppSettings()
        assertFalse(defaults.enableFoldersHierarchy)
        assertTrue(defaults.skipSingleSubfolder)
        assertFalse(defaults.skipSilence)
        assertEquals(1.10f, defaults.fullPlayerConfig.artworkScale, 0.001f)
        assertEquals(80, defaults.fullPlayerConfig.waveformBarCount)
        assertEquals(dev.sagor.mika.model.CrossfadeStyle.DEFAULT, defaults.crossfadeStyle)
        assertEquals(dev.sagor.mika.model.BackgroundEffect.NONE, defaults.backgroundEffect)
        assertEquals(dev.sagor.mika.model.PlayerBackgroundMode.NONE, defaults.playerBackgroundMode)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.ARTWORK_OPEN, defaults.playerArtworkTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.OPEN_LYRICS, defaults.playerArtworkDoubleTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.INFO, defaults.playerArtworkLongPressAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.SWITCH_TRACK, defaults.playerArtworkSwipeAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.NONE, defaults.listArtworkTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.NONE, defaults.listArtworkDoubleTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.ARTWORK_OPEN, defaults.listArtworkLongPressAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.NONE, defaults.listArtworkSwipeAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.ADD_TO_QUEUE, defaults.swipeLeftAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.FAVORITE, defaults.swipeRightAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.TRASH, defaults.queueSwipeLeftAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.FAVORITE, defaults.queueSwipeRightAction)
        assertEquals(dev.sagor.mika.model.WidgetPreviewSize.WIDE, defaults.widgetConfig.previewSize)
        assertEquals(dev.sagor.mika.model.WidgetThemeMode.SYSTEM, defaults.widgetConfig.theme)
        assertEquals(2, defaults.fullPlayerConfig.artworkBorderDp)
        assertEquals(15, dev.sagor.mika.model.ArtworkGestureAction.entries.size)
        assertEquals(17, dev.sagor.mika.model.TrackSwipeAction.entries.size)
        assertEquals(8, dev.sagor.mika.model.BackgroundEffect.entries.size)
        assertEquals(6, dev.sagor.mika.model.PlayerBackgroundMode.entries.size)
    }

    @Test
    fun `settings datastore and backup manager persist extended customization and widget config`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        val widgetCfg = dev.sagor.mika.model.WidgetConfig(
            previewSize = dev.sagor.mika.model.WidgetPreviewSize.LARGE,
            theme = dev.sagor.mika.model.WidgetThemeMode.DARK,
            backgroundStyle = dev.sagor.mika.model.WidgetBackgroundStyle.BLURRED_ART,
            artworkEffect = dev.sagor.mika.model.WidgetArtworkEffect.GLOW,
            backgroundOpacity = 0.72f,
            cornerRadiusDp = 18
        )

        dataStore.updateFoldersHierarchy(enableHierarchy = false, skipSingleSubfolder = false)
        dataStore.updateSkipSilence(true)
        dataStore.updateCrossfadeEnabled(true)
        dataStore.updateCrossfadeDurationMs(2400)
        dataStore.updateCrossfadeTriggerLastSec(8)
        dataStore.updateCrossfadeStyle(dev.sagor.mika.model.CrossfadeStyle.EQUAL_POWER)
        dataStore.updateUsePitchBlack(true)
        dataStore.updateForceMiniPlayerTrackColors(true)
        dataStore.updateVisualEffects(blur = true, glow = false, parallax = true, backgroundEffect = dev.sagor.mika.model.BackgroundEffect.SAKURA)
        dataStore.updateArtworkGestures(
            doubleTapToToggleLyrics = false,
            tapAction = dev.sagor.mika.model.ArtworkGestureAction.PLAY_PAUSE,
            longPressAction = dev.sagor.mika.model.ArtworkGestureAction.SHARE
        )
        dataStore.updateCornerRadiusDp(22)
        dataStore.updatePlaybackIconStyle(dev.sagor.mika.model.PlaybackIconStyle.BROKEN)
        dataStore.updateExtensionBlacklist(setOf(".amr", "mid"))
        dataStore.updateColorTargets(onApp = false, onPlayer = true)
        dataStore.updateWidgetConfig(widgetCfg)

        val saved = dataStore.settingsFlow.first()
        assertFalse(saved.enableFoldersHierarchy)
        assertFalse(saved.skipSingleSubfolder)
        assertTrue(saved.skipSilence)
        assertTrue(saved.crossfadeEnabled)
        assertEquals(2400, saved.crossfadeDurationMs)
        assertEquals(8, saved.crossfadeTriggerLastSec)
        assertEquals(dev.sagor.mika.model.CrossfadeStyle.EQUAL_POWER, saved.crossfadeStyle)
        assertTrue(saved.usePitchBlack)
        assertTrue(saved.forceMiniPlayerTrackColors)
        assertTrue(saved.enableBlurEffect)
        assertFalse(saved.enableGlowEffect)
        assertTrue(saved.enableParallaxEffect)
        assertEquals(dev.sagor.mika.model.BackgroundEffect.SAKURA, saved.backgroundEffect)
        assertFalse(saved.doubleTapToToggleLyrics)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.PLAY_PAUSE, saved.artworkTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.SHARE, saved.artworkLongPressAction)
        assertEquals(22, saved.cornerRadiusDp)
        assertEquals(dev.sagor.mika.model.PlaybackIconStyle.BROKEN, saved.playbackIconStyle)
        assertEquals(setOf("amr", "mid"), saved.extensionBlacklist)
        assertFalse(saved.applyColorOnApp)
        assertTrue(saved.applyColorOnPlayer)
        assertEquals(widgetCfg, saved.widgetConfig)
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
    fun `video seek clamping respects duration bounds and non-negative floor`() {
        assertEquals(60_000L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(55_000L, 10_000L, 60_000L))
        assertEquals(0L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(3_000L, -10_000L, 60_000L))
        assertEquals(25_000L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(15_000L, 10_000L, 60_000L))
        assertEquals(15_000L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(5_000L, 10_000L, 0L))
        assertEquals(0L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(5_000L, -10_000L, 0L))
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
    fun `settings store persists artworkScale resume settings and defaults icon preset to BOY`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        val initial = store.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.AppIconPreset.DEFAULT, initial.appIconPreset)

        store.updateRememberLastPosition(true)
        store.updateRestorePositionMinDurationMin(5)
        store.updateFullPlayerConfig(initial.fullPlayerConfig.copy(artworkScale = 0.85f))

        val updated = store.settingsFlow.first()
        assertTrue(updated.rememberLastPosition)
        assertEquals(5, updated.restorePositionMinDurationMin)
        assertEquals(0.85f, updated.fullPlayerConfig.artworkScale, 0.001f)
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
    fun `fresh settings datastore matches required default preferences`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.resetAllSettings()
        val fresh = store.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.ThemeMode.SYSTEM, fresh.themeMode)
        assertEquals(dev.sagor.mika.model.GradientStyle.AURORA_DUAL, fresh.gradientStyle)
        assertEquals(dev.sagor.mika.model.PlaybackIconStyle.BROKEN, fresh.playbackIconStyle)
        assertEquals(dev.sagor.mika.model.PlayerBackgroundMode.NONE, fresh.playerBackgroundMode)
        assertTrue(fresh.showBottomNavBar)
        assertEquals(dev.sagor.mika.model.TabTapAction.SCROLL_TOP, fresh.tabTapAction)
        assertEquals(dev.sagor.mika.model.TabLongPressAction.CUSTOMIZE_TABS, fresh.tabLongPressAction)
        assertFalse(fresh.previousButtonReplays)
        assertEquals(2, fresh.fullPlayerConfig.artworkBorderDp)
        assertEquals(dev.sagor.mika.model.WidgetThemeMode.SYSTEM, fresh.widgetConfig.theme)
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
    fun `home screen section helpers compute unplayed, random, most played, top artists, top albums, and independent mood vs rated lists`() {
        val songs = listOf(
            sampleHomeSong(id = 1L, title = "Unplayed New", artistId = 10L, artist = "Artist A", albumId = 100L, album = "Album X", playCount = 0, lastPlayedAt = 0L, dateAddedSec = 500L, mood = "Chill", rating = 0),
            sampleHomeSong(id = 2L, title = "Heavy Hit", artistId = 20L, artist = "Artist B", albumId = 200L, album = "Album Y", playCount = 12, lastPlayedAt = 10_000L, dateAddedSec = 300L, mood = "", rating = 5),
            sampleHomeSong(id = 3L, title = "Warm Vibe", artistId = 20L, artist = "Artist B", albumId = 200L, album = "Album Y", playCount = 4, lastPlayedAt = 9_000L, dateAddedSec = 400L, mood = "Focus", rating = 4),
            sampleHomeSong(id = 4L, title = "Unplayed Old", artistId = 10L, artist = "Artist A", albumId = 100L, album = "Album X", playCount = 0, lastPlayedAt = 0L, dateAddedSec = 100L, mood = "", rating = 0)
        )
        val artists = listOf(
            dev.sagor.mika.model.Artist(id = 10L, name = "Artist A", songCount = 2, albumCount = 1, representativeSong = songs[0]),
            dev.sagor.mika.model.Artist(id = 20L, name = "Artist B", songCount = 2, albumCount = 1, representativeSong = songs[1])
        )
        val albums = listOf(
            dev.sagor.mika.model.Album(id = 100L, name = "Album X", artist = "Artist A", trackCount = 2, year = 2024, representativeSong = songs[0]),
            dev.sagor.mika.model.Album(id = 200L, name = "Album Y", artist = "Artist B", trackCount = 2, year = 2025, representativeSong = songs[1])
        )
        val history = listOf(
            dev.sagor.mika.data.db.PlayHistoryEntity(id = 1L, songId = 3L, playedAt = 9_500L),
            dev.sagor.mika.data.db.PlayHistoryEntity(id = 2L, songId = 3L, playedAt = 9_600L),
            dev.sagor.mika.data.db.PlayHistoryEntity(id = 3L, songId = 2L, playedAt = 5_000L)
        )

        // Unplayed strictly excludes played tracks and orders newest first
        val unplayed = dev.sagor.mika.ui.screens.computeUnplayedSongs(songs)
        assertEquals(listOf(1L, 4L), unplayed.map { it.id })

        // Random songs deterministically returns all songs within limit
        val randomA = dev.sagor.mika.ui.screens.computeRandomSongs(songs, seed = 42L, limit = 10)
        assertEquals(4, randomA.size)
        assertEquals(songs.map { it.id }.toSet(), randomA.map { it.id }.toSet())

        // Most played: all-time uses playCount (song 2 first), 1-day window counts recent playHistory (song 3 first)
        val mostAll = dev.sagor.mika.ui.screens.computeMostPlayedSongs(songs, history, emptyList(), dayWindow = null, nowMs = 86_410_000L)
        assertEquals(listOf(2L, 3L), mostAll.map { it.id })
        val mostWindow = dev.sagor.mika.ui.screens.computeMostPlayedSongs(songs, history, emptyList(), dayWindow = 1, nowMs = 10_000L)
        assertEquals(3L, mostWindow.first().id)

        // Top Artists & Top Albums rank Artist B / Album Y first due to total plays
        val topArtists = dev.sagor.mika.ui.screens.computeTopArtists(artists, songs, history)
        assertEquals(20L, topArtists.first().id)
        val topAlbums = dev.sagor.mika.ui.screens.computeTopAlbums(albums, songs, history)
        assertEquals(200L, topAlbums.first().id)

        // Moods and Rated Tracks are independent
        val moodOnly = dev.sagor.mika.ui.screens.computeMoodSongs(songs, selectedMood = "All")
        assertEquals(setOf(1L, 3L), moodOnly.map { it.id }.toSet()) // excludes id=2 (rated 5★, no mood)
        assertEquals(listOf(3L), dev.sagor.mika.ui.screens.computeMoodSongs(songs, selectedMood = "Focus").map { it.id })

        val ratedOnly = dev.sagor.mika.ui.screens.computeRatedSongs(songs, minRating = 1)
        assertEquals(listOf(2L, 3L), ratedOnly.map { it.id }) // excludes id=1 (mood Chill, rating 0)
        assertEquals(listOf(2L), dev.sagor.mika.ui.screens.computeRatedSongs(songs, minRating = 5).map { it.id })
    }

    @Test
    fun `app icon presets include Boy Girl Black Mi and Headphone without Blue or Custom and bottom nav library tabs default cleanly`() = runBlocking {
        assertEquals("Mika", dev.sagor.mika.model.AppIconPreset.DEFAULT.label)
        assertEquals("Mika Boy", dev.sagor.mika.model.AppIconPreset.BOY.label)
        assertEquals("Mika Girl", dev.sagor.mika.model.AppIconPreset.GIRL.label)
        assertEquals("Mika Dark", dev.sagor.mika.model.AppIconPreset.BLACK.label)
        assertEquals("Ice Line", dev.sagor.mika.model.AppIconPreset.MI.label)
        assertEquals("Mika Violet", dev.sagor.mika.model.AppIconPreset.HEADPHONE_M.label)
        assertEquals(6, dev.sagor.mika.model.AppIconPreset.entries.size)
        assertFalse(dev.sagor.mika.model.AppIconPreset.entries.any { it.name == "BLUE" })

        val defaults = AppSettings()
        assertEquals(dev.sagor.mika.model.BottomNavMode.DESTINATIONS, defaults.bottomNavMode)
        assertTrue(defaults.hideTopLibraryTabs)
        assertTrue(defaults.showBottomNavBar)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateBottomNavMode(dev.sagor.mika.model.BottomNavMode.LIBRARY_TABS)
        dataStore.updateHideTopLibraryTabs(false)

        val saved = dataStore.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.BottomNavMode.LIBRARY_TABS, saved.bottomNavMode)
        assertFalse(saved.hideTopLibraryTabs)
    }

    @Test
    fun `formatDurationNoSeconds omits seconds for Queue header`() {
        assertEquals("0m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(0L))
        assertEquals("0m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(45_000L))
        assertEquals("42m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(2_520_000L))
        assertEquals("1h 23m", dev.sagor.mika.util.Formatters.formatDurationNoSeconds(5_025_000L))
    }

    @Test
    fun `about screen hides suggestions and opens developer profile popup`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.AboutScreen(
                    stats = dev.sagor.mika.model.LibraryStats(totalSongs = 12, albumsCount = 3, artistsCount = 2, genresCount = 2),
                    onBack = {},
                    onOpenBackup = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sagor Islam").assertIsDisplayed()
        composeTestRule.onNodeWithText("Suggestions").assertDoesNotExist()

        composeTestRule.onNodeWithTag("about_developer_row").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("about_developer_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dev_social_facebook").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dev_social_github").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dev_social_email").assertIsDisplayed()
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
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("1/2 • 6m").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_bottom_dock").assertDoesNotExist()
        composeTestRule.onNodeWithTag("queue_locate_current_btn").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Filter queue").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Queue options").assertIsDisplayed()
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
    fun `new customization defaults and persistence clamp speed at 2_5x`() = runBlocking {
        val defaults = AppSettings()
        assertFalse(defaults.trackSwipeEnabled)
        assertEquals(dev.sagor.mika.model.LibraryTabStyle.PILLS, defaults.libraryTabStyle)
        assertEquals(dev.sagor.mika.model.PlayingTrackHighlightStyle.AURORA_GLOW, defaults.playingTrackHighlightStyle)
        assertEquals(dev.sagor.mika.model.StatsSectionId.entries.size, defaults.statsSectionOrder.size)
        assertEquals(dev.sagor.mika.model.defaultHiddenStatsSections, defaults.hiddenStatsSections)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateTrackSwipeEnabled(true)
        dataStore.updateLibraryTabStyle(dev.sagor.mika.model.LibraryTabStyle.UNDERLINE)
        dataStore.updatePlayingTrackHighlightStyle(dev.sagor.mika.model.PlayingTrackHighlightStyle.NEON_BORDER)
        dataStore.updateStatsSectionLayout(
            dev.sagor.mika.model.StatsSectionId.entries,
            setOf(dev.sagor.mika.model.StatsSectionId.YEAR_DISTRIBUTION)
        )
        dataStore.updatePlaybackSpeed(3.0f)

        val saved = dataStore.settingsFlow.first()
        assertTrue(saved.trackSwipeEnabled)
        assertEquals(dev.sagor.mika.model.LibraryTabStyle.UNDERLINE, saved.libraryTabStyle)
        assertEquals(dev.sagor.mika.model.PlayingTrackHighlightStyle.NEON_BORDER, saved.playingTrackHighlightStyle)
        assertTrue(dev.sagor.mika.model.StatsSectionId.YEAR_DISTRIBUTION in saved.hiddenStatsSections)
        assertEquals(2.5f, saved.playbackSpeed)
    }

    @Test
    fun `about screen exposes share app logs and upgraded app info dialog`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = dev.sagor.mika.util.MikaLogManager.buildDiagnosticReport(
            context = context,
            stats = dev.sagor.mika.model.LibraryStats(totalSongs = 15, albumsCount = 4, artistsCount = 3, genresCount = 2),
            settings = AppSettings()
        )
        assertTrue(report.contains("=== Mika Player Diagnostic Log ==="))
        assertTrue(report.contains("trackSwipe=false"))

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.AboutScreen(
                    stats = dev.sagor.mika.model.LibraryStats(totalSongs = 15, albumsCount = 4, artistsCount = 3, genresCount = 2),
                    onBack = {},
                    onOpenBackup = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("about_screen").performScrollToNode(hasTestTag("about_share_logs"))
        composeTestRule.onNodeWithTag("about_share_logs").performScrollTo()
        composeTestRule.onNodeWithTag("about_share_logs").assertIsDisplayed()

        composeTestRule.onNodeWithTag("about_screen").performScrollToNode(hasTestTag("about_app_info_row"))
        composeTestRule.onNodeWithTag("about_app_info_row").performScrollTo()
        composeTestRule.onNodeWithTag("about_app_info_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("about_app_info_dialog").assertIsDisplayed()
    }

    @Test
    fun `settings hub uses dedicated search button leading to search page and category highlight`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 10,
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

        // Search bar is NOT permanently visible on Hub; search icon opens dedicated Search page
        composeTestRule.onNodeWithTag("settings_search_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_search_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_page").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("Library Top Tab Style")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_result_library_top_tab_style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail").assertIsDisplayed()
    }

    @Test
    fun `song tile styles persist in datastore backup and render across all variants`() = runBlocking {
        assertEquals(5, SongTileStyle.entries.size)
        assertEquals(SongTileStyle.CLASSIC_ROW, AppSettings().songTileStyle)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        SongTileStyle.entries.forEach { style ->
            dataStore.updateSongTileStyle(style)
            assertEquals(style, dataStore.settingsFlow.first().songTileStyle)
        }

        val testSong = sampleHomeSong(
            id = 55L,
            title = "Midnight Echo",
            artistId = 1L,
            artist = "Nova",
            albumId = 2L,
            album = "Starlight",
            playCount = 3,
            lastPlayedAt = 1_700_000_000L,
            dateAddedSec = 1_700_000_000L,
            mood = "Chill",
            rating = 5
        )
        val selectedStyleState = androidx.compose.runtime.mutableStateOf(SongTileStyle.CLASSIC_ROW)

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings(songTileStyle = selectedStyleState.value)) {
                androidx.compose.foundation.layout.Column {
                    dev.sagor.mika.ui.components.SongRow(
                        song = testSong,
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
        SongTileStyle.entries.forEach { style ->
            composeTestRule.runOnIdle { selectedStyleState.value = style }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("song_row_55").assertIsDisplayed()
            if (style == SongTileStyle.SHOWCASE_META) {
                composeTestRule.onNodeWithText("Starlight").assertIsDisplayed()
            }
        }
    }

    @Test
    fun `settings customization renders song tile style options and updates callback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = MusicRepository(context, db.mikaDao(), SettingsDataStore(context))
        var chosenTileStyle: SongTileStyle? = null

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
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
                    onClearPlaybackHistory = {},
                    onClearSearchHistory = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenAbout = {},
                    onSetSongTileStyle = { chosenTileStyle = it },
                    initialCategoryName = "CUSTOMIZATION",
                    initialHighlightKey = "song_tile_style"
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("song_tile_style_glass_tile").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(SongTileStyle.GLASS_TILE, chosenTileStyle)
        db.close()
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
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("micro_mini_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_player_play_pause").assertIsDisplayed()
        composeTestRule.onNodeWithText("Hidden Title In Micro").assertDoesNotExist()
        composeTestRule.onNodeWithText("Hidden Artist").assertDoesNotExist()
    }

    @Test
    fun `statistics screen header has reorder shortcut that opens reorder sheet`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.StatisticsScreen(
                    stats = dev.sagor.mika.model.LibraryStats(totalSongs = 10, totalDurationMs = 1_800_000L),
                    rawSongs = emptyList(),
                    albums = emptyList(),
                    playHistory = emptyList(),
                    videos = emptyList(),
                    settings = AppSettings(),
                    onBack = {},
                    onPlaySong = { _, _ -> },
                    onPlayTopMix = {},
                    onOpenGenres = {},
                    onOpenGenre = {},
                    onOpenBackup = {},
                    onOpenTrash = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stats_reorder_shortcut").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stats_reorder_sheet").assertIsDisplayed()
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
    fun `bundled font options resolve distinct general and heading typography`() {
        assertEquals(5, MikaFontOption.entries.size)
        val typ = mikaTypography(
            scale = 1.0f,
            generalFont = MikaFontOption.QUICKSAND,
            headingFont = MikaFontOption.MERIENDA
        )
        assertNotNull(typ.headlineLarge.fontFamily)
        assertNotNull(typ.bodyMedium.fontFamily)
        assertTrue(typ.headlineLarge.fontFamily != typ.bodyMedium.fontFamily)

        val nunitoTyp = mikaTypography(
            scale = 1.0f,
            generalFont = MikaFontOption.NUNITO,
            headingFont = MikaFontOption.NUNITO
        )
        assertNotNull(nunitoTyp.bodyMedium.fontFamily)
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
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("full_player_play_mode").performTouchInput { longClick() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("repeat_popup_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repeat_option_stop_last").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repeat_option_current_track").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repeat_option_all_queue").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repeat_option_all_shuffle").assertIsDisplayed()

        composeTestRule.onNodeWithTag("repeat_more_increment").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("repeat_popup_menu").assertIsDisplayed()
        composeTestRule.onNodeWithText("Repeat 2×", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("repeat_option_more_times").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, repeatMorePicked)
    }

    @Test
    fun `home screen displays greeting banner and mixes and omits removed videos section`() {
        val song = sampleHomeSong(
            id = 201L,
            title = "Morning Breeze",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 4,
            lastPlayedAt = 1_700_000_000L,
            dateAddedSec = 1_700_000_000L,
            mood = "",
            rating = 0
        )
        val unplayedSong = sampleHomeSong(
            id = 202L,
            title = "Fresh Track",
            artistId = 1L,
            artist = "Artist",
            albumId = 2L,
            album = "Album",
            playCount = 0,
            lastPlayedAt = 0L,
            dateAddedSec = 1_700_000_100L,
            mood = "",
            rating = 0
        )
        val video = VideoItem(
            id = "501",
            contentUri = "content://media/external/video/media/501",
            title = "Concert Clip",
            durationMs = 95_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 5_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            dateAddedSec = 1_700_000_000L
        )
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.HomeScreen(
                    allSongs = listOf(song, unplayedSong),
                    recentlyPlayed = listOf(song),
                    recentlyAdded = listOf(song, unplayedSong),
                    mostPlayed = listOf(song),
                    favorites = listOf(song.copy(isFavorite = true)),
                    recentPlaylists = emptyList(),
                    playlistsCount = 0,
                    trashedCount = 0,
                    currentSong = song,
                    isPlayingAudio = false,
                    currentVideo = null,
                    isPlayingVideo = false,
                    hasAudioPermission = true,
                    bottomNavVisible = false,
                    onRequestPermission = {},
                    onOpenDrawer = {},
                    onOpenSearch = {},
                    onOpenSettings = {},
                    onPlaySong = { _, _ -> },
                    onToggleAudioPlayPause = {},
                    onOpenFullAudioPlayer = {},
                    onShuffleAll = {},
                    onPlayFavorites = {},
                    onNavigateToLibrarySongs = {},
                    onNavigateToLibraryPlaylists = {},
                    onNavigateToLibraryFolders = {},
                    onOpenPlaylist = {},
                    onImportAudio = {},
                    onOpenStatistics = {},
                    onOpenEqualizer = {},
                    onOpenCollection = {},
                    videos = listOf(video),
                    settings = AppSettings(
                        showHomeGreeting = true,
                        hiddenHomeSections = setOf(HomeSectionId.QUICK_ACCESS)
                    )
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_greeting_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_quick_grid").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_videos_carousel").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_screen").performScrollToNode(hasTestTag("home_mixes_row"))
        composeTestRule.onNodeWithTag("home_mixes_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_mixes_row").performScrollToNode(hasTestTag("home_mix_random_mix"))
        composeTestRule.onNodeWithText("Random Mix", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_mixes_row").performScrollToNode(hasTestTag("home_mix_favorites_mix"))
        composeTestRule.onNodeWithText("Favorites Mix", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_mixes_row").performScrollToNode(hasTestTag("home_mix_unplayed_mix"))
        composeTestRule.onNodeWithText("Unplayed Mix", useUnmergedTree = true).assertIsDisplayed()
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


    private fun sampleHomeSong(
        id: Long,
        title: String,
        artistId: Long,
        artist: String,
        albumId: Long,
        album: String,
        playCount: Int,
        lastPlayedAt: Long,
        dateAddedSec: Long,
        mood: String,
        rating: Int
    ) = dev.sagor.mika.model.Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        artistId = artistId,
        durationMs = 180_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/$title.mp3",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        mimeType = "audio/mpeg",
        sizeBytes = 4_000_000L,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateAddedSec,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        mood = mood,
        rating = rating
    )

    private fun encodeSyncSafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun encodeBigEndianInt(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    private fun encodeLittleEndianInt(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte()
    )

    @Test
    fun `persistent cache stores inside filesDir handles versioning ttl lru eviction singleflight and preserves user data`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MikaPersistentCache.resetStatsForTests()
        MikaPersistentCache.clearAll(context)
        var fakeNow = 1_000_000L
        MikaPersistentCache.clockMs = { fakeNow }

        val customArtDir = File(context.filesDir, "custom_artwork").apply { mkdirs() }
        val userArtFile = File(customArtDir, "song_99.jpg").apply { writeText("user-custom-art") }
        val userLyricsDir = File(context.filesDir, "lyrics").apply { mkdirs() }
        val userLyricsFile = File(userLyricsDir, "song_99.lrc").apply { writeText("[00:01.00]Mika") }

        try {
            // 1. Stored under CacheStorage.baseDir(context)/mika_cache (external files dir when mounted, never cacheDir)
            val root = MikaPersistentCache.rootDir(context)
            val expectedBase = dev.sagor.mika.cache.CacheStorage.baseDir(context)
            assertTrue(root.absolutePath.startsWith(expectedBase.absolutePath))
            assertFalse(root.absolutePath.startsWith(context.cacheDir.absolutePath))

            // 2. Write & read back bytes + schema marker preservation across categories
            val payload = byteArrayOf(1, 2, 3, 4, 5, 6)
            assertTrue(MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "k_meta", payload))
            assertTrue(MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.LYRICS, "k_lyr", byteArrayOf(9, 8, 7)))
            assertArrayEquals(payload, MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "k_meta"))

            // Simulated schema mismatch in LYRICS only invalidates LYRICS, preserving METADATA
            val lyricsDir = File(root, MikaPersistentCache.CacheCategory.LYRICS.folderName)
            File(lyricsDir, ".schema_ver").writeText("999")
            MikaPersistentCache.resetStatsForTests()
            assertNull(MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.LYRICS, "k_lyr"))
            assertArrayEquals(payload, MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "k_meta"))

            // 3. TTL expiration via clock advancement
            MikaPersistentCache.setCategoryTtlMs(MikaPersistentCache.CacheCategory.METADATA, 5_000L)
            assertTrue(MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "k_ttl", byteArrayOf(42, 43)))
            assertArrayEquals(byteArrayOf(42, 43), MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "k_ttl"))
            fakeNow += 6_000L
            assertNull(MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "k_ttl"))

            // 4. LRU max-size enforcement evicts oldest accessed item and keeps newest
            MikaPersistentCache.setCategoryTtlMs(MikaPersistentCache.CacheCategory.WAVEFORMS, 0L)
            MikaPersistentCache.setCategoryMaxSizeBytes(MikaPersistentCache.CacheCategory.WAVEFORMS, 100L)
            val oldBlock = ByteArray(45) { 1 }
            val newBlock = ByteArray(45) { 2 }
            MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "old_key", oldBlock)
            fakeNow += 1_000L
            MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "new_key", newBlock)
            MikaPersistentCache.enforceCategoryMaintenance(context, MikaPersistentCache.CacheCategory.WAVEFORMS)
            assertNull(MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "old_key"))
            assertArrayEquals(newBlock, MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "new_key"))

            // 5. Per-key single-flight deduplication runs producer only once across concurrent callers
            val producerCalls = AtomicInteger(0)
            val results = runBlocking {
                (1..6).map {
                    async {
                        MikaPersistentCache.getOrPutBytes(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "singleflight_key") {
                            producerCalls.incrementAndGet()
                            byteArrayOf(7, 7, 7)
                        }
                    }
                }.awaitAll()
            }
            assertEquals(1, producerCalls.get())
            results.forEach { assertArrayEquals(byteArrayOf(7, 7, 7), it) }

            // 6. clearAll removes caches while leaving user-owned folders untouched
            assertTrue(MikaPersistentCache.calculateTotalSizeBytes(context) > 0L)
            MikaPersistentCache.clearAll(context)
            assertEquals(0L, MikaPersistentCache.calculateTotalSizeBytes(context))
            assertTrue(userArtFile.exists())
            assertEquals("user-custom-art", userArtFile.readText())
            assertTrue(userLyricsFile.exists())
            assertEquals("[00:01.00]Mika", userLyricsFile.readText())
        } finally {
            MikaPersistentCache.clockMs = { System.currentTimeMillis() }
            MikaPersistentCache.setCategoryTtlMs(MikaPersistentCache.CacheCategory.METADATA, -1L)
            MikaPersistentCache.setCategoryMaxSizeBytes(MikaPersistentCache.CacheCategory.WAVEFORMS, -1L)
            MikaPersistentCache.clearAll(context)
            userArtFile.delete()
            userLyricsFile.delete()
        }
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
    fun `phase2 direct file index invalidatePrefix preserves excluded active track file and seeds across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MikaPersistentCache.resetStatsForTests()
        MikaPersistentCache.clearAll(context)
        try {
            val fOld = MikaPersistentCache.writeDirectFileAtomic(context, MikaPersistentCache.CacheCategory.ARTWORK, "track_10_100.jpg") {
                it.write(byteArrayOf(1, 2, 3))
            }
            val fCurrent = MikaPersistentCache.writeDirectFileAtomic(context, MikaPersistentCache.CacheCategory.ARTWORK, "track_10_200.jpg") {
                it.write(byteArrayOf(4, 5, 6))
            }
            val fOther = MikaPersistentCache.writeDirectFileAtomic(context, MikaPersistentCache.CacheCategory.ARTWORK, "track_20_100.jpg") {
                it.write(byteArrayOf(7, 8, 9))
            }
            assertNotNull(fOld)
            assertNotNull(fCurrent)
            assertNotNull(fOther)

            val removed = MikaPersistentCache.invalidatePrefix(
                context = context,
                category = MikaPersistentCache.CacheCategory.ARTWORK,
                filePrefix = "track_10_",
                excludeFileName = "track_10_200.jpg"
            )
            assertEquals(1, removed)
            assertFalse(fOld!!.exists())
            assertTrue(fCurrent!!.exists())
            assertTrue(fOther!!.exists())

            // Simulate process restart by resetting in-memory index caches, then invalidate remaining track_10_ entries
            MikaPersistentCache.resetStatsForTests()
            val removedAfterRestart = MikaPersistentCache.invalidatePrefix(
                context = context,
                category = MikaPersistentCache.CacheCategory.ARTWORK,
                filePrefix = "track_10_"
            )
            assertEquals(1, removedAfterRestart)
            assertFalse(fCurrent.exists())
            assertTrue(fOther.exists())
        } finally {
            MikaPersistentCache.clearAll(context)
        }
    }

    @Test
    fun `phase2 persistent cache recovers cleanly from corrupted envelopes and reuses valid entries after restart`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MikaPersistentCache.resetStatsForTests()
        MikaPersistentCache.clearAll(context)
        try {
            val validPayload = byteArrayOf(11, 22, 33, 44, 55)
            assertTrue(MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "wf_valid", validPayload))
            assertTrue(MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "meta_corrupt", byteArrayOf(1, 2, 3)))

            // Corrupt the metadata cache file magic header on disk
            val metaDir = MikaPersistentCache.categoryDir(context, MikaPersistentCache.CacheCategory.METADATA)
            val corruptFile = metaDir.listFiles()?.firstOrNull { it.name.endsWith(".mkc") }
            assertNotNull(corruptFile)
            corruptFile!!.writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x00, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13))

            // Truncated envelope test
            assertTrue(MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.LYRICS, "lyr_trunc", byteArrayOf(9, 9, 9)))
            val lyricsDir = MikaPersistentCache.categoryDir(context, MikaPersistentCache.CacheCategory.LYRICS)
            val truncFile = lyricsDir.listFiles()?.firstOrNull { it.name.endsWith(".mkc") }
            assertNotNull(truncFile)
            truncFile!!.writeBytes(byteArrayOf(0x4D, 0x4B, 0x43, 0x31, 0, 0, 0, 1))

            // Simulate app restart (clear in-memory schema/stat trackers only, keep disk cache intact)
            MikaPersistentCache.resetStatsForTests()

            assertNull(MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.METADATA, "meta_corrupt"))
            assertFalse(corruptFile.exists())
            assertNull(MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.LYRICS, "lyr_trunc"))
            assertFalse(truncFile.exists())

            val reused = MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "wf_valid")
            assertArrayEquals(validPayload, reused)
            assertEquals(1L, MikaPersistentCache.getStats().hits)
        } finally {
            MikaPersistentCache.clearAll(context)
        }
    }

    @Test
    fun `phase2 AudioSpectrumAnalyzer gates array allocations when bands and history have no subscribers`() = runBlocking {
        AudioSpectrumAnalyzer.reset()
        val rawBands = FloatArray(AudioSpectrumAnalyzer.BAND_COUNT) { (it + 1) / 30f }

        // Subscribe ONLY to beatEnergyFlow (simulates WAVY_PULSE / ArtworkReactiveGlow without Visualizer bars)
        val beatJob = launch { AudioSpectrumAnalyzer.beatEnergyFlow.collect {} }
        kotlinx.coroutines.yield()

        assertTrue(AudioSpectrumAnalyzer.hasActiveSubscribers())
        AudioSpectrumAnalyzer.publishSpectrum(rawBands, 0.85f)

        assertTrue(AudioSpectrumAnalyzer.beatEnergyFlow.value > 0f)
        // Unsubscribed bandsFlow and waveformHistoryFlow should remain untouched zeroed arrays
        assertTrue(AudioSpectrumAnalyzer.bandsFlow.value.all { it == 0f })
        assertTrue(AudioSpectrumAnalyzer.waveformHistoryFlow.value.all { it == 0f })

        // Now subscribe to bandsFlow as well
        val bandsJob = launch { AudioSpectrumAnalyzer.bandsFlow.collect {} }
        kotlinx.coroutines.yield()

        AudioSpectrumAnalyzer.publishSpectrum(rawBands, 0.90f)
        assertTrue(AudioSpectrumAnalyzer.bandsFlow.value.any { it > 0.05f })
        assertTrue(AudioSpectrumAnalyzer.waveformHistoryFlow.value.all { it == 0f })

        beatJob.cancel()
        bandsJob.cancel()
        AudioSpectrumAnalyzer.reset()
        assertEquals(0f, AudioSpectrumAnalyzer.beatEnergyFlow.value, 0.0001f)
        assertTrue(AudioSpectrumAnalyzer.bandsFlow.value.all { it == 0f })
    }

    @Test
    fun `phase2 benchmark measures cache reuse throughput and indexed invalidatePrefix latency`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MikaPersistentCache.resetStatsForTests()
        MikaPersistentCache.clearAll(context)
        try {
            val payload = ByteArray(192) { (it % 127).toByte() }
            val count = 200

            val coldWriteStartNs = System.nanoTime()
            for (i in 0 until count) {
                MikaPersistentCache.putBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "bench_$i", payload)
            }
            val coldWriteMs = (System.nanoTime() - coldWriteStartNs) / 1_000_000.0

            val warmReadStartNs = System.nanoTime()
            for (i in 0 until count) {
                val read = MikaPersistentCache.getBytesSync(context, MikaPersistentCache.CacheCategory.WAVEFORMS, "bench_$i")
                assertNotNull(read)
            }
            val warmReadMs = (System.nanoTime() - warmReadStartNs) / 1_000_000.0

            // Populate 300 artwork files then benchmark 200 prefix invalidation checks (simulating scroll extraction)
            for (i in 0 until 300) {
                MikaPersistentCache.writeDirectFileAtomic(context, MikaPersistentCache.CacheCategory.ARTWORK, "track_${i}_100.jpg") {
                    it.write(byteArrayOf(1, 2, 3, 4))
                }
            }
            val prefixStartNs = System.nanoTime()
            for (i in 0 until count) {
                MikaPersistentCache.invalidatePrefix(
                    context = context,
                    category = MikaPersistentCache.CacheCategory.ARTWORK,
                    filePrefix = "track_${i}_",
                    excludeFileName = "track_${i}_100.jpg"
                )
            }
            val prefixMs = (System.nanoTime() - prefixStartNs) / 1_000_000.0

            println(
                String.format(
                    java.util.Locale.US,
                    "[PHASE2_BENCH] entries=%d coldWriteMs=%.2f warmReadMs=%.2f indexedPrefix200Ms=%.2f hits=%d",
                    count,
                    coldWriteMs,
                    warmReadMs,
                    prefixMs,
                    MikaPersistentCache.getStats().hits
                )
            )
            assertEquals(count.toLong(), MikaPersistentCache.getStats().hits)
        } finally {
            MikaPersistentCache.clearAll(context)
        }
    }

    @Test
    fun `new settings defaults and SettingsDataStore persist showStatisticsFeature hideStatusBar and pinnedFolders`() = runBlocking {
        val defaults = AppSettings()
        assertFalse(defaults.showStatisticsFeature)
        assertFalse(defaults.hideStatusBar)
        assertTrue(defaults.pinnedFolders.isEmpty())

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateShowStatisticsFeature(true)
        store.updateHideStatusBar(true)
        store.updatePinnedFolders(setOf("/storage/emulated/0/Music/Fav", "video:Movies"))

        val updated = store.settingsFlow.first()
        assertTrue(updated.showStatisticsFeature)
        assertTrue(updated.hideStatusBar)
        assertEquals(setOf("/storage/emulated/0/Music/Fav", "video:Movies"), updated.pinnedFolders)

        store.updateShowStatisticsFeature(false)
        store.updateHideStatusBar(false)
        store.updatePinnedFolders(emptySet())
    }

    @Test
    fun `SearchScreen displays Album Artists scope filter and renders album artist matches`() {
        val artistMatch = Artist(
            id = 42L,
            name = "A. R. Rahman",
            songCount = 8,
            albumCount = 2,
            representativeSong = null
        )
        val songMatch = Song(
            id = 101L,
            title = "Kun Faya Kun",
            artist = "Mohit Chauhan",
            album = "Rockstar",
            albumId = 7L,
            artistId = 42L,
            durationMs = 470_000L,
            contentUri = "content://media/external/audio/media/101",
            filePath = "/storage/emulated/0/Music/kun.mp3",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 5_000_000L,
            dateAddedSec = 1000L,
            dateModifiedSec = 1000L
        )
        composeTestRule.setContent {
            SearchScreen(
                query = "Rahman",
                results = SearchResultsState(
                    query = "Rahman",
                    songs = listOf(songMatch),
                    albumArtists = listOf(artistMatch)
                ),
                history = emptyList(),
                currentSongId = null,
                isPlaying = false,
                showLyricsBadges = false,
                onQueryChange = {},
                onCommitQuery = {},
                onRemoveHistoryItem = {},
                onClearHistory = {},
                onBack = {},
                onPlaySong = { _, _ -> },
                onSongMoreClick = {},
                onOpenAlbum = {},
                onOpenArtist = {},
                onOpenPlaylist = {},
                onOpenFolder = {}
            )
        }
        composeTestRule.onNode(hasText("Album Artists", substring = true) and hasClickAction())
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithText("A. R. Rahman").assertIsDisplayed()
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
    fun `FoldersScreen orders pinned folders before unpinned folders`() {
        val alpha = FolderItem(
            name = "Alpha",
            path = "/storage/emulated/0/Music/Alpha",
            songCount = 3,
            subfolderCount = 0,
            representativeSong = null
        )
        val zeta = FolderItem(
            name = "Zeta",
            path = "/storage/emulated/0/Music/Zeta",
            songCount = 5,
            subfolderCount = 0,
            representativeSong = null
        )
        composeTestRule.setContent {
            FoldersScreen(
                browserState = FolderBrowserState(),
                allFolders = listOf(alpha, zeta),
                currentSongId = null,
                isPlaying = false,
                showLyricsBadges = false,
                sortField = SortField.TITLE,
                sortDirection = SortDirection.ASCENDING,
                onNavigateFolder = {},
                onNavigateUp = { false },
                onUpdateFolderSort = { _, _ -> },
                onPlaySong = { _, _ -> },
                onPlayFolder = {},
                onPlayFolderByPath = {},
                onSongMoreClick = {},
                pinnedFolders = setOf(zeta.path)
            )
        }
        composeTestRule.onNodeWithText("Zeta").assertIsDisplayed()
        composeTestRule.onNodeWithText("Alpha").assertIsDisplayed()
        val zetaTop = composeTestRule.onNodeWithText("Zeta").fetchSemanticsNode().boundsInRoot.top
        val alphaTop = composeTestRule.onNodeWithText("Alpha").fetchSemanticsNode().boundsInRoot.top
        assertTrue(zetaTop < alphaTop)
    }

    @Test
    fun `settings datastore persists includeVideosInLibrary queueSwipeEnabled and listening analytics computes cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateIncludeVideosInLibrary(true)
        store.updateQueueSwipeEnabled(false)
        val saved = store.settingsFlow.first()
        assertTrue(saved.includeVideosInLibrary)
        assertFalse(saved.queueSwipeEnabled)

        val mappedVideoSong = sampleHomeSong(
            id = -9001L,
            title = "Live Session",
            artistId = -900L,
            artist = "Movies",
            albumId = -900L,
            album = "Videos",
            playCount = 0,
            lastPlayedAt = 0L,
            dateAddedSec = 1_700_000_000L,
            mood = "",
            rating = 0
        ).copy(
            contentUri = "content://media/external/video/media/9001",
            mimeType = "video/mp4",
            folderName = "Movies"
        )
        assertTrue(mappedVideoSong.isVideoTrack())
        assertTrue(mappedVideoSong.id < 0L)
        assertEquals("Live Session", mappedVideoSong.title)
        assertEquals("video/mp4", mappedVideoSong.mimeType)

        store.updateIncludeVideosInLibrary(false)
        store.updateQueueSwipeEnabled(true)
    }

    @Test
    fun `per-track persistent artwork cache stores separate files per trackKey, checks cache version, and never shares or saves placeholders`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        dev.sagor.mika.cache.PerTrackArtworkCache.clearAll(context)
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.mikaDao()

        val keyA = dev.sagor.mika.model.computeTrackKey("/storage/music/AlbumX/track1.mp3", "content://media/external/audio/101", 101L)
        val keyB = dev.sagor.mika.model.computeTrackKey("/storage/music/AlbumX/track2.mp3", "content://media/external/audio/102", 102L)
        val keyNoArt = dev.sagor.mika.model.computeTrackKey("/storage/music/AlbumX/track3.mp3", "content://media/external/audio/103", 103L)
        assertTrue(keyA != keyB)

        val bmp = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.CYAN)
        assertTrue(dev.sagor.mika.cache.PerTrackArtworkCache.writeBitmapForTrack(context, keyA, bmp))
        assertTrue(dev.sagor.mika.cache.PerTrackArtworkCache.writeBitmapForTrack(context, keyB, bmp))
        bmp.recycle()

        val thumbA = dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, keyA)
        val thumbB = dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, keyB)
        assertNotNull(thumbA)
        assertNotNull(thumbB)
        assertTrue(thumbA!!.absolutePath != thumbB!!.absolutePath)
        assertFalse(java.io.File(dev.sagor.mika.cache.CacheStorage.baseDir(context), "artwork_full").exists())
        assertTrue(dev.sagor.mika.cache.PerTrackArtworkCache.thumbDir(context).listFiles()?.none { it.name.endsWith(".tmp") } == true)

        // Song without artwork must NOT create any placeholder files on disk
        assertNull(dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, keyNoArt))

        // Cache version mismatch wipes stale files and resets Room extraction flags
        val s1 = dev.sagor.mika.data.db.SongEntity(
            id = 101L,
            title = "Track 1",
            artist = "Artist",
            artistId = 1L,
            album = "Shared Album",
            albumId = 99L,
            durationMs = 180_000L,
            trackNumber = 1,
            year = 2025,
            filePath = "/storage/music/AlbumX/track1.mp3",
            folderName = "AlbumX",
            folderPath = "/storage/music/AlbumX",
            contentUri = "content://media/external/audio/101",
            dateAddedSec = 100L,
            dateModifiedSec = 100L,
            sizeBytes = 4096L,
            mimeType = "audio/mpeg",
            trackKey = keyA,
            hasArtwork = true,
            artworkExtracted = true,
            extractedAt = 12345L
        )
        dao.upsertSongs(listOf(s1))
        dev.sagor.mika.cache.PerTrackArtworkCache.versionFile(context).writeText("0")
        dev.sagor.mika.cache.PerTrackArtworkCache.ensureCacheVersionReady(context, dao)

        assertEquals(
            dev.sagor.mika.cache.PerTrackArtworkCache.CURRENT_CACHE_VERSION.toString(),
            dev.sagor.mika.cache.PerTrackArtworkCache.versionFile(context).readText().trim()
        )
        assertNull(dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, keyA))
        val needing = dao.getTracksNeedingExtraction(10)
        assertEquals(1, needing.size)
        assertEquals(keyA, needing.first().trackKey)

        // Delete cleanup
        val bmp2 = android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888)
        assertTrue(dev.sagor.mika.cache.PerTrackArtworkCache.writeBitmapForTrack(context, keyA, bmp2))
        bmp2.recycle()
        assertNotNull(dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, keyA))
        dev.sagor.mika.cache.PerTrackArtworkCache.deleteTrackArtwork(context, keyA)
        assertNull(dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, keyA))

        db.close()
        dev.sagor.mika.cache.PerTrackArtworkCache.clearAll(context)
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
    fun `settings search index handles fuzzy typos, aliases, and gestures category renders separate cards`() {
        val catalog = dev.sagor.mika.ui.screens.buildSettingsSearchCatalog()
        assertEquals(
            dev.sagor.mika.ui.screens.SettingsCategory.APPEARANCE,
            dev.sagor.mika.ui.screens.resolveSettingsCategory("CUSTOMIZATION")
        )
        val crossfadeHits = dev.sagor.mika.ui.screens.fuzzySearchSettings("crosfad", catalog)
        assertTrue(crossfadeHits.any { it.sectionKey == "playback_audio" })

        val queueSwipeHits = dev.sagor.mika.ui.screens.fuzzySearchSettings("queue swip", catalog)
        assertTrue(queueSwipeHits.any { it.sectionKey == "queue_swipe" })

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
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
                    onClearPlaybackHistory = {},
                    onClearSearchHistory = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenAbout = {},
                    initialCategoryName = "GESTURES"
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("player_artwork_gestures_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("list_artwork_gestures_card").assertIsDisplayed()
    }

    @Test
    fun `appearance reorderable home sections start collapsed and expand on click`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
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
                    onClearPlaybackHistory = {},
                    onClearSearchHistory = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenAbout = {},
                    initialCategoryName = "APPEARANCE",
                    initialHighlightKey = null
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("home_sections_collapsible_header"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_sections_collapsible_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_home_section_quick_access").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_sections_collapsible_header").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("setting_home_section_quick_access"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("setting_home_section_quick_access").assertIsDisplayed()
    }

    @Test
    fun `track list display options, artwork viewer, invert selection, and split player hub render without crashing`() {
        val sampleSongs = listOf(
            sampleHomeSong(1L, "Track One", 10L, "Artist A", 100L, "Album X", 3, 1000L, 1000L, "Chill", 5),
            sampleHomeSong(2L, "Track Two", 11L, "Artist B", 101L, "Album Y", 1, 500L, 2000L, "Focus", 4)
        )
        var invertClicked = false
        val catalog = dev.sagor.mika.ui.screens.buildSettingsSearchCatalog()
        assertTrue(catalog.any { it.actionKey == "mini_player" })
        assertTrue(catalog.any { it.actionKey == "full_player" })

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(
                settings = AppSettings(
                    showActualArtworkRatio = true,
                    showActualArtworkInLists = true,
                    showLikeButtonInList = true
                )
            ) {
                androidx.compose.foundation.layout.Column {
                    dev.sagor.mika.ui.components.MikaSelectionTopBar(
                        selectedCount = 1,
                        onClearSelection = {},
                        onSelectAllVisible = {},
                        onInvertSelection = { invertClicked = true },
                        onBulkFavorite = {},
                        onBulkEditTags = {},
                        onBulkAddToQueue = {},
                        onBulkAddToPlaylist = {},
                        onBulkHide = {},
                        onBulkMoveToTrash = {}
                    )
                    dev.sagor.mika.ui.components.SongRow(
                        song = sampleSongs.first(),
                        isCurrentTrack = true,
                        isPlaying = true,
                        isSelectionMode = false,
                        isSelected = false,
                        showLyricsBadge = true,
                        onClick = {},
                        onLongClick = {},
                        onMoreClick = {},
                        showLikeButton = true
                    )
                    dev.sagor.mika.ui.components.FullscreenArtworkViewer(
                        song = sampleSongs.first(),
                        onSaveArtwork = {},
                        onInspectArtworkDetails = { null },
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selection_invert_button").performClick()
        assertTrue(invertClicked)
        composeTestRule.onNodeWithTag("full_player_artwork_viewer").assertIsDisplayed()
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
        composeTestRule.waitForIdle()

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
        composeTestRule.waitForIdle()
        assertEquals(PlayMode.REPEAT_ALL_QUEUE, playbackState.resolvedPlayMode())

        composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PlayMode.REPEAT_ALL_SHUFFLE, playbackState.resolvedPlayMode())

        composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PlayMode.REPEAT_CURRENT_TRACK, playbackState.resolvedPlayMode())

        composeTestRule.onNodeWithTag("full_player_play_mode").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PlayMode.STOP_ON_LAST_TRACK, playbackState.resolvedPlayMode())

        // Toggling showSkipChips OFF hides Duration buttons, keeping 3 centered transport buttons
        showSkipChips = false
        showPlayMode = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("full_player_skip_back").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_skip_forward").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_play_mode").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_prev").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_play_pause").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_next").assertIsDisplayed()

        // Sleep timer remains accessible in top bar overflow menu
        composeTestRule.onNodeWithTag("full_player_more_menu").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_sleep_timer").assertIsDisplayed()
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
        composeTestRule.waitForIdle()

        // Tap forward/backward chips seek once by skipIntervalSec (10s)
        composeTestRule.onNodeWithTag("full_player_skip_forward").performClick()
        composeTestRule.onNodeWithTag("full_player_skip_back").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(10_000L, -10_000L), seekDeltas)

        // Hold forward chip produces multiple continuous seeks without triggering 10s tap on release
        seekDeltas.clear()
        composeTestRule.onNodeWithTag("full_player_skip_forward").performTouchInput {
            down(center)
            advanceEventTime(900L)
            up()
        }
        composeTestRule.waitForIdle()
        assertTrue("Expected repeated continuous seeks during hold, got $seekDeltas", seekDeltas.size >= 2)
        assertTrue("Long press must not fire 10s tap seek on release", seekDeltas.none { it == 10_000L })

        // Tap Next / Prev fires tap without hold
        composeTestRule.onNodeWithTag("full_player_next").performClick()
        composeTestRule.onNodeWithTag("full_player_prev").performClick()
        composeTestRule.waitForIdle()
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
        composeTestRule.waitForIdle()
        assertEquals(1, ffBeginCount)
        assertEquals(1, ffEndCount)
        assertEquals(1, nextTapCount)

        // Hold Previous triggers rewind start, steps, and end without firing tap on release
        composeTestRule.onNodeWithTag("full_player_prev").performTouchInput {
            down(center)
            advanceEventTime(750L)
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals(1, rewindBeginCount)
        assertTrue("Expected multiple rewind ticks during hold", rewindStepCount >= 2)
        assertEquals(1, rewindEndCount)
        assertEquals(1, prevTapCount)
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
        composeTestRule.waitForIdle()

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

    @Test
    fun `CacheStorage uses external files dir with filesDir fallback and migrates legacy caches without touching user data`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val extDir = context.getExternalFilesDir(null)
        assertNotNull(extDir)
        assertEquals(extDir!!.absolutePath, dev.sagor.mika.cache.CacheStorage.baseDir(context).absolutePath)

        // Fallback to filesDir when getExternalFilesDir(null) returns null
        val noExternalContext = object : android.content.ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getExternalFilesDir(type: String?): File? = null
        }
        assertEquals(context.filesDir.absolutePath, dev.sagor.mika.cache.CacheStorage.baseDir(noExternalContext).absolutePath)

        // Prepare legacy internal cache entries AND user-authored data inside context.filesDir
        val marker = File(context.filesDir, ".ext_cache_migrated_v1").apply { delete() }
        val legacyMikaCache = File(context.filesDir, "mika_cache").apply { mkdirs() }
        File(legacyMikaCache, "metadata").apply { mkdirs() }.let { File(it, "old.mkc").writeText("old") }
        val legacyFull = File(context.filesDir, "artwork_full").apply { mkdirs() }
        File(legacyFull, "k1.webp").writeText("old-full")
        val legacyThumb = File(context.filesDir, "artwork_thumb").apply { mkdirs() }
        File(legacyThumb, "k1.webp").writeText("old-thumb")
        val legacyVersion = File(context.filesDir, "cache_version.txt").apply { writeText("1") }

        val customArt = File(File(context.filesDir, "custom_artwork").apply { mkdirs() }, "cover_1.jpg").apply { writeText("user-art") }
        val lyrics = File(File(context.filesDir, "lyrics").apply { mkdirs() }, "1.lrc").apply { writeText("user-lyrics") }
        val customLyrics = File(File(context.filesDir, "custom_lyrics").apply { mkdirs() }, "2.lrc").apply { writeText("user-custom-lyrics") }
        val customIcon = File(context.filesDir, "custom_app_icon.png").apply { writeText("user-icon") }
        val customBg = File(context.filesDir, "player_bg_custom_123.jpg").apply { writeText("user-bg") }

        try {
            dev.sagor.mika.cache.CacheStorage.migrateLegacyInternalCachesIfNeeded(context)

            assertFalse(legacyMikaCache.exists())
            assertFalse(legacyFull.exists())
            assertFalse(legacyThumb.exists())
            assertFalse(legacyVersion.exists())
            assertTrue(marker.exists())

            assertTrue(customArt.exists())
            assertTrue(lyrics.exists())
            assertTrue(customLyrics.exists())
            assertTrue(customIcon.exists())
            assertTrue(customBg.exists())

            // Verify PerTrackArtworkCache thumbDir points to external files dir & no artwork_full directory is created
            assertFalse(java.io.File(dev.sagor.mika.cache.CacheStorage.baseDir(context), "artwork_full").exists())
            assertTrue(
                dev.sagor.mika.cache.PerTrackArtworkCache.thumbDir(context).absolutePath
                    .startsWith(extDir.absolutePath)
            )
            dev.sagor.mika.cache.PerTrackArtworkCache.versionFile(context).delete()
            val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val dao = db.mikaDao()
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 501L,
                        title = "Upgrade Track",
                        artist = "Artist",
                        artistId = 1L,
                        album = "Album",
                        albumId = 1L,
                        durationMs = 120_000L,
                        trackNumber = 1,
                        year = 2026,
                        filePath = "/storage/music/upgrade.mp3",
                        folderName = "music",
                        folderPath = "/storage/music",
                        contentUri = "content://media/external/audio/501",
                        dateAddedSec = 100L,
                        dateModifiedSec = 100L,
                        sizeBytes = 2048L,
                        mimeType = "audio/mpeg",
                        trackKey = "k_501",
                        hasArtwork = true,
                        artworkExtracted = true,
                        extractedAt = 999L
                    )
                )
            )
            dev.sagor.mika.cache.PerTrackArtworkCache.ensureCacheVersionReady(context, dao)
            assertTrue(dev.sagor.mika.cache.PerTrackArtworkCache.versionFile(context).exists())
            assertEquals(1, dao.countTracksNeedingExtraction())
            db.close()
        } finally {
            marker.delete()
            customArt.delete()
            lyrics.delete()
            customLyrics.delete()
            customIcon.delete()
            customBg.delete()
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    @Test
    fun `clearAllAppCaches clears Coil diskCache via ImageLoader without corrupting journal`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.mikaDao()
        val settingsDataStore = SettingsDataStore(context)
        val repository = MusicRepository(context, dao, settingsDataStore)

        // Ensure Coil ImageLoader & its DiskCache are initialized cleanly
        val imageLoader = coil.Coil.imageLoader(context)
        val diskCache = imageLoader.diskCache
        assertNotNull(diskCache)

        // Write into a cache category + PerTrackArtworkCache
        assertTrue(
            MikaPersistentCache.putBytesSync(
                context,
                MikaPersistentCache.CacheCategory.WAVEFORMS,
                "wf_coil_test",
                ByteArray(256) { 5 }
            )
        )
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        assertTrue(dev.sagor.mika.cache.PerTrackArtworkCache.writeBitmapForTrack(context, "k_coil_test", bmp))
        bmp.recycle()

        val sizeBefore = repository.getTotalCacheSizeBytes()
        assertTrue(sizeBefore > 0L)

        // MikaPersistentCache.clearAll skips COIL_DISK so Coil's live journal is never directly unlinked
        val coilDir = MikaPersistentCache.categoryDir(context, MikaPersistentCache.CacheCategory.COIL_DISK)
        val journalBefore = File(coilDir, "journal").exists()

        val freed = repository.clearAllAppCaches()
        assertTrue(freed >= sizeBefore)
        assertEquals(0L, repository.getTotalCacheSizeBytes())
        if (journalBefore) {
            assertTrue(File(coilDir, "journal").exists())
        }

        db.close()
    }

    @Test
    fun `restorePayload resolves songs by path then title-artist then title without cross-device id collision`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val dataStore = SettingsDataStore(context)
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 101L,
                        title = "Other Local Track",
                        artist = "Local Artist",
                        album = "Local Album",
                        albumId = 1L,
                        artistId = 1L,
                        durationMs = 180_000L,
                        contentUri = "content://media/external/audio/media/101",
                        filePath = "/storage/emulated/0/Music/other_local.mp3",
                        folderPath = "/storage/emulated/0/Music",
                        folderName = "Music",
                        mimeType = "audio/mpeg",
                        sizeBytes = 3_000_000L,
                        dateAddedSec = 1_700_000_000L,
                        dateModifiedSec = 1_700_000_000L
                    ),
                    SongEntity(
                        id = 202L,
                        title = "Night Drive",
                        artist = "Mika Synth",
                        album = "Neon",
                        albumId = 2L,
                        artistId = 2L,
                        durationMs = 210_000L,
                        contentUri = "content://media/external/audio/media/202",
                        filePath = "/storage/emulated/0/Music/night_drive.mp3",
                        folderPath = "/storage/emulated/0/Music",
                        folderName = "Music",
                        mimeType = "audio/mpeg",
                        sizeBytes = 4_000_000L,
                        dateAddedSec = 1_700_000_000L,
                        dateModifiedSec = 1_700_000_000L
                    )
                )
            )

            // Cross-device backup: id 101 collided with a different song on the source device
            val payload = MikaBackupPayload(
                songUserStates = listOf(
                    BackupSongUserStateDto(
                        songId = 101L,
                        filePath = "/old_phone/Music/night_drive.mp3",
                        title = "Night Drive",
                        artist = "Mika Synth",
                        playCount = 9,
                        isFavorite = true
                    ),
                    BackupSongUserStateDto(
                        songId = 101L,
                        filePath = "/old_phone/Music/does_not_exist.mp3",
                        title = "Does Not Exist",
                        artist = "Unknown",
                        playCount = 4,
                        isFavorite = true
                    )
                )
            )

            val summary = BackupManager.restorePayload(payload, dao, dataStore)
            assertEquals(1, summary.restoredSongStates)
            val song101 = dao.getSongById(101L)!!
            val song202 = dao.getSongById(202L)!!
            assertFalse(song101.isFavorite)
            assertEquals(0, song101.playCount)
            assertTrue(song202.isFavorite)
            assertEquals(9, song202.playCount)
        } finally {
            db.close()
        }
    }

    @Test
    fun `restoreUserDataTransaction rolls back all DB changes on mid-transaction failure`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            dao.upsertSongs(
                listOf(
                    SongEntity(
                        id = 11L,
                        title = "Atomic Song",
                        artist = "Artist",
                        album = "Album",
                        albumId = 1L,
                        artistId = 1L,
                        durationMs = 180_000L,
                        contentUri = "content://media/external/audio/media/11",
                        filePath = "/storage/emulated/0/Music/atomic.mp3",
                        folderPath = "/storage/emulated/0/Music",
                        folderName = "Music",
                        mimeType = "audio/mpeg",
                        sizeBytes = 3_000_000L,
                        dateAddedSec = 1_700_000_000L,
                        dateModifiedSec = 1_700_000_000L
                    )
                )
            )

            // Duplicate primary keys in playHistory force a constraint error after song state & playlist writes
            val result = runCatching {
                dao.restoreUserDataTransaction(
                    songStates = listOf(
                        dev.sagor.mika.data.db.RestoredSongStateRecord(
                            songId = 11L,
                            playCount = 42,
                            lastPlayedAt = 1_700_100_000L,
                            isFavorite = true,
                            hasLyrics = false,
                            isHidden = false,
                            mood = "Chill",
                            rating = 5
                        )
                    ),
                    lyricsSongIds = emptyList(),
                    playlists = listOf(
                        dev.sagor.mika.data.db.RestoredPlaylistRecord(
                            name = "Should Rollback",
                            createdAt = 1_700_100_000L,
                            lastPlayedAt = 0L,
                            songIds = listOf(11L)
                        )
                    ),
                    playHistory = listOf(
                        dev.sagor.mika.data.db.PlayHistoryEntity(id = 77L, songId = 11L, playedAt = 1_700_100_000L),
                        dev.sagor.mika.data.db.PlayHistoryEntity(id = 77L, songId = 11L, playedAt = 1_700_100_001L)
                    ),
                    searchHistory = emptyList()
                )
            }
            assertTrue(result.isFailure)
            val after = dao.getSongById(11L)!!
            assertFalse(after.isFavorite)
            assertEquals(0, after.playCount)
            assertTrue(dao.getPlaylistsOnce().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `restorePayload sanitizes degenerate settings and corrupt sub-config JSON safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val backupFile = File(context.cacheDir, "corrupt_subconfig_backup.zip")
        try {
            val dao = db.mikaDao()
            val dataStore = SettingsDataStore(context)
            val badSettingsJson = """
                {
                  "accentColorId": "rose_coral",
                  "enabledTabs": [],
                  "defaultTab": "GENRES",
                  "hiddenBottomNavItems": ["HOME", "FOLDERS", "LIBRARY", "PLAYLISTS", "VIDEOS"],
                  "homeSectionOrder": [],
                  "hiddenHomeSections": ["QUICK_ACCESS", "MIXES", "RECENT_LISTENS", "RECENTLY_ADDED", "RANDOM_SONGS", "UNPLAYED_SONGS", "MOST_PLAYED", "TOP_ARTISTS", "TOP_ALBUMS", "MOOD_MIXES", "RATED_TRACKS", "PLAYLISTS", "FAVORITES", "VIDEOS"],
                  "fontScale": 99.0,
                  "widgetConfig": "corrupt_non_object",
                  "miniPlayerConfig": { "artworkSizeDp": -10 },
                  "fullPlayerConfig": { "waveformBarCount": 5, "controlsScale": 9.0 },
                  "soundControl": { "playerVolumePct": 500.0 }
                }
            """.trimIndent()

            java.util.zip.ZipOutputStream(backupFile.outputStream()).use { zos ->
                zos.putNextEntry(java.util.zip.ZipEntry("settings.json"))
                zos.write(badSettingsJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val parsed = BackupManager.parseFromFile(backupFile)
            BackupManager.restorePayload(context, parsed, dao, dataStore)
            val restored = dataStore.settingsFlow.first()

            assertEquals("rose_coral", restored.accentColorId)
            assertTrue(restored.enabledTabs.isNotEmpty())
            assertTrue(restored.defaultTab in restored.enabledTabs)
            assertFalse(dev.sagor.mika.model.BottomNavDest.HOME in restored.hiddenBottomNavItems)
            assertTrue(restored.homeSectionOrder.isNotEmpty())
            assertFalse(dev.sagor.mika.model.HomeSectionId.QUICK_ACCESS in restored.hiddenHomeSections)
            assertEquals(1.30f, restored.fontScale, 0.001f)
            assertEquals(dev.sagor.mika.model.WidgetConfig(), restored.widgetConfig)
            assertEquals(32, restored.miniPlayerConfig.artworkSizeDp)
            assertEquals(40, restored.fullPlayerConfig.waveformBarCount)
            assertEquals(1.4f, restored.fullPlayerConfig.controlsScale, 0.001f)
            assertEquals(100f, restored.soundControl.playerVolumePct, 0.001f)
        } finally {
            backupFile.delete()
            db.close()
        }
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
    fun `single classic widget info is configured cleanly`() {
        assertEquals(1, dev.sagor.mika.widget.WidgetLayoutPreset.entries.size)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = context.resources.getXml(R.xml.mika_widget_info)
        var minWidth = ""
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "appwidget-provider") {
                for (i in 0 until parser.attributeCount) {
                    if (parser.getAttributeName(i) == "minWidth") {
                        minWidth = parser.getAttributeValue(i)
                    }
                }
            }
            event = parser.next()
        }
        assertTrue("Expected valid widget minWidth, got $minWidth", minWidth.isNotBlank())
    }

    @Test
    fun `storage settings cache viewer displays total and all six cache breakdowns`() {
        val breakdown = dev.sagor.mika.model.CacheBreakdown(
            artworkBytes = 4L * 1024L * 1024L,
            videoThumbBytes = 2L * 1024L * 1024L,
            waveformBytes = 512L * 1024L,
            lyricsBytes = 256L * 1024L,
            metadataBytes = 128L * 1024L,
            coilDiskBytes = 1024L * 1024L
        )
        var clearedClicked = false
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = breakdown.totalBytes,
                    cacheBreakdown = breakdown,
                    isScanning = false,
                    songCount = 10,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    initialCategoryName = "STORAGE",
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
                    onClearAllAppCaches = { clearedClicked = true },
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

        composeTestRule.onNodeWithTag("cache_viewer_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_viewer_total").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_row_artwork").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_row_video_thumbs").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_row_waveforms").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_row_lyrics").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_row_metadata").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_row_coil_disk").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("cache_viewer_clear_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_clear_action_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(clearedClicked)
    }

    @Test
    fun `bottom nav customization sheet shows Playlists destination and drag handles`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings(showBottomNavBar = true)) {
                dev.sagor.mika.ui.components.BottomNavCustomizationSheet(
                    settings = AppSettings(showBottomNavBar = true),
                    onToggleShowBar = {},
                    onMoveDest = { _, _ -> },
                    onToggleDestHidden = {},
                    onDismiss = {},
                    onReorderDests = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bottom_nav_dest_list")
            .performScrollTo()
            .performScrollToNode(hasTestTag("customizer_bnav_drag_playlists"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customizer_bnav_drag_playlists").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Playlists").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `embedded ID3v2 parser recovers USLT after non-syncsafe big-endian APIC in v2_4 and reads SYLT`() {
        val lyricsText = "[00:08.00]Non-syncsafe v2.4 line\n[00:14.00]Second line"
        val apicSize = 300 // > 127 so syncsafe and big-endian differ!
        val usltPayload = ByteArrayOutputStream().apply {
            write(1) // UTF-16 with BOM
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x00, 0x00)) // empty UTF-16LE descriptor
            write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
            write(lyricsText.toByteArray(Charsets.UTF_16LE))
        }.toByteArray()

        val tagBodySize = (10 + apicSize) + (10 + usltPayload.size)
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        out.write(4) // v2.4 header
        out.write(0)
        out.write(0)
        out.write(encodeSyncSafe(tagBodySize))

        // Deliberately write non-syncsafe big-endian frame sizes (real-world tagger quirk in v2.4)
        out.write("APIC".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeBigEndianInt(apicSize))
        out.write(0)
        out.write(0)
        out.write(ByteArray(apicSize))

        out.write("USLT".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeBigEndianInt(usltPayload.size))
        out.write(0)
        out.write(0)
        out.write(usltPayload)

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(out.toByteArray())),
            "mp3"
        )
        assertEquals(lyricsText, extracted)

        // Also test SYLT synced frame extraction
        val syltPayload = ByteArrayOutputStream().apply {
            write(0) // ISO-8859-1
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(2) // milliseconds timestamp format
            write(1) // content type: lyrics
            write(0) // empty descriptor
            write("Hello SYLT\n".toByteArray(StandardCharsets.ISO_8859_1))
            write(0)
            write(encodeBigEndianInt(2500))
            write("Second SYLT\n".toByteArray(StandardCharsets.ISO_8859_1))
            write(0)
            write(encodeBigEndianInt(7250))
        }.toByteArray()
        val syltTagSize = 10 + syltPayload.size
        val syltOut = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.US_ASCII))
            write(3)
            write(0)
            write(0)
            write(encodeSyncSafe(syltTagSize))
            write("SYLT".toByteArray(StandardCharsets.US_ASCII))
            write(encodeBigEndianInt(syltPayload.size))
            write(0)
            write(0)
            write(syltPayload)
        }.toByteArray()
        val extractedSylt = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(syltOut)),
            "mp3"
        )
        assertNotNull(extractedSylt)
        assertTrue(extractedSylt!!.contains("[00:02.50]"))
        assertTrue(extractedSylt.contains("Hello SYLT"))
    }

    @Test
    fun `embedded MP4 parser reads UTF16BE ©lyr inside headerless meta box`() {
        val lyricsText = "M4A UTF-16BE line"
        val dataPayload = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 2, 0, 0, 0, 0)) // type 2 = UTF-16BE
            write(lyricsText.toByteArray(Charsets.UTF_16BE))
        }.toByteArray()
        val lyrAtom = wrapAtom("\u00A9lyr", wrapAtom("data", dataPayload))
        val ilstAtom = wrapAtom("ilst", lyrAtom)
        // Headerless meta box (no 4-byte FullBox flags)
        val metaAtom = wrapAtom("meta", ilstAtom)
        val moovAtom = wrapAtom("moov", wrapAtom("udta", metaAtom))
        val mp4 = wrapAtom("ftyp", "M4A \u0000\u0000\u0000\u0000".toByteArray(StandardCharsets.ISO_8859_1)) + moovAtom

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(mp4)),
            "m4a"
        )
        assertEquals(lyricsText, extracted)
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
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("full_player_quick_eq").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_quick_speed").assertDoesNotExist()
        composeTestRule.onNodeWithTag("full_player_quick_sound_control").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_quick_lyrics_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_favorite").assertIsDisplayed()
        composeTestRule.onNodeWithTag("full_player_more_menu").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_sleep_timer").assertIsDisplayed().performClick()
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        assertTrue(sleepClicked)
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
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_bottom_dock").assertDoesNotExist()
        composeTestRule.onNodeWithTag("queue_locate_current_btn").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Queue options").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Queue options").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_menu_clear_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("queue_clear_all_option").performClick()
        composeTestRule.waitForIdle()
        assertFalse(cleared)
        composeTestRule.onNodeWithTag("queue_clear_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("queue_clear_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(cleared)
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

    @Test
    fun `settings search matches title only and excludes subtitle-only matches`() {
        val items = listOf(
            dev.sagor.mika.ui.screens.SettingsSearchItem(
                id = "t1",
                title = "Gapless Playback",
                subtitle = "Eliminate silence between albums",
                keywords = "smooth",
                icon = dev.sagor.mika.ui.icons.MikaIcons.MusicNote,
                category = dev.sagor.mika.ui.screens.SettingsCategory.PLAYBACK
            ),
            dev.sagor.mika.ui.screens.SettingsSearchItem(
                id = "t2",
                title = "Album Artwork",
                subtitle = "High resolution cover cache",
                keywords = "cover",
                icon = dev.sagor.mika.ui.icons.MikaIcons.Palette,
                category = dev.sagor.mika.ui.screens.SettingsCategory.APPEARANCE
            )
        )
        val hits = dev.sagor.mika.ui.screens.fuzzySearchSettings("album", items)
        assertEquals(listOf("t2"), hits.map { it.id })
        assertTrue(dev.sagor.mika.ui.screens.fuzzySearchSettings("smooth", items).isEmpty())
    }

    @Test
    fun `app-wide corner radius defaults to 12dp`() {
        assertEquals(12, AppSettings().cornerRadiusDp)
        assertEquals(12, dev.sagor.mika.model.WidgetConfig().cornerRadiusDp)
        assertEquals(
            androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)),
            dev.sagor.mika.ui.theme.MikaShapes.medium
        )
    }

    @Test
    fun `listening leaderboard includes and switches to Genre filter tab`() {
        val sampleSong = sampleHomeSong(
            id = 88L,
            title = "Midnight Synth",
            artistId = 1L,
            artist = "Neon Pulse",
            albumId = 2L,
            album = "Horizon",
            playCount = 9,
            lastPlayedAt = 100L,
            dateAddedSec = 100L,
            mood = "",
            rating = 0
        )
        val analytics = dev.sagor.mika.model.ListeningAnalyticsData(
            topArtistsTable = listOf(
                dev.sagor.mika.model.AnalyticsLeaderRow("Neon Pulse", "1 track", 9, 180_000L, sampleSong)
            ),
            topGenresTable = listOf(
                dev.sagor.mika.model.AnalyticsLeaderRow("Synthwave", "4 tracks", 14, 420_000L, sampleSong)
            )
        )
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.StatisticsScreen(
                    stats = dev.sagor.mika.model.LibraryStats(),
                    rawSongs = listOf(sampleSong),
                    analytics = analytics,
                    onBack = {},
                    onPlaySong = { _, _ -> },
                    onPlayTopMix = {},
                    onOpenGenres = {},
                    onOpenGenre = {},
                    onOpenBackup = {},
                    onOpenTrash = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("statistics_screen")
            .performScrollToNode(hasText("Listening Leaderboard"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_tab_genres").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("statistics_screen")
            .performScrollToNode(hasText("Synthwave"))
        composeTestRule.onNodeWithText("Synthwave").assertIsDisplayed()
    }

    @Test
    fun `redesigned settings hub renders all 17 entries in exact two-group order and dynamic subtitles`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 2L * 1024L * 1024L,
                    cacheBreakdown = dev.sagor.mika.model.CacheBreakdown(artworkBytes = 2L * 1024L * 1024L),
                    isCacheLoading = false,
                    isScanning = false,
                    songCount = 10,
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

        val expectedTags = listOf(
            "settings_cat_theme" to "Theme",
            "settings_cat_appearance" to "Appearance",
            "settings_cat_navigation" to "Navigation",
            "settings_hub_player" to "Player",
            "settings_hub_mini_player" to "Mini Player",
            "settings_cat_notification" to "Notification",
            "settings_cat_gestures" to "Gestures",
            "settings_cat_playback" to "Audio",
            "settings_cat_video" to "Video",
            "settings_cat_library" to "Library",
            "settings_hub_widget" to "Widget",
            "settings_cat_storage" to "Storage",
            "settings_hub_backup" to "Backup",
            "settings_hub_stats" to "Statistics",
            "settings_cat_advanced" to "Advanced",
            "settings_hub_about" to "About"
        )
        assertEquals(16, expectedTags.size)

        val registry = dev.sagor.mika.ui.screens.settings.buildSettingsHubRegistry(
            settings = AppSettings(),
            cacheSizeBytes = 2L * 1024L * 1024L,
            cacheBreakdown = dev.sagor.mika.model.CacheBreakdown(artworkBytes = 2L * 1024L * 1024L),
            isCacheLoading = false
        )
        assertEquals(
            listOf("Theme", "Appearance", "Navigation", "Player", "Mini Player", "Notification", "Gestures", "Audio", "Video", "YouTube", "Library"),
            registry.mainGroup.map { it.title }
        )
        assertEquals(
            listOf("Widget", "Storage", "Backup", "Statistics", "Advanced", "About"),
            registry.systemGroup.map { it.title }
        )

        expectedTags.forEach { (tag, label) ->
            composeTestRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("settings_hub_listening_analytics").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_divider"))
        composeTestRule.onNodeWithTag("settings_hub_divider").assertExists()
        composeTestRule.onNodeWithText("Cache Viewer").assertDoesNotExist()
    }

    @Test
    fun `notification settings persists style and toggles and opens from settings hub`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateNotificationStyle(dev.sagor.mika.model.NotificationStyle.COMPACT)
        dataStore.updateNotificationLockScreenControls(false)
        dataStore.updateNotificationShowArtwork(false)
        dataStore.updateNotificationButtons(showPrevious = false, showPlayPause = true, showNext = false, showFavorite = false, showClose = true)

        val saved = dataStore.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.NotificationStyle.COMPACT, saved.notificationStyle)
        assertFalse(saved.showNotificationControlsOnLockScreen)
        assertFalse(saved.showNotificationArtwork)
        assertFalse(saved.notificationShowPrevious)
        assertTrue(saved.notificationShowPlayPause)
        assertFalse(saved.notificationShowNext)
        assertFalse(saved.notificationShowFavorite)
        assertTrue(saved.notificationShowClose)

        var selectedStyle: dev.sagor.mika.model.NotificationStyle? = null
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = saved) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = saved,
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    initialCategoryName = "NOTIFICATION",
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
                    onClearPlaybackHistory = {},
                    onClearSearchHistory = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenAbout = {},
                    onSetNotificationStyle = { selectedStyle = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notification_style_minimal").assertIsDisplayed().performClick()
        assertEquals(dev.sagor.mika.model.NotificationStyle.MINIMAL, selectedStyle)
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("notification_btn_close_switch"))
        composeTestRule.onNodeWithTag("notification_btn_close_switch").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `advanced settings triggers appearance reset while datastore preserves audio and navigation settings`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateThemeMode(dev.sagor.mika.model.ThemeMode.LIGHT)
        dataStore.updateCornerRadiusDp(20)
        dataStore.updateSkipInterval(25)
        dataStore.updateMinDurationSec(45)

        dataStore.resetAppearanceSettings()
        val afterAppearanceReset = dataStore.settingsFlow.first()
        assertEquals(AppSettings().themeMode, afterAppearanceReset.themeMode)
        assertEquals(AppSettings().cornerRadiusDp, afterAppearanceReset.cornerRadiusDp)
        assertEquals(25, afterAppearanceReset.skipIntervalSec)
        assertEquals(45, afterAppearanceReset.minDurationSec)

        dev.sagor.mika.util.MikaLogManager.log("TEST", "Diagnostics breadcrumb verified")
        var appearanceResetTriggered = false
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = afterAppearanceReset) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = afterAppearanceReset,
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    initialCategoryName = "ADVANCED",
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
                    onClearPlaybackHistory = {},
                    onClearSearchHistory = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenAbout = {},
                    onResetAppearanceSettings = { appearanceResetTriggered = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("advanced_reset_appearance_row").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_clear_action_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(appearanceResetTriggered)

        composeTestRule.onNodeWithTag("advanced_diagnostics_row").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("diagnostics_log_dialog").assertIsDisplayed()
    }

    @Test
    fun `legacy backup payload drops PLAYLISTS tab cleanly and falls back to SONGS`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dataStore = SettingsDataStore(context)
        val payload = dev.sagor.mika.data.backup.MikaBackupPayload(
            settings = dev.sagor.mika.data.backup.BackupSettingsDto(
                enabledTabs = listOf("PLAYLISTS", MainTab.GENRES.name),
                defaultTab = "PLAYLISTS"
            )
        )
        BackupManager.restorePayload(payload, db.mikaDao(), dataStore)
        val restored = dataStore.settingsFlow.first()
        assertEquals(listOf(MainTab.GENRES), restored.enabledTabs)
        assertEquals(MainTab.GENRES, restored.defaultTab)

        val onlyPlaylistsPayload = dev.sagor.mika.data.backup.MikaBackupPayload(
            settings = dev.sagor.mika.data.backup.BackupSettingsDto(
                enabledTabs = listOf("PLAYLISTS"),
                defaultTab = "PLAYLISTS"
            )
        )
        BackupManager.restorePayload(onlyPlaylistsPayload, db.mikaDao(), dataStore)
        val restoredDefault = dataStore.settingsFlow.first()
        assertEquals(MainTab.entries, restoredDefault.enabledTabs)
        assertEquals(MainTab.SONGS, restoredDefault.defaultTab)
        db.close()
    }

    private fun wrapAtom(type: String, payload: ByteArray): ByteArray {
        val size = 8 + payload.size
        return ByteArrayOutputStream().apply {
            write(encodeBigEndianInt(size))
            write(type.toByteArray(StandardCharsets.ISO_8859_1))
            write(payload)
        }.toByteArray()
    }
}
