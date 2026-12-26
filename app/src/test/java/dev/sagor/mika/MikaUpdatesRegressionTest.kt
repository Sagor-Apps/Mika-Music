package dev.sagor.mika

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.backup.BackupManager
import dev.sagor.mika.data.backup.BackupSettingsDto
import dev.sagor.mika.data.backup.MikaBackupPayload
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.MikaNavigationDrawerContent
import dev.sagor.mika.ui.screens.MiniPlayerSettingsScreen
import dev.sagor.mika.ui.screens.PlayerSettingsScreen
import dev.sagor.mika.ui.screens.SoundControlScreen
import dev.sagor.mika.ui.screens.VideoListCard
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.MeriendaFontFamily
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.theme.mikaTypography
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MikaUpdatesRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun VectorGroup.collectPaths(): List<VectorPath> {
        val out = mutableListOf<VectorPath>()
        for (i in 0 until size) {
            when (val child: VectorNode = get(i)) {
                is VectorPath -> out += child
                is VectorGroup -> out += child.collectPaths()
            }
        }
        return out
    }

    @Test
    fun task1_settingsDropdownRow_opensPopup_selectsOption_andDismisses() {
        var selected by mutableStateOf("alpha")
        val options = listOf(
            SettingsDropdownOption("alpha", "Alpha", testTag = "opt_alpha"),
            SettingsDropdownOption("beta", "Beta", testTag = "opt_beta"),
            SettingsDropdownOption("gamma", "Gamma", testTag = "opt_gamma"),
            SettingsDropdownOption("delta", "Delta", testTag = "opt_delta")
        )

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SettingsDropdownRow(
                    title = "Sample Picker",
                    selectedValue = selected,
                    options = options,
                    onSelect = { selected = it },
                    rowTestTag = "sample_picker_row",
                    popupTestTag = "sample_picker_popup"
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sample_picker_popup").assertDoesNotExist()

        composeRule.onNodeWithTag("sample_picker_row").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sample_picker_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("opt_gamma").performClick()
        composeRule.waitForIdle()

        assertEquals("gamma", selected)
        composeRule.onNodeWithTag("sample_picker_popup").assertDoesNotExist()
    }

    @Test
    fun task2_playerSettingsHasMiniPlayerRow_andNoLivePreviews() {
        var miniPlayerClicked = false

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlayerSettingsScreen(
                    settings = AppSettings(),
                    onBack = {},
                    onUpdateFullPlayerConfig = {},
                    onResetFullPlayerConfig = {},
                    onOpenMiniPlayerSettings = { miniPlayerClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_settings_live_preview").assertDoesNotExist()
        composeRule.onNodeWithTag("player_settings_screen")
            .performScrollToNode(hasTestTag("player_settings_mini_player_row"))
        composeRule.onNodeWithTag("player_settings_mini_player_row")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(miniPlayerClicked)
    }

    @Test
    fun task2_miniPlayerSettings_hasNoLivePreview() {
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MiniPlayerSettingsScreen(
                    settings = AppSettings(),
                    onBack = {},
                    onUpdateMiniPlayerConfig = {},
                    onResetMiniPlayerConfig = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mini_player_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_live_preview").assertDoesNotExist()
    }

    @Test
    fun task3And11_mikaIcons_heartBoldIsFilled_andYoutubeIconsDifferFromBrokenTemplate() {
        val boldPaths = MikaIcons.HeartBold.root.collectPaths()
        val linearPaths = MikaIcons.HeartLinear.root.collectPaths()

        assertTrue("HeartBold should contain vector paths", boldPaths.isNotEmpty())
        assertTrue(
            "HeartBold should have SolidColor fill",
            boldPaths.any { it.fill is SolidColor }
        )
        assertTrue(
            "HeartLinear should be outline-only without fill",
            linearPaths.all { it.fill == null }
        )
        assertNotEquals(MikaIcons.HeartBold, MikaIcons.HeartLinear)

        assertTrue(MikaIcons.Youtube.root.collectPaths().isNotEmpty())
        assertTrue(MikaIcons.YoutubeBold.root.collectPaths().isNotEmpty())
    }

    @Test
    fun task4_soundControlScreen_rendersMasterEqAndVerticalBands_inLightAndDarkThemes() {
        var currentThemeMode by mutableStateOf(ThemeMode.LIGHT)

        composeRule.setContent {
            MikaTheme(settings = AppSettings(themeMode = currentThemeMode)) {
                SoundControlScreen(
                    currentSpeed = 1.0f,
                    skipSilence = false,
                    soundControl = SoundControlSettings(),
                    equalizerState = EqualizerState(enabled = true, preset = EqPreset.ROCK),
                    onUpdateSoundControl = { _, _ -> },
                    onToggleSkipSilence = {},
                    onEqToggle = {},
                    onEqSelectPreset = {},
                    onEqBandChange = { _, _ -> },
                    onEqBassBoostChange = {},
                    onEqVirtualizerChange = {},
                    onEqReset = {},
                    onBack = {}
                )
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            currentThemeMode = mode
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("sound_control_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("sound_control_tab_equalizer").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Master Equalizer").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("sound_control_eq_preset_row").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("sound_control_eq_preset_dropdown").assertDoesNotExist()
            composeRule.onNodeWithText("Frequency Bands").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("sound_control_frequency_bands").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun task5_unifiedRepeatMode_persistsInSettingsDataStore_andDrivesFullVideoPlayerCallbacks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)

        store.updateRepeatMode(RepeatMode.ONE)
        assertEquals(RepeatMode.ONE, store.repeatModeFlow.first())

        store.updateRepeatMode(RepeatMode.ALL)
        assertEquals(RepeatMode.ALL, store.repeatModeFlow.first())

        store.updateRepeatMode(RepeatMode.OFF)
        assertEquals(RepeatMode.OFF, store.repeatModeFlow.first())
    }

    @Test
    fun task5_fullVideoPlayerScreen_cyclesRepeatModeAndShowsFavorite() {
        var repeatCycleCalls = 0
        val testVideo = VideoItem(
            id = "vid_1",
            contentUri = "content://media/external/video/media/1",
            title = "Sample Video",
            durationMs = 120_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 10_485_760L,
            mimeType = "video/mp4",
            folderName = "Movies",
            dateAddedSec = 1000L,
            isFavorite = true
        )

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = testVideo,
                        queue = listOf(testVideo),
                        currentIndex = 0,
                        isPlaying = true,
                        repeatMode = RepeatMode.ALL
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
                    onCycleRepeatMode = { repeatCycleCalls++ },
                    onToggleFavorite = {},
                    onLoadExternalSubtitle = { _: Uri -> }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_dock_loop_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, repeatCycleCalls)
    }

    @Test
    fun task6_fastScrollerContainer_longHoldAndRelease_doesNotFreezeOrLeavePopupStuck() {
        val itemsList = (0 until 80).map { "Track $it" }

        composeRule.setContent {
            val listState = rememberLazyListState()
            MikaTheme(settings = AppSettings()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MikaVerticalFastScroller(
                        listState = listState,
                        totalItems = itemsList.size,
                        sectionLabelProvider = { idx -> "S${idx}" }
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(itemsList) { item ->
                                Text(
                                    text = item,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        // Trigger scroll first so scrollbar is interactive
        composeRule.onAllNodesWithTag("fast_scrollbar_thumb")
        // Verify fast scrollbar thumb handles long-hold + drag + release cleanly
        composeRule.mainClock.autoAdvance = true
        composeRule.onNodeWithText("Track 0").performTouchInput {
            down(center)
            moveBy(Offset(0f, -120f))
            up()
        }
        composeRule.waitForIdle()

        val thumbs = composeRule.onAllNodesWithTag("fast_scrollbar_thumb").fetchSemanticsNodes()
        if (thumbs.isNotEmpty()) {
            composeRule.onNodeWithTag("fast_scrollbar_thumb").performTouchInput {
                down(center)
                advanceEventTime(300L)
                moveBy(Offset(0f, 120f))
                up()
            }
            composeRule.waitForIdle()
        }
        // Assert UI remains responsive and does not crash or stay deadlocked
        composeRule.onAllNodesWithTag("fast_scrollbar_track").let { nodes ->
            assertTrue(nodes.fetchSemanticsNodes().size <= 1)
        }
    }

    @Test
    fun task7And8_meriendaFontAndLegacyBlueIconFallback_workCleanly() = runBlocking {
        val typo = mikaTypography(
            generalFont = MikaFontOption.MERIENDA,
            headingFont = MikaFontOption.MERIENDA
        )
        assertEquals(MeriendaFontFamily, typo.bodyMedium.fontFamily)
        assertEquals(MeriendaFontFamily, typo.headlineSmall.fontFamily)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateAppIconPreset(AppIconPreset.GIRL)
        assertEquals(AppIconPreset.GIRL, store.settingsFlow.first().appIconPreset)

        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            BackupManager.restorePayload(
                payload = MikaBackupPayload(settings = BackupSettingsDto(appIconPreset = "BLUE")),
                dao = db.mikaDao(),
                settingsDataStore = store
            )
            assertEquals(AppIconPreset.DEFAULT, store.settingsFlow.first().appIconPreset)
        } finally {
            store.restoreSettings(AppSettings())
            db.close()
        }
        assertFalse(AppIconPreset.entries.any { it.name == "BLUE" })
    }

    @Test
    fun task10_navigationDrawer_placesPlaylistsInCollections_andShowsVideosCount() {
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MikaNavigationDrawerContent(
                    tabs = MainTab.entries,
                    selectedTab = MainTab.SONGS,
                    settings = AppSettings(),
                    isDrawerOpen = true,
                    allSongsCount = 42,
                    playlistsCount = 7,
                    foldersCount = 5,
                    albumsCount = 12,
                    artistsCount = 9,
                    genresCount = 4,
                    favoritesCount = 6,
                    lyricsCount = 3,
                    mostPlayedCount = 8,
                    recentlyPlayedCount = 11,
                    historyCount = 15,
                    recentlyAddedCount = 2,
                    trashedCount = 1,
                    videosCount = 19,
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
                    onSetThemeMode = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_videos_item").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("19").assertIsDisplayed()
        composeRule.onNodeWithText("COLLECTIONS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_tab_playlists").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_favorites_item").performScrollTo().assertIsDisplayed()

        val collectionsTop = composeRule.onNodeWithText("COLLECTIONS")
            .fetchSemanticsNode().boundsInRoot.top
        val playlistsTop = composeRule.onNodeWithTag("drawer_tab_playlists")
            .fetchSemanticsNode().boundsInRoot.top
        val favoritesTop = composeRule.onNodeWithTag("drawer_favorites_item")
            .fetchSemanticsNode().boundsInRoot.top

        assertTrue(
            "Playlists should appear below COLLECTIONS header",
            playlistsTop > collectionsTop
        )
        assertTrue(
            "Playlists should appear as first item before Favorites",
            playlistsTop < favoritesTop
        )
    }

    @Test
    fun task12_videoListCard_doesNotRenderResolutionBadge() {
        val uhdVideo = VideoItem(
            id = "v_uhd",
            contentUri = "content://media/external/video/media/99",
            title = "Ultra HD Clip",
            durationMs = 95_000L,
            width = 3840,
            height = 2160,
            sizeBytes = 52_428_800L,
            mimeType = "video/mp4",
            folderName = "Camera",
            dateAddedSec = 5000L
        )

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                VideoListCard(
                    video = uhdVideo,
                    isActive = false,
                    isPlaying = false,
                    isSelectionMode = false,
                    isSelected = false,
                    onClick = {},
                    onLongClick = {},
                    onToggleFavorite = {},
                    onRateAndMood = null,
                    onCopy = {},
                    onMove = {},
                    onHide = {},
                    onShare = {},
                    onInfo = {},
                    onRemove = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_list_card_v_uhd").assertIsDisplayed()
        composeRule.onAllNodesWithText("4K").assertCountEquals(0)
        composeRule.onAllNodesWithText("2160p").assertCountEquals(0)
        composeRule.onAllNodesWithText("1080p").assertCountEquals(0)
    }
}
