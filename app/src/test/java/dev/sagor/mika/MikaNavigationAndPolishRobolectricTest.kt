package dev.sagor.mika

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.ui.components.HomeLibraryStatsSection
import dev.sagor.mika.ui.components.MikaGlobalHeader
import dev.sagor.mika.ui.screens.LibraryCategoryMode
import dev.sagor.mika.ui.screens.MikaNavigationDrawerContent
import dev.sagor.mika.ui.screens.SearchScreen
import dev.sagor.mika.ui.screens.SoundControlScreen
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.viewmodel.SearchResultsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MikaNavigationAndPolishRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomNavDest_labelsMatchSpec_andDefaultsHideYouTube() {
        val defaults = AppSettings()
        val defaultVisible = (defaults.bottomNavOrder + BottomNavDest.entries)
            .distinct()
            .filter { it !in defaults.hiddenBottomNavItems }
        assertEquals(
            listOf("Home", "Folders", "Tracks", "Playlists", "Videos"),
            defaultVisible.map { it.label }
        )
        assertTrue(BottomNavDest.YOUTUBE in defaults.hiddenBottomNavItems)
    }

    @Test
    fun globalHeader_showsAppIconFixedTitleSearchAndSettings_andOpensDrawer() {
        var drawerClicks = 0
        var searchClicks = 0
        var settingsClicks = 0
        composeRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.LIGHT)) {
                MikaGlobalHeader(
                    onOpenDrawer = { drawerClicks++ },
                    onOpenSearch = { searchClicks++ },
                    onOpenSettings = { settingsClicks++ }
                )
            }
        }
        composeRule.onNodeWithTag("global_header_app_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Mika Player").assertIsDisplayed()
        composeRule.onNodeWithTag("global_drawer_button").performClick()
        composeRule.onNodeWithTag("global_search_button").performClick()
        composeRule.onNodeWithTag("global_settings_button").performClick()
        assertEquals(1, drawerClicks)
        assertEquals(1, searchClicks)
        assertEquals(1, settingsClicks)
    }

    @Test
    fun homeLibraryStatsSection_displaysCountsDurationAndFiresCallbacks() {
        var songsClicked = false
        var shuffleClicked = false
        var albumsClicked = false
        var artistsClicked = false
        val totalMs = 146L * 60L * 60L * 1000L

        composeRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.LIGHT)) {
                HomeLibraryStatsSection(
                    songsCount = 556,
                    totalDurationMs = totalMs,
                    albumsCount = 94,
                    artistsCount = 30,
                    onSongsClick = { songsClicked = true },
                    onShuffleAllClick = { shuffleClicked = true },
                    onAlbumsClick = { albumsClicked = true },
                    onArtistsClick = { artistsClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("SONGS").assertIsDisplayed()
        composeRule.onNodeWithText("556").assertIsDisplayed()
        composeRule.onNodeWithText("146 h of music").assertIsDisplayed()
        composeRule.onNodeWithText("ALBUMS").assertIsDisplayed()
        composeRule.onNodeWithText("94").assertIsDisplayed()
        composeRule.onNodeWithText("ARTISTS").assertIsDisplayed()
        composeRule.onNodeWithText("30").assertIsDisplayed()

        composeRule.onNodeWithTag("home_stats_shuffle_all_button").performClick()
        composeRule.onNodeWithTag("home_stats_songs_card").performClick()
        composeRule.onNodeWithTag("home_stats_albums_card").performClick()
        composeRule.onNodeWithTag("home_stats_artists_card").performClick()

        assertTrue(shuffleClicked)
        assertTrue(songsClicked)
        assertTrue(albumsClicked)
        assertTrue(artistsClicked)
    }

    @Test
    fun searchScreen_browseGridAppearsOnlyOnLocalEmptyQuery() {
        var query by mutableStateOf("")
        var browsedComposer = false
        var browsedYear = false

        composeRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.LIGHT)) {
                SearchScreen(
                    query = query,
                    results = SearchResultsState(),
                    history = emptyList(),
                    currentSongId = null,
                    isPlaying = false,
                    showLyricsBadges = false,
                    onQueryChange = { query = it },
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
                    onBrowseComposers = { browsedComposer = true },
                    onBrowseYears = { browsedYear = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_browse_grid").assertIsDisplayed()
        listOf("songs", "albums", "artists", "genres", "folders", "playlists", "composers", "years").forEach { id ->
            composeRule.onNodeWithTag("search_browse_card_$id").performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("search_browse_card_composers").performScrollTo().performClick()
        composeRule.onNodeWithTag("search_browse_card_years").performScrollTo().performClick()
        assertTrue(browsedComposer)
        assertTrue(browsedYear)

        // Switching to YouTube tab hides the Browse grid
        composeRule.onNodeWithTag("search_source_tab_youtube").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_browse_grid").assertDoesNotExist()

        // Returning to Local tab with non-blank query also hides the Browse grid
        composeRule.onNodeWithTag("search_source_tab_local").performClick()
        query = "beatles"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_browse_grid").assertDoesNotExist()
    }

    @Test
    fun equalizerTab_usesSingleFlowRowPresetSelector_andEnlargedGraph() {
        var selectedPreset: EqPreset? = null
        composeRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.DARK)) {
                SoundControlScreen(
                    currentSpeed = 1.0f,
                    skipSilence = false,
                    soundControl = SoundControlSettings(),
                    equalizerState = EqualizerState(
                        isSupported = true,
                        enabled = true,
                        preset = EqPreset.NORMAL,
                        bandFrequenciesHz = listOf(60, 230, 910, 3600, 14000),
                        bandLevelsMb = listOf(0, 200, -100, 300, 100)
                    ),
                    onUpdateSoundControl = { _, _ -> },
                    onToggleSkipSilence = {},
                    onEqToggle = {},
                    onEqSelectPreset = { selectedPreset = it },
                    onEqBandChange = { _, _ -> },
                    onEqBassBoostChange = {},
                    onEqVirtualizerChange = {},
                    onEqReset = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("sound_control_tab_equalizer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sound_control_eq_preview")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(240.dp)
        composeRule.onNodeWithTag("sound_control_eq_preset_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sound_control_eq_preset_dropdown").assertDoesNotExist()
        composeRule.onNodeWithTag("sound_control_eq_preset_rock").performScrollTo().performClick()
        assertEquals(EqPreset.ROCK, selectedPreset)
    }

    @Test
    fun navigationDrawer_showsAll17RequestedItemsAndWiresNewEntries() {
        var queuesOpened = false
        val categoriesOpened = mutableListOf<LibraryCategoryMode>()

        composeRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = ThemeMode.DARK)) {
                MikaNavigationDrawerContent(
                    tabs = MainTab.entries,
                    selectedTab = MainTab.SONGS,
                    settings = AppSettings(),
                    isDrawerOpen = true,
                    allSongsCount = 12,
                    playlistsCount = 4,
                    foldersCount = 3,
                    albumsCount = 5,
                    artistsCount = 6,
                    genresCount = 2,
                    favoritesCount = 7,
                    lyricsCount = 1,
                    mostPlayedCount = 8,
                    recentlyPlayedCount = 9,
                    historyCount = 10,
                    recentlyAddedCount = 11,
                    trashedCount = 0,
                    videosCount = 2,
                    sleepTimerState = SleepTimerState(),
                    onSelectTab = {},
                    onCloseDrawer = {},
                    onOpenAbout = {},
                    onOpenGenres = {},
                    onOpenCollection = {},
                    onOpenStatistics = {},
                    onOpenEqualizer = {},
                    onOpenTrash = {},
                    onOpenBackup = {},
                    onOpenSettings = {},
                    onOpenSleepTimer = {},
                    onSetThemeMode = {},
                    onOpenQueues = { queuesOpened = true },
                    onOpenLibraryCategory = { categoriesOpened.add(it) }
                )
            }
        }

        val requiredTags = listOf(
            "drawer_global_home_item",
            "drawer_folders_item",
            "drawer_tab_songs",
            "drawer_tab_playlists",
            "drawer_videos_item",
            "drawer_youtube_item",
            "drawer_tab_albums",
            "drawer_tab_artists",
            "drawer_genres_item",
            "drawer_queues_item",
            "drawer_favorites_item",
            "drawer_history_item",
            "drawer_most_played_item",
            "drawer_moods_item",
            "drawer_tags_item",
            "drawer_rating_item",
            "drawer_stats_item"
        )
        requiredTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        composeRule.onNodeWithTag("drawer_queues_item").performScrollTo().performClick()
        composeRule.onNodeWithTag("drawer_moods_item").performScrollTo().performClick()
        composeRule.onNodeWithTag("drawer_tags_item").performScrollTo().performClick()
        composeRule.onNodeWithTag("drawer_rating_item").performScrollTo().performClick()

        assertTrue(queuesOpened)
        assertEquals(
            listOf(LibraryCategoryMode.MOODS, LibraryCategoryMode.TAGS, LibraryCategoryMode.RATING),
            categoriesOpened
        )
        assertFalse(categoriesOpened.isEmpty())
    }
}
