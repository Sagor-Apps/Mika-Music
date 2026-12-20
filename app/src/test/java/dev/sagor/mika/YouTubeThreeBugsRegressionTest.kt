package dev.sagor.mika

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.youtube.data.auth.EncryptedCookieJar
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin
import dev.sagor.mika.youtube.data.auth.InnerTubeAuthClient
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.data.cache.ConnectivityObserver
import dev.sagor.mika.youtube.data.newpipe.BotGuardChallengeParser
import dev.sagor.mika.youtube.data.newpipe.NewPipeStreamResolver
import dev.sagor.mika.youtube.data.newpipe.NewPipeYouTubeRepository
import dev.sagor.mika.youtube.data.newpipe.PoTokenGenerationException
import dev.sagor.mika.youtube.data.newpipe.PoTokenMemoryCache
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.CachedChannelDetail
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.viewmodel.YouTubeSettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.services.youtube.PoTokenResult
import java.io.IOException

@kotlinx.coroutines.ExperimentalCoroutinesApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YouTubeThreeBugsRegressionTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var paths: YouTubeStoragePaths
    private lateinit var settingsStore: YouTubeSettingsStore
    private lateinit var fileStore: YouTubeFileStore

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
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
        settingsStore = YouTubeSettingsStore(paths)
        fileStore = YouTubeFileStore(paths)
        runBlocking { fileStore.clearEverything() }
    }

    @After
    fun tearDown() {
        runBlocking { fileStore.clearEverything() }
        Dispatchers.resetMain()
    }

    // --- Bug 1: Empty Guest Library & Legacy Fake Seed Purge ---

    @Test
    fun `production repository starts empty in guest mode and purges legacy fake sample data`() = runBlocking {
        // Simulate legacy FakeYouTubeRepository artifacts persisted on disk by an older build
        val fakeChannel = Channel(
            id = "ch_lofi_garden",
            name = "Mika Lo-Fi Garden",
            handle = "@mika.lofi",
            avatarUrl = "https://fake.mika.yt/avatar/ch_lofi_garden.png",
            bannerUrl = "",
            subscriberCountText = "1.42M subscribers",
            videoCountText = "184 videos",
            isSubscribed = true,
            hasNewVideo = true
        )
        val fakePlaylist = Playlist(
            id = "yt_pl_late_night",
            title = "Late Night Synth & Rain",
            description = "Sample",
            coverUrl = "https://fake.mika.yt/thumb/yt_v1.png",
            videoCount = 3,
            totalDurationText = "2h 13m",
            privacy = PlaylistPrivacy.PRIVATE,
            isUserOwned = true
        )
        val realUserPlaylist = Playlist(
            id = "yt_pl_custom99",
            title = "My Real Mix",
            description = "User created",
            coverUrl = "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
            videoCount = 0,
            totalDurationText = "0m",
            privacy = PlaylistPrivacy.PRIVATE,
            isUserOwned = true
        )

        fileStore.writeChannelDetail(CachedChannelDetail(fakeChannel, emptyList(), emptyList(), System.currentTimeMillis()))
        fileStore.writeUserPlaylists(listOf(fakePlaylist, realUserPlaylist), System.currentTimeMillis())
        fileStore.writeLibrarySnapshot(YouTubeLibrarySnapshot(subscribedChannelIds = setOf("ch_lofi_garden")))

        val prodSource = NewPipeYouTubeRepository(sessionLogin = null, authClient = null)
        val repo = CachedYouTubeRepository(
            source = prodSource,
            fileStore = fileStore,
            settingsStore = settingsStore,
            connectivityObserver = ConnectivityObserver(context, settingsStore)
        )
        repo.ensureInitialized()

        val channels = repo.observeSubscribedChannels().first()
        val playlists = repo.observeUserPlaylists().first()

        assertTrue("Legacy fake channel must be purged", channels.isEmpty())
        assertEquals("Only real user playlist should remain", listOf("yt_pl_custom99"), playlists.map { it.id })
    }

    // --- Bug 2: Sign-In Cookie Priority, Live Session UI, InnerTube Parsers ---

    @Test
    fun `captureRawCookies gives priority to later youtube domain cookies`() {
        val jar = EncryptedCookieJar(context = null, backend = null)
        val login = GoogleSessionWebViewLogin(jar)

        val ok = login.captureRawCookies(
            "SAPISID=google_val; SID=google_sid",
            "SAPISID=youtube_val; SID=youtube_sid; __Secure-3PAPISID=yt_3p"
        )

        assertTrue(ok)
        assertTrue(login.hasActiveSession())
        assertEquals("youtube_val", jar.loadCookies()["SAPISID"])
        assertEquals("youtube_sid", jar.loadCookies()["SID"])
    }

    @Test
    fun `YouTubeSettingsViewModel reflects sessionActive live even before profile resolves`() {
        runBlocking {
            val jar = EncryptedCookieJar(context = null, backend = null)
            val login = GoogleSessionWebViewLogin(jar)
            val repo = CachedYouTubeRepository(
                source = NewPipeYouTubeRepository(sessionLogin = login, authClient = null),
                fileStore = fileStore,
                settingsStore = settingsStore,
                connectivityObserver = ConnectivityObserver(context, settingsStore)
            )
            val vm = YouTubeSettingsViewModel(repo, login)
            assertFalse(vm.sessionActive.value)

            login.captureRawCookies("SAPISID=abc; SID=def")
            assertTrue("sessionActive must update live when cookies are captured", vm.sessionActive.value)
        }
    }

    @Test
    fun `InnerTubeAuthClient parses lockupViewModel playlists and maps channel fields correctly`() = runBlocking {
        val jar = EncryptedCookieJar(context = null, backend = null)
        jar.saveCookies(mapOf("SAPISID" to "test_sapisid", "SID" to "test_sid"))

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val reqBody = chain.request().body?.let {
                    val buf = okio.Buffer()
                    it.writeTo(buf)
                    buf.readUtf8()
                }.orEmpty()
                val payload = when {
                    url.contains("browse") && reqBody.contains("FEchannels") -> """
                        {
                          "contents": {
                            "gridChannelRenderer": {
                              "channelId": "UCreal123456",
                              "title": {"simpleText": "Real Channel"},
                              "subscriberCountText": {"simpleText": "120K subscribers"},
                              "videoCountText": {"simpleText": "45 videos"},
                              "navigationEndpoint": {"browseEndpoint": {"canonicalBaseUrl": "/@realchannel"}}
                            }
                          }
                        }
                    """.trimIndent()
                    url.contains("browse") && reqBody.contains("FElibrary") -> """
                        {
                          "contents": {
                            "lockupViewModel": {
                              "contentType": "LOCKUP_CONTENT_TYPE_PLAYLIST",
                              "contentId": "PLreal999",
                              "metadata": {
                                "lockupMetadataViewModel": {
                                  "title": {"content": "Liked Favorites"}
                                }
                              }
                            }
                          }
                        }
                    """.trimIndent()
                    else -> "{}"
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody())
                    .build()
            }
            .build()

        val auth = InnerTubeAuthClient(client, jar)
        val channels = auth.fetchSubscribedChannels()
        assertEquals(1, channels.size)
        assertEquals("@realchannel", channels[0].handle)
        assertEquals("120K subscribers", channels[0].subscriberCountText)
        assertEquals("45 videos", channels[0].videoCountText)

        val playlists = auth.fetchUserPlaylists()
        assertEquals(1, playlists.size)
        assertEquals("PLreal999", playlists[0].id)
        assertEquals("Liked Favorites", playlists[0].title)
    }

    @Test
    fun `CachedYouTubeRepository merges remote playlists on forceRefresh instead of discarding them`() = runBlocking {
        val localPl = Playlist(
            id = "yt_pl_local1",
            title = "Local Only",
            description = "",
            coverUrl = "",
            videoCount = 0,
            totalDurationText = "0m",
            privacy = PlaylistPrivacy.PRIVATE,
            isUserOwned = true
        )
        fileStore.writeUserPlaylists(listOf(localPl), System.currentTimeMillis())

        val jar = EncryptedCookieJar(context = null, backend = null)
        jar.saveCookies(mapOf("SAPISID" to "s", "SID" to "t"))
        val login = GoogleSessionWebViewLogin(jar)

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val payload = """
                    {
                      "contents": {
                        "gridPlaylistRenderer": {
                          "playlistId": "PLremote123",
                          "title": {"simpleText": "Synced Playlist"},
                          "videoCountText": {"simpleText": "7 videos"}
                        }
                      }
                    }
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody())
                    .build()
            }
            .build()
        val auth = InnerTubeAuthClient(mockClient, jar)
        val repo = CachedYouTubeRepository(
            source = NewPipeYouTubeRepository(sessionLogin = login, authClient = auth),
            fileStore = fileStore,
            settingsStore = settingsStore,
            connectivityObserver = ConnectivityObserver(context, settingsStore)
        )
        repo.ensureInitialized()
        repo.refreshSignedInLibrary()

        val ids = repo.observeUserPlaylists(forceRefresh = false).first().map { it.id }
        assertTrue("Remote synced playlist must be kept", "PLremote123" in ids)
        assertTrue("Local playlist must be preserved", "yt_pl_local1" in ids)
    }

    // --- Bug 3: PoToken Cache, Challenge Validation & Retry Error Handling ---

    @Test
    fun `PoTokenMemoryCache reuses valid token and refreshes proactively near expiry`() {
        var nowMs = 1_000L
        val cache = PoTokenMemoryCache(
            ttlMs = 10_000L,
            refreshAheadMs = 2_000L,
            clockMs = { nowMs }
        )
        val token = PoTokenResult("visitor_abc", "po_token_1234567890", "po_token_1234567890")
        cache.put("anonymous", token)

        assertNotNull(cache.getUsable("anonymous"))
        nowMs = 8_500L // within usable window (7_500ms < 8_000ms)
        assertNotNull(cache.getUsable("anonymous"))

        nowMs = 9_500L // inside proactive refresh window (8_500ms > 8_000ms)
        assertNull("Should proactively refresh before hard expiry", cache.getUsable("anonymous"))
        assertNotNull("Stale fallback still allowed until hard expiry", cache.getStaleIfNotExpired("anonymous"))

        cache.invalidate()
        assertNull(cache.getStaleIfNotExpired("anonymous"))
    }

    @Test
    fun `BotGuardChallengeParser accepts allowlisted https URLs and rejects unsafe hosts`() {
        val valid = BotGuardChallengeParser.parse(
            """
            {
              "responseContext": {"visitorData": "Cgtsb2dpbl92aXNpdG9y"},
              "bgChallenge": {
                "interpreterUrl": {"privateDoNotAccessOrElseTrustedResourceUrlWrappedValue": "//www.google.com/js/th/abc123.js"},
                "program": "TEST_PROGRAM",
                "globalName": "_yt_player"
              }
            }
            """.trimIndent()
        )
        assertNotNull(valid)
        assertEquals("https://www.google.com/js/th/abc123.js", valid?.interpreterUrl)

        assertNull(BotGuardChallengeParser.normalizeAndValidateInterpreterUrl("http://www.google.com/a.js"))
        assertNull(BotGuardChallengeParser.normalizeAndValidateInterpreterUrl("https://evil.example.com/a.js"))
        assertNull(BotGuardChallengeParser.normalizeAndValidateInterpreterUrl("javascript:alert(1)"))
    }

    @Test
    fun `NewPipeStreamResolver invalidates poToken once on page reload error and returns friendly message`() = runBlocking {
        var attempts = 0
        val invalidations = mutableListOf<String>()

        val resolver = NewPipeStreamResolver(
            poTokenInvalidator = { reason -> invalidations.add(reason) },
            lastPoTokenFailure = { PoTokenGenerationException("WebView timeout") },
            streamInfoFetcher = {
                attempts++
                throw ContentNotAvailableException("Got error: \"The page needs to be reloaded.\"")
            }
        )

        var thrown: IOException? = null
        try {
            resolver.resolvePlayableStream("dQw4w9WgXcQ")
        } catch (e: IOException) {
            thrown = e
        }

        assertEquals("Should retry exactly once after invalidation", 2, attempts)
        assertEquals(1, invalidations.size)
        assertEquals(NewPipeStreamResolver.VERIFICATION_ERROR_MESSAGE, thrown?.message)
    }
}
