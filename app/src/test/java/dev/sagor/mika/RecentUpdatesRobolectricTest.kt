package dev.sagor.mika

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.backup.BackupSettingsDto
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.components.MikaAutoHideHeaderState
import dev.sagor.mika.ui.components.MikaGlobalHeader
import dev.sagor.mika.ui.screens.PlaylistsScreen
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
class RecentUpdatesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `global header renders Mika Player and auto-hide state responds to scroll direction`() {
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MikaGlobalHeader(
                    onOpenDrawer = {},
                    onOpenSearch = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNodeWithText("Mika Player").assertIsDisplayed()
        composeRule.onNodeWithTag("global_drawer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("global_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("global_settings_button").assertIsDisplayed()

        val state = MikaAutoHideHeaderState().apply { heightPx = 120f }
        assertEquals(1f, state.visibleFraction, 0.001f)

        // Scroll down hides header
        state.nestedScrollConnection.onPreScroll(Offset(0f, -60f), NestedScrollSource.UserInput)
        assertEquals(0.5f, state.visibleFraction, 0.001f)
        state.nestedScrollConnection.onPreScroll(Offset(0f, -120f), NestedScrollSource.UserInput)
        assertEquals(0f, state.visibleFraction, 0.001f)

        // Scroll up reveals header
        state.nestedScrollConnection.onPreScroll(Offset(0f, 90f), NestedScrollSource.UserInput)
        assertEquals(0.75f, state.visibleFraction, 0.001f)
        state.show()
        assertEquals(1f, state.visibleFraction, 0.001f)
    }

    @Test
    fun `live flow waveform is removed and live waveform toggle stays disabled`() = runBlocking {
        assertFalse(SeekBarStyle.entries.any { it.name == "LIVE_FLOW_WAVEFORM" })
        assertEquals(
            setOf("SLEEK_CAPSULE", "WAVEFORM_BARS", "REAL_WAVEFORM", "WAVY_PULSE", "MINIMAL_GLOW"),
            SeekBarStyle.entries.map { it.name }.toSet()
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateShowLiveWaveformSeekbar(true)
        assertFalse(store.settingsFlow.first().showLiveWaveformSeekbar)
    }

    @Test
    fun `bottom navigation bar defaults to enabled`() {
        assertTrue(AppSettings().showBottomNavBar)
        assertTrue(BackupSettingsDto().showBottomNavBar)
    }

    @Test
    fun `statistics sections exclude removed rankings while keeping required sections`() {
        val names = StatsSectionId.entries.map { it.name }.toSet()
        assertFalse("TOP_TRACKS" in names)
        assertFalse("MOST_PLAYED" in names)
        assertFalse("TOP_ARTISTS" in names)
        assertTrue(
            setOf(
                "LISTENING_LEADERBOARD",
                "GENRE_BREAKDOWN",
                "CHARTS",
                "MONTHS",
                "TOTAL_LISTENS",
                "DAYS",
                "LISTENING_CLOCK",
                "HABITS"
            ).all { it in names }
        )
    }

    @Test
    fun `playlists screen uses icon-only sort button and smart playlist card has no quick delete button`() {
        val smart = SmartPlaylistWithSongs(
            smartPlaylist = SmartPlaylist(id = "sp1", name = "Road Trip"),
            songs = emptyList()
        )
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistsScreen(
                    playlists = emptyList(),
                    favoritesCount = 0,
                    lyricsCount = 0,
                    mostPlayedCount = 0,
                    recentlyPlayedCount = 0,
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = {},
                    onOpenCollection = {},
                    smartPlaylists = listOf(smart),
                    currentSortField = PlaylistSortField.NAME,
                    currentSortDirection = SortDirection.ASCENDING,
                    onSelectSort = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("playlists_inline_sort_button").assertIsDisplayed()
        composeRule.onNodeWithText("Name").assertDoesNotExist()
        composeRule.onNodeWithTag("smart_playlist_card_sp1").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_playlist_quick_delete_sp1").assertDoesNotExist()
    }
}
