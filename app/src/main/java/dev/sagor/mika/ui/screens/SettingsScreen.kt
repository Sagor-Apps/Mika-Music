package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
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
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.ConfirmClearAction
import dev.sagor.mika.ui.screens.settings.ExcludedFoldersSheet
import dev.sagor.mika.ui.screens.settings.SettingsHubRow
import dev.sagor.mika.ui.screens.settings.settingsAppearanceCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsGesturesCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsLibraryCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsNavigationCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsPlaybackCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsStorageCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsThemeCategoryItems
import dev.sagor.mika.ui.screens.settings.settingsVideoCategoryItems
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    cacheSizeBytes: Long,
    cacheBreakdown: CacheBreakdown = CacheBreakdown(),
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
    onClearArtworkCache: () -> Unit,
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
    onResetStatsSectionLayout: () -> Unit = {},
    onSetShowHomeGreeting: (Boolean) -> Unit = {},
    onToggleHomeSectionHidden: (HomeSectionId) -> Unit = {},
    onMoveHomeSection: (HomeSectionId, Int) -> Unit = { _, _ -> },
    onResetHomeSectionLayout: () -> Unit = {},
    onSetFoldersHierarchy: (Boolean, Boolean) -> Unit = { _, _ -> },
    onSetShowStatisticsFeature: (Boolean) -> Unit = {},
    onOpenListeningAnalytics: () -> Unit = {},
    onSetIncludeVideosInLibrary: (Boolean) -> Unit = {},
    onSetQueueSwipeEnabled: (Boolean) -> Unit = {},
    onSetQueueSwipeActions: (TrackSwipeAction?, TrackSwipeAction?) -> Unit = { _, _ -> },
    onSetHideStatusBar: (Boolean) -> Unit = {},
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
    onSetVideoOrientationMode: (dev.sagor.mika.model.VideoOrientationMode) -> Unit = {},
    onSetKillPlayerOnDismiss: (KillPlayerOnDismissMode) -> Unit = {},
    onSetOnNotificationTap: (NotificationTapAction) -> Unit = {},
    onSetDismissibleMiniplayer: (Boolean) -> Unit = {},
    onSetAutoKillIdleMinutes: (Int) -> Unit = {},
    onOpenCacheViewer: () -> Unit = {},
    onOpenYouTubeSettings: () -> Unit = {},
    isDrawerOpen: Boolean = false,
    initialCategoryName: String? = null,
    initialHighlightKey: String? = null,
    onOpenCategory: ((String, String?) -> Unit)? = null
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
    var isSearchPageOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingHighlightKey by remember(initialHighlightKey) { mutableStateOf(initialHighlightKey) }
    var pendingExpandGroupKey by remember(initialHighlightKey) { mutableStateOf(initialHighlightKey) }
    var activeHighlightKey by remember { mutableStateOf<String?>(null) }

    val openCategory: (SettingsCategory, String?, String?) -> Unit = { cat, highlightKey, expandGroupKey ->
        if (onOpenCategory != null) {
            onOpenCategory(cat.name, expandGroupKey ?: highlightKey)
        } else {
            pendingHighlightKey = highlightKey
            pendingExpandGroupKey = expandGroupKey ?: highlightKey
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
        val (dialogTitle, dialogBody, confirmLabel) = when (action) {
            ConfirmClearAction.ARTWORK_CACHE -> Triple(
                "Clear Artwork Cache?",
                "Cached individual track covers will be removed and re-extracted automatically as needed.",
                "Clear"
            )
            ConfirmClearAction.ALL_APP_CACHE -> Triple(
                "Clear All App Cache?",
                "Removes cached artwork, waveforms, video thumbnails, and image cache (${Formatters.formatFileSize(maxOf(cacheSizeBytes, cacheBreakdown.totalBytes))}).",
                "Clear Cache"
            )
            ConfirmClearAction.PLAYBACK_HISTORY -> Triple(
                "Clear Playback History?",
                "All recently played timestamps and song play counts will be reset to zero. Your tracks and playlists remain untouched.",
                "Clear"
            )
            ConfirmClearAction.SEARCH_HISTORY -> Triple(
                "Clear Search History?",
                "All saved recent search queries will be permanently deleted.",
                "Clear"
            )
            ConfirmClearAction.RESET_SETTINGS -> Triple(
                "Reset All Settings?",
                "Appearance, player styles, playback options, and tab layouts will be restored to defaults. Your library and playlists stay safe.",
                "Reset"
            )
            ConfirmClearAction.CLEAR_ALL_DATA -> Triple(
                "Clear All App Data?",
                "Playlists, favorites, playback history, custom tags, lyrics overrides, and settings will be wiped. Audio files on storage are NOT deleted.",
                "Clear All"
            )
        }
        AlertDialog(
            onDismissRequest = { pendingClearAction = null },
            title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
            text = { Text(dialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingClearAction = null
                        when (action) {
                            ConfirmClearAction.ARTWORK_CACHE -> onClearArtworkCache()
                            ConfirmClearAction.ALL_APP_CACHE -> onClearAllAppCaches()
                            ConfirmClearAction.PLAYBACK_HISTORY -> onClearPlaybackHistory()
                            ConfirmClearAction.SEARCH_HISTORY -> onClearSearchHistory()
                            ConfirmClearAction.RESET_SETTINGS -> onResetAllSettings()
                            ConfirmClearAction.CLEAR_ALL_DATA -> onClearAllAppData()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_action_button")
                ) {
                    Text(confirmLabel, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearAction = null }) {
                    Text("Cancel")
                }
            }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                    }
                )
            } else if (isSearchPageOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MikaTooltipIconButton(
                        description = "Close settings search",
                        onClick = {
                            isSearchPageOpen = false
                            searchQuery = ""
                        },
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
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (searchQuery.isNotEmpty()) accent.copy(alpha = 0.65f)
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
                                tint = if (searchQuery.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(mikaScaledIcon(18.dp))
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search settings, styles, gestures...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { searchQuery = "" }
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
                if (targetState != "hub") {
                    (slideInHorizontally(tween(170)) { it / 5 } + fadeIn(tween(150)))
                        .togetherWith(slideOutHorizontally(tween(150)) { -it / 7 } + fadeOut(tween(120)))
                } else {
                    (slideInHorizontally(tween(170)) { -it / 5 } + fadeIn(tween(150)))
                        .togetherWith(slideOutHorizontally(tween(150)) { it / 7 } + fadeOut(tween(120)))
                }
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
                val hubListState = rememberLazyListState()
                val searchableEntries = remember { buildSettingsSearchCatalog() }
                val filteredSearch = remember(searchQuery, searchableEntries) {
                    fuzzySearchSettings(searchQuery, searchableEntries)
                }
                if (currentStateKey == "search") {
                    val quickTags = remember {
                        listOf("Song Tile", "Tab Style", "Artwork Gesture", "Queue Swipe", "Blacklist", "Crossfade", "Seek Bar", "Theme")
                    }
                    MikaVerticalFastScroller(
                        listState = hubListState,
                        totalItems = filteredSearch.size + 2,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = hubListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("settings_search_page"),
                            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            item(key = "quick_chips") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(quickTags, key = { it }) { tag ->
                                        val selected = searchQuery.equals(tag, ignoreCase = true)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { searchQuery = if (selected) "" else tag },
                                            label = { Text(tag, fontWeight = FontWeight.SemiBold) }
                                        )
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
                                items(filteredSearch, key = { it.id }) { entry ->
                                    SettingsHubRow(
                                        icon = entry.icon,
                                        title = entry.title,
                                        subtitle = entry.subtitle,
                                        categoryBadge = entry.category?.badgeLabel ?: "Quick Action",
                                        onClick = {
                                            isSearchPageOpen = false
                                            searchQuery = ""
                                            when {
                                                entry.category != null -> openCategory(
                                                    entry.category,
                                                    entry.sectionKey.ifBlank { null },
                                                    entry.collapsibleGroupKey
                                                )
                                                entry.actionKey == "widget" -> onOpenWidgetSettings()
                                                entry.actionKey == "mini_player" -> onOpenMiniPlayerSettings()
                                                entry.actionKey == "full_player" -> onOpenPlayerSettings()
                                                entry.actionKey == "player_bg" -> onOpenPlayerBackground()
                                                entry.actionKey == "backup" -> onOpenBackup()
                                                entry.actionKey == "stats" -> onOpenStatistics()
                                                entry.actionKey == "listening_analytics" -> onOpenListeningAnalytics()
                                                entry.actionKey == "cache_viewer" -> onOpenCacheViewer()
                                                entry.actionKey == "about" -> onOpenAbout()
                                                entry.actionKey == "youtube" -> onOpenYouTubeSettings()
                                            }
                                        },
                                        testTag = entry.testTag
                                    )
                                }
                            }
                        }
                    }
                } else {
                    MikaVerticalFastScroller(
                        listState = hubListState,
                        totalItems = 17,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = hubListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("settings_hub_list"),
                            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Palette,
                                    title = SettingsCategory.THEME.title,
                                    subtitle = SettingsCategory.THEME.subtitle,
                                    onClick = { openCategory(SettingsCategory.THEME, null, null) },
                                    testTag = "settings_cat_theme"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Brush,
                                    title = SettingsCategory.APPEARANCE.title,
                                    subtitle = SettingsCategory.APPEARANCE.subtitle,
                                    onClick = { openCategory(SettingsCategory.APPEARANCE, null, null) },
                                    testTag = "settings_cat_appearance"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.SwapHorizontal,
                                    title = SettingsCategory.GESTURES.title,
                                    subtitle = SettingsCategory.GESTURES.subtitle,
                                    onClick = { openCategory(SettingsCategory.GESTURES, null, null) },
                                    testTag = "settings_cat_gestures"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Category,
                                    title = SettingsCategory.NAVIGATION.title,
                                    subtitle = SettingsCategory.NAVIGATION.subtitle,
                                    onClick = { openCategory(SettingsCategory.NAVIGATION, null, null) },
                                    testTag = "settings_cat_navigation"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Equalizer,
                                    title = SettingsCategory.PLAYBACK.title,
                                    subtitle = SettingsCategory.PLAYBACK.subtitle,
                                    onClick = { openCategory(SettingsCategory.PLAYBACK, null, null) },
                                    testTag = "settings_cat_playback"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Folder,
                                    title = SettingsCategory.LIBRARY.title,
                                    subtitle = SettingsCategory.LIBRARY.subtitle,
                                    onClick = { openCategory(SettingsCategory.LIBRARY, null, null) },
                                    testTag = "settings_cat_library"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.VideoLinear,
                                    title = SettingsCategory.VIDEO.title,
                                    subtitle = SettingsCategory.VIDEO.subtitle,
                                    onClick = { openCategory(SettingsCategory.VIDEO, null, null) },
                                    testTag = "settings_cat_video"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Cleaning,
                                    title = SettingsCategory.STORAGE.title,
                                    subtitle = SettingsCategory.STORAGE.subtitle,
                                    onClick = { openCategory(SettingsCategory.STORAGE, null, null) },
                                    testTag = "settings_cat_storage"
                                )
                            }

                            item {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }

                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.MusicPlay,
                                    title = "Mini Player",
                                    subtitle = if (settings.miniPlayerConfig.enableMicroMiniPlayer) {
                                        "Micro: ${settings.miniPlayerConfig.microStyle.label}"
                                    } else {
                                        settings.miniPlayerConfig.style.label
                                    },
                                    onClick = onOpenMiniPlayerSettings,
                                    testTag = "settings_hub_mini_player"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.StyleTune,
                                    title = "Player",
                                    subtitle = "${settings.fullPlayerConfig.visualizerStyle.label} · Layout & Effects",
                                    onClick = onOpenPlayerSettings,
                                    testTag = "settings_hub_player"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.HomeLinear,
                                    title = "Home Screen Widget",
                                    onClick = onOpenWidgetSettings,
                                    testTag = "settings_hub_widget"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Database,
                                    title = "Cache Viewer",
                                    subtitle = Formatters.formatFileSize(maxOf(cacheSizeBytes, cacheBreakdown.totalBytes)),
                                    onClick = onOpenCacheViewer,
                                    testTag = "settings_hub_cache_viewer"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.BackupUpload,
                                    title = "Backup & Restore",
                                    onClick = onOpenBackup,
                                    testTag = "settings_hub_backup"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Chart,
                                    title = "Statistics",
                                    onClick = onOpenStatistics,
                                    testTag = "settings_hub_stats"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.PresentionChart,
                                    title = "Listening Analytics",
                                    subtitle = "7-day pulse, codec efficiency & leaderboards",
                                    onClick = onOpenListeningAnalytics,
                                    testTag = "settings_hub_listening_analytics"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = Icons.Rounded.SmartDisplay,
                                    title = "YouTube",
                                    subtitle = "Playback quality, privacy & cache storage",
                                    onClick = onOpenYouTubeSettings,
                                    testTag = "settings_hub_youtube"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.InfoCircle,
                                    title = "About",
                                    onClick = onOpenAbout,
                                    testTag = "settings_hub_about"
                                )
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
                            "color_extras" to 2
                        )
                        SettingsCategory.APPEARANCE -> mapOf(
                            "launcher_icon" to 0,
                            "typography_sizing" to 1,
                            "library_tab_style" to 2,
                            "playing_highlight_style" to 3,
                            "song_tile_style" to 4,
                            "playback_icons" to 5,
                            "list_display" to 6,
                            "home_customization" to 7,
                            "home_sections" to 7,
                            "statistics_layout" to 8,
                            "stats_sections" to 8
                        )
                        SettingsCategory.GESTURES -> mapOf(
                            "player_artwork_gestures" to 0,
                            "list_artwork_gestures" to 1,
                            "track_swipe" to 2,
                            "queue_swipe" to 3
                        )
                        SettingsCategory.NAVIGATION -> mapOf(
                            "bottom_nav" to 0,
                            "bottom_destinations" to 0,
                            "visible_tabs" to 1,
                            "visible_tabs_list" to 1,
                            "tab_actions" to 2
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
                            "cache_viewer" to 0,
                            "cache_history" to 1,
                            "reset_data" to 2
                        )
                    }
                }
                LaunchedEffect(activeCategory, pendingHighlightKey) {
                    val targetKey = pendingHighlightKey
                    if (!targetKey.isNullOrBlank()) {
                        val targetIndex = sectionIndexMap[targetKey]
                        if (targetIndex != null) {
                            detailListState.animateScrollToItem(targetIndex)
                            activeHighlightKey = when (targetKey) {
                                "home_sections" -> "home_customization"
                                "stats_sections" -> "statistics_layout"
                                "bottom_destinations" -> "bottom_nav"
                                "visible_tabs_list" -> "visible_tabs"
                                else -> targetKey
                            }
                            delay(2200L)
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
                    LazyColumn(
                        state = detailListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("settings_category_detail"),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 120.dp),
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
                                onSetApplyColorOnPlayer = onSetApplyColorOnPlayer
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
                                onSetLibraryTabStyle = onSetLibraryTabStyle,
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
                                onSetShowStatisticsFeature = onSetShowStatisticsFeature,
                                onOpenListeningAnalytics = onOpenListeningAnalytics,
                                onResetStatsSectionLayout = onResetStatsSectionLayout,
                                onToggleStatsSectionHidden = onToggleStatsSectionHidden,
                                onMoveStatsSection = onMoveStatsSection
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
                            SettingsCategory.NAVIGATION -> settingsNavigationCategoryItems(
                                settings = settings,
                                accent = accent,
                                activeHighlightKey = activeHighlightKey,
                                pendingExpandGroupKey = pendingExpandGroupKey,
                                onConsumedExpandKey = { pendingExpandGroupKey = null },
                                onSetShowBottomNavBar = onSetShowBottomNavBar,
                                onSetBottomNavMode = onSetBottomNavMode,
                                onSetBottomNavStyle = onSetBottomNavStyle,
                                onToggleBottomNavDestHidden = onToggleBottomNavDestHidden,
                                onMoveBottomNavDest = onMoveBottomNavDest,
                                onSetHideTopLibraryTabs = onSetHideTopLibraryTabs,
                                onToggleTabEnabled = onToggleTabEnabled,
                                onMoveTab = onMoveTab,
                                onSetDefaultTab = onSetDefaultTab,
                                onSetTabActions = onSetTabActions
                            )
                            SettingsCategory.PLAYBACK -> settingsPlaybackCategoryItems(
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
                                onSetMinDurationSec = onSetMinDurationSec,
                                onSetMinFileSizeKb = onSetMinFileSizeKb,
                                onSetShowLyricsBadges = onSetShowLyricsBadges,
                                onScanDuplicates = onScanDuplicates,
                                onDeleteDuplicateSong = onDeleteDuplicateSong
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
                                onSetVideoOrientationMode = onSetVideoOrientationMode
                            )
                            SettingsCategory.STORAGE -> settingsStorageCategoryItems(
                                cacheSizeBytes = cacheSizeBytes,
                                cacheBreakdown = cacheBreakdown,
                                accent = accent,
                                activeHighlightKey = activeHighlightKey,
                                onRefreshCacheBreakdown = onRefreshCacheBreakdown,
                                onRequestClearAction = { pendingClearAction = it },
                                onOpenCacheViewer = onOpenCacheViewer
                            )
                        }
                    }
                }
            }
        }
    }
}
