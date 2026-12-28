package dev.sagor.mika.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricsCustomizationConfig
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.LibraryFabAction
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.NotificationActionButton
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.SettingsCategory
import dev.sagor.mika.ui.screens.buildSettingsSearchCatalog
import dev.sagor.mika.ui.screens.fuzzySearchSettings
import dev.sagor.mika.ui.screens.resolveSettingsCategory
import dev.sagor.mika.ui.screens.settings.components.ConfirmClearAction
import dev.sagor.mika.ui.screens.settings.components.SettingsConfirmActionDialog
import dev.sagor.mika.ui.screens.settings.components.SettingsGroupCard
import dev.sagor.mika.ui.screens.settings.components.SettingsHubRow
import dev.sagor.mika.ui.screens.settings.components.SettingsInsetDivider
import dev.sagor.mika.ui.screens.settings.sections.settingsAdvancedCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsAppearanceCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsAudioCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsGesturesCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsLibraryCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsLyricsCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsNavigationCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsNotificationCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsStorageCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsThemeCategoryItems
import dev.sagor.mika.ui.screens.settings.sections.settingsVideoCategoryItems
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.theme.MikaMotion
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    cacheSizeBytes: Long,
    cacheBreakdown: CacheBreakdown = CacheBreakdown(),
    isCacheLoading: Boolean = false,
    onRefreshCacheBreakdown: () -> Unit = {},
    isScanning: Boolean,
    songCount: Int,
    trashedCount: Int,
    availableFolders: List<MediaScanner.DeviceFolderSummary>,
    duplicateGroups: List<MusicRepository.DuplicateTrackGroup> = emptyList(),
    isScanningDuplicates: Boolean = false,
    onBack: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentColor: (String) -> Unit,
    onSetCustomAccentColor: (Long) -> Unit,
    onSetAutoColoring: (Boolean) -> Unit,
    onSetApplyColorOnApp: (Boolean) -> Unit = {},
    onSetApplyColorOnPlayer: (Boolean) -> Unit = {},
    onSetFontScale: (Float) -> Unit,
    onSetGeneralFont: (MikaFontOption) -> Unit = {},
    onSetHeadingFont: (MikaFontOption) -> Unit = {},
    onSetCornerRadiusDp: (Int) -> Unit = {},
    onSetGradientStyle: (GradientStyle) -> Unit,
    onSetGradientTargets: (Boolean, Boolean, Boolean) -> Unit,
    onToggleTabEnabled: (MainTab) -> Unit,
    onMoveTab: (MainTab, Int) -> Unit,
    onReorderEnabledTabs: (List<MainTab>) -> Unit = {},
    onSetDefaultTab: (MainTab) -> Unit,
    onSetTabActions: (TabTapAction?, TabLongPressAction?) -> Unit = { _, _ -> },
    onRefreshFolders: () -> Unit,
    onToggleExcludedFolder: (String) -> Unit,
    onClearExcludedFolders: () -> Unit,
    onSetMinDurationSec: (Int) -> Unit,
    onSetMinFileSizeKb: (Int) -> Unit,
    onRescanLibrary: () -> Unit,
    onSetShowLyricsBadges: (Boolean) -> Unit,
    onSetObeyNoMedia: (Boolean) -> Unit = {},
    onSetAutoScanOnStartup: (Boolean) -> Unit = {},
    onUpdateExtensionBlacklist: (Set<String>) -> Unit = {},
    onSetExtensionBlacklistEnabled: (Boolean) -> Unit = {},
    onSetGroupArtworkByAlbum: (Boolean) -> Unit = {},
    onScanDuplicates: () -> Unit = {},
    onDeleteDuplicateSong: (Song, Boolean) -> Unit = { _, _ -> },
    onSetGapless: (Boolean) -> Unit,
    onSetCrossfade: (Int) -> Unit,
    onSetSkipInterval: (Int) -> Unit,
    onSetRememberLastPosition: (Boolean) -> Unit,
    onSetAllowSimultaneousPlayback: (Boolean) -> Unit,
    onSetShowBottomNavBar: (Boolean) -> Unit = {},
    onSetBottomNavMode: (BottomNavMode) -> Unit = {},
    onSetHideTopLibraryTabs: (Boolean) -> Unit = {},
    onSetBottomNavStyle: (BottomNavStyle) -> Unit = {},
    onSetNavBarPosition: (dev.sagor.mika.model.NavBarPosition) -> Unit = {},
    onClearArtworkCache: () -> Unit,
    onClearVideoThumbCache: () -> Unit = {},
    onClearWaveformCache: () -> Unit = {},
    onClearLyricsCache: () -> Unit = {},
    onClearMetadataCache: () -> Unit = {},
    onClearCoilDiskCache: () -> Unit = {},
    onClearAllAppCaches: () -> Unit = {},
    onClearPlaybackHistory: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenWidgetSettings: () -> Unit = {},
    onOpenPlayerBackground: () -> Unit = {},
    onOpenMiniPlayerSettings: () -> Unit = {},
    onOpenPlayerSettings: () -> Unit = {},
    onSetPickColorsFromWallpaper: (Boolean) -> Unit = {},
    onSetForceMiniPlayerTrackColors: (Boolean) -> Unit = {},
    onSetUsePitchBlack: (Boolean) -> Unit = {},
    onSetCustomDarkAccentColor: (Long) -> Unit = {},
    onSetSkipSilence: (Boolean) -> Unit = {},
    onSetCrossfadeEnabled: (Boolean) -> Unit = {},
    onSetCrossfadeDurationMs: (Int) -> Unit = {},
    onSetCrossfadeTriggerLastSec: (Int) -> Unit = {},
    onSetCrossfadeStyle: (CrossfadeStyle) -> Unit = {},
    onSetPlayPauseFadeEnabled: (Boolean) -> Unit = {},
    onSetPlayFadeDurationMs: (Int) -> Unit = {},
    onSetPauseFadeDurationMs: (Int) -> Unit = {},
    onSetJumpToFirstAfterQueue: (Boolean) -> Unit = {},
    onSetPreviousButtonReplays: (Boolean) -> Unit = {},
    onSetRestorePositionMinDurationMin: (Int) -> Unit = {},
    onSetVisualEffects: (Boolean?, Boolean?, Boolean?, BackgroundEffect?) -> Unit = { _, _, _, _ -> },
    onSetArtworkGestures: (Boolean?, ArtworkGestureAction?, ArtworkGestureAction?) -> Unit = { _, _, _ -> },
    onResetArtworkGestures: () -> Unit = {},
    onSetPlayerArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit = { _, _, _, _ -> },
    onResetPlayerArtworkGestures: () -> Unit = {},
    onSetListArtworkGestures: (
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?,
        ArtworkGestureAction?
    ) -> Unit = { _, _, _, _ -> },
    onResetListArtworkGestures: () -> Unit = {},
    onMoveBottomNavDest: (BottomNavDest, Int) -> Unit = { _, _ -> },
    onReorderBottomNavDest: (List<BottomNavDest>) -> Unit = {},
    onToggleBottomNavDestHidden: (BottomNavDest) -> Unit = {},
    onSetAutoScan: (Boolean?, Boolean?) -> Unit = { _, _ -> },
    onSetAppIconScale: (Float) -> Unit = {},
    onSetAppIconPreset: (AppIconPreset) -> Unit = {},
    onSetPlaybackIconStyle: (PlaybackIconStyle) -> Unit = {},
    onSetShowActualArtworkInLists: (Boolean) -> Unit = {},
    onSetShowActualArtworkRatio: (Boolean) -> Unit = {},
    onSetShowLikeButtonInList: (Boolean) -> Unit = {},
    onSetTrackSwipeEnabled: (Boolean) -> Unit = {},
    onSetTrackSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit = { _, _ -> },
    onSetSwipeToOpenDrawer: (Boolean) -> Unit = {},
    onSetLibraryTabStyle: (LibraryTabStyle) -> Unit = {},
    onSetPlayingTrackHighlightStyle: (PlayingTrackHighlightStyle) -> Unit = {},
    onSetSongTileStyle: (SongTileStyle) -> Unit = {},
    onToggleStatsSectionHidden: (StatsSectionId) -> Unit = {},
    onMoveStatsSection: (StatsSectionId, Int) -> Unit = { _, _ -> },
    onReorderStatsSections: (List<StatsSectionId>) -> Unit = {},
    onResetStatsSectionLayout: () -> Unit = {},
    onSetShowHomeGreeting: (Boolean) -> Unit = {},
    onToggleHomeSectionHidden: (HomeSectionId) -> Unit = {},
    onMoveHomeSection: (HomeSectionId, Int) -> Unit = { _, _ -> },
    onReorderHomeSections: (List<HomeSectionId>) -> Unit = {},
    onResetHomeSectionLayout: () -> Unit = {},
    onSetFoldersHierarchy: (Boolean, Boolean) -> Unit = { _, _ -> },
    onSetShowStatisticsFeature: (Boolean) -> Unit = {},
    onSetPartyModeEnabled: (Boolean) -> Unit = {},
    onSetPartyModeEdgeColorsSwitching: (Boolean) -> Unit = {},
    onSetPartyModePulseEnabled: (Boolean) -> Unit = {},
    onSetPartyModeColorPreset: (dev.sagor.mika.model.PartyModeColorPreset) -> Unit = {},
    onSetPartyModeThicknessDp: (Float) -> Unit = {},
    onSetPartyModeRotationEnabled: (Boolean) -> Unit = {},
    onSetPartyModeRotationSpeed: (Float) -> Unit = {},
    onSetFloatingMiniPlayerEnabled: (Boolean) -> Unit = {},
    onSetResumeUiEnabled: (Boolean) -> Unit = {},
    onSetIncludeVideosInLibrary: (Boolean) -> Unit = {},
    onSetQueueSwipeEnabled: (Boolean) -> Unit = {},
    onSetQueueSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit = { _, _ -> },
    onSetHideStatusBar: (Boolean) -> Unit = {},
    onResetAppearanceSettings: () -> Unit = {},
    onResetAllSettings: () -> Unit = {},
    onClearAllAppData: () -> Unit = {},
    videoCount: Int = 0,
    onRescanVideos: () -> Unit = {},
    onSetVideoGridView: (Boolean) -> Unit = {},
    onSetRememberVideoPosition: (Boolean) -> Unit = {},
    onSetAutoRotateVideo: (Boolean) -> Unit = {},
    onSetDefaultVideoSpeed: (Float) -> Unit = {},
    onSetVideoSeekStepSec: (Int) -> Unit = {},
    onSetAutoPlayOnNextPrevious: (Boolean) -> Unit = {},
    onSetAutoPlayNextVideo: (Boolean) -> Unit = {},
    onSetVideoDoubleTapToSeek: (Boolean) -> Unit = {},
    onSetVideoLongPress2xSpeed: (Boolean) -> Unit = {},
    onSetVideoDoubleTapToPause: (Boolean) -> Unit = {},
    onSetVideoHorizontalSwipeSeek: (Boolean) -> Unit = {},
    onSetVideoRightSwipeVolume: (Boolean) -> Unit = {},
    onSetVideoLeftSwipeBrightness: (Boolean) -> Unit = {},
    onSetEnablePipOnMinimize: (Boolean) -> Unit = {},
    onSetVideoOrientationMode: (VideoOrientationMode) -> Unit = {},
    onSetKillPlayerOnDismiss: (KillPlayerOnDismissMode) -> Unit = {},
    onSetOnNotificationTap: (NotificationTapAction) -> Unit = {},
    onSetDismissibleMiniplayer: (Boolean) -> Unit = {},
    onSetAutoKillIdleMinutes: (Int) -> Unit = {},
    onSetNotificationStyle: (NotificationStyle) -> Unit = {},
    onSetNotificationLockScreenControls: (Boolean) -> Unit = {},
    onSetNotificationShowArtwork: (Boolean) -> Unit = {},
    onSetNotificationButtons: (Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit = { _, _, _, _, _ -> },
    onSetNotificationCustomButtons: (List<NotificationActionButton>) -> Unit = {},
    onSetLibraryFabAction: (LibraryFabAction) -> Unit = {},
    onTogglePipContentMode: (PipContentMode) -> Unit = {},
    isDrawerOpen: Boolean = false,
    initialCategoryName: String? = null,
    initialHighlightKey: String? = null,
    onOpenCategory: ((String, String?) -> Unit)? = null,
    hiddenCount: Int = 0,
    onOpenHiddenSongs: () -> Unit = {},
    onSetAutoPurgeTrash30Days: (Boolean) -> Unit = {},
    onSetSubpageHeaderStyles: (SubpageHeaderStyle?, SubpageHeaderStyle?, SubpageHeaderStyle?, SubpageHeaderStyle?) -> Unit = { _, _, _, _ -> },
    onSetForceSquaredTrackThumbnail: (Boolean) -> Unit = {},
    onSetTrackThumbnailSizeDp: (Int) -> Unit = {},
    onSetTrackTileHeightDp: (Int) -> Unit = {},
    onSetEnableArtworkCache: (Boolean) -> Unit = {},
    onSetUniqueArtworkHash: (Boolean) -> Unit = {},
    onSetLyricsConfig: (LyricsCustomizationConfig) -> Unit = {},
    onSetAppBackgroundWallpaper: (AppBackgroundWallpaper) -> Unit = {},
    onSetAppBackgroundApplyTarget: (dev.sagor.mika.model.BackgroundApplyTarget) -> Unit = {},
    onSetAppBackgroundBlurEnabled: (Boolean) -> Unit = {},
    onSetAppBackgroundBlurIntensity: (Float) -> Unit = {},
    onSetAppBackgroundAnimated: (Boolean) -> Unit = {},
    onSetAppBackgroundAnimationSpeed: (Float) -> Unit = {},
    onOpenBackgrounds: () -> Unit = {}
) {
    val routeCategory = remember(initialCategoryName) {
        resolveSettingsCategory(initialCategoryName)
    }
    var localSelectedCategory by rememberSaveable(
        initialCategoryName,
        stateSaver = Saver(
            save = { it?.name },
            restore = { saved -> resolveSettingsCategory(saved) }
        )
    ) { mutableStateOf(routeCategory) }
    val selectedCategory = if (onOpenCategory != null) routeCategory else localSelectedCategory
    LaunchedEffect(selectedCategory) {
        if (selectedCategory == SettingsCategory.STORAGE) {
            onRefreshCacheBreakdown()
        }
    }
    val searchableEntries = remember { buildSettingsSearchCatalog() }
    val resolveExpandKeyForId: (String?) -> String? = { key ->
        when {
            key.isNullOrBlank() -> null
            key in setOf(
                "home_sections",
                "stats_sections",
                "bottom_destinations",
                "visible_tabs_list",
                "player_artwork_gestures",
                "list_artwork_gestures",
                "track_tile_customization"
            ) -> key
            else -> searchableEntries.firstOrNull { it.id == key }?.collapsibleGroupKey
        }
    }
    var isSearchPageOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingHighlightKey by remember(initialHighlightKey) { mutableStateOf(initialHighlightKey) }
    var pendingExpandGroupKey by remember(initialHighlightKey) {
        mutableStateOf(resolveExpandKeyForId(initialHighlightKey))
    }
    var activeHighlightKey by remember { mutableStateOf<String?>(null) }

    val hubListState = rememberLazyListState()

    val context = androidx.compose.ui.platform.LocalContext.current
    val searchHistoryPrefs = remember(context) {
        context.getSharedPreferences("mika_settings_search", android.content.Context.MODE_PRIVATE)
    }
    var searchHistory by remember {
        val raw = searchHistoryPrefs.getString("history_csv", "").orEmpty()
        mutableStateOf(
            raw.split("\u001F").map { it.trim() }.filter { it.isNotEmpty() }.take(12)
        )
    }
    val saveSearchHistory: (List<String>) -> Unit = { list ->
        val cleaned = list.take(12)
        searchHistory = cleaned
        searchHistoryPrefs.edit().putString("history_csv", cleaned.joinToString("\u001F")).apply()
    }
    val recordSearchQuery: (String) -> Unit = { raw ->
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) {
            val updated = listOf(trimmed) + searchHistory.filterNot { it.equals(trimmed, ignoreCase = true) }
            saveSearchHistory(updated)
        }
    }
    val removeSearchHistoryItem: (String) -> Unit = { term ->
        saveSearchHistory(searchHistory.filterNot { it.equals(term, ignoreCase = true) })
    }
    val clearSearchHistoryItems: () -> Unit = {
        saveSearchHistory(emptyList())
    }

    val openCategory: (SettingsCategory, String?, String?) -> Unit = { cat, highlightKey, expandGroupKey ->
        if (onOpenCategory != null) {
            onOpenCategory(cat.name, highlightKey ?: expandGroupKey)
        } else {
            pendingHighlightKey = highlightKey
            pendingExpandGroupKey = expandGroupKey ?: resolveExpandKeyForId(highlightKey)
            localSelectedCategory = cat
        }
    }
    var showExcludedFoldersSheet by remember { mutableStateOf(false) }
    var showCustomColorPicker by remember(settings.accentColorId) {
        mutableStateOf(settings.accentColorId == "custom")
    }
    var pendingClearAction by remember { mutableStateOf<ConfirmClearAction?>(null) }
    var activeDefaultColorTarget by remember { mutableStateOf<Int?>(null) } // 1 = Light, 2 = Dark
    val accent = MaterialTheme.colorScheme.primary

    var hubEntranceReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hubEntranceReady = true
    }

    if (activeDefaultColorTarget != null) {
        val isDarkTarget = activeDefaultColorTarget == 2
        SimpleHueColorPickerDialog(
            title = if (isDarkTarget) "Default Color (Dark)" else "Default Color",
            initialArgb = if (isDarkTarget) settings.customDarkAccentArgb else settings.customAccentArgb,
            onSelectArgb = { argb ->
                if (isDarkTarget) onSetCustomDarkAccentColor(argb) else onSetCustomAccentColor(argb)
            },
            onDismiss = { activeDefaultColorTarget = null }
        )
    }

    BackHandler(
        enabled = !isDrawerOpen && (
            isSearchPageOpen || searchQuery.isNotEmpty() || (onOpenCategory == null && localSelectedCategory != null)
            )
    ) {
        if (onOpenCategory == null && localSelectedCategory != null) {
            localSelectedCategory = null
            activeHighlightKey = null
            pendingHighlightKey = null
        } else if (isSearchPageOpen) {
            isSearchPageOpen = false
            searchQuery = ""
        } else {
            searchQuery = ""
        }
    }

    pendingClearAction?.let { action ->
        SettingsConfirmActionDialog(
            action = action,
            totalCacheBytes = maxOf(cacheSizeBytes, cacheBreakdown.totalBytes),
            onConfirm = { confirmed ->
                pendingClearAction = null
                when (confirmed) {
                    ConfirmClearAction.ARTWORK_CACHE -> onClearArtworkCache()
                    ConfirmClearAction.ALL_APP_CACHE -> onClearAllAppCaches()
                    ConfirmClearAction.PLAYBACK_HISTORY -> onClearPlaybackHistory()
                    ConfirmClearAction.SEARCH_HISTORY -> onClearSearchHistory()
                    ConfirmClearAction.RESET_APPEARANCE -> onResetAppearanceSettings()
                    ConfirmClearAction.RESET_SETTINGS -> onResetAllSettings()
                    ConfirmClearAction.CLEAR_ALL_DATA -> onClearAllAppData()
                }
            },
            onDismiss = { pendingClearAction = null }
        )
    }

    if (showExcludedFoldersSheet) {
        ExcludedFoldersSheet(
            availableFolders = availableFolders,
            excludedFolders = settings.excludedFolders,
            onToggleFolder = onToggleExcludedFolder,
            onClearAll = onClearExcludedFolders,
            onDismiss = { showExcludedFoldersSheet = false }
        )
    }

    var pendingCategoryReset by remember { mutableStateOf<SettingsCategory?>(null) }
    val performCategoryReset: (SettingsCategory) -> Unit = { cat ->
        when (cat) {
            SettingsCategory.THEME -> {
                onSetThemeMode(ThemeMode.SYSTEM)
                onSetAccentColor("violet")
                onSetAutoColoring(true)
                onSetApplyColorOnApp(true)
                onSetApplyColorOnPlayer(true)
                onSetPickColorsFromWallpaper(false)
                onSetForceMiniPlayerTrackColors(false)
                onSetUsePitchBlack(false)
                onSetGradientStyle(GradientStyle.SUBTLE_LINEAR)
                onSetGradientTargets(true, true, true)
                onSetAppBackgroundWallpaper(AppBackgroundWallpaper.NONE)
                onSetAppBackgroundApplyTarget(dev.sagor.mika.model.BackgroundApplyTarget.BOTH)
                onSetAppBackgroundBlurEnabled(true)
                onSetAppBackgroundBlurIntensity(0.5f)
            }
            SettingsCategory.APPEARANCE -> onResetAppearanceSettings()
            SettingsCategory.NAVIGATION -> {
                onSetBottomNavStyle(BottomNavStyle.CLASSIC_BAR)
                onSetNavBarPosition(dev.sagor.mika.model.NavBarPosition.BOTTOM)
            }
            SettingsCategory.LYRICS -> onSetLyricsConfig(LyricsCustomizationConfig())
            SettingsCategory.NOTIFICATION -> {
                onSetNotificationStyle(NotificationStyle.MEDIA_DEFAULT)
                onSetNotificationLockScreenControls(true)
                onSetNotificationShowArtwork(true)
                onSetNotificationButtons(true, true, true, true, false)
                onSetOnNotificationTap(NotificationTapAction.OPEN_APP)
            }
            SettingsCategory.GESTURES -> {
                onResetArtworkGestures()
                onResetPlayerArtworkGestures()
                onResetListArtworkGestures()
                onSetTrackSwipeEnabled(true)
                onSetTrackSwipeActions(TrackSwipeAction.ADD_TO_QUEUE, TrackSwipeAction.FAVORITE)
                onSetQueueSwipeEnabled(true)
                onSetQueueSwipeActions(TrackSwipeAction.TRASH, TrackSwipeAction.PLAY_NEXT)
                onSetSwipeToOpenDrawer(true)
            }
            SettingsCategory.PLAYBACK -> {
                onSetGapless(true)
                onSetSkipSilence(false)
                onSetCrossfadeEnabled(false)
                onSetCrossfade(0)
                onSetCrossfadeDurationMs(4000)
                onSetCrossfadeTriggerLastSec(4)
                onSetCrossfadeStyle(CrossfadeStyle.SMOOTH)
                onSetPlayPauseFadeEnabled(false)
                onSetPlayFadeDurationMs(200)
                onSetPauseFadeDurationMs(200)
                onSetSkipInterval(10)
                onSetRememberLastPosition(true)
                onSetRestorePositionMinDurationMin(0)
                onSetAllowSimultaneousPlayback(false)
                onSetJumpToFirstAfterQueue(false)
                onSetPreviousButtonReplays(true)
            }
            SettingsCategory.VIDEO -> {
                onSetAutoScan(null, true)
                onSetVideoGridView(false)
                onSetRememberVideoPosition(true)
                onSetAutoRotateVideo(true)
                onSetDefaultVideoSpeed(1.0f)
                onSetVideoSeekStepSec(10)
                onSetAutoPlayOnNextPrevious(true)
                onSetAutoPlayNextVideo(true)
                onSetVideoDoubleTapToSeek(true)
                onSetVideoLongPress2xSpeed(true)
                onSetVideoDoubleTapToPause(true)
                onSetVideoHorizontalSwipeSeek(true)
                onSetVideoRightSwipeVolume(true)
                onSetVideoLeftSwipeBrightness(true)
                onSetEnablePipOnMinimize(false)
                onSetVideoOrientationMode(VideoOrientationMode.SYSTEM)
            }
            SettingsCategory.LIBRARY -> {
                onSetMinDurationSec(0)
                onSetMinFileSizeKb(0)
                onSetObeyNoMedia(true)
                onSetAutoScanOnStartup(true)
                onSetAutoScan(true, null)
                onSetShowLyricsBadges(true)
                onSetIncludeVideosInLibrary(false)
                onSetAutoPurgeTrash30Days(true)
                onClearExcludedFolders()
            }
            SettingsCategory.STORAGE -> {
                onSetEnableArtworkCache(true)
                onSetGroupArtworkByAlbum(false)
                onSetUniqueArtworkHash(false)
            }
            SettingsCategory.ADVANCED -> onResetAllSettings()
        }
    }

    pendingCategoryReset?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingCategoryReset = null },
            title = { Text("Reset ${cat.title}?", fontWeight = FontWeight.Bold) },
            text = { Text("This will restore ${cat.title} settings back to their default values.") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingCategoryReset = null
                        performCategoryReset(cat)
                    },
                    modifier = Modifier.testTag("settings_category_reset_confirm")
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCategoryReset = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = if (
            settings.appBackgroundWallpaper != AppBackgroundWallpaper.NONE &&
            settings.appBackgroundApplyTarget != dev.sagor.mika.model.BackgroundApplyTarget.PLAYER_ONLY
        ) {
            Color.Transparent
        } else {
            MaterialTheme.colorScheme.background
        },
        topBar = {
            val activeCat = selectedCategory
            if (activeCat != null) {
                MikaScreenHeader(
                    title = activeCat.title,
                    onNavigationClick = {
                        if (onOpenCategory != null) {
                            onBack()
                        } else {
                            localSelectedCategory = null
                            activeHighlightKey = null
                            pendingHighlightKey = null
                        }
                    },
                    actions = {
                        MikaTooltipIconButton(
                            description = "Reset ${activeCat.title}",
                            onClick = { pendingCategoryReset = activeCat },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_category_reset_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Reset ${activeCat.title}",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(mikaScaledIcon(20.dp))
                            )
                        }
                    }
                )
            } else if (isSearchPageOpen) {
                SettingsSearchHeader(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onSubmit = { recordSearchQuery(searchQuery) },
                    onClose = {
                        isSearchPageOpen = false
                        searchQuery = ""
                    }
                )
            } else {
                MikaScreenHeader(
                    title = "Settings",
                    onNavigationClick = onBack,
                    actions = {
                        MikaTooltipIconButton(
                            description = "Search settings",
                            onClick = { isSearchPageOpen = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_search_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Search,
                                contentDescription = "Search settings",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(mikaScaledIcon(22.dp))
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        val viewStateKey = when {
            selectedCategory != null -> "cat_${selectedCategory.name}"
            isSearchPageOpen -> "search"
            else -> "hub"
        }
        AnimatedContent(
            targetState = viewStateKey,
            transitionSpec = {
                MikaMotion.settingsTransition(isForward = targetState != "hub")
            },
            label = "settings_navigation",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("settings_screen")
        ) { currentStateKey ->
            val activeCategory = if (currentStateKey.startsWith("cat_")) {
                SettingsCategory.entries.firstOrNull { "cat_${it.name}" == currentStateKey }
            } else null

            if (activeCategory == null) {
                val filteredSearch = remember(searchQuery, searchableEntries) {
                    fuzzySearchSettings(searchQuery, searchableEntries)
                }
                val hubRegistry = remember(settings, cacheSizeBytes, cacheBreakdown, isCacheLoading) {
                    buildSettingsHubRegistry(
                        settings = settings,
                        cacheSizeBytes = cacheSizeBytes,
                        cacheBreakdown = cacheBreakdown,
                        isCacheLoading = isCacheLoading
                    )
                }
                val dispatchHubEntryClick: (SettingsHubEntry) -> Unit = { entry ->
                    when {
                        entry.category != null -> openCategory(entry.category, null, null)
                        entry.actionKey == "full_player" -> onOpenPlayerSettings()
                        entry.actionKey == "mini_player" -> onOpenMiniPlayerSettings()
                        entry.actionKey == "widget" -> onOpenWidgetSettings()
                        entry.actionKey == "backup" -> onOpenBackup()
                        entry.actionKey == "stats" -> onOpenStatistics()
                        entry.actionKey == "about" -> onOpenAbout()
                    }
                }

                if (currentStateKey == "search") {
                    val searchListState = rememberLazyListState()
                    val quickTags = remember {
                        listOf("Theme", "Notification", "Advanced", "Storage", "Song Tile", "Queue Swipe", "Blacklist", "Crossfade")
                    }
                    MikaVerticalFastScroller(
                        listState = searchListState,
                        totalItems = 2,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val miniInset = LocalMikaMiniPlayerBottomInset.current
                            LazyColumn(
                                state = searchListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .fillMaxHeight()
                                    .testTag("settings_search_page"),
                                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 28.dp + miniInset),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "quick_chips") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(quickTags, key = { it }) { tag ->
                                            val selected = searchQuery.equals(tag, ignoreCase = true)
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    if (selected) {
                                                        searchQuery = ""
                                                    } else {
                                                        searchQuery = tag
                                                        recordSearchQuery(tag)
                                                    }
                                                },
                                                label = { Text(tag, fontWeight = FontWeight.SemiBold) }
                                            )
                                        }
                                    }
                                }
                                if (searchQuery.isBlank() && searchHistory.isNotEmpty()) {
                                    item(key = "search_history_card") {
                                        SettingsGroupCard(modifier = Modifier.testTag("settings_search_history")) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Recent searches",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                TextButton(
                                                    onClick = clearSearchHistoryItems,
                                                    modifier = Modifier.testTag("settings_search_history_clear")
                                                ) {
                                                    Text("Clear", fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                            searchHistory.forEachIndexed { idx, term ->
                                                if (idx > 0) SettingsInsetDivider()
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            searchQuery = term
                                                            recordSearchQuery(term)
                                                        }
                                                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = MikaIcons.Clock,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = term,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    androidx.compose.material3.IconButton(
                                                        onClick = { removeSearchHistoryItem(term) },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = MikaIcons.Close,
                                                            contentDescription = "Remove $term",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (filteredSearch.isEmpty()) {
                                    item(key = "empty_search") {
                                        Text(
                                            text = "No matching settings found for \"$searchQuery\"",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp)
                                        )
                                    }
                                } else {
                                    val groupedResults = filteredSearch.groupBy { it.category?.badgeLabel ?: "Quick" }
                                    groupedResults.forEach { (sectionTitle, entries) ->
                                        item(key = "search_header_$sectionTitle") {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = accent.copy(alpha = 0.10f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp, bottom = 2.dp)
                                                    .testTag("settings_search_section_$sectionTitle")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = sectionTitle,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontWeight = FontWeight.ExtraBold,
                                                            letterSpacing = 0.3.sp
                                                        ),
                                                        color = accent
                                                    )
                                                    Text(
                                                        text = "${entries.size}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = accent.copy(alpha = 0.85f)
                                                    )
                                                }
                                            }
                                        }
                                        item(key = "search_results_card_$sectionTitle") {
                                            SettingsGroupCard {
                                                entries.forEachIndexed { index, entry ->
                                                    if (index > 0) {
                                                        SettingsInsetDivider()
                                                    }
                                                    SettingsHubRow(
                                                        icon = entry.icon,
                                                        title = entry.title,
                                                        subtitle = entry.subtitle,
                                                        categoryBadge = null,
                                                        indexLabel = "${index + 1}.",
                                                        onClick = {
                                                            if (searchQuery.isNotBlank()) {
                                                                recordSearchQuery(searchQuery)
                                                            } else {
                                                                recordSearchQuery(entry.title)
                                                            }
                                                            when {
                                                                entry.category != null -> openCategory(
                                                                    entry.category,
                                                                    entry.id,
                                                                    entry.collapsibleGroupKey
                                                                )
                                                                entry.actionKey == "widget" -> onOpenWidgetSettings()
                                                                entry.actionKey == "mini_player" -> onOpenMiniPlayerSettings()
                                                                entry.actionKey == "full_player" -> onOpenPlayerSettings()
                                                                entry.actionKey == "player_bg" -> onOpenPlayerBackground()
                                                                entry.actionKey == "backup" -> onOpenBackup()
                                                                entry.actionKey == "stats" -> onOpenStatistics()
                                                                entry.actionKey == "about" -> onOpenAbout()
                                                            }
                                                        },
                                                        testTag = entry.testTag
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val shortcutsAlpha by animateFloatAsState(
                        targetValue = if (hubEntranceReady) 1f else 0.72f,
                        animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing),
                        label = "hub_shortcuts_alpha"
                    )
                    val shortcutsOffset by animateFloatAsState(
                        targetValue = if (hubEntranceReady) 0f else 8f,
                        animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing),
                        label = "hub_shortcuts_offset"
                    )
                    val unifiedCardAlpha by animateFloatAsState(
                        targetValue = if (hubEntranceReady) 1f else 0.72f,
                        animationSpec = tween(durationMillis = 220, delayMillis = 40, easing = FastOutSlowInEasing),
                        label = "hub_unified_alpha"
                    )
                    val unifiedCardOffset by animateFloatAsState(
                        targetValue = if (hubEntranceReady) 0f else 12f,
                        animationSpec = tween(durationMillis = 220, delayMillis = 40, easing = FastOutSlowInEasing),
                        label = "hub_unified_offset"
                    )
                    val cornerDp = LocalMikaColors.current.cornerRadiusDp.coerceIn(4, 28).dp

                    MikaVerticalFastScroller(
                        listState = hubListState,
                        totalItems = 2,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val miniInset = LocalMikaMiniPlayerBottomInset.current
                            LazyColumn(
                                state = hubListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .fillMaxHeight()
                                    .testTag("settings_hub_list"),
                                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 28.dp + miniInset),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "hub_shortcuts_grid") {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = shortcutsAlpha
                                                translationY = shortcutsOffset
                                            }
                                            .testTag("settings_shortcuts_grid")
                                    ) {
                                        hubRegistry.shortcuts.chunked(2).forEach { rowEntries ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                rowEntries.forEach { entry ->
                                                    Surface(
                                                        onClick = { dispatchHubEntryClick(entry) },
                                                        shape = RoundedCornerShape(cornerDp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                                                        ),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag(entry.testTag)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 12.dp, vertical = 14.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(40.dp)
                                                                    .clip(RoundedCornerShape((cornerDp - 2.dp).coerceAtLeast(6.dp)))
                                                                    .background(accent.copy(alpha = 0.14f)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = entry.icon,
                                                                    contentDescription = entry.title,
                                                                    tint = accent,
                                                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                                                )
                                                            }
                                                            Column(
                                                                modifier = Modifier.weight(1f),
                                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                                            ) {
                                                                Text(
                                                                    text = entry.title,
                                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                                        fontWeight = FontWeight.Bold
                                                                    ),
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                if (!entry.subtitle.isNullOrBlank()) {
                                                                    Text(
                                                                        text = entry.subtitle,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item(key = "hub_group_unified") {
                                    SettingsGroupCard(
                                        modifier = Modifier.graphicsLayer {
                                            alpha = unifiedCardAlpha
                                            translationY = unifiedCardOffset
                                        }
                                    ) {
                                        hubRegistry.unifiedGroup.forEachIndexed { index, entry ->
                                            if (index > 0) {
                                                SettingsInsetDivider()
                                            }
                                            SettingsHubRow(
                                                icon = entry.icon,
                                                title = entry.title,
                                                subtitle = entry.subtitle,
                                                onClick = { dispatchHubEntryClick(entry) },
                                                testTag = entry.testTag
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val detailListState = rememberLazyListState()
                val sectionIndexMap = remember(activeCategory) {
                    when (activeCategory) {
                        SettingsCategory.THEME -> mapOf(
                            "theme_colors" to 0,
                            "gradients" to 1,
                            "color_extras" to 2,
                            "app_wallpaper" to 3
                        )
                        SettingsCategory.APPEARANCE -> mapOf(
                            "launcher_icon" to 0,
                            "typography_sizing" to 1,
                            "playing_highlight_style" to 2,
                            "song_tile_style" to 3,
                            "playback_icons" to 4,
                            "list_display" to 5,
                            "track_tile_customization" to 6,
                            "home_customization" to 7,
                            "home_sections" to 7,
                            "statistics_layout" to 8,
                            "stats_sections" to 8,
                            "party_mode_and_resume_ui" to 9
                        )
                        SettingsCategory.NAVIGATION -> mapOf(
                            "bottom_destinations" to 0,
                            "nav_tabs" to 0,
                            "bottom_nav_style" to 0,
                            "nav_bar_position" to 0
                        )
                        SettingsCategory.LYRICS -> mapOf(
                            "lyrics_simple_line" to 0,
                            "lyrics_normal_view" to 1,
                            "lyrics_expanded_view" to 2
                        )
                        SettingsCategory.NOTIFICATION -> mapOf(
                            "notification_style" to 0,
                            "notification_visibility" to 1,
                            "notification_controls" to 2
                        )
                        SettingsCategory.GESTURES -> mapOf(
                            "player_artwork_gestures" to 0,
                            "list_artwork_gestures" to 1,
                            "track_swipe" to 2,
                            "queue_swipe" to 3
                        )
                        SettingsCategory.PLAYBACK -> mapOf(
                            "background_playback" to 0,
                            "playback_audio" to 1,
                            "session_focus" to 2
                        )
                        SettingsCategory.LIBRARY -> mapOf(
                            "auto_scan_folders" to 0,
                            "indexing_filters" to 1,
                            "extension_blacklist" to 1,
                            "duplicate_detector" to 2
                        )
                        SettingsCategory.VIDEO -> mapOf(
                            "video_scanning" to 0,
                            "video_display" to 1,
                            "video_playback" to 2,
                            "video_touch_gestures" to 3,
                            "video_swipe_gestures" to 4,
                            "video_other" to 5
                        )
                        SettingsCategory.STORAGE -> mapOf(
                            "artwork_cache" to 0,
                            "cache_breakdown" to 1,
                            "cache_viewer" to 1,
                            "cache_history" to 2,
                            "trash_retention" to 3
                        )
                        SettingsCategory.ADVANCED -> mapOf(
                            "reset_options" to 0,
                            "diagnostics" to 1,
                            "danger_zone" to 2
                        )
                    }
                }
                LaunchedEffect(activeCategory, pendingHighlightKey) {
                    val targetKey = pendingHighlightKey
                    if (!targetKey.isNullOrBlank()) {
                        val resolvedSectionKey = searchableEntries
                            .firstOrNull { it.id == targetKey }
                            ?.sectionKey
                            ?.takeIf { it.isNotBlank() }
                        val targetIndex = sectionIndexMap[targetKey]
                            ?: resolvedSectionKey?.let { sectionIndexMap[it] }
                        if (targetIndex != null) {
                            detailListState.animateScrollToItem(targetIndex)
                            activeHighlightKey = targetKey
                            delay(2400L)
                            activeHighlightKey = null
                        }
                        pendingHighlightKey = null
                    }
                }
                MikaVerticalFastScroller(
                    listState = detailListState,
                    totalItems = sectionIndexMap.values.distinct().size.coerceAtLeast(2),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val miniInset = LocalMikaMiniPlayerBottomInset.current
                        LazyColumn(
                            state = detailListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .fillMaxHeight()
                                .testTag("settings_category_detail"),
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 28.dp + miniInset),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (activeCategory) {
                                SettingsCategory.THEME -> settingsThemeCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    showCustomColorPicker = showCustomColorPicker,
                                    onToggleCustomColorPicker = { showCustomColorPicker = !showCustomColorPicker },
                                    onShowCustomColorPicker = { showCustomColorPicker = true },
                                    onSetThemeMode = onSetThemeMode,
                                    onSetAccentColor = onSetAccentColor,
                                    onSetCustomAccentColor = onSetCustomAccentColor,
                                    onSetGradientStyle = onSetGradientStyle,
                                    onSetGradientTargets = onSetGradientTargets,
                                    onSetAutoColoring = onSetAutoColoring,
                                    onSetPickColorsFromWallpaper = onSetPickColorsFromWallpaper,
                                    onSetForceMiniPlayerTrackColors = onSetForceMiniPlayerTrackColors,
                                    onSetUsePitchBlack = onSetUsePitchBlack,
                                    onOpenLightColorPicker = { activeDefaultColorTarget = 1 },
                                    onOpenDarkColorPicker = { activeDefaultColorTarget = 2 },
                                    onSetApplyColorOnApp = onSetApplyColorOnApp,
                                    onSetApplyColorOnPlayer = onSetApplyColorOnPlayer,
                                    onSetAppBackgroundWallpaper = onSetAppBackgroundWallpaper,
                                    onSetAppBackgroundApplyTarget = onSetAppBackgroundApplyTarget,
                                    onSetAppBackgroundBlurEnabled = onSetAppBackgroundBlurEnabled,
                                    onSetAppBackgroundBlurIntensity = onSetAppBackgroundBlurIntensity,
                                    onSetAppBackgroundAnimated = onSetAppBackgroundAnimated,
                                    onSetAppBackgroundAnimationSpeed = onSetAppBackgroundAnimationSpeed,
                                    onOpenBackgrounds = onOpenBackgrounds
                                )
                                SettingsCategory.APPEARANCE -> settingsAppearanceCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    pendingExpandGroupKey = pendingExpandGroupKey,
                                    onConsumedExpandKey = { pendingExpandGroupKey = null },
                                    onSetAppIconPreset = onSetAppIconPreset,
                                    onSetGeneralFont = onSetGeneralFont,
                                    onSetHeadingFont = onSetHeadingFont,
                                    onSetFontScale = onSetFontScale,
                                    onSetAppIconScale = onSetAppIconScale,
                                    onSetCornerRadiusDp = onSetCornerRadiusDp,
                                    onSetPlayingTrackHighlightStyle = onSetPlayingTrackHighlightStyle,
                                    onSetSongTileStyle = onSetSongTileStyle,
                                    onSetPlaybackIconStyle = onSetPlaybackIconStyle,
                                    onSetShowActualArtworkInLists = onSetShowActualArtworkInLists,
                                    onSetShowLikeButtonInList = onSetShowLikeButtonInList,
                                    onSetShowActualArtworkRatio = onSetShowActualArtworkRatio,
                                    onSetShowHomeGreeting = onSetShowHomeGreeting,
                                    onResetHomeSectionLayout = onResetHomeSectionLayout,
                                    onToggleHomeSectionHidden = onToggleHomeSectionHidden,
                                    onMoveHomeSection = onMoveHomeSection,
                                    onReorderHomeSections = onReorderHomeSections,
                                    onSetShowStatisticsFeature = onSetShowStatisticsFeature,
                                    onResetStatsSectionLayout = onResetStatsSectionLayout,
                                    onToggleStatsSectionHidden = onToggleStatsSectionHidden,
                                    onMoveStatsSection = onMoveStatsSection,
                                    onReorderStatsSections = onReorderStatsSections,
                                    onSetSubpageHeaderStyles = onSetSubpageHeaderStyles,
                                    onSetForceSquaredTrackThumbnail = onSetForceSquaredTrackThumbnail,
                                    onSetTrackThumbnailSizeDp = onSetTrackThumbnailSizeDp,
                                    onSetTrackTileHeightDp = onSetTrackTileHeightDp,
                                    onSetTrackSwipeActions = onSetTrackSwipeActions,
                                    onSetListArtworkGestures = onSetListArtworkGestures,
                                    onSetPartyModeEnabled = onSetPartyModeEnabled,
                                    onSetPartyModeEdgeColorsSwitching = onSetPartyModeEdgeColorsSwitching,
                                    onSetPartyModePulseEnabled = onSetPartyModePulseEnabled,
                                    onSetPartyModeColorPreset = onSetPartyModeColorPreset,
                                    onSetPartyModeThicknessDp = onSetPartyModeThicknessDp,
                                    onSetPartyModeRotationEnabled = onSetPartyModeRotationEnabled,
                                    onSetPartyModeRotationSpeed = onSetPartyModeRotationSpeed,
                                    onSetFloatingMiniPlayerEnabled = onSetFloatingMiniPlayerEnabled,
                                    onSetResumeUiEnabled = onSetResumeUiEnabled,
                                    onSetLibraryFabAction = onSetLibraryFabAction
                                )
                                SettingsCategory.NAVIGATION -> settingsNavigationCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    pendingExpandGroupKey = pendingExpandGroupKey,
                                    onConsumedExpandKey = { pendingExpandGroupKey = null },
                                    onSetBottomNavStyle = onSetBottomNavStyle,
                                    onSetNavBarPosition = onSetNavBarPosition,
                                    onToggleBottomNavDestHidden = onToggleBottomNavDestHidden,
                                    onReorderBottomNavDest = onReorderBottomNavDest
                                )
                                SettingsCategory.LYRICS -> settingsLyricsCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    onSetLyricsConfig = onSetLyricsConfig
                                )
                                SettingsCategory.NOTIFICATION -> settingsNotificationCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    onSetNotificationStyle = onSetNotificationStyle,
                                    onSetNotificationLockScreenControls = onSetNotificationLockScreenControls,
                                    onSetNotificationShowArtwork = onSetNotificationShowArtwork,
                                    onSetNotificationButtons = onSetNotificationButtons,
                                    onSetNotificationCustomButtons = onSetNotificationCustomButtons
                                )
                                SettingsCategory.GESTURES -> settingsGesturesCategoryItems(
                                    settings = settings,
                                    activeHighlightKey = activeHighlightKey,
                                    pendingExpandGroupKey = pendingExpandGroupKey,
                                    onConsumedExpandKey = { pendingExpandGroupKey = null },
                                    onSetPlayerArtworkGestures = onSetPlayerArtworkGestures,
                                    onResetPlayerArtworkGestures = onResetPlayerArtworkGestures,
                                    onSetListArtworkGestures = onSetListArtworkGestures,
                                    onResetListArtworkGestures = onResetListArtworkGestures,
                                    onSetSwipeToOpenDrawer = onSetSwipeToOpenDrawer,
                                    onSetTrackSwipeEnabled = onSetTrackSwipeEnabled,
                                    onSetTrackSwipeActions = onSetTrackSwipeActions,
                                    onSetQueueSwipeEnabled = onSetQueueSwipeEnabled,
                                    onSetQueueSwipeActions = onSetQueueSwipeActions
                                )
                                SettingsCategory.PLAYBACK -> settingsAudioCategoryItems(
                                    settings = settings,
                                    activeHighlightKey = activeHighlightKey,
                                    onSetSkipSilence = onSetSkipSilence,
                                    onSetGapless = onSetGapless,
                                    onSetCrossfadeEnabled = onSetCrossfadeEnabled,
                                    onSetCrossfadeDurationMs = onSetCrossfadeDurationMs,
                                    onSetCrossfadeTriggerLastSec = onSetCrossfadeTriggerLastSec,
                                    onSetCrossfadeStyle = onSetCrossfadeStyle,
                                    onSetPlayPauseFadeEnabled = onSetPlayPauseFadeEnabled,
                                    onSetPlayFadeDurationMs = onSetPlayFadeDurationMs,
                                    onSetPauseFadeDurationMs = onSetPauseFadeDurationMs,
                                    onSetJumpToFirstAfterQueue = onSetJumpToFirstAfterQueue,
                                    onSetPreviousButtonReplays = onSetPreviousButtonReplays,
                                    onSetSkipInterval = onSetSkipInterval,
                                    onSetRestorePositionMinDurationMin = onSetRestorePositionMinDurationMin,
                                    onSetRememberLastPosition = onSetRememberLastPosition,
                                    onSetAllowSimultaneousPlayback = onSetAllowSimultaneousPlayback,
                                    onSetAutoPlayOnNextPrevious = onSetAutoPlayOnNextPrevious,
                                    onSetKillPlayerOnDismiss = onSetKillPlayerOnDismiss,
                                    onSetOnNotificationTap = onSetOnNotificationTap,
                                    onSetDismissibleMiniplayer = onSetDismissibleMiniplayer,
                                    onSetAutoKillIdleMinutes = onSetAutoKillIdleMinutes
                                )
                                SettingsCategory.LIBRARY -> settingsLibraryCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    isScanning = isScanning,
                                    songCount = songCount,
                                    duplicateGroups = duplicateGroups,
                                    isScanningDuplicates = isScanningDuplicates,
                                    onSetAutoScanOnStartup = onSetAutoScanOnStartup,
                                    onSetAutoScan = onSetAutoScan,
                                    onSetObeyNoMedia = onSetObeyNoMedia,
                                    onSetGroupArtworkByAlbum = onSetGroupArtworkByAlbum,
                                    onSetFoldersHierarchy = onSetFoldersHierarchy,
                                    onRescanLibrary = onRescanLibrary,
                                    onOpenExcludedFolders = {
                                        onRefreshFolders()
                                        showExcludedFoldersSheet = true
                                    },
                                    onUpdateExtensionBlacklist = onUpdateExtensionBlacklist,
                                    onSetExtensionBlacklistEnabled = onSetExtensionBlacklistEnabled,
                                    onSetMinDurationSec = onSetMinDurationSec,
                                    onSetMinFileSizeKb = onSetMinFileSizeKb,
                                    onSetShowLyricsBadges = onSetShowLyricsBadges,
                                    onScanDuplicates = onScanDuplicates,
                                    onDeleteDuplicateSong = onDeleteDuplicateSong,
                                    hiddenCount = hiddenCount,
                                    onOpenHiddenSongs = onOpenHiddenSongs
                                )
                                SettingsCategory.VIDEO -> settingsVideoCategoryItems(
                                    settings = settings,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    videoCount = videoCount,
                                    onSetAutoScanVideo = { onSetAutoScan(null, it) },
                                    onSetIncludeVideosInLibrary = onSetIncludeVideosInLibrary,
                                    onSetVideoGridView = onSetVideoGridView,
                                    onSetRememberVideoPosition = onSetRememberVideoPosition,
                                    onSetAutoRotateVideo = onSetAutoRotateVideo,
                                    onSetDefaultVideoSpeed = onSetDefaultVideoSpeed,
                                    onSetVideoSeekStepSec = onSetVideoSeekStepSec,
                                    onRescanVideos = onRescanVideos,
                                    onSetAutoPlayNextVideo = onSetAutoPlayNextVideo,
                                    onSetVideoDoubleTapToSeek = onSetVideoDoubleTapToSeek,
                                    onSetVideoLongPress2xSpeed = onSetVideoLongPress2xSpeed,
                                    onSetVideoDoubleTapToPause = onSetVideoDoubleTapToPause,
                                    onSetVideoHorizontalSwipeSeek = onSetVideoHorizontalSwipeSeek,
                                    onSetVideoRightSwipeVolume = onSetVideoRightSwipeVolume,
                                    onSetVideoLeftSwipeBrightness = onSetVideoLeftSwipeBrightness,
                                    onSetEnablePipOnMinimize = onSetEnablePipOnMinimize,
                                    onTogglePipContentMode = onTogglePipContentMode,
                                    onSetVideoOrientationMode = onSetVideoOrientationMode
                                )
                                SettingsCategory.STORAGE -> settingsStorageCategoryItems(
                                    cacheSizeBytes = cacheSizeBytes,
                                    cacheBreakdown = cacheBreakdown,
                                    isCacheLoading = isCacheLoading,
                                    accent = accent,
                                    activeHighlightKey = activeHighlightKey,
                                    onRefreshCacheBreakdown = onRefreshCacheBreakdown,
                                    onClearArtworkCache = onClearArtworkCache,
                                    onClearVideoThumbCache = onClearVideoThumbCache,
                                    onClearWaveformCache = onClearWaveformCache,
                                    onClearLyricsCache = onClearLyricsCache,
                                    onClearMetadataCache = onClearMetadataCache,
                                    onClearCoilDiskCache = onClearCoilDiskCache,
                                    onRequestClearAction = { pendingClearAction = it },
                                    autoPurgeTrash30Days = settings.autoPurgeTrash30Days,
                                    onSetAutoPurgeTrash30Days = onSetAutoPurgeTrash30Days,
                                    enableArtworkCache = settings.enableArtworkCache,
                                    groupArtworkByAlbum = settings.groupArtworkByAlbum,
                                    uniqueArtworkHash = settings.uniqueArtworkHash,
                                    onSetEnableArtworkCache = onSetEnableArtworkCache,
                                    onSetGroupArtworkByAlbum = onSetGroupArtworkByAlbum,
                                    onSetUniqueArtworkHash = onSetUniqueArtworkHash
                                )
                                SettingsCategory.ADVANCED -> settingsAdvancedCategoryItems(
                                    settings = settings,
                                    activeHighlightKey = activeHighlightKey,
                                    onRequestClearAction = { pendingClearAction = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val searchFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
        val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
        MikaTooltipIconButton(
            description = "Close settings search",
            onClick = onClose,
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_search_back")
        ) {
            Icon(
                imageVector = MikaIcons.ArrowLeft,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(mikaScaledIcon(24.dp))
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                width = 1.dp,
                color = if (query.isNotEmpty()) accent.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = MikaIcons.Search,
                    contentDescription = "Search settings",
                    tint = if (query.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search setting titles…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSearch = {
                                onSubmit()
                                keyboardController?.hide()
                            }
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .testTag("settings_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onQueryChange("") }
                            .testTag("settings_search_clear"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
