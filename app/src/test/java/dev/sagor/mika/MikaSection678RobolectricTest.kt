package dev.sagor.mika

import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.VideoEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.SettingsCategory
import dev.sagor.mika.ui.screens.settings.SettingsScreen
import dev.sagor.mika.ui.screens.VIDEO_2X_INDICATOR_HIDE_DELAY_MS
import dev.sagor.mika.ui.screens.computeCentroidZoomPan
import dev.sagor.mika.ui.screens.settings.sections.settingsVideoCategoryItems
import dev.sagor.mika.ui.theme.MikaTheme
import kotlinx.coroutines.flow.first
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
@Config(sdk = [36])
class MikaSection678RobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun songRowPositionsFavoriteDirectlyNextToMoreButton() {
        val song = Song(
            id = 42L,
            title = "Midnight Echo",
            artist = "Nova",
            album = "Afterglow",
            albumId = 10L,
            artistId = 20L,
            durationMs = 210_000L,
            contentUri = "content://media/external/audio/media/42",
            filePath = "/storage/emulated/0/Music/Midnight.mp3",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 4_200_000L,
            dateAddedSec = 1_700_000L,
            dateModifiedSec = 1_700_000L
        )
        var favToggled = false
        var moreClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SongRow(
                    song = song,
                    isCurrentTrack = false,
                    isPlaying = false,
                    isSelectionMode = false,
                    isSelected = false,
                    showLyricsBadge = false,
                    onClick = {},
                    onLongClick = {},
                    onMoreClick = { moreClicked = true },
                    showLikeButton = true,
                    onToggleFavorite = { favToggled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        val favBounds = composeTestRule.onNodeWithTag("song_like_42")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        val moreBounds = composeTestRule.onNodeWithTag("song_more_42")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow

        // Heart sits directly to the left of the More button with minimal gap
        assertTrue(favBounds.right <= moreBounds.left + 2f)
        assertTrue(moreBounds.left - favBounds.right < 24f)

        composeTestRule.onNodeWithTag("song_like_42").performClick()
        composeTestRule.onNodeWithTag("song_more_42").performClick()
        assertTrue(favToggled)
        assertTrue(moreClicked)
    }

    @Test
    fun daoPersistsVideoFavoriteRatingAndMood() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val uri = "content://media/external/video/media/701"
            dao.upsertVideos(
                listOf(
                    VideoEntity(
                        id = "701",
                        contentUri = uri,
                        title = "Concert Clip",
                        durationMs = 95_000L,
                        width = 1920,
                        height = 1080,
                        sizeBytes = 25_000_000L,
                        mimeType = "video/mp4",
                        folderName = "Movies",
                        dateAddedSec = 1_700_000_000L
                    )
                )
            )
            dao.setVideoFavorite(uri, true)
            dao.setVideoRating(uri, 5)
            dao.setVideoMood(uri, "Energetic")

            val loaded = dao.getAllVideosOnce().single()
            assertTrue(loaded.isFavorite)
            assertEquals(5, loaded.rating)
            assertEquals("Energetic", loaded.mood)
        } finally {
            db.close()
        }
    }

    @Test
    fun storageSettingsShowsAllSevenCachesPerRowClearAndClearAllAndRefreshes() {
        var breakdown by mutableStateOf(
            CacheBreakdown(
                artworkBytes = 1_048_576L,
                videoThumbBytes = 2_097_152L,
                waveformBytes = 524_288L,
                lyricsBytes = 262_144L,
                youtubeImagesBytes = 1_500_000L,
                metadataBytes = 786_432L,
                coilDiskBytes = 1_572_864L
            )
        )
        var refreshCalls = 0
        var clearCalls = 0
        var youtubeRowClears = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = breakdown.totalBytes,
                    cacheBreakdown = breakdown,
                    isScanning = false,
                    songCount = 5,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    initialCategoryName = SettingsCategory.STORAGE.name,
                    onBack = {},
                    onRefreshCacheBreakdown = { refreshCalls++ },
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
                    onClearYouTubeCache = {
                        youtubeRowClears++
                        breakdown = breakdown.copy(youtubeImagesBytes = 0L, youtubeMetadataBytes = 0L)
                    },
                    onClearAllAppCaches = {
                        clearCalls++
                        breakdown = CacheBreakdown()
                    },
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

        composeTestRule.onNodeWithTag("cache_viewer_total").performScrollTo().assertIsDisplayed()
        listOf(
            "cache_row_artwork",
            "cache_row_video_thumbs",
            "cache_row_waveforms",
            "cache_row_lyrics",
            "cache_row_youtube",
            "cache_row_metadata",
            "cache_row_coil_disk"
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        // Per-row Clear for YouTube works immediately without clearing other caches
        composeTestRule.onNodeWithTag("clear_cache_row_youtube").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, youtubeRowClears)

        val initialRefreshes = refreshCalls
        composeTestRule.onNodeWithTag("cache_viewer_clear_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_clear_action_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, clearCalls)
        composeTestRule.onNodeWithTag("cache_viewer_refresh").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(refreshCalls > initialRefreshes)
        composeTestRule.onNodeWithTag("cache_viewer_total").performScrollTo().assertTextContains("0 B")
    }

    @Test
    fun videoSettingsCategoryAndDataStorePersistVideoPreferences() = runBlocking {
        assertTrue(SettingsCategory.VIDEO.title == "Video")

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateRememberVideoPosition(false)
        dataStore.updateAutoRotateVideo(false)
        dataStore.updateDefaultVideoSpeed(1.5f)
        dataStore.updateVideoSeekStepSec(15)

        val saved = dataStore.settingsFlow.first()
        assertFalse(saved.rememberVideoPosition)
        assertFalse(saved.autoRotateVideo)
        assertEquals(1.5f, saved.defaultVideoSpeed, 0.01f)
        assertEquals(15, saved.videoSeekStepSec)

        var rememberToggled = false
        var speedChosen = 0f
        composeTestRule.setContent {
            MikaTheme(settings = saved) {
                LazyColumn(modifier = Modifier.testTag("video_settings_lazy_column")) {
                    settingsVideoCategoryItems(
                        settings = saved,
                        accent = androidx.compose.ui.graphics.Color(0xFF6366F1),
                        activeHighlightKey = null,
                        videoCount = 12,
                        onSetAutoScanVideo = {},
                        onSetIncludeVideosInLibrary = {},
                        onSetVideoGridView = {},
                        onSetRememberVideoPosition = { rememberToggled = true },
                        onSetAutoRotateVideo = {},
                        onSetDefaultVideoSpeed = { speedChosen = it },
                        onSetVideoSeekStepSec = {},
                        onRescanVideos = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auto_scan_video_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("include_videos_in_library_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_settings_lazy_column")
            .performScrollToNode(hasTestTag("remember_video_position_switch"))
        composeTestRule.onNodeWithTag("remember_video_position_switch").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_settings_lazy_column")
            .performScrollToNode(hasTestTag("video_default_speed_dropdown"))
        composeTestRule.onNodeWithTag("video_default_speed_dropdown").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_speed_chip_1.25").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_settings_lazy_column")
            .performScrollToNode(hasTestTag("video_skip_duration_dropdown"))
        composeTestRule.onNodeWithTag("video_skip_duration_dropdown").assertIsDisplayed()

        assertTrue(rememberToggled)
        assertEquals(1.25f, speedChosen, 0.01f)
    }

    @Test
    fun centroidZoomFollowsPinchFocalPointAndAllowsAnyDirectionPan() {
        // Pinch around right-bottom quadrant (750, 450) in a 1000x600 container
        val zoomed = computeCentroidZoomPan(
            currentScale = 1f,
            currentOffsetX = 0f,
            currentOffsetY = 0f,
            zoomDelta = 2f,
            panDeltaX = 0f,
            panDeltaY = 0f,
            centroidX = 750f,
            centroidY = 450f,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        assertEquals(2f, zoomed.scale, 0.001f)
        // Focal point was +250 horizontally and +150 vertically from center, so offset shifts by -250, -150
        assertEquals(-250f, zoomed.offsetX, 0.5f)
        assertEquals(-150f, zoomed.offsetY, 0.5f)

        // Pan diagonally in positive X and negative Y while zoomed (clamped within bounds)
        val panned = computeCentroidZoomPan(
            currentScale = zoomed.scale,
            currentOffsetX = zoomed.offsetX,
            currentOffsetY = zoomed.offsetY,
            zoomDelta = 1f,
            panDeltaX = 80f,
            panDeltaY = -60f,
            centroidX = 500f,
            centroidY = 300f,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        assertEquals(-170f, panned.offsetX, 0.5f)
        assertEquals(-210f, panned.offsetY, 0.5f)

        // Even a narrow portrait video in FIT mode allows panning horizontally when zoomed
        val portraitPan = computeCentroidZoomPan(
            currentScale = 2f,
            currentOffsetX = 0f,
            currentOffsetY = 0f,
            zoomDelta = 1f,
            panDeltaX = 120f,
            panDeltaY = 90f,
            centroidX = 500f,
            centroidY = 300f,
            containerWidth = 1000f,
            containerHeight = 600f,
            contentWidth = 340f,
            contentHeight = 600f
        )
        assertEquals(120f, portraitPan.offsetX, 0.5f)
        assertEquals(90f, portraitPan.offsetY, 0.5f)

        // Zooming back to <= 1.01 snaps cleanly back to center
        val reset = computeCentroidZoomPan(
            currentScale = 1.1f,
            currentOffsetX = 40f,
            currentOffsetY = -30f,
            zoomDelta = 0.85f,
            panDeltaX = 0f,
            panDeltaY = 0f,
            centroidX = 500f,
            centroidY = 300f,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        assertEquals(1f, reset.scale, 0.001f)
        assertEquals(0f, reset.offsetX, 0.001f)
        assertEquals(0f, reset.offsetY, 0.001f)
    }

    @Test
    fun fullVideoPlayerUsesMinimalTopBarControlsAboveSeekbarAndQueuePanel() {
        assertEquals(2_000L, VIDEO_2X_INDICATOR_HIDE_DELAY_MS)

        val video = VideoItem("v1", "content://video/1", "Scene One", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        val audioSong = Song(
            id = 99L,
            title = "Soundtrack",
            artist = "Composer",
            album = "OST",
            albumId = 1L,
            artistId = 1L,
            durationMs = 180_000L,
            contentUri = "content://audio/99",
            filePath = "",
            folderPath = "/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 3_000_000L,
            dateAddedSec = 1L,
            dateModifiedSec = 1L
        )
        val videoSong = Song(
            id = -900L,
            title = "Scene One",
            artist = "Movies",
            album = "Videos",
            albumId = -900L,
            artistId = -900L,
            durationMs = 120_000L,
            contentUri = "content://video/1",
            filePath = "",
            folderPath = "/Videos/Movies",
            folderName = "Movies",
            mimeType = "video/mp4",
            sizeBytes = 1000L,
            dateAddedSec = 1L,
            dateModifiedSec = 1L
        )

        var selectedQueueIdx = -1

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = video,
                        queue = listOf(video),
                        currentIndex = 0,
                        isPlaying = false,
                        isFullScreenOpen = true
                    ),
                    videoAspectRatio = 16f / 9f,
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {},
                    sharedQueue = listOf(audioSong, videoSong),
                    sharedQueueIndex = 1,
                    onSelectSharedQueueIndex = { selectedQueueIdx = it },
                    soundControlContent = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Forward/backward 10s buttons removed
        composeTestRule.onNodeWithContentDescription("Rewind 10s").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Forward 10s").assertDoesNotExist()

        // Only Queue & More at top right; playback controls sit ABOVE the seekbar
        composeTestRule.onNodeWithTag("video_queue_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_dock_quick_actions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_time_elapsed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_time_total").assertIsDisplayed()

        val transportBounds = composeTestRule.onNodeWithTag("video_transport_row")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        val seekbarBounds = composeTestRule.onNodeWithTag("video_full_seekbar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        assertTrue(transportBounds.bottom <= seekbarBounds.top + 4f)

        composeTestRule.onNodeWithTag("video_full_prev").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_full_play_pause").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_full_next").assertIsDisplayed()

        // Queue button opens side panel showing the shared queue
        composeTestRule.onNodeWithTag("video_queue_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_queue_side_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_queue_item_0").assertIsDisplayed().performClick()
        assertEquals(0, selectedQueueIdx)
        composeTestRule.onNodeWithTag("video_queue_close_button").performClick()
        composeTestRule.waitForIdle()

        // Floating Mini Player was removed; More menu exposes Sound Control instead
        composeTestRule.onNodeWithTag("video_more_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_more_floating_mini_player").assertDoesNotExist()
        composeTestRule.onNodeWithTag("video_more_sound_control").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun embeddedMediaArtworkExtractorExtractsMp4CovrAndMkvAttachmentsAndCachesSingleThumbLocation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        dev.sagor.mika.cache.MikaPersistentCache.clearAll(context)
        dev.sagor.mika.cache.PerTrackArtworkCache.clearAll(context)

        // Generate a distinct solid crimson JPEG bitmap as embedded cover art
        val sourceBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(210, 35, 75))
        }
        val jpegStream = java.io.ByteArrayOutputStream()
        assertTrue(sourceBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, jpegStream))
        sourceBmp.recycle()
        val jpegBytes = jpegStream.toByteArray()

        // 1) Synthetic MP4 with ftyp + moov -> udta -> meta -> ilst -> covr -> data
        fun mp4Box(type: String, payload: ByteArray): ByteArray {
            val size = 8 + payload.size
            val buf = java.nio.ByteBuffer.allocate(size)
            buf.putInt(size)
            buf.put(type.toByteArray(Charsets.US_ASCII))
            buf.put(payload)
            return buf.array()
        }
        val dataPayload = java.io.ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 13)) // type 13 = JPEG
            write(byteArrayOf(0, 0, 0, 0))  // locale
            write(jpegBytes)
        }.toByteArray()
        val covrBox = mp4Box("covr", mp4Box("data", dataPayload))
        val ilstBox = mp4Box("ilst", covrBox)
        val metaPayload = ByteArray(4 + ilstBox.size).also {
            System.arraycopy(ilstBox, 0, it, 4, ilstBox.size) // 4-byte FullBox version/flags = 0
        }
        val moovBox = mp4Box("moov", mp4Box("udta", mp4Box("meta", metaPayload)))
        val ftypBox = mp4Box("ftyp", "isom\u0000\u0000\u0002\u0000isom".toByteArray(Charsets.US_ASCII))

        val tempDir = java.io.File(context.cacheDir, "embedded_art_test").apply { mkdirs() }
        val mp4File = java.io.File(tempDir, "sample_with_cover.mp4")
        mp4File.writeBytes(ftypBox + moovBox)

        val mp4Extracted = dev.sagor.mika.media.EmbeddedMediaArtworkExtractor.extractFromFile(mp4File)
        assertTrue(mp4Extracted != null && mp4Extracted.contentEquals(jpegBytes))

        // Verify VideoScanner prefers embedded art and writes ONLY to VIDEO_THUMBS
        val uriStr = "file://${mp4File.absolutePath}"
        val cachedFile = dev.sagor.mika.media.VideoScanner.ensureVideoThumbnailCached(
            context = context,
            contentUri = uriStr,
            filePath = mp4File.absolutePath
        )
        assertTrue(cachedFile != null && cachedFile.exists())
        val expectedVideoThumbsDir = dev.sagor.mika.cache.MikaPersistentCache.categoryDir(
            context,
            dev.sagor.mika.cache.MikaPersistentCache.CacheCategory.VIDEO_THUMBS
        )
        assertEquals(expectedVideoThumbsDir.absolutePath, cachedFile!!.parentFile?.absolutePath)
        assertEquals(0, dev.sagor.mika.cache.PerTrackArtworkCache.fullDir(context).listFiles()?.count { !it.name.startsWith(".") } ?: 0)
        assertEquals(0, dev.sagor.mika.cache.PerTrackArtworkCache.thumbDir(context).listFiles()?.count { !it.name.startsWith(".") } ?: 0)
        assertEquals(0, dev.sagor.mika.cache.MikaPersistentCache.categoryDir(
            context,
            dev.sagor.mika.cache.MikaPersistentCache.CacheCategory.COIL_DISK
        ).listFiles()?.count { !it.name.startsWith(".") } ?: 0)

        val decoded = android.graphics.BitmapFactory.decodeFile(cachedFile.absolutePath)
        assertTrue(decoded != null)
        val centerPixel = decoded!!.getPixel(decoded.width / 2, decoded.height / 2)
        assertTrue(android.graphics.Color.red(centerPixel) > 150)
        assertTrue(android.graphics.Color.blue(centerPixel) < 120)
        decoded.recycle()

        // 2) Synthetic MKV (EBML) with Segment -> Attachments -> AttachedFile
        fun vintSize(len: Int): ByteArray = when {
            len < 0x7F -> byteArrayOf((0x80 or len).toByte())
            len < 0x3FFF -> byteArrayOf((0x40 or (len shr 8)).toByte(), (len and 0xFF).toByte())
            else -> byteArrayOf(
                0x10.toByte(),
                ((len shr 16) and 0xFF).toByte(),
                ((len shr 8) and 0xFF).toByte(),
                (len and 0xFF).toByte()
            )
        }
        fun ebmlElem(id: ByteArray, payload: ByteArray): ByteArray = id + vintSize(payload.size) + payload

        val fileNameEl = ebmlElem(byteArrayOf(0x46, 0x6E), "cover.jpg".toByteArray(Charsets.UTF_8))
        val mimeEl = ebmlElem(byteArrayOf(0x46, 0x60), "image/jpeg".toByteArray(Charsets.UTF_8))
        val fileDataEl = ebmlElem(byteArrayOf(0x46, 0x5C), jpegBytes)
        val attachedFileEl = ebmlElem(byteArrayOf(0x61, 0xA7.toByte()), fileNameEl + mimeEl + fileDataEl)
        val attachmentsEl = ebmlElem(byteArrayOf(0x19, 0x41, 0xA4.toByte(), 0x69), attachedFileEl)
        val segmentEl = ebmlElem(byteArrayOf(0x18, 0x53, 0x80.toByte(), 0x67), attachmentsEl)
        val ebmlHeader = ebmlElem(byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()), ByteArray(0))

        val mkvFile = java.io.File(tempDir, "sample_with_cover.mkv")
        mkvFile.writeBytes(ebmlHeader + segmentEl)
        val mkvExtracted = dev.sagor.mika.media.EmbeddedMediaArtworkExtractor.extractFromFile(mkvFile)
        assertTrue(mkvExtracted != null && mkvExtracted.contentEquals(jpegBytes))

        tempDir.deleteRecursively()
        dev.sagor.mika.cache.MikaPersistentCache.clearAll(context)
    }

    @Test
    fun redesignedRepeatPopupOmitsSubtitlesAndSupportsPresetSelection() {
        val song = Song(
            id = 55L,
            title = "Night Drive",
            artist = "Synth",
            album = "Neon",
            albumId = 5L,
            artistId = 6L,
            durationMs = 200_000L,
            contentUri = "content://media/external/audio/media/55",
            filePath = "",
            folderPath = "/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 3_500_000L,
            dateAddedSec = 1L,
            dateModifiedSec = 1L
        )
        val progressFlow = kotlinx.coroutines.flow.MutableStateFlow(
            dev.sagor.mika.model.PlaybackProgressState(positionMs = 10_000L, durationMs = 200_000L)
        )
        var pickedRepeatMore = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.FullPlayerScreen(
                    playbackState = dev.sagor.mika.model.PlaybackUiState(
                        currentSong = song,
                        queue = listOf(song),
                        currentIndex = 0,
                        isPlaying = false
                    ),
                    isFavorite = false,
                    progressFlow = progressFlow,
                    lyrics = null,
                    artworkAccentPair = null,
                    sleepTimerState = dev.sagor.mika.model.SleepTimerState(),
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
                    onSetRepeatForMoreTimes = { pickedRepeatMore = it },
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
        composeTestRule.onNodeWithTag("full_player_play_mode").performTouchInput {
            longClick()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("repeat_popup_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("repeat_option_stop_last").assertIsDisplayed()
        composeTestRule.onNodeWithText("Repeat 1×", useUnmergedTree = true).assertIsDisplayed()

        // All old subtitles are removed
        composeTestRule.onNodeWithText("Play queue once without looping", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Loop this song continuously", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Plays the current track a set number of times", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Loop entire queue in order", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Loop entire queue in shuffled order", useUnmergedTree = true).assertDoesNotExist()

        // Preset chips (2x, 3x, 5x, 10x) were removed while keeping -/+ stepper
        composeTestRule.onNodeWithText("3×", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("5×", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("10×", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("repeat_more_increment").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("repeat_option_more_times").performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, pickedRepeatMore)
    }

    @Test
    fun videosScreenRemovesLikeButtonInBothListAndGridViews() {
        val sampleVideo = VideoItem(
            id = "v_like_test",
            contentUri = "content://media/external/video/media/9001",
            title = "Demo Reel",
            durationMs = 45_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 12_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            dateAddedSec = 1_700_000_000L
        )
        var gridMode by mutableStateOf(false)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.VideosScreen(
                    videos = listOf(sampleVideo),
                    currentVideoId = null,
                    isPlaying = false,
                    isLoading = false,
                    sortField = dev.sagor.mika.model.VideoSortField.DATE_ADDED,
                    sortDirection = dev.sagor.mika.model.SortDirection.DESCENDING,
                    bottomNavVisible = true,
                    onPlayVideo = {},
                    onRemoveVideo = {},
                    onSetSort = { _, _ -> },
                    onRefresh = {},
                    onOpenDrawer = {},
                    onOpenSettings = {},
                    isGridView = gridMode,
                    onToggleGridView = { gridMode = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // List view: no inline like button, more menu remains
        composeTestRule.onNodeWithTag("video_like_v_like_test").assertDoesNotExist()
        composeTestRule.onNodeWithTag("video_more_v_like_test").assertIsDisplayed()

        // Grid view: no inline like button, more menu remains
        gridMode = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_like_v_like_test").assertDoesNotExist()
        composeTestRule.onNodeWithTag("video_more_v_like_test").assertIsDisplayed()

        // Updated icons render safely as ImageVectors
        assertTrue(dev.sagor.mika.ui.icons.MikaIcons.DrawerMenu.defaultWidth.value > 0f)
        assertTrue(dev.sagor.mika.ui.icons.MikaIcons.Sort.defaultWidth.value > 0f)
        assertTrue(dev.sagor.mika.ui.icons.MikaIcons.Playlist.defaultWidth.value > 0f)
        assertTrue(dev.sagor.mika.ui.icons.MikaIcons.PlaylistBold.defaultWidth.value > 0f)
    }
}
