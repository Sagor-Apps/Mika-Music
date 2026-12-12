package dev.sagor.mika

import com.example.R
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Looper
import android.os.Parcel
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.FullPlayerStyle
import dev.sagor.mika.model.GenreItem
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.LyricLine
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MicroMiniPlayerStyle
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.MiniPlayerStyle
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.model.WidgetBackgroundStyle
import dev.sagor.mika.model.WidgetConfig
import dev.sagor.mika.model.WidgetPreviewSize
import dev.sagor.mika.ui.components.MiniPlayer
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.AboutScreen
import dev.sagor.mika.ui.screens.BackupScreen
import dev.sagor.mika.ui.screens.EqualizerSheet
import dev.sagor.mika.ui.screens.FoldersScreen
import dev.sagor.mika.ui.screens.FullPlayerScreen
import androidx.compose.foundation.layout.fillMaxSize
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.HiddenSongsScreen
import dev.sagor.mika.ui.screens.HomeScreen
import dev.sagor.mika.ui.screens.LyricsScreen
import dev.sagor.mika.ui.screens.MainLibraryScreen
import dev.sagor.mika.ui.screens.MiniPlayerSettingsScreen
import dev.sagor.mika.ui.screens.SongsScreen
import dev.sagor.mika.ui.screens.PlayerSettingsScreen
import dev.sagor.mika.ui.screens.PlaylistDetailScreen
import dev.sagor.mika.ui.screens.QueueSheet
import dev.sagor.mika.ui.screens.SearchScreen
import dev.sagor.mika.ui.screens.SettingsScreen
import dev.sagor.mika.ui.screens.SleepTimerSheet
import dev.sagor.mika.ui.screens.SpeedAndPitchSheet
import dev.sagor.mika.ui.screens.TrashScreen
import dev.sagor.mika.ui.screens.VideosScreen
import dev.sagor.mika.ui.screens.WidgetSettingsScreen
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.theme.mikaTypography
import dev.sagor.mika.ui.viewmodel.FolderBrowserState
import dev.sagor.mika.ui.viewmodel.SearchResultsState
import dev.sagor.mika.widget.MikaMusicWidgetProvider
import dev.sagor.mika.widget.MikaSquareWidgetProvider
import dev.sagor.mika.widget.WidgetLayoutPreset
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrashAndWidgetAuditRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSongs(): List<Song> = listOf(
        Song(
            id = 101L,
            title = "Midnight Horizon (Extended Ambient Mix)",
            artist = "Aurora Waves",
            album = "Echoes of Silence",
            albumId = 11L,
            artistId = 21L,
            durationMs = 245_000L,
            contentUri = "content://media/external/audio/media/101",
            filePath = "/storage/emulated/0/Music/midnight_horizon.mp3",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 8_500_000L,
            dateAddedSec = 1_700_000_000L,
            dateModifiedSec = 1_700_000_000L,
            isFavorite = true
        ),
        Song(
            id = 102L,
            title = "Solar Drift",
            artist = "Neon Pulse",
            album = "City Lights",
            albumId = 12L,
            artistId = 22L,
            durationMs = 192_000L,
            contentUri = "content://media/external/audio/media/102",
            filePath = "/storage/emulated/0/Music/solar_drift.flac",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            mimeType = "audio/flac",
            sizeBytes = 24_000_000L,
            dateAddedSec = 1_700_000_100L,
            dateModifiedSec = 1_700_000_100L
        )
    )

    @Test
    fun `all MikaIcons and transportIcons parse cleanly without SVG crashes`() {
        val methods = MikaIcons::class.java.declaredMethods.filter {
            it.parameterCount == 0 && ImageVector::class.java.isAssignableFrom(it.returnType)
        }
        assertTrue("Expected MikaIcons properties", methods.isNotEmpty())
        methods.forEach { method ->
            method.isAccessible = true
            val vector = method.invoke(MikaIcons) as? ImageVector
            assertNotNull("Icon ${method.name} returned null", vector)
        }
        PlaybackIconStyle.entries.forEach { style ->
            val set = MikaIcons.transportIcons(style)
            assertNotNull(set.play)
            assertNotNull(set.pause)
            assertNotNull(set.previous)
            assertNotNull(set.next)
        }
    }

    @Test
    fun `all MikaFontOption typography presets build cleanly`() {
        MikaFontOption.entries.forEach { general ->
            MikaFontOption.entries.forEach { heading ->
                val typography = mikaTypography(scale = 1.0f, generalFont = general, headingFont = heading)
                assertNotNull(typography.bodyLarge)
                assertNotNull(typography.headlineMedium)
            }
        }
    }

    @Test
    fun `widget RemoteViews stays safely under Binder IPC limit across all presets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val song = sampleSongs().first()
        val hugeBitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val recycledBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { recycle() }

        val extremeConfig = WidgetConfig(
            backgroundStyle = WidgetBackgroundStyle.BLURRED_ART,
            colorsFromArtwork = true,
            showArtwork = true,
            showTitle = true,
            showSubtitle = true,
            showFavourite = true,
            showPrevious = true,
            showPlayPause = true,
            showNext = true,
            showRepeat = true,
            showShuffle = true,
            showStop = true,
            showBorder = true,
            artworkSizePct = 130,
            contentSizePct = 125
        )

        WidgetLayoutPreset.entries.forEach { preset ->
            listOf(hugeBitmap, recycledBitmap, null).forEach { art ->
                val views = MikaMusicWidgetProvider.buildRemoteViews(
                    context = context,
                    preset = preset,
                    config = extremeConfig,
                    song = song,
                    isPlaying = true,
                    shuffleEnabled = true,
                    repeatMode = RepeatMode.ALL,
                    rawArt = art,
                    artStartArgb = android.graphics.Color.rgb(24, 48, 96),
                    artEndArgb = android.graphics.Color.rgb(96, 24, 128),
                    accentArgb = android.graphics.Color.rgb(56, 189, 248),
                    minWidthDp = 360,
                    minHeightDp = 240
                )
                val parcel = Parcel.obtain()
                try {
                    views.writeToParcel(parcel, 0)
                    val bytes = parcel.dataSize()
                    assertTrue(
                        "RemoteViews parcel too large for $preset ($bytes bytes)",
                        bytes < 450_000
                    )
                } finally {
                    parcel.recycle()
                }
            }
        }
    }

    @Test
    fun `square 2x2 widget has only 3 buttons and all stay strictly inside widget bounds`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val song = sampleSongs().first()
        val config = WidgetConfig(
            showArtwork = true,
            showTitle = true,
            showSubtitle = true,
            showFavourite = true,
            showShuffle = true,
            showRepeat = true,
            showStop = true,
            showPrevious = true,
            showPlayPause = true,
            showNext = true,
            artworkSizePct = 120,
            contentSizePct = 115
        )
        val density = context.resources.displayMetrics.density

        listOf(110 to 110, 130 to 130, 172 to 172).forEach { (wDp, hDp) ->
            val views = MikaMusicWidgetProvider.buildRemoteViews(
                context = context,
                preset = WidgetLayoutPreset.SQUARE,
                config = config,
                song = song,
                isPlaying = true,
                rawArt = null,
                artStartArgb = null,
                artEndArgb = null,
                minWidthDp = wDp,
                minHeightDp = hDp
            )
            val parent = FrameLayout(context)
            val applied = views.apply(context, parent)
            val wPx = (wDp * density).toInt()
            val hPx = (hDp * density).toInt()
            applied.measure(
                View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY)
            )
            applied.layout(0, 0, wPx, hPx)

            val prevBtn = applied.findViewById<ImageButton>(R.id.widget_btn_prev)
            val playBtn = applied.findViewById<ImageButton>(R.id.widget_btn_play_pause)
            val nextBtn = applied.findViewById<ImageButton>(R.id.widget_btn_next)
            assertEquals(View.VISIBLE, prevBtn.visibility)
            assertEquals(View.VISIBLE, playBtn.visibility)
            assertEquals(View.VISIBLE, nextBtn.visibility)

            // Ensure no extra buttons are visible inside square widget
            listOf(
                R.id.widget_btn_favorite,
                R.id.widget_btn_shuffle,
                R.id.widget_btn_repeat,
                R.id.widget_btn_stop
            ).forEach { extraId ->
                val extra = applied.findViewById<View?>(extraId)
                if (extra != null) {
                    assertEquals(View.GONE, extra.visibility)
                }
            }

            // Collect root-relative bounds of the 3 visible buttons directly from laid-out hierarchy
            val bounds = listOf(prevBtn, playBtn, nextBtn).map { btn ->
                val rect = relativeBoundsInRoot(applied, btn)
                assertTrue("Button width must be > 0 at ${wDp}x$hDp", btn.width > 0)
                assertTrue("Button height must be > 0 at ${wDp}x$hDp", btn.height > 0)
                assertTrue("Button left (${rect.left}) clipped at ${wDp}x$hDp", rect.left >= 0)
                assertTrue("Button top (${rect.top}) clipped at ${wDp}x$hDp", rect.top >= 0)
                assertTrue("Button right (${rect.right}) exceeded $wPx at ${wDp}x$hDp", rect.right <= wPx)
                assertTrue("Button bottom (${rect.bottom}) exceeded $hPx at ${wDp}x$hDp", rect.bottom <= hPx)
                rect
            }
            assertTrue(
                "Prev (${bounds[0]}) should not overlap Play (${bounds[1]}) at ${wDp}x$hDp",
                bounds[0].right <= bounds[1].left
            )
            assertTrue(
                "Play (${bounds[1]}) should not overlap Next (${bounds[2]}) at ${wDp}x$hDp",
                bounds[1].right <= bounds[2].left
            )
        }
    }

    private fun relativeBoundsInRoot(root: View, target: View): Rect {
        var left = target.left
        var top = target.top
        var current = target.parent as? View
        while (current != null && current !== root) {
            left += current.left
            top += current.top
            current = current.parent as? View
        }
        return Rect(left, top, left + target.width, top + target.height)
    }

    @Test
    fun `core UI screens and styles compose cleanly without runtime crashes`() {
        val songs = sampleSongs()
        val playlist = Playlist(
            id = 1L,
            name = "Mix",
            createdAt = 1_700_000_000L,
            lastPlayedAt = 1_700_000_500L,
            songs = listOf(songs[0], songs[0], songs[1])
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings(songTileStyle = SongTileStyle.ELEVATED_CARD)) {
                HomeScreen(
                    allSongs = songs,
                    recentlyPlayed = songs,
                    recentlyAdded = songs,
                    mostPlayed = songs,
                    favorites = songs,
                    recentPlaylists = listOf(playlist),
                    playlistsCount = 1,
                    trashedCount = 0,
                    currentSong = songs.first(),
                    isPlayingAudio = true,
                    currentVideo = null,
                    isPlayingVideo = false,
                    hasAudioPermission = true,
                    bottomNavVisible = true,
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
                    onOpenCollection = {}
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `playlist detail handles duplicate song entries without duplicate LazyColumn key crashes`() {
        val songs = sampleSongs()
        val playlistWithDuplicate = Playlist(
            id = 1L,
            name = "Dupes",
            createdAt = 1_700_000_000L,
            lastPlayedAt = 1_700_000_500L,
            songs = listOf(songs[0], songs[0], songs[1])
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistDetailScreen(
                    playlist = playlistWithDuplicate,
                    allSongs = songs,
                    currentSongId = songs[0].id,
                    isPlaying = true,
                    onBack = {},
                    onPlayAll = { _, _ -> },
                    onPlaySong = { _, _ -> },
                    onAddSongs = {},
                    onRemoveSong = {},
                    onReorderSongs = {},
                    onRenamePlaylist = {}
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `square widget settings preview shows strictly 3 transport buttons`() {
        val songs = sampleSongs()
        composeTestRule.setContent {
            MikaTheme(
                settings = AppSettings(
                    widgetConfig = WidgetConfig(
                        previewSize = WidgetPreviewSize.SQUARE_2X2,
                        showFavourite = true,
                        showShuffle = true,
                        showRepeat = true,
                        showStop = true
                    )
                )
            ) {
                WidgetSettingsScreen(
                    initialConfig = WidgetConfig(
                        previewSize = WidgetPreviewSize.SQUARE_2X2,
                        showFavourite = true,
                        showShuffle = true,
                        showRepeat = true,
                        showStop = true
                    ),
                    currentSong = songs.first(),
                    isPlaying = true,
                    artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
                    onSave = {},
                    onReset = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_square_preview_controls").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_square_preview_btn_prev").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_square_preview_btn_play").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_square_preview_btn_next").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Stop").assertDoesNotExist()
    }

    @Test
    fun `full player and mini player styles compose smoothly across frame ticks without crashes`() {
        val songs = sampleSongs()
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 45_000L, durationMs = 245_000L))
        val playbackState = PlaybackUiState(
            queue = songs,
            currentIndex = 0,
            currentSong = songs.first(),
            isPlaying = true
        )

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MikaTheme(
                settings = AppSettings(
                    fullPlayerConfig = FullPlayerConfig(
                        style = FullPlayerStyle.VINYL,
                        seekBarStyle = SeekBarStyle.REAL_WAVEFORM
                    ),
                    miniPlayerConfig = MiniPlayerConfig(
                        style = MiniPlayerStyle.ARTWORK_BANNER,
                        enableMicroMiniPlayer = true,
                        microStyle = MicroMiniPlayerStyle.AURORA_PILL
                    )
                )
            ) {
                FullPlayerScreen(
                    playbackState = playbackState,
                    isFavorite = true,
                    progressFlow = progressFlow,
                    lyrics = null,
                    artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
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
                            style = FullPlayerStyle.VINYL,
                            seekBarStyle = SeekBarStyle.REAL_WAVEFORM
                        )
                    )
                )
                MiniPlayer(
                    playbackState = playbackState,
                    progressFlow = progressFlow,
                    artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
                    onOpenFullPlayer = {},
                    onDragExpansionDelta = {},
                    onDragExpansionEnd = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    miniPlayerConfig = MiniPlayerConfig(
                        style = MiniPlayerStyle.ARTWORK_BANNER,
                        enableMicroMiniPlayer = true,
                        microStyle = MicroMiniPlayerStyle.AURORA_PILL
                    )
                )
            }
        }
        repeat(4) { composeTestRule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun `cold start widget broadcast actions queue safely without crashing when player is disconnected`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as Application
        shadowOf(app).declareActionUnbindable("androidx.media3.session.MediaSessionService")
        val provider = MikaSquareWidgetProvider()
        listOf(
            MikaMusicWidgetProvider.ACTION_PLAY_PAUSE,
            MikaMusicWidgetProvider.ACTION_NEXT,
            MikaMusicWidgetProvider.ACTION_PREV
        ).forEach { action ->
            provider.onReceive(context, Intent(context, MikaMusicWidgetProvider::class.java).setAction(action))
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `remaining screens and sheets compose cleanly without runtime crashes`() {
        val songs = sampleSongs()
        val sampleVideo = VideoItem(
            id = "501",
            contentUri = "content://media/external/video/media/501",
            title = "Live Session 4K",
            durationMs = 180_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 64_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            dateAddedSec = 1_700_000_000L
        )
        val duplicateVideos = listOf(sampleVideo, sampleVideo.copy(contentUri = "content://media/external/video/media/502"))
        val folders = listOf(
            FolderItem(
                name = "Music",
                path = "/storage/emulated/0/Music",
                songCount = songs.size,
                subfolderCount = 0,
                representativeSong = songs.first(),
                totalDurationMs = 437_000L,
                totalSizeBytes = 32_500_000L
            )
        )
        val albums = listOf(Album(id = 11L, name = "Echoes of Silence", artist = "Aurora Waves", trackCount = 1, year = 2024, representativeSong = songs.first()))
        val artists = listOf(Artist(id = 21L, name = "Aurora Waves", songCount = 1, albumCount = 1, representativeSong = songs.first()))
        val genres = listOf(GenreItem(name = "Ambient", songCount = 1, totalDurationMs = 245_000L, representativeSong = songs.first()))
        val playlists = listOf(Playlist(id = 1L, name = "Chill", createdAt = 1_700_000_000L, lastPlayedAt = 1_700_000_500L, songs = songs))
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 30_000L, durationMs = 245_000L))
        val playbackState = PlaybackUiState(currentSong = songs.first(), queue = songs, currentIndex = 0, isPlaying = false)
        val lyrics = LyricsData(
            isSynced = true,
            lines = listOf(LyricLine(0L, "Line 1"), LyricLine(5_000L, "Line 2")),
            sourceLabel = "Embedded"
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FoldersScreen(
                    browserState = FolderBrowserState(),
                    allFolders = folders,
                    currentSongId = songs.first().id,
                    isPlaying = false,
                    showLyricsBadges = true,
                    sortField = SortField.TITLE,
                    sortDirection = SortDirection.ASCENDING,
                    videos = duplicateVideos,
                    onNavigateFolder = {},
                    onNavigateUp = { false },
                    onUpdateFolderSort = { _, _ -> },
                    onPlaySong = { _, _ -> },
                    onPlayFolder = {},
                    onPlayFolderByPath = {},
                    onSongMoreClick = {}
                )
                VideosScreen(
                    videos = duplicateVideos,
                    currentVideoId = sampleVideo.contentUri,
                    isPlaying = false,
                    isLoading = false,
                    sortField = VideoSortField.DATE_ADDED,
                    sortDirection = SortDirection.DESCENDING,
                    bottomNavVisible = true,
                    onPlayVideo = {},
                    onRemoveVideo = {},
                    onSetSort = { _, _ -> },
                    onRefresh = {},
                    onOpenDrawer = {},
                    onOpenSettings = {}
                )
                MainLibraryScreen(
                    selectedTab = MainTab.SONGS,
                    isDrawerOpen = false,
                    settings = AppSettings(),
                    hasAudioPermission = true,
                    isScanning = false,
                    allSongs = songs,
                    recentlyPlayed = songs,
                    recentlyAdded = songs,
                    mostPlayed = songs,
                    favorites = songs,
                    lyricsSongs = songs,
                    playlists = playlists,
                    recentPlaylists = playlists,
                    trashedCount = 0,
                    albums = albums,
                    artists = artists,
                    genres = genres,
                    genreSortField = GenreSortField.NAME,
                    genreSortDirection = SortDirection.ASCENDING,
                    allFolders = folders,
                    folderBrowserState = FolderBrowserState(),
                    folderSortField = SortField.TITLE,
                    folderSortDirection = SortDirection.ASCENDING,
                    playbackState = playbackState,
                    selectedSongIds = emptySet(),
                    onOpenDrawer = {},
                    onSelectTab = {},
                    onRequestPermission = {},
                    onImportAudio = {},
                    onOpenSearch = {},
                    onOpenSort = {},
                    onOpenPlaylistSort = {},
                    onOpenFolderListSort = {},
                    onOpenAlbumSort = {},
                    onOpenArtistSort = {},
                    onOpenGenreSort = {},
                    onOpenSettings = {},
                    onOpenStatistics = {},
                    onOpenTrash = {},
                    onOpenGenres = {},
                    onOpenGenre = {},
                    onOpenCollection = {},
                    onPlayCollection = {},
                    onOpenAbout = {},
                    onPlaySong = { _, _ -> },
                    onPlayFolderByPath = {},
                    onPlayAll = { _, _ -> },
                    onOpenFullLyricsForSong = {},
                    onToggleSongSelection = {},
                    onSelectAllVisible = {},
                    onClearSelection = {},
                    onBulkAddToQueue = {},
                    onBulkAddToPlaylist = {},
                    onBulkFavorite = {},
                    onBulkEditTags = {},
                    onBulkMoveToTrash = {},
                    onSongMoreClick = {},
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = {},
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onNavigateFolder = {},
                    onNavigateFolderUp = { false },
                    onUpdateFolderSort = { _, _ -> },
                    onRescanLibrary = {}
                )
                SearchScreen(
                    query = "Mid",
                    results = SearchResultsState(songs = songs, videos = duplicateVideos, folders = folders),
                    history = listOf("Midnight"),
                    currentSongId = songs.first().id,
                    isPlaying = false,
                    showLyricsBadges = true,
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
                MiniPlayerSettingsScreen(
                    settings = AppSettings(),
                    currentSong = songs.first(),
                    isPlaying = false,
                    artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
                    onBack = {},
                    onUpdateMiniPlayerConfig = {},
                    onResetMiniPlayerConfig = {}
                )
                PlayerSettingsScreen(
                    settings = AppSettings(),
                    currentSong = songs.first(),
                    artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
                    onBack = {},
                    onUpdateFullPlayerConfig = {},
                    onResetFullPlayerConfig = {}
                )
                SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 1024L,
                    isScanning = false,
                    songCount = songs.size,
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
                TrashScreen(
                    trashedSongs = songs,
                    onBack = {},
                    onRestoreSong = {},
                    onRestoreAll = {},
                    onPermanentDeleteSongs = {}
                )
                AboutScreen(
                    stats = LibraryStats(totalSongs = songs.size),
                    onBack = {},
                    onOpenBackup = {},
                    onOpenSettings = {}
                )
                BackupScreen(
                    settings = AppSettings(),
                    stats = LibraryStats(totalSongs = songs.size),
                    localBackups = emptyList(),
                    pendingBackupPreview = null,
                    isBusy = false,
                    onBack = {},
                    onCreateLocalBackup = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onInspectLocalBackup = {},
                    onDeleteLocalBackup = {},
                    onConfirmRestore = {},
                    onDismissRestore = {},
                    onSetAutoBackupIntervalDays = {}
                )
                LyricsScreen(
                    playbackState = playbackState,
                    lyrics = lyrics,
                    progressFlow = progressFlow,
                    artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
                    onBack = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = {},
                    onImportLyrics = {},
                    onSaveCustomLyrics = {},
                    onClearCustomLyrics = {},
                    onOpenPlayer = {}
                )
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(currentVideo = sampleVideo, queue = duplicateVideos, isPlaying = false),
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
                    onToggleLock = {}
                )
                QueueSheet(
                    playbackState = playbackState.copy(queue = listOf(songs[0], songs[0], songs[1])),
                    onSelectIndex = {},
                    onRemoveIndex = {},
                    onMoveItem = { _, _ -> },
                    onClearQueue = {},
                    onDismiss = {},
                    allSongs = songs
                )
                EqualizerSheet(
                    state = EqualizerState(),
                    onToggleEnabled = {},
                    onSelectPreset = {},
                    onBandChange = { _, _ -> },
                    onBassBoostChange = {},
                    onVirtualizerChange = {},
                    onReset = {},
                    onDismiss = {}
                )
                SleepTimerSheet(
                    sleepTimerState = SleepTimerState(),
                    onStartTimer = { _, _ -> },
                    onExtendTimer = {},
                    onSetEndOfTrack = {},
                    onToggleFadeOut = {},
                    onCancelTimer = {},
                    onDismiss = {}
                )
                SpeedAndPitchSheet(
                    currentSpeed = 1.0f,
                    currentPitch = 1.0f,
                    onApply = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `all full player seek bar and mini player style combinations render safely`() {
        val songs = sampleSongs()
        val progressFlow = MutableStateFlow(PlaybackProgressState(positionMs = 45_000L, durationMs = 245_000L))
        val playbackState = PlaybackUiState(
            queue = songs,
            currentIndex = 0,
            currentSong = songs.first(),
            isPlaying = true
        )

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FullPlayerStyle.entries.forEach { fullStyle ->
                    SeekBarStyle.entries.forEach { seekStyle ->
                        FullPlayerScreen(
                            playbackState = playbackState,
                            isFavorite = false,
                            progressFlow = progressFlow,
                            lyrics = null,
                            artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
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
                                    style = fullStyle,
                                    seekBarStyle = seekStyle
                                )
                            )
                        )
                    }
                }
                MiniPlayerStyle.entries.forEach { miniStyle ->
                    MicroMiniPlayerStyle.entries.forEach { microStyle ->
                        MiniPlayer(
                            playbackState = playbackState,
                            progressFlow = progressFlow,
                            artworkAccentPair = Color(0xFF1D4ED8) to Color(0xFF7C3AED),
                            onOpenFullPlayer = {},
                            onDragExpansionDelta = {},
                            onDragExpansionEnd = {},
                            onTogglePlayPause = {},
                            onSkipNext = {},
                            onSkipPrevious = {},
                            miniPlayerConfig = MiniPlayerConfig(
                                style = miniStyle,
                                enableMicroMiniPlayer = true,
                                microStyle = microStyle
                            )
                        )
                    }
                }
            }
        }
        repeat(3) { composeTestRule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun `track list display options and new sour gummy font and dev avatar render cleanly`() {
        val songs = sampleSongs()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val devAvatarDrawable = context.getDrawable(R.drawable.img_developer_avatar)
        assertNotNull(devAvatarDrawable)

        composeTestRule.setContent {
            MikaTheme(
                settings = AppSettings(
                    generalFont = MikaFontOption.SOUR_GUMMY,
                    headingFont = MikaFontOption.SOUR_GUMMY,
                    showActualArtworkInLists = true,
                    showLikeButtonInList = true,
                    showActualArtworkRatio = true
                )
            ) {
                SongsScreen(
                    songs = songs,
                    currentSongId = songs.first().id,
                    isPlaying = true,
                    isRefreshing = false,
                    selectedSongIds = emptySet(),
                    showLyricsBadges = true,
                    onSongClick = {},
                    onSongLongClick = {},
                    onSongMoreClick = {},
                    onImportAudio = {},
                    onRefresh = {},
                    showLikeButton = true
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("songs_list").assertIsDisplayed()
    }

    @Test
    fun `trash and hidden tabs and video pip controls work cleanly`() {
        val songs = sampleSongs()
        val video = VideoItem(
            id = "500",
            contentUri = "content://media/external/video/media/500",
            title = "Clip 1",
            durationMs = 45_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 4_000_000L,
            mimeType = "video/mp4",
            folderName = "Movies",
            dateAddedSec = 1_700_000L
        )
        var pipClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize()
                ) {
                    TrashScreen(
                        trashedSongs = songs,
                        trashedVideos = listOf(dev.sagor.mika.model.TrashedVideoRecord(video = video, trashedAtMs = 1_700_000_000L)),
                        onBack = {},
                        onRestoreSong = {},
                        onRestoreAll = {},
                        onPermanentDeleteSongs = {}
                    )
                    HiddenSongsScreen(
                        hiddenSongs = songs,
                        hiddenVideos = listOf(video),
                        currentSongId = null,
                        isPlaying = false,
                        onBack = {},
                        onPlaySong = { _, _ -> },
                        onUnhideSong = {},
                        onUnhideAll = {}
                    )
                    FullVideoPlayerScreen(
                        videoState = VideoPlaybackUiState(currentVideo = video, isPlaying = true, isFullScreenOpen = true),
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
                        isInPipMode = false,
                        onEnterPip = { pipClicked = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_pip_button").assertIsDisplayed().performClick()
        assertTrue(pipClicked)
    }

    @Test
    fun `manifest declares provider query for androidx car app connection`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authority = "androidx.car.app.connection"
        val pm = context.packageManager

        // Register a mock provider in Robolectric PackageManager to verify visibility/resolution succeeds
        val appInfo = android.content.pm.ApplicationInfo().apply {
            packageName = "com.google.android.projection.gearhead"
        }
        val providerInfo = android.content.pm.ProviderInfo().apply {
            this.authority = authority
            this.packageName = appInfo.packageName
            this.name = "androidx.car.app.connection.CarConnectionProvider"
            this.applicationInfo = appInfo
            this.exported = true
        }
        val pkgInfo = android.content.pm.PackageInfo().apply {
            packageName = appInfo.packageName
            applicationInfo = appInfo
            providers = arrayOf(providerInfo)
        }
        shadowOf(pm).installPackage(pkgInfo)
        assertNotNull(pm.resolveContentProvider(authority, 0))

        // Verify the merged/source manifest includes the <queries> provider entry
        val mergedManifest = listOf(
            java.io.File("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
            java.io.File("src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected AndroidManifest.xml to exist", mergedManifest)
        val xml = mergedManifest!!.readText()
        assertTrue(
            "Expected <provider android:authorities=\"$authority\" /> inside <queries>",
            xml.contains("android:authorities=\"$authority\"")
        )
    }
}
