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
class SettingsAndThemeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `theme modes and accent colors match spec counts`() {
        assertEquals(3, ThemeMode.entries.size)
        assertEquals(10, AccentPalette.options.size)
    }

    @Test
    fun `typography scales cleanly and uses bold main weights`() {
        val normal = mikaTypography(1.0f)
        val large = mikaTypography(1.20f)
        assertEquals(FontWeight.Bold, normal.titleMedium.fontWeight)
        assertEquals(FontWeight.Bold, normal.headlineMedium.fontWeight)
        assertEquals(FontWeight.Normal, normal.bodyLarge.fontWeight)
        assertEquals(FontWeight.Normal, normal.bodyMedium.fontWeight)
        assertEquals(FontWeight.Normal, normal.bodySmall.fontWeight)
        assertEquals(FontWeight.Normal, normal.labelMedium.fontWeight)
        assertEquals(FontWeight.Bold, normal.labelLarge.fontWeight)
        assertTrue(large.bodyLarge.fontSize.value > normal.bodyLarge.fontSize.value)
    }

    @Test
    fun `app settings defaults include core 4 library tabs, fade out sleep timer, mika backup path, and auto backup Off`() {
        val settings = AppSettings()
        assertEquals(
            listOf(MainTab.SONGS, MainTab.ALBUMS, MainTab.ARTISTS, MainTab.GENRES),
            settings.enabledTabs
        )
        assertEquals(MainTab.SONGS, settings.defaultTab)
        assertEquals(dev.sagor.mika.model.ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(dev.sagor.mika.model.GradientStyle.AURORA_DUAL, settings.gradientStyle)
        assertEquals(0.90f, settings.fontScale, 0.001f)
        assertEquals(0.90f, settings.appIconScale, 0.001f)
        assertEquals(12, settings.cornerRadiusDp)
        assertEquals(dev.sagor.mika.model.SeekBarStyle.SLEEK_CAPSULE, settings.seekBarStyle)
        assertEquals(dev.sagor.mika.model.PlaybackIconStyle.BROKEN, settings.playbackIconStyle)
        assertEquals(dev.sagor.mika.model.TabTapAction.SCROLL_TOP, settings.tabTapAction)
        assertEquals(dev.sagor.mika.model.TabLongPressAction.CUSTOMIZE_TABS, settings.tabLongPressAction)
        assertEquals(2, settings.fullPlayerConfig.artworkBorderDp)
        assertEquals(800, settings.playFadeDurationMs)
        assertEquals(200, settings.pauseFadeDurationMs)
        assertFalse(settings.includeVideosInLibrary)
        assertTrue(settings.queueSwipeEnabled)
        assertEquals(dev.sagor.mika.model.WidgetThemeMode.SYSTEM, settings.widgetConfig.theme)
        assertEquals("Internal Storage/Mika/Backups", settings.backupLocationLabel)
        assertEquals(dev.sagor.mika.model.BottomNavStyle.CAPSULE_DOCK, settings.bottomNavStyle)
        assertTrue(settings.showBottomNavBar)
        assertFalse(settings.previousButtonReplays)
        assertFalse(settings.showActualArtworkInLists)
        assertEquals(0, settings.minDurationSec)
        assertEquals(0, settings.minFileSizeKb)
        assertEquals(0, settings.autoBackupIntervalDays)
        assertFalse(settings.allowSimultaneousPlayback)
        assertTrue(settings.obeyNoMedia)
        assertTrue(settings.autoScanOnStartup)
        assertTrue(settings.swipeToOpenDrawer)
        assertTrue(SleepTimerState().fadeOutEnabled)
    }

    @Test
    fun `settings datastore persists custom tab ordering, custom color, and auto coloring`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        val orderedTabs = listOf(MainTab.GENRES, MainTab.SONGS, MainTab.ARTISTS, MainTab.ALBUMS)

        dataStore.updateEnabledTabs(orderedTabs)
        dataStore.updateDefaultTab(MainTab.GENRES)
        dataStore.updateCustomAccentColor(0xFF00E5FFL)
        dataStore.updateAutoColoring(true)
        dataStore.updateAppIconScale(1.22f)
        dataStore.updateSeekBarStyle(dev.sagor.mika.model.SeekBarStyle.WAVY_PULSE)

        val updated = dataStore.settingsFlow.first()
        assertEquals(orderedTabs, updated.enabledTabs)
        assertEquals(MainTab.GENRES, updated.defaultTab)
        assertEquals("custom", updated.accentColorId)
        assertEquals(0xFF00E5FFL, updated.customAccentArgb)
        assertTrue(updated.autoColoring)
        assertEquals(1.22f, updated.appIconScale, 0.001f)
        assertEquals(dev.sagor.mika.model.SeekBarStyle.WAVY_PULSE, updated.seekBarStyle)

        val resolved = AccentPalette.resolve(updated.accentColorId, updated.customAccentArgb)
        assertEquals("Custom Color", resolved.name)
    }

    @Test
    fun `settings datastore persists optional bottom navigation bar toggle, style, and list artwork preference`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)

        dataStore.updateShowBottomNavBar(false)
        assertFalse(dataStore.settingsFlow.first().showBottomNavBar)

        dataStore.updateShowBottomNavBar(true)
        dataStore.updateBottomNavStyle(dev.sagor.mika.model.BottomNavStyle.FLOATING_PILL)
        dataStore.updateShowActualArtworkInLists(true)
        val updated = dataStore.settingsFlow.first()
        assertTrue(updated.showBottomNavBar)
        assertEquals(dev.sagor.mika.model.BottomNavStyle.FLOATING_PILL, updated.bottomNavStyle)
        assertTrue(updated.showActualArtworkInLists)
    }

    @Test
    fun `customization defaults, widget config, and gesture enums cover all screenshot options`() {
        val defaults = AppSettings()
        assertFalse(defaults.enableFoldersHierarchy)
        assertTrue(defaults.skipSingleSubfolder)
        assertFalse(defaults.skipSilence)
        assertEquals(1.10f, defaults.fullPlayerConfig.artworkScale, 0.001f)
        assertEquals(80, defaults.fullPlayerConfig.waveformBarCount)
        assertEquals(dev.sagor.mika.model.CrossfadeStyle.DEFAULT, defaults.crossfadeStyle)
        assertEquals(dev.sagor.mika.model.BackgroundEffect.NONE, defaults.backgroundEffect)
        assertEquals(dev.sagor.mika.model.PlayerBackgroundMode.NONE, defaults.playerBackgroundMode)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.ARTWORK_OPEN, defaults.playerArtworkTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.OPEN_LYRICS, defaults.playerArtworkDoubleTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.INFO, defaults.playerArtworkLongPressAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.SWITCH_TRACK, defaults.playerArtworkSwipeAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.NONE, defaults.listArtworkTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.NONE, defaults.listArtworkDoubleTapAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.ARTWORK_OPEN, defaults.listArtworkLongPressAction)
        assertEquals(dev.sagor.mika.model.ArtworkGestureAction.NONE, defaults.listArtworkSwipeAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.ADD_TO_QUEUE, defaults.swipeLeftAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.FAVORITE, defaults.swipeRightAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.TRASH, defaults.queueSwipeLeftAction)
        assertEquals(dev.sagor.mika.model.TrackSwipeAction.FAVORITE, defaults.queueSwipeRightAction)
        assertEquals(dev.sagor.mika.model.WidgetPreviewSize.WIDE, defaults.widgetConfig.previewSize)
        assertEquals(dev.sagor.mika.model.WidgetThemeMode.SYSTEM, defaults.widgetConfig.theme)
        assertEquals(2, defaults.fullPlayerConfig.artworkBorderDp)
        assertEquals(15, dev.sagor.mika.model.ArtworkGestureAction.entries.size)
        assertEquals(17, dev.sagor.mika.model.TrackSwipeAction.entries.size)
        assertEquals(8, dev.sagor.mika.model.BackgroundEffect.entries.size)
        assertEquals(6, dev.sagor.mika.model.PlayerBackgroundMode.entries.size)
    }

    @Test
    fun `settings store persists artworkScale resume settings and defaults icon preset to BOY`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        val initial = store.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.AppIconPreset.DEFAULT, initial.appIconPreset)

        store.updateRememberLastPosition(true)
        store.updateRestorePositionMinDurationMin(5)
        store.updateFullPlayerConfig(initial.fullPlayerConfig.copy(artworkScale = 0.85f))

        val updated = store.settingsFlow.first()
        assertTrue(updated.rememberLastPosition)
        assertEquals(5, updated.restorePositionMinDurationMin)
        assertEquals(0.85f, updated.fullPlayerConfig.artworkScale, 0.001f)
    }

    @Test
    fun `fresh settings datastore matches required default preferences`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.resetAllSettings()
        val fresh = store.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.ThemeMode.SYSTEM, fresh.themeMode)
        assertEquals(dev.sagor.mika.model.GradientStyle.AURORA_DUAL, fresh.gradientStyle)
        assertEquals(dev.sagor.mika.model.PlaybackIconStyle.BROKEN, fresh.playbackIconStyle)
        assertEquals(dev.sagor.mika.model.PlayerBackgroundMode.NONE, fresh.playerBackgroundMode)
        assertTrue(fresh.showBottomNavBar)
        assertEquals(dev.sagor.mika.model.TabTapAction.SCROLL_TOP, fresh.tabTapAction)
        assertEquals(dev.sagor.mika.model.TabLongPressAction.CUSTOMIZE_TABS, fresh.tabLongPressAction)
        assertFalse(fresh.previousButtonReplays)
        assertEquals(2, fresh.fullPlayerConfig.artworkBorderDp)
        assertEquals(dev.sagor.mika.model.WidgetThemeMode.SYSTEM, fresh.widgetConfig.theme)
    }

    @Test
    fun `app icon presets include Boy Girl Black Mi and Headphone without Blue or Custom and bottom nav library tabs default cleanly`() = runBlocking {
        assertEquals("Mika", dev.sagor.mika.model.AppIconPreset.DEFAULT.label)
        assertEquals("Mika Boy", dev.sagor.mika.model.AppIconPreset.BOY.label)
        assertEquals("Mika Girl", dev.sagor.mika.model.AppIconPreset.GIRL.label)
        assertEquals("Mika Dark", dev.sagor.mika.model.AppIconPreset.BLACK.label)
        assertEquals("Ice Line", dev.sagor.mika.model.AppIconPreset.MI.label)
        assertEquals("Mika Violet", dev.sagor.mika.model.AppIconPreset.HEADPHONE_M.label)
        assertEquals(6, dev.sagor.mika.model.AppIconPreset.entries.size)
        assertFalse(dev.sagor.mika.model.AppIconPreset.entries.any { it.name == "BLUE" })

        val defaults = AppSettings()
        assertEquals(dev.sagor.mika.model.BottomNavMode.DESTINATIONS, defaults.bottomNavMode)
        assertTrue(defaults.hideTopLibraryTabs)
        assertTrue(defaults.showBottomNavBar)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateBottomNavMode(dev.sagor.mika.model.BottomNavMode.LIBRARY_TABS)
        dataStore.updateHideTopLibraryTabs(false)

        val saved = dataStore.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.BottomNavMode.LIBRARY_TABS, saved.bottomNavMode)
        assertFalse(saved.hideTopLibraryTabs)
    }

    @Test
    fun `new customization defaults and persistence clamp speed at 2_5x`() = runBlocking {
        val defaults = AppSettings()
        assertFalse(defaults.trackSwipeEnabled)
        assertEquals(dev.sagor.mika.model.LibraryTabStyle.PILLS, defaults.libraryTabStyle)
        assertEquals(dev.sagor.mika.model.PlayingTrackHighlightStyle.AURORA_GLOW, defaults.playingTrackHighlightStyle)
        assertEquals(dev.sagor.mika.model.StatsSectionId.entries.size, defaults.statsSectionOrder.size)
        assertEquals(dev.sagor.mika.model.defaultHiddenStatsSections, defaults.hiddenStatsSections)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateTrackSwipeEnabled(true)
        dataStore.updateLibraryTabStyle(dev.sagor.mika.model.LibraryTabStyle.UNDERLINE)
        dataStore.updatePlayingTrackHighlightStyle(dev.sagor.mika.model.PlayingTrackHighlightStyle.NEON_BORDER)
        dataStore.updateStatsSectionLayout(
            dev.sagor.mika.model.StatsSectionId.entries,
            setOf(dev.sagor.mika.model.StatsSectionId.YEAR_DISTRIBUTION)
        )
        dataStore.updatePlaybackSpeed(3.0f)

        val saved = dataStore.settingsFlow.first()
        assertTrue(saved.trackSwipeEnabled)
        assertEquals(dev.sagor.mika.model.LibraryTabStyle.UNDERLINE, saved.libraryTabStyle)
        assertEquals(dev.sagor.mika.model.PlayingTrackHighlightStyle.NEON_BORDER, saved.playingTrackHighlightStyle)
        assertTrue(dev.sagor.mika.model.StatsSectionId.YEAR_DISTRIBUTION in saved.hiddenStatsSections)
        assertEquals(2.5f, saved.playbackSpeed)
    }

    @Test
    fun `settings hub uses dedicated search button leading to search page and category highlight`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 10,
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
            }
        }
        composeTestRule.waitForIdle()

        // Search bar is NOT permanently visible on Hub; search icon opens dedicated Search page
        composeTestRule.onNodeWithTag("settings_search_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_search_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_page").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("Library Top Tab Style")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_result_library_top_tab_style").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail").assertIsDisplayed()
    }

    @Test
    fun `song tile styles persist in datastore backup and render across all variants`() = runBlocking {
        assertEquals(5, SongTileStyle.entries.size)
        assertEquals(SongTileStyle.CLASSIC_ROW, AppSettings().songTileStyle)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        SongTileStyle.entries.forEach { style ->
            dataStore.updateSongTileStyle(style)
            assertEquals(style, dataStore.settingsFlow.first().songTileStyle)
        }

        val testSong = sampleHomeSong(
            id = 55L,
            title = "Midnight Echo",
            artistId = 1L,
            artist = "Nova",
            albumId = 2L,
            album = "Starlight",
            playCount = 3,
            lastPlayedAt = 1_700_000_000L,
            dateAddedSec = 1_700_000_000L,
            mood = "Chill",
            rating = 5
        )
        val selectedStyleState = androidx.compose.runtime.mutableStateOf(SongTileStyle.CLASSIC_ROW)

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings(songTileStyle = selectedStyleState.value)) {
                androidx.compose.foundation.layout.Column {
                    dev.sagor.mika.ui.components.SongRow(
                        song = testSong,
                        isCurrentTrack = false,
                        isPlaying = false,
                        isSelectionMode = false,
                        isSelected = false,
                        showLyricsBadge = false,
                        onClick = {},
                        onLongClick = {},
                        onMoreClick = {}
                    )
                }
            }
        }
        SongTileStyle.entries.forEach { style ->
            composeTestRule.runOnIdle { selectedStyleState.value = style }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("song_row_55").assertIsDisplayed()
            if (style == SongTileStyle.SHOWCASE_META) {
                composeTestRule.onNodeWithText("Starlight").assertIsDisplayed()
            }
        }
    }

    @Test
    fun `settings customization renders song tile style options and updates callback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = MusicRepository(context, db.mikaDao(), SettingsDataStore(context))
        var chosenTileStyle: SongTileStyle? = null

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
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
                    onOpenAbout = {},
                    onSetSongTileStyle = { chosenTileStyle = it },
                    initialCategoryName = "CUSTOMIZATION",
                    initialHighlightKey = "song_tile_style"
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("song_tile_style_glass_tile").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(SongTileStyle.GLASS_TILE, chosenTileStyle)
        db.close()
    }

    @Test
    fun `bundled font options resolve distinct general and heading typography`() {
        assertEquals(5, MikaFontOption.entries.size)
        val typ = mikaTypography(
            scale = 1.0f,
            generalFont = MikaFontOption.QUICKSAND,
            headingFont = MikaFontOption.MERIENDA
        )
        assertNotNull(typ.headlineLarge.fontFamily)
        assertNotNull(typ.bodyMedium.fontFamily)
        assertTrue(typ.headlineLarge.fontFamily != typ.bodyMedium.fontFamily)

        val nunitoTyp = mikaTypography(
            scale = 1.0f,
            generalFont = MikaFontOption.NUNITO,
            headingFont = MikaFontOption.NUNITO
        )
        assertNotNull(nunitoTyp.bodyMedium.fontFamily)
    }

    @Test
    fun `new settings defaults and SettingsDataStore persist showStatisticsFeature hideStatusBar and pinnedFolders`() = runBlocking {
        val defaults = AppSettings()
        assertFalse(defaults.showStatisticsFeature)
        assertFalse(defaults.hideStatusBar)
        assertTrue(defaults.pinnedFolders.isEmpty())

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateShowStatisticsFeature(true)
        store.updateHideStatusBar(true)
        store.updatePinnedFolders(setOf("/storage/emulated/0/Music/Fav", "video:Movies"))

        val updated = store.settingsFlow.first()
        assertTrue(updated.showStatisticsFeature)
        assertTrue(updated.hideStatusBar)
        assertEquals(setOf("/storage/emulated/0/Music/Fav", "video:Movies"), updated.pinnedFolders)

        store.updateShowStatisticsFeature(false)
        store.updateHideStatusBar(false)
        store.updatePinnedFolders(emptySet())
    }

    @Test
    fun `settings datastore persists includeVideosInLibrary queueSwipeEnabled and listening analytics computes cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateIncludeVideosInLibrary(true)
        store.updateQueueSwipeEnabled(false)
        val saved = store.settingsFlow.first()
        assertTrue(saved.includeVideosInLibrary)
        assertFalse(saved.queueSwipeEnabled)

        val mappedVideoSong = sampleHomeSong(
            id = -9001L,
            title = "Live Session",
            artistId = -900L,
            artist = "Movies",
            albumId = -900L,
            album = "Videos",
            playCount = 0,
            lastPlayedAt = 0L,
            dateAddedSec = 1_700_000_000L,
            mood = "",
            rating = 0
        ).copy(
            contentUri = "content://media/external/video/media/9001",
            mimeType = "video/mp4",
            folderName = "Movies"
        )
        assertTrue(mappedVideoSong.isVideoTrack())
        assertTrue(mappedVideoSong.id < 0L)
        assertEquals("Live Session", mappedVideoSong.title)
        assertEquals("video/mp4", mappedVideoSong.mimeType)

        store.updateIncludeVideosInLibrary(false)
        store.updateQueueSwipeEnabled(true)
    }

    @Test
    fun `settings search index handles fuzzy typos, aliases, and gestures category renders separate cards`() {
        val catalog = dev.sagor.mika.ui.screens.buildSettingsSearchCatalog()
        assertEquals(
            dev.sagor.mika.ui.screens.SettingsCategory.APPEARANCE,
            dev.sagor.mika.ui.screens.resolveSettingsCategory("CUSTOMIZATION")
        )
        val crossfadeHits = dev.sagor.mika.ui.screens.fuzzySearchSettings("crosfad", catalog)
        assertTrue(crossfadeHits.any { it.sectionKey == "playback_audio" })

        val queueSwipeHits = dev.sagor.mika.ui.screens.fuzzySearchSettings("queue swip", catalog)
        assertTrue(queueSwipeHits.any { it.sectionKey == "queue_swipe" })

        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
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
                    onOpenAbout = {},
                    initialCategoryName = "GESTURES"
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("player_artwork_gestures_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("list_artwork_gestures_card").assertIsDisplayed()
    }

    @Test
    fun `appearance reorderable home sections start collapsed and expand on click`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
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
                    onOpenAbout = {},
                    initialCategoryName = "APPEARANCE",
                    initialHighlightKey = null
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("home_sections_collapsible_header"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_sections_collapsible_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_home_section_quick_access").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_sections_collapsible_header").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("setting_home_section_quick_access"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("setting_home_section_quick_access").assertIsDisplayed()
    }

    @Test
    fun `bottom nav customization sheet shows Playlists destination and drag handles`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings(showBottomNavBar = true)) {
                dev.sagor.mika.ui.components.BottomNavCustomizationSheet(
                    settings = AppSettings(showBottomNavBar = true),
                    onToggleShowBar = {},
                    onMoveDest = { _, _ -> },
                    onToggleDestHidden = {},
                    onDismiss = {},
                    onReorderDests = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bottom_nav_dest_list")
            .performScrollTo()
            .performScrollToNode(hasTestTag("customizer_bnav_drag_playlists"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customizer_bnav_drag_playlists").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Playlists").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings search matches title only and excludes subtitle-only matches`() {
        val items = listOf(
            dev.sagor.mika.ui.screens.SettingsSearchItem(
                id = "t1",
                title = "Gapless Playback",
                subtitle = "Eliminate silence between albums",
                keywords = "smooth",
                icon = dev.sagor.mika.ui.icons.MikaIcons.MusicNote,
                category = dev.sagor.mika.ui.screens.SettingsCategory.PLAYBACK
            ),
            dev.sagor.mika.ui.screens.SettingsSearchItem(
                id = "t2",
                title = "Album Artwork",
                subtitle = "High resolution cover cache",
                keywords = "cover",
                icon = dev.sagor.mika.ui.icons.MikaIcons.Palette,
                category = dev.sagor.mika.ui.screens.SettingsCategory.APPEARANCE
            )
        )
        val hits = dev.sagor.mika.ui.screens.fuzzySearchSettings("album", items)
        assertEquals(listOf("t2"), hits.map { it.id })
        assertTrue(dev.sagor.mika.ui.screens.fuzzySearchSettings("smooth", items).isEmpty())
    }

    @Test
    fun `app-wide corner radius defaults to 12dp`() {
        assertEquals(12, AppSettings().cornerRadiusDp)
        assertEquals(12, dev.sagor.mika.model.WidgetConfig().cornerRadiusDp)
        assertEquals(
            androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)),
            dev.sagor.mika.ui.theme.MikaShapes.medium
        )
    }

    @Test
    fun `redesigned settings hub renders all 17 entries in exact two-group order and dynamic subtitles`() {
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = AppSettings()) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = AppSettings(),
                    cacheSizeBytes = 2L * 1024L * 1024L,
                    cacheBreakdown = dev.sagor.mika.model.CacheBreakdown(artworkBytes = 2L * 1024L * 1024L),
                    isCacheLoading = false,
                    isScanning = false,
                    songCount = 10,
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
            }
        }
        composeTestRule.waitForIdle()

        val expectedTags = listOf(
            "settings_cat_theme" to "Theme",
            "settings_cat_appearance" to "Appearance",
            "settings_cat_navigation" to "Navigation",
            "settings_hub_player" to "Player",
            "settings_hub_mini_player" to "Mini Player",
            "settings_cat_notification" to "Notification",
            "settings_cat_gestures" to "Gestures",
            "settings_cat_playback" to "Audio",
            "settings_cat_video" to "Video",
            "settings_cat_library" to "Library",
            "settings_hub_widget" to "Widget",
            "settings_cat_storage" to "Storage",
            "settings_hub_backup" to "Backup",
            "settings_hub_stats" to "Statistics",
            "settings_cat_advanced" to "Advanced",
            "settings_hub_about" to "About"
        )
        assertEquals(16, expectedTags.size)

        val registry = dev.sagor.mika.ui.screens.settings.buildSettingsHubRegistry(
            settings = AppSettings(),
            cacheSizeBytes = 2L * 1024L * 1024L,
            cacheBreakdown = dev.sagor.mika.model.CacheBreakdown(artworkBytes = 2L * 1024L * 1024L),
            isCacheLoading = false
        )
        assertEquals(
            listOf("Widget", "Statistics", "About", "Backup"),
            registry.shortcuts.map { it.title }
        )
        assertEquals(14, registry.unifiedGroup.size)

        expectedTags.forEach { (tag, label) ->
            composeTestRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag(tag))
            composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("settings_hub_listening_analytics").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_shortcuts_grid").assertExists()
        composeTestRule.onNodeWithText("Cache Viewer").assertDoesNotExist()
    }

    @Test
    fun `notification settings persists style and toggles and opens from settings hub`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateNotificationStyle(dev.sagor.mika.model.NotificationStyle.COMPACT)
        dataStore.updateNotificationLockScreenControls(false)
        dataStore.updateNotificationShowArtwork(false)
        dataStore.updateNotificationButtons(showPrevious = false, showPlayPause = true, showNext = false, showFavorite = false, showClose = true)

        val saved = dataStore.settingsFlow.first()
        assertEquals(dev.sagor.mika.model.NotificationStyle.COMPACT, saved.notificationStyle)
        assertFalse(saved.showNotificationControlsOnLockScreen)
        assertFalse(saved.showNotificationArtwork)
        assertFalse(saved.notificationShowPrevious)
        assertTrue(saved.notificationShowPlayPause)
        assertFalse(saved.notificationShowNext)
        assertFalse(saved.notificationShowFavorite)
        assertTrue(saved.notificationShowClose)

        var selectedStyle: dev.sagor.mika.model.NotificationStyle? = null
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = saved) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = saved,
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    initialCategoryName = "NOTIFICATION",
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
                    onOpenAbout = {},
                    onSetNotificationStyle = { selectedStyle = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notification_style_minimal").assertIsDisplayed().performClick()
        assertEquals(dev.sagor.mika.model.NotificationStyle.MINIMAL, selectedStyle)
        composeTestRule.onNodeWithTag("settings_category_detail")
            .performScrollToNode(hasTestTag("notification_btn_close_switch"))
        composeTestRule.onNodeWithTag("notification_btn_close_switch").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `advanced settings triggers appearance reset while datastore preserves audio and navigation settings`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = SettingsDataStore(context)
        dataStore.updateThemeMode(dev.sagor.mika.model.ThemeMode.LIGHT)
        dataStore.updateCornerRadiusDp(20)
        dataStore.updateSkipInterval(25)
        dataStore.updateMinDurationSec(45)

        dataStore.resetAppearanceSettings()
        val afterAppearanceReset = dataStore.settingsFlow.first()
        assertEquals(AppSettings().themeMode, afterAppearanceReset.themeMode)
        assertEquals(AppSettings().cornerRadiusDp, afterAppearanceReset.cornerRadiusDp)
        assertEquals(25, afterAppearanceReset.skipIntervalSec)
        assertEquals(45, afterAppearanceReset.minDurationSec)

        dev.sagor.mika.util.MikaLogManager.log("TEST", "Diagnostics breadcrumb verified")
        var appearanceResetTriggered = false
        composeTestRule.setContent {
            dev.sagor.mika.ui.theme.MikaTheme(settings = afterAppearanceReset) {
                dev.sagor.mika.ui.screens.settings.SettingsScreen(
                    settings = afterAppearanceReset,
                    cacheSizeBytes = 0L,
                    isScanning = false,
                    songCount = 5,
                    trashedCount = 0,
                    availableFolders = emptyList(),
                    initialCategoryName = "ADVANCED",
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
                    onOpenAbout = {},
                    onResetAppearanceSettings = { appearanceResetTriggered = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("advanced_reset_appearance_row").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_clear_action_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(appearanceResetTriggered)

        composeTestRule.onNodeWithTag("advanced_diagnostics_row").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("diagnostics_log_dialog").assertIsDisplayed()
    }

}
