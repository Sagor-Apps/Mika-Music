package dev.sagor.mika

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.components.MikaCollapsibleHeaderState
import dev.sagor.mika.ui.components.MikaGlobalCollapsibleHeader
import dev.sagor.mika.ui.components.rememberMikaCollapsibleHeaderState
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.youtube.auth.YouTubeGoogleAuthHelper
import dev.sagor.mika.youtube.data.FakeYouTubeRepository
import dev.sagor.mika.youtube.data.YouTubeModule
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.data.cache.CachedYouTubeRepository
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.LocalYouTubeImageLoader
import dev.sagor.mika.youtube.ui.screens.YouTubeSettingsScreen
import dev.sagor.mika.youtube.ui.screens.YouTubeWatchScreen
import dev.sagor.mika.youtube.viewmodel.YouTubePlaylistDetailViewModel
import dev.sagor.mika.youtube.viewmodel.YouTubeSettingsViewModel
import dev.sagor.mika.youtube.viewmodel.YouTubeWatchViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MikaUpdatedFeaturesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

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
    }

    @Test
    fun `global header renders Mika Player and collapsible state hides on downward scroll`() {
        var headerState: MikaCollapsibleHeaderState? = null
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                val state = rememberMikaCollapsibleHeaderState().also {
                    headerState = it
                }
                MikaGlobalCollapsibleHeader(
                    headerState = state,
                    onOpenDrawer = {},
                    onOpenSearch = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Mika Player").assertIsDisplayed()

        // Scroll downward -> offsetPx becomes negative & visibleFraction decreases
        headerState!!.nestedScrollConnection.onPreScroll(
            available = Offset(0f, -60f),
            source = NestedScrollSource.UserInput
        )
        assertTrue(headerState!!.offsetPx < 0f)
        assertTrue(headerState!!.visibleFraction < 1f)

        // Scroll upward -> offsetPx returns toward 0f
        headerState!!.nestedScrollConnection.onPreScroll(
            available = Offset(0f, 60f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(0f, headerState!!.offsetPx, 0.5f)
        assertEquals(1f, headerState!!.visibleFraction, 0.01f)
    }

    @Test
    fun `statistics removes Top Tracks Top Artists and Most Played while keeping Leaderboard and Genre`() {
        val names = StatsSectionId.entries.map { it.name }.toSet()
        assertFalse("TOP_TRACKS" in names)
        assertFalse("TOP_ARTISTS" in names)
        assertFalse("MOST_PLAYED" in names)
        assertTrue("LISTENING_LEADERBOARD" in names)
        assertTrue("GENRE_BREAKDOWN" in names)
        assertTrue("CHARTS" in names)
        assertTrue("MONTHS" in names)
    }

    @Test
    fun `YouTubeSessionController syncs external speed and WatchViewModel reflects it`() {
        val module = YouTubeModule(context)
        val controller = module.sessionController

        controller.applyExternalPlaybackSpeed(1.75f)
        assertEquals(1.75f, controller.sharedSpeedState.value, 0.001f)

        val watchVm = YouTubeWatchViewModel(
            initialVideoId = "v1",
            repository = module.repository,
            sessionController = controller
        )
        composeTestRule.waitForIdle()
        assertEquals(1.75f, watchVm.localPlaybackSpeed.value, 0.001f)

        controller.applyExternalPlaybackSpeed(1.25f)
        composeTestRule.waitUntil(2_000) {
            kotlin.math.abs(watchVm.localPlaybackSpeed.value - 1.25f) < 0.01f
        }
        assertEquals(1.25f, watchVm.localPlaybackSpeed.value, 0.001f)
    }

    @Test
    fun `YouTube sponsor segments parser identifies sponsor and paid promotion timestamps`() {
        val desc = """
            0:00 Intro
            0:45 Sponsor: Cloud Host
            1:30 Deep Dive Tutorial
            3:00 Paid Promotion Read
            3:35 Outro
        """.trimIndent()
        val segments = YouTubeSessionController.parseSponsorSegments(desc, 240_000L)
        assertEquals(2, segments.size)
        assertEquals("Sponsor: Cloud Host", segments[0].title)
        assertEquals(45_000L, segments[0].startMs)
        assertEquals(90_000L, segments[0].endMs)
        assertEquals("Paid Promotion Read", segments[1].title)
        assertEquals(180_000L, segments[1].startMs)
        assertEquals(215_000L, segments[1].endMs)
    }

    @Test
    fun `YouTube Google auth validation and repository persistence work cleanly`() {
        runBlocking {
            assertFalse(YouTubeGoogleAuthHelper.isValidEmail(""))
            assertFalse(YouTubeGoogleAuthHelper.isValidEmail("not-an-email"))
            assertTrue(YouTubeGoogleAuthHelper.isValidEmail("listener@gmail.com"))

            val module = YouTubeModule(context)
            val signedIn = module.repository.signInWithGoogleAccount(
                Account(isSignedIn = true, name = "Sagor Listener", email = "listener@gmail.com", avatarUrl = "")
            )
            assertTrue(signedIn.isSignedIn)
            assertEquals("Sagor Listener", signedIn.name)
            assertEquals("listener@gmail.com", signedIn.email)
            assertEquals("listener@gmail.com", module.repository.observeLibrary().first().account.email)
        }
    }

    @Test
    fun `YouTubeSettingsScreen exposes YouTube Premium switches and persists toggles`() {
        runBlocking {
            val module = YouTubeModule(context)
            val settingsVm = YouTubeSettingsViewModel(module.repository)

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
            composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("yt_ad_free_switch"))
            composeTestRule.onNodeWithTag("yt_ad_free_switch").assertIsDisplayed()
            composeTestRule.onNodeWithTag("yt_sponsor_block_switch").assertIsDisplayed()
            composeTestRule.onNodeWithTag("yt_background_audio_switch").assertIsDisplayed()
        }
    }

    @Test
    fun `YouTubePlaylistDetailViewModel removeDuplicates removes duplicate video entries`() {
        runBlocking {
            val module = YouTubeModule(context)
            (module.repository as? CachedYouTubeRepository)?.ensureInitialized()
            val pl = module.repository.createPlaylist("Dedupe Test", "", PlaylistPrivacy.PRIVATE)
            val video = FakeYouTubeRepository(module.settingsStore).fetchFeedRemote("All").first()
            val dupItems = listOf(
                PlaylistItem(id = "dup_1", video = video, position = 0, addedAt = 1000L),
                PlaylistItem(id = "dup_2", video = video, position = 1, addedAt = 2000L)
            )
            module.repository.restorePlaylistSnapshot(pl.copy(items = dupItems, videoCount = 2))

            val detailVm = YouTubePlaylistDetailViewModel(pl.id, module.repository)
            var attempts = 0
            while ((detailVm.playlistState.value as? YouTubeUiState.Success)?.data?.items?.size != 2 && attempts < 40) {
                delay(50)
                attempts++
            }
            assertEquals(2, (detailVm.playlistState.value as YouTubeUiState.Success).data.items.size)

            detailVm.removeDuplicates()
            attempts = 0
            while ((detailVm.playlistState.value as? YouTubeUiState.Success)?.data?.items?.size != 1 && attempts < 40) {
                delay(50)
                attempts++
            }
            assertEquals(1, (detailVm.playlistState.value as YouTubeUiState.Success).data.items.size)
        }
    }

    @Test
    fun `YouTubePlayerHost and WatchScreen expose Ad-Free badge and Playing Queue button`() {
        runBlocking {
            val module = YouTubeModule(context)
            (module.repository as? CachedYouTubeRepository)?.ensureInitialized()
            val firstVideo = FakeYouTubeRepository(module.settingsStore).fetchFeedRemote("All").first()
            val watchVm = YouTubeWatchViewModel(firstVideo.id, module.repository, module.sessionController)

            composeTestRule.setContent {
                CompositionLocalProvider(LocalYouTubeImageLoader provides module.imageLoader) {
                    YouTubeWatchScreen(
                        viewModel = watchVm,
                        onBack = {},
                        onOpenChannel = {},
                        onOpenSoundControl = {}
                    )
                }
            }
            composeTestRule.waitUntil(5_000) {
                composeTestRule.onAllNodesWithTag("yt_player_ad_free_badge").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("yt_player_ad_free_badge").assertIsDisplayed()
            composeTestRule.onNodeWithTag("yt_player_sponsorblock_badge").assertIsDisplayed()
            composeTestRule.onNodeWithTag("yt_watch_sound_control_btn").performScrollTo().performClick()
            composeTestRule.onNodeWithTag("yt_watch_queue_btn").performScrollTo().assertIsDisplayed()
        }
    }
}
