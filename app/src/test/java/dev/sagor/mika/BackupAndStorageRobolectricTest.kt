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
class BackupAndStorageRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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

}
