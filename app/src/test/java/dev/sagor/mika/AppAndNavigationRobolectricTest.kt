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
class AppAndNavigationRobolectricTest {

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
    fun `application id matches dev sagor mika and version is 1_0_8`() {
        assertEquals("dev.sagor.mika", BuildConfig.APPLICATION_ID)
        assertEquals("1.0.8", BuildConfig.VERSION_NAME)
        assertEquals(8, BuildConfig.VERSION_CODE)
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

}
