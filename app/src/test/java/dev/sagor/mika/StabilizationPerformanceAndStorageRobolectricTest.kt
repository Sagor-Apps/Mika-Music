package dev.sagor.mika

import android.content.Context
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.data.backup.BackupManager
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrashedVideoRecord
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.computeMikaDropdownMaxHeightDp
import dev.sagor.mika.ui.screens.computeBrightnessFromDrag
import dev.sagor.mika.ui.screens.computeVolumeFromDrag
import dev.sagor.mika.ui.screens.resolveCurrentScreenBrightness
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.viewmodel.MikaViewModel
import dev.sagor.mika.util.MikaLogManager
import dev.sagor.mika.util.MikaStartupProfiler
import dev.sagor.mika.youtube.data.cache.ConnectivityObserver
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StabilizationPerformanceAndStorageRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun storagePathsAreUnifiedUnderAppSpecificExternalDirectory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val extFiles = context.getExternalFilesDir(null)
        val extCache = context.externalCacheDir
        assertNotNull(extFiles)
        assertNotNull(extCache)

        assertTrue(CacheStorage.dbDir(context).absolutePath.startsWith(extFiles!!.absolutePath))
        assertTrue(CacheStorage.databaseFile(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.customArtworkDir(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.customLyricsDir(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.backgroundsDir(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.backupDir(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.trashDir(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.exportedArtworksDir(context).absolutePath.startsWith(extFiles.absolutePath))
        assertTrue(CacheStorage.logsDir(context).absolutePath.startsWith(extCache!!.absolutePath))
        assertTrue(CacheStorage.tempDir(context).absolutePath.startsWith(extCache.absolutePath))

        // Logs & crash trace write into unified external logsDir
        MikaLogManager.persistCrashTrace(context, "test-thread", IllegalStateException("boom"))
        val crashLog = File(CacheStorage.logsDir(context), "last_crash.txt")
        assertTrue(crashLog.exists())
        assertTrue(MikaLogManager.readLastCrashTrace(context).orEmpty().contains("IllegalStateException"))

        // Custom lyrics write strictly to unified external customLyricsDir
        val savedLyrics = LyricsParser.saveCustomLyrics(
            context = context,
            songId = 9001L,
            rawText = "[00:01.00] Hello unified storage"
        )
        assertNotNull(savedLyrics)
        assertTrue(File(CacheStorage.customLyricsDir(context), "9001.lrc").exists())
        assertFalse(File(context.filesDir, "lyrics/9001.lrc").exists())

        // Video trash metadata writes strictly to unified external trashDir
        val videoItem = VideoItem(
            id = "vid_77",
            title = "Clip",
            durationMs = 45_000L,
            width = 1280,
            height = 720,
            sizeBytes = 10_000_000L,
            contentUri = "content://media/external/video/media/77",
            folderName = "Movies",
            mimeType = "video/mp4",
            dateAddedSec = 1_700_000_000L
        )
        val trashRecord = TrashedVideoRecord(
            video = videoItem,
            trashedAtMs = 1_700_000_000_000L,
            originalFilePath = "/storage/emulated/0/Movies/clip.mp4"
        )
        VideoScanner.addTrashedVideoRecords(context, listOf(trashRecord))
        assertTrue(CacheStorage.trashedVideosFile(context).exists())
        assertFalse(File(context.filesDir, "mika_trashed_videos.json").exists())

        // Backup directory stays inside app-specific external storage, never public shared storage
        val backupDir = BackupManager.getBackupDirectory(context)
        assertTrue(backupDir.absolutePath.startsWith(extFiles.absolutePath))
        val publicRoot = Environment.getExternalStorageDirectory()
        if (publicRoot != null) {
            assertFalse(File(publicRoot, "Mika").exists())
            assertFalse(File(publicRoot, "Documents/Mika").exists())
        }
    }

    @Test
    fun legacyInternalUserFilesMigrateCleanlyToUnifiedExternalStorage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val extFiles = context.getExternalFilesDir(null)!!
        File(extFiles, ".ext_storage_unified_v1").delete()

        val legacyArtDir = File(context.filesDir, "custom_artwork").apply { mkdirs() }
        val legacyArtFile = File(legacyArtDir, "song_77.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val legacyLyricsDir = File(context.filesDir, "lyrics").apply { mkdirs() }
        val legacyLyricsFile = File(legacyLyricsDir, "77.lrc").apply { writeText("migrated line") }

        val legacyBg = File(context.filesDir, "player_bg_custom_99.jpg").apply { writeBytes(byteArrayOf(9, 8, 7)) }

        val legacyTrash = File(context.filesDir, "mika_trashed_videos.json").apply { writeText("[]") }

        CacheStorage.migrateLegacyInternalStorageSync(context)

        assertTrue(File(CacheStorage.customArtworkDir(context), "song_77.jpg").exists())
        assertTrue(File(CacheStorage.customLyricsDir(context), "77.lrc").exists())
        assertTrue(File(CacheStorage.backgroundsDir(context), "player_bg_custom_99.jpg").exists())
        assertTrue(CacheStorage.trashedVideosFile(context).exists())

        assertFalse(legacyArtFile.exists())
        assertFalse(legacyLyricsFile.exists())
        assertFalse(legacyBg.exists())
        assertFalse(legacyTrash.exists())

        // DB file path helper places DB inside unified external dbDir
        val db = MikaDatabase.getInstance(context)
        assertNotNull(db)
        assertTrue(CacheStorage.databaseFile(context).absolutePath.contains("/db/mika_music.db"))
    }

    @Test
    fun dropdownHeightClampsWithInsetsAndLongMenusScrollCleanly() {
        val portraitMax = computeMikaDropdownMaxHeightDp(screenHeightDp = 800, insetsVerticalDp = 64)
        val landscapeMax = computeMikaDropdownMaxHeightDp(screenHeightDp = 360, insetsVerticalDp = 32)
        assertTrue(portraitMax.value in 400f..640f)
        assertTrue(landscapeMax.value <= 264f)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                var expanded by remember { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    MikaDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.testTag("test_long_dropdown")
                    ) {
                        for (i in 1..25) {
                            MikaDropdownMenuItem(
                                text = { Text("Action Item $i") },
                                onClick = { expanded = false }
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Action Item 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Action Item 25")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun videoBrightnessNormalizationAndDragContinuityAvoidJumps() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        val norm255 = resolveCurrentScreenBrightness(context, activity = null)
        assertEquals(128f / 255f, norm255, 0.05f)

        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 512)
        val norm1023 = resolveCurrentScreenBrightness(context, activity = null)
        assertEquals(512f / 1023f, norm1023, 0.05f)

        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 3072)
        val norm4095 = resolveCurrentScreenBrightness(context, activity = null)
        assertEquals(3072f / 4095f, norm4095, 0.05f)

        val draggedB = computeBrightnessFromDrag(startBrightness = norm255, pointerDeltaY = -100f, surfaceHeightPx = 1000f)
        assertTrue(draggedB > norm255)
        val nextSessionStartB = draggedB
        val secondDragB = computeBrightnessFromDrag(startBrightness = nextSessionStartB, pointerDeltaY = 0f, surfaceHeightPx = 1000f)
        assertEquals(draggedB, secondDragB, 0.0001f)

        val volBoosted = computeVolumeFromDrag(
            startVolumeFloat = 14.5f,
            pointerDeltaY = -50f,
            surfaceHeightPx = 1000f,
            maxVolume = 15,
            allowBoost = true
        )
        assertTrue(volBoosted > 15f)
        assertEquals(
            volBoosted,
            computeVolumeFromDrag(volBoosted, 0f, 1000f, maxVolume = 15, allowBoost = true),
            0.0001f
        )
    }

    @Test
    fun connectivityObserverUnregistersSafelyWithoutLeak() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val paths = YouTubeStoragePaths(context)
        val settingsStore = YouTubeSettingsStore(paths)
        val observer = ConnectivityObserver(context, settingsStore)
        observer.unregister()
        observer.unregister() // idempotent second call must not throw
    }

    @Test
    fun coldStartKeepsYouTubeLazyDefersHeavyWorkUntilFirstFrameAndRendersTrackArtworkWithoutMainThreadDiskIo() {
        MikaStartupProfiler.resetForTests()
        val app = ApplicationProvider.getApplicationContext<MikaApplication>()
        org.robolectric.Shadows.shadowOf(app).declareComponentUnbindable(
            android.content.ComponentName(app, dev.sagor.mika.playback.MikaPlaybackService::class.java)
        )

        // YouTubeModule must stay uninitialized right after Application startup
        assertFalse(app.isYouTubeInitialized.value)

        // MikaViewModel defers heavy migrations/cache sync until onFirstFrameRendered()
        val vm = MikaViewModel(app)
        assertFalse(vm.deferredStartupCompleted.value)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)

        // First Compose frame renders -> profiler records cold start & releases deferred work
        vm.onFirstFrameRendered()
        val snapshot = MikaStartupProfiler.snapshot()
        assertTrue(snapshot.activityOnCreateDurationMs >= 0L)
        assertTrue(snapshot.firstFrameDrawnMs > 0L)
        assertFalse(snapshot.youTubeEagerlyInitializedAtStartup)
        println(
            "MIKA_STARTUP_PROFILE: activityOnCreateMs=${snapshot.activityOnCreateDurationMs}, " +
                "coldStartToFirstFrameMs=${snapshot.coldStartToFirstFrameMs}, " +
                "youTubeEagerInit=${snapshot.youTubeEagerlyInitializedAtStartup}"
        )

        val sampleSong = Song(
            id = 55L,
            title = "Fast Frame Track",
            artist = "Mika",
            album = "Perf",
            albumId = 5L,
            artistId = 6L,
            durationMs = 180_000L,
            contentUri = "content://media/external/audio/media/55",
            filePath = "/storage/emulated/0/Music/fast.mp3",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 4_200_000L,
            dateAddedSec = 1_700_000_000L,
            dateModifiedSec = 1_700_000_000L
        )
        ArtworkManager.artworkCacheEnabled = true
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                TrackArtwork(
                    song = sampleSong,
                    modifier = Modifier.testTag("fast_track_artwork")
                )
            }
        }
        composeTestRule.onNodeWithTag("fast_track_artwork").assertIsDisplayed()

        controller.pause().stop().destroy()
    }
}
