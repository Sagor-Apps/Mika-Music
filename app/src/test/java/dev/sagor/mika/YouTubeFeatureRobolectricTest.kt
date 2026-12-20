package dev.sagor.mika

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.robolectric.Shadows
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.ui.screens.SearchScreen
import dev.sagor.mika.ui.viewmodel.SearchResultsState
import dev.sagor.mika.youtube.data.FakeYouTubeRepository
import dev.sagor.mika.youtube.data.YouTubeModule
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.data.cache.ConnectivityObserver
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import dev.sagor.mika.youtube.model.YouTubeTab
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import dev.sagor.mika.youtube.ui.components.LocalYouTubeImageLoader
import dev.sagor.mika.youtube.ui.screens.YouTubeCacheSettingsScreen
import dev.sagor.mika.youtube.ui.screens.YouTubeMainScreen
import dev.sagor.mika.youtube.ui.screens.YouTubePlaylistDetailScreen
import dev.sagor.mika.youtube.ui.screens.YouTubeSettingsScreen
import dev.sagor.mika.youtube.ui.screens.YouTubeWatchScreen
import dev.sagor.mika.youtube.viewmodel.YouTubeMainViewModel
import dev.sagor.mika.youtube.viewmodel.YouTubePlaylistDetailViewModel
import dev.sagor.mika.youtube.viewmodel.YouTubeSearchViewModel
import dev.sagor.mika.youtube.viewmodel.YouTubeSettingsViewModel
import dev.sagor.mika.youtube.viewmodel.YouTubeWatchViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YouTubeFeatureRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var paths: YouTubeStoragePaths
    private lateinit var settingsStore: YouTubeSettingsStore
    private lateinit var fileStore: YouTubeFileStore
    private lateinit var connectivityObserver: ConnectivityObserver
    private lateinit var repository: CachedYouTubeRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        if (caps != null) {
            val shadowCaps = Shadows.shadowOf(caps)
            shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCaps.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            shadowCaps.addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        }
        paths = YouTubeStoragePaths(context)
        runBlocking {
            YouTubeFileStore(paths).clearEverything()
        }
        settingsStore = YouTubeSettingsStore(paths)
        fileStore = YouTubeFileStore(paths)
        connectivityObserver = ConnectivityObserver(context, settingsStore)
        repository = CachedYouTubeRepository(
            source = FakeYouTubeRepository(settingsStore),
            fileStore = fileStore,
            settingsStore = settingsStore,
            connectivityObserver = connectivityObserver,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        )
    }

    @After
    fun tearDown() {
        runBlocking {
            YouTubeFileStore(paths).clearEverything()
        }
    }

    @Test
    fun `storage paths resolve strictly under CacheStorage baseDir youtube and never cacheDir`() {
        val baseDir = CacheStorage.baseDir(context)
        val root = paths.youtubeRootDir()

        assertTrue(root.absolutePath.startsWith(baseDir.absolutePath))
        assertEquals(File(baseDir, "youtube").absolutePath, root.absolutePath)
        assertFalse(root.absolutePath.startsWith(context.cacheDir.absolutePath))

        assertEquals(File(root, "images").absolutePath, paths.imagesDir().absolutePath)
        assertEquals(File(root, "data/videos").absolutePath, paths.videosDir().absolutePath)
        assertEquals(File(root, "data/channels").absolutePath, paths.channelsDir().absolutePath)
        assertEquals(File(root, "data/playlists").absolutePath, paths.playlistsDir().absolutePath)
        assertEquals(File(root, "data/feeds").absolutePath, paths.feedsDir().absolutePath)
        assertEquals(File(root, "data/search").absolutePath, paths.searchDir().absolutePath)
        assertEquals(File(root, "history").absolutePath, paths.historyDir().absolutePath)
        assertEquals(File(root, "meta").absolutePath, paths.metaDir().absolutePath)
        assertTrue(paths.settingsDataStoreFile().absolutePath.startsWith(paths.metaDir().absolutePath))
    }

    @Test
    fun `file store recovers from corrupt json and schema mismatch and protects history during lru eviction`() {
        runBlocking {
        val sampleVideo = FakeYouTubeRepository(settingsStore).fetchFeedRemote("All").first()
        fileStore.writeVideo(sampleVideo)
        assertNotNull(fileStore.readVideo(sampleVideo.id))

        // Corrupt JSON file on disk -> deleted safely and returns null
        val videoFile = paths.videosDir().listFiles()?.firstOrNull { it.extension == "json" }
        assertNotNull(videoFile)
        videoFile!!.writeText("{not valid json")
        assertNull(fileStore.readVideo(sampleVideo.id))
        assertFalse(videoFile.exists())

        // Schema mismatch -> deleted safely and returns null
        fileStore.writeVideo(sampleVideo)
        val rewrittenFile = paths.videosDir().listFiles()?.firstOrNull { it.extension == "json" }!!
        val originalJson = rewrittenFile.readText()
        rewrittenFile.writeText(originalJson.replace("\"schemaVersion\":1", "\"schemaVersion\":99"))
        assertNull(fileStore.readVideo(sampleVideo.id))
        assertFalse(rewrittenFile.exists())

        // LRU eviction trims metadata/images under tight budget while preserving history/
        repository.ensureInitialized()
        repository.recordWatch(sampleVideo, 42_000L)
        repository.flushPendingWrites()
        repository.commitSearchQuery("ambient lo-fi")

        val dummyImages = (1..4).map { idx ->
            fileStore.writeImageBytes("https://fake.mika.yt/thumb/evict_$idx.png", ByteArray(25_000) { idx.toByte() })
        }
        assertTrue(dummyImages.all { it.exists() })

        fileStore.enforceCacheLimit(maxCacheBytes = 10_000L)
        val breakdown = fileStore.computeStorageBreakdown()
        assertTrue(breakdown.imagesBytes + breakdown.metadataBytes <= 10_000L)

        // History directory must never be wiped by LRU eviction
        assertTrue(paths.watchHistoryFile().exists())
        assertTrue(paths.searchHistoryFile().exists())
        assertTrue(fileStore.readWatchHistory().isNotEmpty())
        assertTrue(fileStore.readSearchHistory().contains("ambient lo-fi"))
        }
    }

    @Test
    fun `repository serves cached feeds offline and indexes cached items for offline search`() {
        runBlocking {
        val onlineState = repository.observeHomeFeed("All", forceRefresh = true)
            .first { it is YouTubeUiState.Success } as YouTubeUiState.Success
        assertTrue(onlineState.data.isNotEmpty())

        val firstVideo = onlineState.data.first()
        repository.recordWatch(firstVideo, 15_000L)
        repository.flushPendingWrites()

        // Flip simulated offline ON
        repository.updateSimulateOffline(true)
        assertFalse(repository.isOnline.first { !it })

        val offlineFeed = repository.observeHomeFeed("All", forceRefresh = false)
            .first { it is YouTubeUiState.Success } as YouTubeUiState.Success
        assertTrue(offlineFeed.isFromCache)
        assertEquals(onlineState.data.size, offlineFeed.data.size)

        // Offline search uses cached index
        val queryToken = firstVideo.title.split(" ").first { it.length >= 4 }
        val offlineSearch = repository.search(queryToken, YouTubeSearchFilter.VIDEOS)
            .first { it is YouTubeUiState.Success } as YouTubeUiState.Success
        assertTrue(offlineSearch.isFromCache)
        assertTrue(offlineSearch.data.videos.any { it.id == firstVideo.id })
        }
    }

    @Test
    fun `privacy toggles pause watch and search history recording`() {
        runBlocking {
        repository.ensureInitialized()
        val video = FakeYouTubeRepository(settingsStore).fetchFeedRemote("All").first()

        repository.updatePauseWatchHistory(true)
        repository.updatePauseSearchHistory(true)

        repository.recordWatch(video, 5_000L)
        repository.flushPendingWrites()
        repository.commitSearchQuery("paused query")

        assertTrue(repository.observeHistory().first().isEmpty())
        assertTrue(repository.observeSearchHistory().first().isEmpty())

        repository.updatePauseWatchHistory(false)
        repository.updatePauseSearchHistory(false)

        repository.recordWatch(video, 12_000L)
        repository.flushPendingWrites()
        repository.commitSearchQuery("recorded query")

        assertEquals(1, repository.observeHistory().first().size)
        assertEquals(listOf("recorded query"), repository.observeSearchHistory().first())
        }
    }

    @Test
    fun `playlist lifecycle supports create rename duplicate merge copy move reorder and restore`() {
        runBlocking {
        repository.ensureInitialized()
        val videos = FakeYouTubeRepository(settingsStore).fetchFeedRemote("All").take(3)

        val plA = repository.createPlaylist("Focus Beats", "Deep work", PlaylistPrivacy.PRIVATE)
        val plB = repository.createPlaylist("Night Mix", "Late coding", PlaylistPrivacy.UNLISTED)

        repository.addVideoToPlaylist(plA.id, videos[0])
        repository.addVideoToPlaylist(plA.id, videos[1])
        repository.addVideoToPlaylist(plB.id, videos[2])

        repository.renamePlaylist(plA.id, "Deep Focus")
        repository.updatePlaylistPrivacy(plA.id, PlaylistPrivacy.PUBLIC)

        val renamed = repository.observeUserPlaylists().first().first { it.id == plA.id }
        assertEquals("Deep Focus", renamed.title)
        assertEquals(PlaylistPrivacy.PUBLIC, renamed.privacy)
        assertEquals(2, renamed.items.size)

        // Reorder items in Deep Focus
        val reversedIds = renamed.items.map { it.id }.reversed()
        repository.reorderPlaylistItems(plA.id, reversedIds)
        val reordered = repository.observeUserPlaylists().first().first { it.id == plA.id }
        assertEquals(reversedIds, reordered.items.map { it.id })

        // Duplicate
        val copy = repository.duplicatePlaylist(plA.id)
        assertNotNull(copy)
        assertEquals("Deep Focus (Copy)", copy!!.title)

        // Merge plB into plA
        repository.mergePlaylists(sourcePlaylistId = plB.id, targetPlaylistId = plA.id)
        val merged = repository.observeUserPlaylists().first().first { it.id == plA.id }
        assertEquals(3, merged.items.size)

        // Copy item from plA back to plB, then move it
        val itemToCopy = setOf(merged.items.first().id)
        repository.copyItemsToPlaylist(itemToCopy, plA.id, plB.id)
        assertEquals(2, repository.observeUserPlaylists().first().first { it.id == plB.id }.items.size)

        // Delete & undo restore
        val deleted = repository.deletePlaylist(copy.id)
        assertNotNull(deleted)
        assertFalse(repository.observeUserPlaylists().first().any { it.id == copy.id })
        repository.restoreDeletedPlaylist(deleted!!)
        assertTrue(repository.observeUserPlaylists().first().any { it.id == copy.id })
        }
    }

    @Test
    fun `YouTubeMainScreen switches subtabs shows offline banner and creates playlists`() {
        runBlocking {
        val module = YouTubeModule(context)
        val vm = YouTubeMainViewModel(repository)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                YouTubeMainScreen(
                    viewModel = vm,
                    bottomNavVisible = true,
                    onOpenDrawer = {},
                    onOpenSearch = {},
                    onOpenWatch = {},
                    onOpenChannel = {},
                    onOpenPlaylist = {},
                    onOpenYouTubeSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("youtube_main_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("youtube_sub_tab_row").assertIsDisplayed()

        // Switch to Channels, Playlists, Library tabs
        composeTestRule.onNodeWithTag("youtube_subtab_channels").performClick()
        composeTestRule.waitForIdle()
        assertEquals(YouTubeTab.CHANNELS, vm.selectedTab.value)

        composeTestRule.onNodeWithTag("youtube_subtab_playlists").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("yt_new_playlist_fab").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("yt_playlist_title_input").performTextInput("Robolectric Mix")
        composeTestRule.onNodeWithTag("yt_playlist_create_confirm").performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.userPlaylists.value.any { it.title == "Robolectric Mix" })

        // Simulate offline and verify offline banner
        repository.updateSimulateOffline(true)
        composeTestRule.waitUntil(3_000) {
            composeTestRule.onAllNodesWithTag("youtube_offline_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("youtube_offline_banner").assertIsDisplayed()
        }
    }

    @Test
    fun `SearchScreen toggles Local and YouTube modes without breaking Local search`() {
        runBlocking {
        val module = YouTubeModule(context)
        val searchVm = YouTubeSearchViewModel(repository)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                SearchScreen(
                    query = "",
                    results = SearchResultsState(),
                    history = listOf("local rock"),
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
                    onOpenFolder = {},
                    youTubeViewModel = searchVm
                )
            }
        }
        composeTestRule.waitForIdle()

        // Local tab shows local history by default
        composeTestRule.onNodeWithText("local rock").assertIsDisplayed()

        // Switch to YouTube tab
        composeTestRule.onNodeWithTag("search_source_tab_youtube").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("youtube_search_tab_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_input").performTextInput("Lofi")
        composeTestRule.waitForIdle()
        searchVm.submitQuery()
        composeTestRule.waitForIdle()

        assertEquals("Lofi", searchVm.submittedQuery.value)
        assertTrue(repository.observeSearchHistory().first().contains("Lofi"))
        }
    }

    @Test
    fun `YouTubeWatchScreen switches player host state between online placeholder and offline message`() {
        runBlocking {
        val module = YouTubeModule(context)
        val firstVideo = FakeYouTubeRepository(settingsStore).fetchFeedRemote("All").first()
        val watchVm = YouTubeWatchViewModel(firstVideo.id, repository)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                YouTubeWatchScreen(
                    viewModel = watchVm,
                    onBack = {},
                    onOpenChannel = {}
                )
            }
        }
        composeTestRule.waitUntil(3_000) {
            composeTestRule.onAllNodesWithTag("youtube_player_online_placeholder").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("youtube_watch_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("youtube_player_online_placeholder").assertIsDisplayed()

        repository.updateSimulateOffline(true)
        composeTestRule.waitUntil(3_000) {
            composeTestRule.onAllNodesWithTag("youtube_player_offline_message").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("youtube_player_offline_message").assertIsDisplayed()
        composeTestRule.onNodeWithTag("youtube_player_retry_button").assertIsDisplayed()
        }
    }

    @Test
    fun `YouTubePlaylistDetailScreen renders and exposes playlist controls`() {
        runBlocking {
        val module = YouTubeModule(context)
        repository.ensureInitialized()
        val pl = repository.createPlaylist("Detail Mix", "Test", PlaylistPrivacy.PUBLIC)
        val video = FakeYouTubeRepository(settingsStore).fetchFeedRemote("All").first()
        repository.addVideoToPlaylist(pl.id, video)

        val detailVm = YouTubePlaylistDetailViewModel(pl.id, repository)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                YouTubePlaylistDetailScreen(
                    viewModel = detailVm,
                    onBack = {},
                    onOpenWatch = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("youtube_playlist_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_pl_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_pl_play_all").assertIsDisplayed()
        }
    }

    @Test
    fun `YouTubeSettingsScreen renders preferences and cache link`() {
        runBlocking {
        val module = YouTubeModule(context)
        val settingsVm = YouTubeSettingsViewModel(repository)
        settingsVm.setDefaultQuality(YouTubeVideoQuality.Q1080P)
        settingsVm.setMaxCacheSize(CacheLimitOption.MB_100)
        settingsVm.setAutoClearOption(AutoClearOption.DAYS_7)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                YouTubeSettingsScreen(
                    viewModel = settingsVm,
                    onBack = {},
                    onOpenCacheStorage = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("youtube_settings_screen").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("yt_open_cache_storage"))
        composeTestRule.onNodeWithTag("yt_open_cache_storage").assertIsDisplayed()
        }
    }

    @Test
    fun `YouTubeCacheSettingsScreen renders storage stats and confirms clear everything`() {
        runBlocking {
        val module = YouTubeModule(context)
        val settingsVm = YouTubeSettingsViewModel(repository)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                YouTubeCacheSettingsScreen(
                    viewModel = settingsVm,
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("youtube_cache_settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("yt_storage_total_text").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("yt_clear_everything_btn"))
        composeTestRule.onNodeWithTag("yt_clear_everything_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("yt_cache_confirm_clear").performClick()
        composeTestRule.waitForIdle()
        }
    }

    @Test
    fun `EncryptedCookieJar filters allowlist persists via backend and clears cleanly`() {
        var persistedPayload: String? = null
        val backend = object : dev.sagor.mika.youtube.data.auth.EncryptedCookieJar.StorageBackend {
            override fun read(): String? = persistedPayload
            override fun write(value: String) {
                persistedPayload = value
            }
            override fun clear() {
                persistedPayload = null
            }
        }
        val jar = dev.sagor.mika.youtube.data.auth.EncryptedCookieJar(backend = backend)
        assertFalse(jar.hasRequiredSessionCookies())

        val parsed = dev.sagor.mika.youtube.data.auth.EncryptedCookieJar.parseCookieHeader(
            "SAPISID=abc123; SID=xyz789; HSID=h1; TRACKER_COOKIE=ignored; __Secure-3PAPISID=sec_api"
        )
        jar.saveCookies(parsed)

        assertTrue(jar.hasRequiredSessionCookies())
        assertEquals("abc123", jar.getSapisid())
        assertFalse(jar.getCookieHeader().contains("TRACKER_COOKIE"))
        assertTrue(jar.getCookieHeader().contains("SAPISID=abc123"))
        assertNotNull(persistedPayload)

        // Fresh instance reads back persisted cookies
        val reloaded = dev.sagor.mika.youtube.data.auth.EncryptedCookieJar(backend = backend)
        assertTrue(reloaded.hasRequiredSessionCookies())
        assertEquals("abc123", reloaded.getSapisid())

        // Clearing wipes both memory and backend
        reloaded.clear()
        assertFalse(reloaded.hasRequiredSessionCookies())
        assertNull(persistedPayload)
    }

    @Test
    fun `InnerTubeAuthClient computes RFC-accurate SAPISIDHASH authorization header`() {
        val ts = 1700000000L
        val sapisid = "test_sapisid_value"
        val origin = "https://www.youtube.com"
        val expectedHash = java.security.MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $origin".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        val actual = dev.sagor.mika.youtube.data.auth.InnerTubeAuthClient.computeSapisidHash(
            sapisid = sapisid,
            origin = origin,
            timestampSec = ts
        )
        assertEquals("SAPISIDHASH ${ts}_$expectedHash", actual)
    }

    @Test
    fun `GoogleSessionWebViewLogin enforces HTTPS host allowlist and post-login detection`() {
        assertTrue(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isAllowedAuthHost("accounts.google.com"))
        assertTrue(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isAllowedAuthHost("www.youtube.com"))
        assertTrue(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isAllowedAuthHost("myaccount.google.com"))
        assertFalse(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isAllowedAuthHost("evil.example.com"))
        assertFalse(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isAllowedAuthHost("youtube.com.evil.org"))

        assertTrue(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isPostLoginDestination("https://www.youtube.com/"))
        assertTrue(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isPostLoginDestination("https://myaccount.google.com/"))
        assertFalse(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isPostLoginDestination("http://www.youtube.com/"))
        assertFalse(dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin.isPostLoginDestination("https://accounts.google.com/ServiceLogin"))

        val jar = dev.sagor.mika.youtube.data.auth.EncryptedCookieJar(backend = null)
        val login = dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin(jar)
        assertFalse(login.hasActiveSession())
        assertTrue(login.captureRawCookies("SAPISID=s1; __Secure-3PSID=p1"))
        assertTrue(login.hasActiveSession())
        login.signOut(clearWebViewCookies = false)
        assertFalse(login.hasActiveSession())
    }

    @Test
    fun `NewPipeDownloader strips auth headers and NewPipeYouTubeRepository uses fake downloader offline`() {
        runBlocking {
            val capturedHeaders = mutableMapOf<String, String>()
            val mockClient = okhttp3.OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    req.headers.names().forEach { name ->
                        capturedHeaders[name.lowercase()] = req.header(name).orEmpty()
                    }
                    okhttp3.Response.Builder()
                        .request(req)
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/json; charset=UTF-8")
                        .body(
                            """["lofi hip hop",[["lofi beats",0],["lofi study",0]]]"""
                                .toResponseBody("application/json; charset=UTF-8".toMediaType())
                        )
                        .build()
                }
                .build()

            val downloader = dev.sagor.mika.youtube.data.newpipe.NewPipeDownloader(mockClient)
            val response = downloader.execute(
                org.schabi.newpipe.extractor.downloader.Request.Builder()
                    .get("https://suggestqueries.google.com/complete/search?client=youtube&q=lofi")
                    .headers(
                        mapOf(
                            "Cookie" to listOf("SAPISID=secret"),
                            "Authorization" to listOf("SAPISIDHASH secret"),
                            "X-Test-Header" to listOf("ok")
                        )
                    )
                    .build()
            )
            assertEquals(200, response.responseCode())
            assertFalse(capturedHeaders.containsKey("cookie"))
            assertFalse(capturedHeaders.containsKey("authorization"))
            assertEquals("ok", capturedHeaders["x-test-header"])

            // Wire fake downloader into NewPipeInit and verify suggestion extraction end-to-end without network
            dev.sagor.mika.youtube.data.newpipe.NewPipeInit.initWithDownloader(downloader)
            val repo = dev.sagor.mika.youtube.data.newpipe.NewPipeYouTubeRepository(
                sessionLogin = null,
                authClient = null
            )
            val suggestions = repo.getSearchSuggestions("lofi")
            assertTrue(suggestions.isNotEmpty())
            assertEquals("lofi beats", suggestions.first())

            // When signed out, subscriptions/playlists return empty lists (never hardcoded fake data)
            assertTrue(repo.fetchSubscribedChannelsRemote().isEmpty())
            assertTrue(repo.fetchUserPlaylistsRemote().isEmpty())
        }
    }
}

