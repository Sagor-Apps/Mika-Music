package com.example.ui.screens

import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.repository.MusicRepository
import com.example.media.MediaScanner
import com.example.model.AccentPalette
import com.example.model.AppIconPreset
import com.example.model.AppSettings
import com.example.model.ArtworkGestureAction
import com.example.model.BackgroundEffect
import com.example.model.BottomNavDest
import com.example.model.BottomNavMode
import com.example.model.BottomNavStyle
import androidx.compose.animation.AnimatedContent
import com.example.model.CrossfadeStyle
import com.example.model.GradientStyle
import com.example.model.HomeSectionId
import com.example.model.LibraryTabStyle
import com.example.model.MainTab
import com.example.model.MikaFontOption
import com.example.model.PlaybackIconStyle
import com.example.model.PlayingTrackHighlightStyle
import com.example.model.SeekBarStyle
import com.example.model.Song
import com.example.model.SongTileStyle
import com.example.model.StatsSectionId
import com.example.model.TabLongPressAction
import com.example.model.TabTapAction
import com.example.model.ThemeMode
import com.example.model.TrackSwipeAction
import com.example.ui.components.MikaGlassSurface
import com.example.ui.components.MikaScreenHeader
import com.example.ui.components.MikaSeekBar
import com.example.ui.components.MikaTooltipIconButton
import com.example.ui.components.MikaVerticalFastScroller
import com.example.ui.icons.MikaIcons
import com.example.ui.theme.LocalMikaColors
import com.example.ui.theme.mikaScaledIcon
import com.example.ui.theme.resolveMikaFontFamily
import com.example.util.Formatters
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

private enum class SettingsCategory(
    val title: String,
    val subtitle: String
) {
    THEME("Theme", "Theme mode, colors & gradients"),
    CUSTOMIZATION("Customization", "App icons, text size, effects, seek bars & gestures"),
    NAVIGATION("Navigation & Tabs", "Bottom bar, visible tabs & tap actions"),
    PLAYBACK("Playback & Audio", "Gapless, crossfade, mixing & skip step"),
    LIBRARY("Library & Filters", "Rescan, folders, blacklist & duplicates"),
    STORAGE("Storage & History", "Cache management & history")
}

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val category: SettingsCategory? = null,
    val actionKey: String = "",
    val sectionKey: String = ""
)

private data class FontScalePreset(
    val label: String,
    val scale: Float
)

private val fontScalePresets = listOf(
    FontScalePreset("Compact", 0.90f),
    FontScalePreset("Default", 0.95f),
    FontScalePreset("Normal", 1.00f),
    FontScalePreset("Large", 1.12f),
    FontScalePreset("Extra Large", 1.22f)
)

private enum class ConfirmClearAction {
    ARTWORK_CACHE,
    ALL_APP_CACHE,
    PLAYBACK_HISTORY,
    SEARCH_HISTORY,
    RESET_SETTINGS,
    CLEAR_ALL_DATA
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    cacheSizeBytes: Long,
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
    onOpenPlayerStyleStudio: () -> Unit = {},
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
    onMoveBottomNavDest: (BottomNavDest, Int) -> Unit = { _, _ -> },
    onToggleBottomNavDestHidden: (BottomNavDest) -> Unit = {},
    onSetAutoScan: (Boolean?, Boolean?) -> Unit = { _, _ -> },
    onSetAppIconScale: (Float) -> Unit = {},
    onSetAppIconPreset: (AppIconPreset) -> Unit = {},
    onPickCustomAppIcon: () -> Unit = {},
    onSetSeekBarStyle: (SeekBarStyle) -> Unit = {},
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
    onSetHideStatusBar: (Boolean) -> Unit = {},
    onResetAllSettings: () -> Unit = {},
    onClearAllAppData: () -> Unit = {},
    isDrawerOpen: Boolean = false,
    initialCategoryName: String? = null,
    initialHighlightKey: String? = null,
    onOpenCategory: ((String, String?) -> Unit)? = null
) {
    val routeCategory = remember(initialCategoryName) {
        initialCategoryName?.let { name -> SettingsCategory.entries.firstOrNull { it.name == name } }
    }
    var localSelectedCategory by rememberSaveable(
        initialCategoryName,
        stateSaver = Saver(
            save = { it?.name },
            restore = { saved ->
                saved?.let { name -> SettingsCategory.entries.firstOrNull { it.name == name } }
            }
        )
    ) { mutableStateOf(routeCategory) }
    val selectedCategory = if (onOpenCategory != null) routeCategory else localSelectedCategory
    var isSearchPageOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingHighlightKey by remember(initialHighlightKey) { mutableStateOf(initialHighlightKey) }
    var activeHighlightKey by remember { mutableStateOf<String?>(null) }

    val openCategory: (SettingsCategory, String?) -> Unit = { cat, highlightKey ->
        if (onOpenCategory != null) {
            onOpenCategory(cat.name, highlightKey)
        } else {
            pendingHighlightKey = highlightKey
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
                "Removes cached artwork, waveforms, video thumbnails, and image cache (${Formatters.formatFileSize(cacheSizeBytes)}).",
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
                val searchableEntries = remember {
                    listOf(
                        SettingsSearchEntry("Theme Mode", "Dark, Light or System", "theme dark light system mode", MikaIcons.Palette, SettingsCategory.THEME, sectionKey = "theme_colors"),
                        SettingsSearchEntry("Accent Color", "Preset or custom color picker", "accent color custom picker", MikaIcons.Palette, SettingsCategory.THEME, sectionKey = "theme_colors"),
                        SettingsSearchEntry("Gradients", "Linear & aurora surface styles", "gradient surface player style linear aurora", MikaIcons.Palette, SettingsCategory.THEME, sectionKey = "gradients"),
                        SettingsSearchEntry("Auto Coloring & Color Targets", "Match artwork, wallpaper, pitch black & targets", "auto coloring palette artwork tint apply app player pitch black wallpaper", MikaIcons.Palette, SettingsCategory.THEME, sectionKey = "color_extras"),
                        SettingsSearchEntry("Launcher App Icon", "Switch presets or pick icon from storage", "app icon preset custom aurora violet mono crystal classic mika girl", MikaIcons.MagicPen, SettingsCategory.CUSTOMIZATION, sectionKey = "launcher_icon"),
                        SettingsSearchEntry("Font Style, Size & Corners", "Change general & heading fonts, scale text, icons & corners", "font style general font heading font merienda quicksand archivo rubik wallpoet nunito font size text scale typography app icon size corner border radius rounded", MikaIcons.Lyrics, SettingsCategory.CUSTOMIZATION, sectionKey = "typography_sizing"),
                        SettingsSearchEntry("Library Top Tab Style", "Floating pills, underline, glass, segmented or outline tabs", "library tab style pills underline glass segmented outline top tabs", MikaIcons.Category, SettingsCategory.CUSTOMIZATION, sectionKey = "library_tab_style"),
                        SettingsSearchEntry("Now Playing Highlight Style", "Aurora glow, accent bar, frosted pill, neon or tint", "now playing highlight track style active song glow bar neon tint", MikaIcons.MusicPlay, SettingsCategory.CUSTOMIZATION, sectionKey = "playing_highlight_style"),
                        SettingsSearchEntry("Song Tile Style", "Classic list, elevated card, glass capsule, compact & showcase", "song tile track row layout card glass compact dense showcase style", MikaIcons.MusicNote, SettingsCategory.CUSTOMIZATION, sectionKey = "song_tile_style"),
                        SettingsSearchEntry("Playback Control Icons", "Normal, broken, outline, capsule & minimal", "playback icon style normal broken outline capsule play pause", MikaIcons.PlayLinear, SettingsCategory.CUSTOMIZATION, sectionKey = "playback_icons"),
                        SettingsSearchEntry("Seek Bar Styles", "Capsule, waveform, live flow, wavy or minimal glow", "seek bar slider style waveform live flow wavy pulse minimal glow", MikaIcons.SliderHorizontal, SettingsCategory.CUSTOMIZATION, sectionKey = "seek_bar_style"),
                        SettingsSearchEntry("Track List & Swipe Gestures", "Enable swipe gestures, queue swipe, artwork & like button", "swipe left right enable track queue gesture action like button actual artwork ratio lists drawer", MikaIcons.SwapHorizontal, SettingsCategory.CUSTOMIZATION, sectionKey = "list_swipe"),
                        SettingsSearchEntry("Home Screen Layout", "Greeting banner, show/hide & reorder Home sections", "home greeting sections videos mixes layout reorder hide", MikaIcons.HomeLinear, SettingsCategory.CUSTOMIZATION, sectionKey = "home_customization"),
                        SettingsSearchEntry("Statistics Layout", "Toggle header Statistics button, show, hide or reorder cards", "statistics stats layout header button hide reorder visibility cards", MikaIcons.Chart, SettingsCategory.CUSTOMIZATION, sectionKey = "statistics_layout"),
                        SettingsSearchEntry("Visual Effects, Status Bar & Gestures", "Blur, glow, parallax, hide status bar & seasonal effects", "blur glow parallax snow sakura status bar hide fullscreen artwork tap gesture customization", MikaIcons.Star, SettingsCategory.CUSTOMIZATION, sectionKey = "visual_effects"),
                        SettingsSearchEntry("Artwork Gestures", "Double-tap lyrics, tap & long-press artwork actions", "artwork gestures double tap lyrics long press", MikaIcons.Disc, SettingsCategory.CUSTOMIZATION, sectionKey = "artwork_gestures"),
                        SettingsSearchEntry("Bottom Navigation Bar", "Toggle bottom bar, destinations vs library tabs & dock style", "bottom navigation bar library tabs style capsule pill classic minimal video home folders", MikaIcons.Category, SettingsCategory.NAVIGATION, sectionKey = "bottom_nav"),
                        SettingsSearchEntry("Visible Tabs & Top Bar", "Hide top tabs, reorder tabs & default startup tab", "tabs order visible hide top startup tab", MikaIcons.Category, SettingsCategory.NAVIGATION, sectionKey = "visible_tabs"),
                        SettingsSearchEntry("Tab Interaction Actions", "Configure tab tap & long-press actions", "tab tap long press shuffle scroll top customize", MikaIcons.Category, SettingsCategory.NAVIGATION, sectionKey = "tab_actions"),
                        SettingsSearchEntry("Gapless, Crossfade & Mixing", "Skip silence, fade curve, play/pause fade & seek step", "gapless crossfade fade play pause skip interval silence remember", MikaIcons.Equalizer, SettingsCategory.PLAYBACK, sectionKey = "playback_audio"),
                        SettingsSearchEntry("Session & Audio Focus", "Remember last position & simultaneous playback", "remember last position audio focus simultaneous other apps", MikaIcons.MusicNote, SettingsCategory.PLAYBACK, sectionKey = "session_focus"),
                        SettingsSearchEntry("Auto-Scan & Folders", "Startup scan, audio/video auto-scan, library videos & .nomedia", "auto scan startup audio video include videos library hierarchy subfolder nomedia album artwork", MikaIcons.Folder, SettingsCategory.LIBRARY, sectionKey = "auto_scan_folders"),
                        SettingsSearchEntry("Library Filters & Excluded Folders", "Rescan, excluded folders, min duration & file size", "exclude folder rescan duration file size lyrics badges", MikaIcons.Filter, SettingsCategory.LIBRARY, sectionKey = "indexing_filters"),
                        SettingsSearchEntry("Extension Blacklist", "Exclude specific audio extensions from library scans", "extension blacklist amr 3gp mid wma ogg filter ignore", MikaIcons.FolderExclude, SettingsCategory.LIBRARY, sectionKey = "extension_blacklist"),
                        SettingsSearchEntry("Duplicate File Detector", "Find and remove duplicate tracks", "duplicate file detector clean storage", MikaIcons.Copy, SettingsCategory.LIBRARY, sectionKey = "duplicate_detector"),
                        SettingsSearchEntry("Cache & History", "Clear all app cache, artwork cache or history", "cache clear all artwork history search playback", MikaIcons.Cleaning, SettingsCategory.STORAGE, sectionKey = "cache_history"),
                        SettingsSearchEntry("Reset & Data Management", "Reset all settings or wipe app data", "reset default clear all data storage", MikaIcons.Refresh, SettingsCategory.STORAGE, sectionKey = "reset_data"),
                        SettingsSearchEntry("Player Style Studio", "Customize Mini Player, Micro Mini Player & Full Player styles", "mini player micro mini player compact full player style visualizer vinyl classic", MikaIcons.StyleTune, actionKey = "player_style"),
                        SettingsSearchEntry("Home Screen Widget", "Customize home screen widget & preview", "widget home screen style controls preview", MikaIcons.HomeLinear, actionKey = "widget"),
                        SettingsSearchEntry("Player Background", "Mesh gradient, ambient lights, bokeh or photo", "player background mesh bokeh vignette custom photo", MikaIcons.Palette, actionKey = "player_bg"),
                        SettingsSearchEntry("Backup & Restore", "ZIP backups in Internal Storage/Mika/Backups", "backup restore export import location zip", MikaIcons.BackupUpload, actionKey = "backup"),
                        SettingsSearchEntry("Statistics", "Listening insights & breakdown", "statistics stats top tracks", MikaIcons.Chart, actionKey = "stats"),
                        SettingsSearchEntry("Listening Analytics", "7-day pulse, codec efficiency & leaderboards", "listening analytics 7 day streak codec efficiency leaderboard", MikaIcons.PresentionChart, actionKey = "listening_analytics"),
                        SettingsSearchEntry("About", "Support, app info, share logs & version", "about developer sagor support email github share logs app info", MikaIcons.InfoCircle, actionKey = "about")
                    )
                }
                val filteredSearch = remember(searchQuery, searchableEntries) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) searchableEntries
                    else searchableEntries.filter {
                        it.title.lowercase().contains(q) ||
                            it.subtitle.lowercase().contains(q) ||
                            it.keywords.lowercase().contains(q) ||
                            it.category?.title?.lowercase()?.contains(q) == true
                    }
                }
                if (currentStateKey == "search") {
                    val quickTags = remember {
                        listOf("Song Tile", "Tab Style", "Highlight", "Swipe", "Blacklist", "Crossfade", "Seek Bar", "Theme")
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
                                items(filteredSearch, key = { "${it.title}_${it.sectionKey}" }) { entry ->
                                    SettingsHubRow(
                                        icon = entry.icon,
                                        title = entry.title,
                                        subtitle = entry.subtitle,
                                        categoryBadge = entry.category?.title ?: "Quick Action",
                                        onClick = {
                                            isSearchPageOpen = false
                                            searchQuery = ""
                                            when {
                                                entry.category != null -> openCategory(entry.category, entry.sectionKey.ifBlank { null })
                                                entry.actionKey == "widget" -> onOpenWidgetSettings()
                                                entry.actionKey == "player_style" -> onOpenPlayerStyleStudio()
                                                entry.actionKey == "player_bg" -> onOpenPlayerBackground()
                                                entry.actionKey == "backup" -> onOpenBackup()
                                                entry.actionKey == "stats" -> onOpenStatistics()
                                                entry.actionKey == "listening_analytics" -> onOpenListeningAnalytics()
                                                entry.actionKey == "about" -> onOpenAbout()
                                            }
                                        },
                                        testTag = "settings_search_result_${entry.title.lowercase().replace(" ", "_")}"
                                    )
                                }
                            }
                        }
                    }
                } else {
                    MikaVerticalFastScroller(
                        listState = hubListState,
                        totalItems = 12,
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
                                    onClick = { openCategory(SettingsCategory.THEME, null) },
                                    testTag = "settings_cat_theme"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Brush,
                                    title = SettingsCategory.CUSTOMIZATION.title,
                                    subtitle = SettingsCategory.CUSTOMIZATION.subtitle,
                                    onClick = { openCategory(SettingsCategory.CUSTOMIZATION, null) },
                                    testTag = "settings_cat_customization"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Category,
                                    title = SettingsCategory.NAVIGATION.title,
                                    subtitle = SettingsCategory.NAVIGATION.subtitle,
                                    onClick = { openCategory(SettingsCategory.NAVIGATION, null) },
                                    testTag = "settings_cat_navigation"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Equalizer,
                                    title = SettingsCategory.PLAYBACK.title,
                                    subtitle = SettingsCategory.PLAYBACK.subtitle,
                                    onClick = { openCategory(SettingsCategory.PLAYBACK, null) },
                                    testTag = "settings_cat_playback"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Folder,
                                    title = SettingsCategory.LIBRARY.title,
                                    subtitle = SettingsCategory.LIBRARY.subtitle,
                                    onClick = { openCategory(SettingsCategory.LIBRARY, null) },
                                    testTag = "settings_cat_library"
                                )
                            }
                            item {
                                SettingsHubRow(
                                    icon = MikaIcons.Cleaning,
                                    title = SettingsCategory.STORAGE.title,
                                    subtitle = SettingsCategory.STORAGE.subtitle,
                                    onClick = { openCategory(SettingsCategory.STORAGE, null) },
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
                                    icon = MikaIcons.StyleTune,
                                    title = "Player Style Studio",
                                    subtitle = "Mini: ${settings.miniPlayerConfig.style.label} · Full: ${settings.fullPlayerConfig.style.label}",
                                    onClick = onOpenPlayerStyleStudio,
                                    testTag = "settings_hub_player_style"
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
                        SettingsCategory.CUSTOMIZATION -> mapOf(
                            "launcher_icon" to 0,
                            "typography_sizing" to 1,
                            "library_tab_style" to 2,
                            "playing_highlight_style" to 3,
                            "song_tile_style" to 4,
                            "playback_icons" to 5,
                            "seek_bar_style" to 6,
                            "list_swipe" to 7,
                            "home_customization" to 8,
                            "statistics_layout" to 9,
                            "studios" to 10,
                            "visual_effects" to 11,
                            "artwork_gestures" to 12
                        )
                        SettingsCategory.NAVIGATION -> mapOf(
                            "bottom_nav" to 0,
                            "visible_tabs" to 1,
                            "tab_actions" to 2
                        )
                        SettingsCategory.PLAYBACK -> mapOf(
                            "playback_audio" to 0,
                            "session_focus" to 1
                        )
                        SettingsCategory.LIBRARY -> mapOf(
                            "auto_scan_folders" to 0,
                            "indexing_filters" to 1,
                            "extension_blacklist" to 1,
                            "duplicate_detector" to 2
                        )
                        SettingsCategory.STORAGE -> mapOf(
                            "cache_history" to 0,
                            "reset_data" to 1
                        )
                    }
                }
                LaunchedEffect(activeCategory, pendingHighlightKey) {
                    val targetKey = pendingHighlightKey
                    if (!targetKey.isNullOrBlank()) {
                        val targetIndex = sectionIndexMap[targetKey]
                        if (targetIndex != null) {
                            detailListState.animateScrollToItem(targetIndex)
                            activeHighlightKey = targetKey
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
                            SettingsCategory.THEME -> {
                                item {
                                    SettingsSectionCard(
                                        title = "Theme & Colors",
                                        highlighted = activeHighlightKey == "theme_colors"
                                    ) {
                                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ThemeMode.entries.forEach { mode ->
                                                val selected = settings.themeMode == mode
                                                val modeIcon = when (mode) {
                                                    ThemeMode.DARK -> MikaIcons.Moon
                                                    ThemeMode.LIGHT -> MikaIcons.Sun
                                                    ThemeMode.SYSTEM -> MikaIcons.SystemTheme
                                                }
                                                val shortLabel = mode.label
                                                    .replace(" Mode", "")
                                                    .replace(" Default", "")
                                                Surface(
                                                    onClick = { onSetThemeMode(mode) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) {
                                                        accent.copy(alpha = 0.16f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                                                    },
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("theme_mode_${mode.name}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (selected) accent else MaterialTheme.colorScheme.surface
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = modeIcon,
                                                                contentDescription = mode.label,
                                                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(mikaScaledIcon(18.dp))
                                                            )
                                                        }
                                                        Text(
                                                            text = shortLabel,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Accent Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                if (settings.autoColoring) {
                                                    Text(
                                                        text = "Manual fallback when paused or untagged",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            TextButton(
                                                onClick = { showCustomColorPicker = !showCustomColorPicker },
                                                modifier = Modifier.testTag("toggle_custom_color_picker")
                                            ) {
                                                Icon(MikaIcons.Palette, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (showCustomColorPicker) "Hide Picker" else "Color Picker",
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("accent_color_row")
                                        ) {
                                            items(AccentPalette.options, key = { it.id }) { option ->
                                                val selected = settings.accentColorId == option.id
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .width(66.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable { onSetAccentColor(option.id) }
                                                        .padding(vertical = 4.dp)
                                                        .testTag("accent_${option.id}")
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .background(option.color)
                                                            .then(
                                                                if (selected) {
                                                                    Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                                                } else Modifier
                                                            )
                                                    ) {
                                                        if (selected) {
                                                            Icon(
                                                                imageVector = MikaIcons.Check,
                                                                contentDescription = option.name,
                                                                tint = if (option.color.luminance() > 0.56f) Color(0xFF0A0F1A) else Color.White,
                                                                modifier = Modifier.size(mikaScaledIcon(22.dp))
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.height(5.dp))
                                                    Text(
                                                        text = option.name.substringBefore(" "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            item(key = "custom_color_chip") {
                                                val isCustomSelected = settings.accentColorId == "custom"
                                                val customPreview = if (settings.customAccentArgb != 0L) {
                                                    Color(settings.customAccentArgb.toInt())
                                                } else {
                                                    accent
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .width(66.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable {
                                                            showCustomColorPicker = true
                                                            if (settings.customAccentArgb != 0L) {
                                                                onSetCustomAccentColor(settings.customAccentArgb)
                                                            }
                                                        }
                                                        .padding(vertical = 4.dp)
                                                        .testTag("accent_custom")
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (settings.customAccentArgb != 0L) {
                                                                    Brush.linearGradient(listOf(customPreview, customPreview))
                                                                } else {
                                                                    Brush.sweepGradient(
                                                                        listOf(
                                                                            Color(0xFFEF4444),
                                                                            Color(0xFFF59E0B),
                                                                            Color(0xFF10B981),
                                                                            Color(0xFF1E88FF),
                                                                            Color(0xFF8B5CF6),
                                                                            Color(0xFFEF4444)
                                                                        )
                                                                    )
                                                                }
                                                            )
                                                            .then(
                                                                if (isCustomSelected) {
                                                                    Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                                                } else Modifier
                                                            )
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isCustomSelected) MikaIcons.Check else MikaIcons.Palette,
                                                            contentDescription = "Custom Color Picker",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }
                                                    Spacer(Modifier.height(5.dp))
                                                    Text(
                                                        text = "Custom",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isCustomSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (isCustomSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        if (showCustomColorPicker) {
                                            val initialColorInt = if (settings.customAccentArgb != 0L) {
                                                settings.customAccentArgb.toInt()
                                            } else {
                                                accent.toArgb()
                                            }
                                            AccentColorPickerCard(
                                                initialColorInt = initialColorInt,
                                                onApplyColor = { argbLong ->
                                                    onSetCustomAccentColor(argbLong)
                                                }
                                            )
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Gradients",
                                        highlighted = activeHighlightKey == "gradients"
                                    ) {
                                        Text("Gradient Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(GradientStyle.entries) { style ->
                                                FilterChip(
                                                    selected = settings.gradientStyle == style,
                                                    onClick = { onSetGradientStyle(style) },
                                                    label = { Text(style.label, fontWeight = FontWeight.Bold) }
                                                )
                                            }
                                        }
                                        Text(
                                            text = when (settings.gradientStyle) {
                                                GradientStyle.NONE -> "Flat crisp M3 surfaces without gradient overlays."
                                                GradientStyle.SUBTLE_LINEAR -> "Smooth diagonal sheen tuned from your accent hue."
                                                GradientStyle.AURORA_DUAL -> "Rich multi-point ambient blend reacting to artwork & theme."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        SettingsSwitchRow(
                                            title = "Gradient on Mini-Player",
                                            checked = settings.applyGradientToMiniPlayer,
                                            onCheckedChange = {
                                                onSetGradientTargets(
                                                    it,
                                                    settings.applyGradientToFullPlayer,
                                                    settings.applyGradientToSurfaces
                                                )
                                            }
                                        )
                                        SettingsSwitchRow(
                                            title = "Gradient on Full-Screen Player",
                                            checked = settings.applyGradientToFullPlayer,
                                            onCheckedChange = {
                                                onSetGradientTargets(
                                                    settings.applyGradientToMiniPlayer,
                                                    it,
                                                    settings.applyGradientToSurfaces
                                                )
                                            }
                                        )
                                        SettingsSwitchRow(
                                            title = "Gradient on Library Cards",
                                            checked = settings.applyGradientToSurfaces,
                                            onCheckedChange = {
                                                onSetGradientTargets(
                                                    settings.applyGradientToMiniPlayer,
                                                    settings.applyGradientToFullPlayer,
                                                    it
                                                )
                                            }
                                        )
                                    }
                                }

                                item {
                                    HighlightableSectionWrapper(highlighted = activeHighlightKey == "color_extras") {
                                        ColorAndThemeExtrasCard(
                                            settings = settings,
                                            onToggleAutoColoring = onSetAutoColoring,
                                            onTogglePickColorsFromWallpaper = onSetPickColorsFromWallpaper,
                                            onToggleForceMiniPlayerTrackColors = onSetForceMiniPlayerTrackColors,
                                            onToggleUsePitchBlack = onSetUsePitchBlack,
                                            onOpenLightColorPicker = { activeDefaultColorTarget = 1 },
                                            onOpenDarkColorPicker = { activeDefaultColorTarget = 2 },
                                            onToggleApplyColorOnApp = onSetApplyColorOnApp,
                                            onToggleApplyColorOnPlayer = onSetApplyColorOnPlayer
                                        )
                                    }
                                }
                            }

                            SettingsCategory.CUSTOMIZATION -> {
                                item {
                                    SettingsSectionCard(
                                        title = "Launcher App Icon",
                                        highlighted = activeHighlightKey == "launcher_icon"
                                    ) {
                                        Text(
                                            text = "Choose an app icon preset or import a custom image from storage.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(AppIconPreset.entries, key = { it.name }) { preset ->
                                                val selected = settings.appIconPreset == preset
                                                val previewRes = when (preset) {
                                                    AppIconPreset.HEADPHONE_M -> R.drawable.ic_app_preset_headphone
                                                    AppIconPreset.AURORA_GLASS -> R.drawable.ic_app_preset_aurora
                                                    AppIconPreset.MONO_OUTLINE -> R.drawable.ic_app_preset_mono
                                                    AppIconPreset.VIOLET_LINE -> R.drawable.ic_app_preset_violet
                                                    AppIconPreset.MIKA_GIRL -> R.drawable.ic_app_preset_mika_girl
                                                    AppIconPreset.CUSTOM -> R.drawable.ic_app_preset_headphone
                                                }
                                                Surface(
                                                    onClick = {
                                                        if (preset == AppIconPreset.CUSTOM) {
                                                            onPickCustomAppIcon()
                                                        } else {
                                                            onSetAppIconPreset(preset)
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .width(102.dp)
                                                        .testTag("app_icon_preset_${preset.name.lowercase()}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(10.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(52.dp)
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            val customBitmap = remember(preset, settings.customAppIconPath) {
                                                                if (preset == AppIconPreset.CUSTOM && settings.customAppIconPath.isNotBlank()) {
                                                                    runCatching {
                                                                        BitmapFactory.decodeFile(settings.customAppIconPath)?.asImageBitmap()
                                                                    }.getOrNull()
                                                                } else null
                                                            }
                                                            if (preset == AppIconPreset.CUSTOM && customBitmap == null) {
                                                                Icon(
                                                                    imageVector = MikaIcons.AddCircle,
                                                                    contentDescription = "Pick custom app icon",
                                                                    tint = accent,
                                                                    modifier = Modifier.size(24.dp)
                                                                )
                                                            } else if (customBitmap != null) {
                                                                Image(
                                                                    bitmap = customBitmap,
                                                                    contentDescription = preset.label,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.fillMaxSize()
                                                                )
                                                            } else {
                                                                Image(
                                                                    painter = painterResource(id = previewRes),
                                                                    contentDescription = preset.label,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.fillMaxSize()
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            text = preset.label,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (settings.customAppIconPath.isNotBlank()) {
                                            Text(
                                                text = "Custom icon ready · Tap 'From Storage' to change",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent
                                            )
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Typography, Sizing & Corners",
                                        highlighted = activeHighlightKey == "typography_sizing"
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "General App Font",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = settings.generalFont.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(MikaFontOption.entries, key = { "gen_${it.name}" }) { fontOpt ->
                                                val selected = settings.generalFont == fontOpt
                                                val fontFam = remember(fontOpt) { resolveMikaFontFamily(fontOpt) }
                                                Surface(
                                                    onClick = { onSetGeneralFont(fontOpt) },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .width(126.dp)
                                                        .testTag("general_font_${fontOpt.name.lowercase()}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            text = "Aa Bb · Mika",
                                                            fontFamily = fontFam,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 15.sp,
                                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = fontOpt.label,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "App Heading Font",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = settings.headingFont.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(MikaFontOption.entries, key = { "head_${it.name}" }) { fontOpt ->
                                                val selected = settings.headingFont == fontOpt
                                                val fontFam = remember(fontOpt) { resolveMikaFontFamily(fontOpt) }
                                                Surface(
                                                    onClick = { onSetHeadingFont(fontOpt) },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .width(126.dp)
                                                        .testTag("heading_font_${fontOpt.name.lowercase()}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            text = "Mika Player",
                                                            fontFamily = fontFam,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 16.sp,
                                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = fontOpt.label,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(MikaIcons.Lyrics, null, tint = accent, modifier = Modifier.size(mikaScaledIcon(20.dp)))
                                                Text("Font Size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            }
                                            Text(
                                                text = "${(settings.fontScale * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(fontScalePresets, key = { it.label }) { preset ->
                                                val selected = abs(settings.fontScale - preset.scale) < 0.03f
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { onSetFontScale(preset.scale) },
                                                    label = { Text(preset.label, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.testTag("font_scale_${preset.label.lowercase().replace(" ", "_")}")
                                                )
                                            }
                                        }
                                        CompactSlimSlider(
                                            value = settings.fontScale,
                                            onValueChange = { raw ->
                                                val snapped = kotlin.math.round(raw * 20f) / 20f
                                                onSetFontScale(snapped.coerceIn(0.85f, 1.30f))
                                            },
                                            valueRange = 0.85f..1.30f,
                                            accentColor = accent,
                                            modifier = Modifier.testTag("font_scale_slider")
                                        )

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    MikaIcons.MagicPen,
                                                    null,
                                                    tint = accent,
                                                    modifier = Modifier.size(mikaScaledIcon(20.dp))
                                                )
                                                Text(
                                                    text = "App Icon Size",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "${(settings.appIconScale * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        val iconPresets = listOf(
                                            "Compact" to 0.85f,
                                            "Default" to 0.95f,
                                            "Normal" to 1.00f,
                                            "Large" to 1.15f,
                                            "XL" to 1.25f
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(iconPresets, key = { it.first }) { (label, scaleVal) ->
                                                val selected = abs(settings.appIconScale - scaleVal) < 0.03f
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { onSetAppIconScale(scaleVal) },
                                                    label = { Text(label, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.testTag("icon_scale_${label.lowercase()}")
                                                )
                                            }
                                        }
                                        CompactSlimSlider(
                                            value = settings.appIconScale,
                                            onValueChange = { raw ->
                                                val snapped = kotlin.math.round(raw * 20f) / 20f
                                                onSetAppIconScale(snapped.coerceIn(0.80f, 1.30f))
                                            },
                                            valueRange = 0.80f..1.30f,
                                            accentColor = accent,
                                            modifier = Modifier.testTag("app_icon_scale_slider")
                                        )

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Corner Border Radius", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${settings.cornerRadiusDp}dp",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = accent
                                            )
                                        }
                                        val radiusPresets = listOf("Sharp" to 6, "Soft" to 12, "Rounded" to 16, "Pill" to 24)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(radiusPresets, key = { it.first }) { (label, dpVal) ->
                                                FilterChip(
                                                    selected = abs(settings.cornerRadiusDp - dpVal) <= 1,
                                                    onClick = { onSetCornerRadiusDp(dpVal) },
                                                    label = { Text("$label (${dpVal}dp)", fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.testTag("corner_radius_${label.lowercase()}")
                                                )
                                            }
                                        }
                                        CompactSlimSlider(
                                            value = settings.cornerRadiusDp.toFloat(),
                                            onValueChange = { onSetCornerRadiusDp(it.toInt().coerceIn(4, 28)) },
                                            valueRange = 4f..28f,
                                            accentColor = accent,
                                            modifier = Modifier.testTag("corner_radius_slider")
                                        )
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Library Tab Style",
                                        highlighted = activeHighlightKey == "library_tab_style"
                                    ) {
                                        Text(
                                            text = "Pick how top Library tabs look and feel across the main screen.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            LibraryTabStyle.entries.forEach { style ->
                                                val selected = settings.libraryTabStyle == style
                                                Surface(
                                                    onClick = { onSetLibraryTabStyle(style) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("library_tab_style_${style.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = style.label,
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            Text(
                                                                text = style.description,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        LibraryTabStyleMiniPreview(style = style, accent = accent)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Now Playing Highlight Style",
                                        highlighted = activeHighlightKey == "playing_highlight_style"
                                    ) {
                                        Text(
                                            text = "Customize how the active song stands out in song lists and queue.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PlayingTrackHighlightStyle.entries.forEach { style ->
                                                val selected = settings.playingTrackHighlightStyle == style
                                                Surface(
                                                    onClick = { onSetPlayingTrackHighlightStyle(style) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("playing_highlight_style_${style.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = style.label,
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            Text(
                                                                text = style.description,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        PlayingHighlightMiniPreview(style = style, accent = accent)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Song Tile Style",
                                        highlighted = activeHighlightKey == "song_tile_style"
                                    ) {
                                        Text(
                                            text = "Choose how track tiles look across Library, Albums, Artists, Playlists & Folders.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SongTileStyle.entries.forEach { style ->
                                                val selected = settings.songTileStyle == style
                                                Surface(
                                                    onClick = { onSetSongTileStyle(style) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("song_tile_style_${style.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = style.label,
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                                            )
                                                            Text(
                                                                text = style.description,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        SongTileMiniPreview(style = style, accent = accent)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Playback Control Icons",
                                        highlighted = activeHighlightKey == "playback_icons"
                                    ) {
                                        Text(
                                            text = "Pick the previous, play & next button icon style used across the player.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PlaybackIconStyle.entries.forEach { style ->
                                                val selected = settings.playbackIconStyle == style
                                                val preview = MikaIcons.transportIcons(style)
                                                Surface(
                                                    onClick = { onSetPlaybackIconStyle(style) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("playback_icon_style_${style.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Text(
                                                            text = style.label,
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Icon(preview.previous, "Previous icon", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                                                        Icon(preview.play, "Play icon", tint = if (selected) accent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
                                                        Icon(preview.next, "Next icon", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Seek Bar Styles",
                                        highlighted = activeHighlightKey == "seek_bar_style"
                                    ) {
                                        Text(
                                            text = "Choose how the playback progress seek bar looks and animates in Full Player.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val mikaColors = LocalMikaColors.current
                                        var previewProgress by remember { mutableFloatStateOf(0.58f) }
                                        val previewWaveform = remember {
                                            floatArrayOf(
                                                0.28f, 0.55f, 0.82f, 0.44f, 0.91f, 0.65f, 0.36f, 0.76f,
                                                0.95f, 0.52f, 0.40f, 0.84f, 0.68f, 0.31f, 0.74f, 0.88f,
                                                0.59f, 0.43f, 0.79f, 0.61f, 0.33f, 0.70f, 0.90f, 0.48f,
                                                0.37f, 0.66f, 0.85f, 0.50f, 0.38f, 0.72f, 0.54f, 0.29f
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SeekBarStyle.entries.forEach { style ->
                                                val selected = settings.seekBarStyle == style
                                                Surface(
                                                    onClick = { onSetSeekBarStyle(style) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (selected) {
                                                        accent.copy(alpha = 0.14f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                                    },
                                                    border = BorderStroke(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("seek_bar_style_${style.name.lowercase()}")
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = style.label,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            if (selected) {
                                                                Icon(
                                                                    imageVector = MikaIcons.Check,
                                                                    contentDescription = "Selected",
                                                                    tint = accent,
                                                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                                                )
                                                            }
                                                        }
                                                        MikaSeekBar(
                                                            value = previewProgress,
                                                            onValueChange = {
                                                                previewProgress = it
                                                                onSetSeekBarStyle(style)
                                                            },
                                                            seekBarStyle = style,
                                                            isPlaying = true,
                                                            accentColor = accent,
                                                            secondaryColor = mikaColors.accentSecondary,
                                                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                                                            thumbCenterColor = MaterialTheme.colorScheme.surface,
                                                            trackHeight = 6.dp,
                                                            thumbRadius = 7.dp,
                                                            touchHeight = 32.dp,
                                                            trackWaveform = previewWaveform,
                                                            liveWaveformHistory = previewWaveform
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Track List & Swipe Gestures",
                                        highlighted = activeHighlightKey == "list_swipe"
                                    ) {
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Display Actual Artwork in Lists",
                                            subtitle = "Show embedded track covers instead of album-grouped artwork",
                                            checked = settings.showActualArtworkInLists,
                                            onCheckedChange = onSetShowActualArtworkInLists,
                                            modifier = Modifier.testTag("show_actual_artwork_lists_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Show Like Button in Music Lists",
                                            subtitle = "Quickly favorite tracks directly from song rows",
                                            checked = settings.showLikeButtonInList,
                                            onCheckedChange = onSetShowLikeButtonInList,
                                            modifier = Modifier.testTag("show_like_button_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Show Actual Artwork Proportions",
                                            subtitle = "Preserve natural cover aspect ratio instead of forcing square",
                                            checked = settings.showActualArtworkRatio,
                                            onCheckedChange = onSetShowActualArtworkRatio,
                                            modifier = Modifier.testTag("actual_artwork_ratio_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Swipe Screen Edge to Open Drawer",
                                            subtitle = "Disable if edge swipes conflict with song row swipe gestures",
                                            checked = settings.swipeToOpenDrawer,
                                            onCheckedChange = onSetSwipeToOpenDrawer,
                                            modifier = Modifier.testTag("swipe_open_drawer_switch")
                                        )

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        SettingsSwitchRowWithSubtitle(
                                            title = "Enable Track Swipe Gestures",
                                            subtitle = "Swipe song rows left or right to queue, favorite, or manage tracks",
                                            checked = settings.trackSwipeEnabled,
                                            onCheckedChange = onSetTrackSwipeEnabled,
                                            modifier = Modifier.testTag("track_swipe_enabled_switch")
                                        )

                                        SettingsSwitchRowWithSubtitle(
                                            title = "Queue Swipe Gestures",
                                            subtitle = "Swipe tracks horizontally in Queue to favorite or remove",
                                            checked = settings.queueSwipeEnabled,
                                            onCheckedChange = onSetQueueSwipeEnabled,
                                            modifier = Modifier.testTag("queue_swipe_enabled_switch")
                                        )

                                        AnimatedVisibility(visible = settings.trackSwipeEnabled) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("Swipe Track Right Action", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    items(TrackSwipeAction.entries, key = { "right_${it.name}" }) { action ->
                                                        FilterChip(
                                                            selected = settings.swipeRightAction == action,
                                                            onClick = { onSetTrackSwipeActions(null, action) },
                                                            label = { Text(action.label, fontWeight = FontWeight.Bold) }
                                                        )
                                                    }
                                                }

                                                Text("Swipe Track Left Action", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    items(TrackSwipeAction.entries, key = { "left_${it.name}" }) { action ->
                                                        FilterChip(
                                                            selected = settings.swipeLeftAction == action,
                                                            onClick = { onSetTrackSwipeActions(action, null) },
                                                            label = { Text(action.label, fontWeight = FontWeight.Bold) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    val orderedHome = remember(settings.homeSectionOrder) {
                                        (settings.homeSectionOrder + HomeSectionId.entries).distinct()
                                    }
                                    val visibleHomeCount = orderedHome.count { it !in settings.hiddenHomeSections }
                                    SettingsSectionCard(
                                        title = "Home Screen Layout",
                                        highlighted = activeHighlightKey == "home_customization"
                                    ) {
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Show Time-Based Greeting",
                                            subtitle = "Display Morning, Afternoon, Evening & Night greeting on Home",
                                            checked = settings.showHomeGreeting,
                                            onCheckedChange = onSetShowHomeGreeting,
                                            modifier = Modifier.testTag("setting_home_greeting_switch")
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Show, hide, or reorder Home sections",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = onResetHomeSectionLayout,
                                                modifier = Modifier.testTag("reset_home_layout_button")
                                            ) {
                                                Text("Reset", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            orderedHome.forEachIndexed { idx, section ->
                                                val isVisible = section !in settings.hiddenHomeSections
                                                val isLastVisible = isVisible && visibleHomeCount <= 1
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                                        alpha = if (isVisible) 0.50f else 0.24f
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("setting_home_section_${section.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable(enabled = !isLastVisible) {
                                                                onToggleHomeSectionHidden(section)
                                                            }
                                                            .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Checkbox(
                                                            checked = isVisible,
                                                            enabled = !isLastVisible,
                                                            onCheckedChange = {
                                                                if (!isLastVisible) onToggleHomeSectionHidden(section)
                                                            }
                                                        )
                                                        Text(
                                                            text = section.label,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        MikaTooltipIconButton(
                                                            description = "Move ${section.label} up",
                                                            onClick = { onMoveHomeSection(section, -1) },
                                                            enabled = idx > 0,
                                                            modifier = Modifier.size(44.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = MikaIcons.ArrowUp,
                                                                contentDescription = "Move ${section.label} up",
                                                                tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        MikaTooltipIconButton(
                                                            description = "Move ${section.label} down",
                                                            onClick = { onMoveHomeSection(section, 1) },
                                                            enabled = idx < orderedHome.lastIndex,
                                                            modifier = Modifier.size(44.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = MikaIcons.ArrowDown,
                                                                contentDescription = "Move ${section.label} down",
                                                                tint = if (idx < orderedHome.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    val orderedStats = remember(settings.statsSectionOrder) {
                                        (settings.statsSectionOrder + StatsSectionId.entries).distinct()
                                    }
                                    val visibleStatsCount = orderedStats.count { it !in settings.hiddenStatsSections }
                                    SettingsSectionCard(
                                        title = "Statistics Layout",
                                        highlighted = activeHighlightKey == "statistics_layout"
                                    ) {
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Show Statistics in App Header",
                                            subtitle = "Add a Statistics shortcut button to the Home and Library top bars",
                                            checked = settings.showStatisticsFeature,
                                            onCheckedChange = onSetShowStatisticsFeature,
                                            modifier = Modifier.testTag("setting_show_statistics_switch")
                                        )
                                        SettingsActionRow(
                                            icon = MikaIcons.PresentionChart,
                                            title = "Open Listening Analytics",
                                            subtitle = "Dedicated 7-day insights, codec breakdown & leaderboards",
                                            onClick = onOpenListeningAnalytics
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Show, hide, or reorder Statistics cards",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = onResetStatsSectionLayout,
                                                modifier = Modifier.testTag("reset_stats_layout_button")
                                            ) {
                                                Text("Reset", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            orderedStats.forEachIndexed { idx, section ->
                                                val isVisible = section !in settings.hiddenStatsSections
                                                val isLastVisible = isVisible && visibleStatsCount <= 1
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                                        alpha = if (isVisible) 0.50f else 0.24f
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("setting_stats_section_${section.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable(enabled = !isLastVisible) {
                                                                onToggleStatsSectionHidden(section)
                                                            }
                                                            .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Checkbox(
                                                            checked = isVisible,
                                                            enabled = !isLastVisible,
                                                            onCheckedChange = {
                                                                if (!isLastVisible) onToggleStatsSectionHidden(section)
                                                            }
                                                        )
                                                        Text(
                                                            text = section.label,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        MikaTooltipIconButton(
                                                            description = "Move ${section.label} up",
                                                            onClick = { onMoveStatsSection(section, -1) },
                                                            enabled = idx > 0,
                                                            modifier = Modifier.size(44.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = MikaIcons.ArrowUp,
                                                                contentDescription = "Move ${section.label} up",
                                                                tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                        MikaTooltipIconButton(
                                                            description = "Move ${section.label} down",
                                                            onClick = { onMoveStatsSection(section, 1) },
                                                            enabled = idx < orderedStats.lastIndex,
                                                            modifier = Modifier.size(44.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = MikaIcons.ArrowDown,
                                                                contentDescription = "Move ${section.label} down",
                                                                tint = if (idx < orderedStats.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Studios & Visual Polish",
                                        highlighted = activeHighlightKey == "studios"
                                    ) {
                                        SettingsActionRow(
                                            icon = MikaIcons.Palette,
                                            title = "Player Background",
                                            subtitle = "${settings.playerBackgroundMode.label} · ${if (settings.playerBackgroundAnimated) "Animated" else "Static"}",
                                            trailing = {
                                                Icon(
                                                    imageVector = MikaIcons.ArrowRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                                )
                                            },
                                            onClick = onOpenPlayerBackground
                                        )
                                        SettingsActionRow(
                                            icon = MikaIcons.HomeLinear,
                                            title = "Home Screen Widget",
                                            subtitle = "Customize widget layout, theme & tap actions",
                                            trailing = {
                                                Icon(
                                                    imageVector = MikaIcons.ArrowRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                                )
                                            },
                                            onClick = onOpenWidgetSettings
                                        )
                                    }
                                }

                                item {
                                    HighlightableSectionWrapper(highlighted = activeHighlightKey == "visual_effects") {
                                        VisualAndBackgroundEffectsCard(
                                            settings = settings,
                                            onToggleBlur = { onSetVisualEffects(it, null, null, null) },
                                            onToggleGlow = { onSetVisualEffects(null, it, null, null) },
                                            onToggleParallax = { onSetVisualEffects(null, null, it, null) },
                                            onSelectBackgroundEffect = { onSetVisualEffects(null, null, null, it) },
                                            onOpenPlayerBackground = onOpenPlayerBackground,
                                            onOpenWidgetSettings = onOpenWidgetSettings,
                                            showStudioLinks = false,
                                            onToggleHideStatusBar = onSetHideStatusBar
                                        )
                                    }
                                }

                                item {
                                    HighlightableSectionWrapper(highlighted = activeHighlightKey == "artwork_gestures") {
                                        ArtworkGesturesCollapsibleCard(
                                            settings = settings,
                                            onToggleDoubleTapLyrics = { onSetArtworkGestures(it, null, null) },
                                            onSelectTapAction = { onSetArtworkGestures(null, it, null) },
                                            onSelectLongPressAction = { onSetArtworkGestures(null, null, it) },
                                            onReset = onResetArtworkGestures
                                        )
                                    }
                                }
                            }

                            SettingsCategory.NAVIGATION -> {
                                item {
                                    SettingsSectionCard(
                                        title = "Bottom Navigation",
                                        highlighted = activeHighlightKey == "bottom_nav"
                                    ) {
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Bottom Navigation Bar",
                                            subtitle = settings.bottomNavMode.description,
                                            checked = settings.showBottomNavBar,
                                            onCheckedChange = onSetShowBottomNavBar,
                                            modifier = Modifier.testTag("bottom_nav_bar_switch")
                                        )

                                        AnimatedVisibility(visible = settings.showBottomNavBar) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                Text(
                                                    text = "Bottom Bar Items",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    BottomNavMode.entries.forEach { mode ->
                                                        FilterChip(
                                                            selected = settings.bottomNavMode == mode,
                                                            onClick = { onSetBottomNavMode(mode) },
                                                            label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .testTag("bottom_nav_mode_${mode.name.lowercase()}")
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = if (settings.bottomNavMode == BottomNavMode.LIBRARY_TABS) {
                                                        "Shows your visible Library tabs directly in the bottom navigation bar."
                                                    } else {
                                                        "Shows app sections (Home, Folders, Library & Videos) in the bottom navigation bar."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )

                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                Text(
                                                    text = "Navigation Bar Style",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                LazyRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    items(BottomNavStyle.entries, key = { it.name }) { style ->
                                                        FilterChip(
                                                            selected = settings.bottomNavStyle == style,
                                                            onClick = { onSetBottomNavStyle(style) },
                                                            label = { Text(style.label, fontWeight = FontWeight.Bold) },
                                                            modifier = Modifier.testTag("bottom_nav_style_${style.name.lowercase()}")
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = when (settings.bottomNavStyle) {
                                                        BottomNavStyle.CAPSULE_DOCK -> "Docked frosted pill bar anchored above the navigation bar."
                                                        BottomNavStyle.FLOATING_PILL -> "Compact floating glass capsule hovering over content."
                                                        BottomNavStyle.CLASSIC_BAR -> "Full-width classic Material navigation bar."
                                                        BottomNavStyle.MINIMAL_LINE -> "Sleek borderless icon dock with crisp active indicators."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )

                                                if (settings.bottomNavMode == BottomNavMode.DESTINATIONS) {
                                                    val orderedBottomDests = remember(settings.bottomNavOrder) {
                                                        (settings.bottomNavOrder + BottomNavDest.entries).distinct()
                                                    }
                                                    val visibleBottomCount = orderedBottomDests.count { it !in settings.hiddenBottomNavItems }
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                    Text(
                                                        text = "Bottom Destinations",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "Show, hide, or reorder items in the bottom navigation bar.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        orderedBottomDests.forEachIndexed { idx, dest ->
                                                            val isVisible = dest !in settings.hiddenBottomNavItems
                                                            val isLastVisible = isVisible && visibleBottomCount <= 1
                                                            Surface(
                                                                shape = RoundedCornerShape(14.dp),
                                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                    alpha = if (isVisible) 0.55f else 0.25f
                                                                ),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .testTag("setting_bottom_dest_${dest.name.lowercase()}")
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .clickable(enabled = !isLastVisible) { onToggleBottomNavDestHidden(dest) }
                                                                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Checkbox(
                                                                        checked = isVisible,
                                                                        enabled = !isLastVisible,
                                                                        onCheckedChange = { if (!isLastVisible) onToggleBottomNavDestHidden(dest) }
                                                                    )
                                                                    Text(
                                                                        text = dest.label,
                                                                        style = MaterialTheme.typography.titleSmall,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        modifier = Modifier.weight(1f)
                                                                    )
                                                                    MikaTooltipIconButton(
                                                                        description = "Move ${dest.label} up",
                                                                        onClick = { onMoveBottomNavDest(dest, -1) },
                                                                        enabled = idx > 0,
                                                                        modifier = Modifier.size(48.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = MikaIcons.ArrowUp,
                                                                            contentDescription = "Move ${dest.label} up",
                                                                            tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                    }
                                                                    MikaTooltipIconButton(
                                                                        description = "Move ${dest.label} down",
                                                                        onClick = { onMoveBottomNavDest(dest, 1) },
                                                                        enabled = idx < orderedBottomDests.lastIndex,
                                                                        modifier = Modifier.size(48.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = MikaIcons.ArrowDown,
                                                                            contentDescription = "Move ${dest.label} down",
                                                                            tint = if (idx < orderedBottomDests.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                            modifier = Modifier.size(18.dp)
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
                                }
                                item {
                                    val orderedTabs = remember(settings.enabledTabs) {
                                        settings.enabledTabs + MainTab.entries.filter { it !in settings.enabledTabs }
                                    }
                                    SettingsSectionCard(
                                        title = "Visible Tabs & Order",
                                        highlighted = activeHighlightKey == "visible_tabs"
                                    ) {
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Hide Top Library Tabs",
                                            subtitle = "Hide Library tabs from the top navigation bar",
                                            checked = settings.hideTopLibraryTabs,
                                            onCheckedChange = onSetHideTopLibraryTabs,
                                            modifier = Modifier.testTag("hide_top_library_tabs_switch")
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        Text(
                                            text = "Show, hide, or reorder Library tabs (used by top bar and Library-tab bottom navigation).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            orderedTabs.forEach { tab ->
                                                val isEnabled = tab in settings.enabledTabs
                                                val isDefault = settings.defaultTab == tab
                                                val isLastRemaining = isEnabled && settings.enabledTabs.size <= 1
                                                val enabledIdx = settings.enabledTabs.indexOf(tab)

                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (isEnabled) {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                                    },
                                                    border = BorderStroke(
                                                        width = 1.dp,
                                                        color = if (isDefault && isEnabled) accent.copy(alpha = 0.55f) else Color.Transparent
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("setting_visible_tab_${tab.name.lowercase()}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable(enabled = !isLastRemaining) { onToggleTabEnabled(tab) }
                                                            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Checkbox(
                                                            checked = isEnabled,
                                                            enabled = !isLastRemaining,
                                                            onCheckedChange = { if (!isLastRemaining) onToggleTabEnabled(tab) }
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = tab.label,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            if (isDefault && isEnabled) {
                                                                Text(
                                                                    text = "Default startup tab",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = accent,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }

                                                        if (isEnabled) {
                                                            MikaTooltipIconButton(
                                                                description = "Move ${tab.label} up",
                                                                onClick = { onMoveTab(tab, -1) },
                                                                enabled = enabledIdx > 0,
                                                                modifier = Modifier
                                                                    .size(48.dp)
                                                                    .testTag("move_tab_up_${tab.name.lowercase()}")
                                                            ) {
                                                                Icon(
                                                                    imageVector = MikaIcons.ArrowUp,
                                                                    contentDescription = "Move ${tab.label} up",
                                                                    tint = if (enabledIdx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                            MikaTooltipIconButton(
                                                                description = "Move ${tab.label} down",
                                                                onClick = { onMoveTab(tab, 1) },
                                                                enabled = enabledIdx in 0 until settings.enabledTabs.lastIndex,
                                                                modifier = Modifier
                                                                    .size(48.dp)
                                                                    .testTag("move_tab_down_${tab.name.lowercase()}")
                                                            ) {
                                                                Icon(
                                                                    imageVector = MikaIcons.ArrowDown,
                                                                    contentDescription = "Move ${tab.label} down",
                                                                    tint = if (enabledIdx in 0 until settings.enabledTabs.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(4.dp))
                                        Text("Default Startup Tab", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(settings.enabledTabs, key = { it.name }) { tab ->
                                                val isDefault = settings.defaultTab == tab
                                                FilterChip(
                                                    selected = isDefault,
                                                    onClick = { onSetDefaultTab(tab) },
                                                    label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                                                    modifier = Modifier.testTag("setting_default_tab_${tab.name.lowercase()}")
                                                )
                                            }
                                        }
                                    }
                                }
                                item {
                                    SettingsSectionCard(
                                        title = "Tab Interaction Actions",
                                        highlighted = activeHighlightKey == "tab_actions"
                                    ) {
                                        Text("Tab Tap Action", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(TabTapAction.entries, key = { it.name }) { action ->
                                                FilterChip(
                                                    selected = settings.tabTapAction == action,
                                                    onClick = { onSetTabActions(action, null) },
                                                    label = { Text(action.label, fontWeight = FontWeight.Bold) }
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        Text("Tab Long-Press Action", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(TabLongPressAction.entries, key = { it.name }) { action ->
                                                FilterChip(
                                                    selected = settings.tabLongPressAction == action,
                                                    onClick = { onSetTabActions(null, action) },
                                                    label = { Text(action.label, fontWeight = FontWeight.Bold) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsCategory.PLAYBACK -> {
                                item {
                                    HighlightableSectionWrapper(highlighted = activeHighlightKey == "playback_audio") {
                                        PlaybackAudioAndQueueExtras(
                                            settings = settings,
                                            onToggleSkipSilence = onSetSkipSilence,
                                            onToggleGapless = onSetGapless,
                                            onToggleCrossfadeEnabled = onSetCrossfadeEnabled,
                                            onCrossfadeDurationMs = onSetCrossfadeDurationMs,
                                            onCrossfadeTriggerSec = onSetCrossfadeTriggerLastSec,
                                            onCrossfadeStyle = onSetCrossfadeStyle,
                                            onTogglePlayPauseFade = onSetPlayPauseFadeEnabled,
                                            onPlayFadeDurationMs = onSetPlayFadeDurationMs,
                                            onPauseFadeDurationMs = onSetPauseFadeDurationMs,
                                            onToggleJumpToFirst = onSetJumpToFirstAfterQueue,
                                            onTogglePreviousReplays = onSetPreviousButtonReplays,
                                            onSkipIntervalSec = onSetSkipInterval,
                                            onRestoreMinDurationMin = onSetRestorePositionMinDurationMin
                                        )
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Session & Audio Focus",
                                        highlighted = activeHighlightKey == "session_focus"
                                    ) {
                                        SettingsSwitchRow(
                                            title = "Remember Last Position",
                                            checked = settings.rememberLastPosition,
                                            onCheckedChange = onSetRememberLastPosition
                                        )

                                        SettingsSwitchRowWithSubtitle(
                                            title = "Play Alongside Other Apps",
                                            subtitle = "Continue playing even when another player app starts audio",
                                            checked = settings.allowSimultaneousPlayback,
                                            onCheckedChange = onSetAllowSimultaneousPlayback,
                                            modifier = Modifier.testTag("simultaneous_playback_switch")
                                        )
                                    }
                                }
                            }

                            SettingsCategory.LIBRARY -> {
                                item {
                                    SettingsSectionCard(
                                        title = "Auto-Scan & Folders",
                                        highlighted = activeHighlightKey == "auto_scan_folders"
                                    ) {
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Auto-Scan on Startup",
                                            subtitle = "Automatically refresh library when app launches",
                                            checked = settings.autoScanOnStartup,
                                            onCheckedChange = onSetAutoScanOnStartup,
                                            modifier = Modifier.testTag("auto_scan_startup_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Auto-Scan Device Audio",
                                            subtitle = "Automatically scan and update music from storage",
                                            checked = settings.autoScanAudio,
                                            onCheckedChange = { onSetAutoScan(it, null) },
                                            modifier = Modifier.testTag("auto_scan_audio_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Auto-Scan Device Videos",
                                            subtitle = "Automatically detect videos stored on device",
                                            checked = settings.autoScanVideo,
                                            onCheckedChange = { onSetAutoScan(null, it) },
                                            modifier = Modifier.testTag("auto_scan_video_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Include Videos in Library",
                                            subtitle = "Show supported device videos inside the Library songs list",
                                            checked = settings.includeVideosInLibrary,
                                            onCheckedChange = onSetIncludeVideosInLibrary,
                                            modifier = Modifier.testTag("include_videos_in_library_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Obey .nomedia Files",
                                            subtitle = "Skip directories containing a .nomedia marker",
                                            checked = settings.obeyNoMedia,
                                            onCheckedChange = onSetObeyNoMedia,
                                            modifier = Modifier.testTag("obey_nomedia_switch")
                                        )
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Group Artwork by Album",
                                            subtitle = "Reuse album cover when individual track art is missing",
                                            checked = settings.groupArtworkByAlbum,
                                            onCheckedChange = onSetGroupArtworkByAlbum,
                                            modifier = Modifier.testTag("group_artwork_album_switch")
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        SettingsSwitchRowWithSubtitle(
                                            title = "Enable Folders Hierarchy",
                                            subtitle = "Browse audio folders nested by directory tree instead of flat folders",
                                            checked = settings.enableFoldersHierarchy,
                                            onCheckedChange = { enabled ->
                                                onSetFoldersHierarchy(enabled, settings.skipSingleSubfolder)
                                            },
                                            modifier = Modifier.testTag("enable_folders_hierarchy_switch")
                                        )
                                            AnimatedVisibility(visible = settings.enableFoldersHierarchy) {
                                            SettingsSwitchRowWithSubtitle(
                                                title = "Skip folders with a single subfolder",
                                                subtitle = "Automatically flatten intermediate folders containing only one subfolder",
                                                checked = settings.skipSingleSubfolder,
                                                onCheckedChange = { skip ->
                                                    onSetFoldersHierarchy(settings.enableFoldersHierarchy, skip)
                                                },
                                                modifier = Modifier.testTag("skip_single_subfolder_switch")
                                            )
                                        }
                                    }
                                }
                                item {
                                    SettingsSectionCard(
                                        title = "Library Indexing & Filters",
                                        highlighted = activeHighlightKey == "indexing_filters"
                                    ) {
                                        SettingsActionRow(
                                            icon = MikaIcons.Refresh,
                                            title = "Rescan Local Music",
                                            subtitle = if (isScanning) "Scanning device audio..." else "$songCount audio files indexed",
                                            onClick = { if (!isScanning) onRescanLibrary() }
                                        )

                                        SettingsActionRow(
                                            icon = MikaIcons.FolderExclude,
                                            title = "Excluded Folders",
                                            subtitle = when (settings.excludedFolders.size) {
                                                0 -> "All audio folders included · Tap to filter"
                                                1 -> "1 folder excluded from indexing"
                                                else -> "${settings.excludedFolders.size} folders excluded from indexing"
                                            },
                                            trailing = {
                                                Icon(
                                                    imageVector = MikaIcons.ArrowRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            onClick = {
                                                onRefreshFolders()
                                                showExcludedFoldersSheet = true
                                            }
                                        )

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                        var blacklistInput by remember { mutableStateOf("") }
                                        val isBlacklistHighlighted = activeHighlightKey == "extension_blacklist"
                                        val suggestedExts = remember { listOf("amr", "3gp", "mid", "wma", "ogg") }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isBlacklistHighlighted) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                                            border = BorderStroke(
                                                width = if (isBlacklistHighlighted) 1.5.dp else 1.dp,
                                                color = if (isBlacklistHighlighted) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Extension Blacklist",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = accent.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = if (settings.extensionBlacklist.isEmpty()) "None" else "${settings.extensionBlacklist.size} blocked",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = accent,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(40.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(horizontal = 10.dp),
                                                            contentAlignment = Alignment.CenterStart
                                                        ) {
                                                            if (blacklistInput.isEmpty()) {
                                                                Text(
                                                                    text = "Add ext (e.g. amr, 3gp, mid)",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                            BasicTextField(
                                                                value = blacklistInput,
                                                                onValueChange = { blacklistInput = it },
                                                                singleLine = true,
                                                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                ),
                                                                cursorBrush = SolidColor(accent),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .testTag("extension_blacklist_input")
                                                            )
                                                        }
                                                    }
                                                    FilledTonalButton(
                                                        onClick = {
                                                            val clean = blacklistInput.trim().lowercase().removePrefix(".")
                                                            if (clean.isNotEmpty()) {
                                                                onUpdateExtensionBlacklist(settings.extensionBlacklist + clean)
                                                                blacklistInput = ""
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(40.dp)
                                                    ) {
                                                        Text("Add", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    (settings.extensionBlacklist + suggestedExts).distinct().forEach { ext ->
                                                        val isBlocked = ext in settings.extensionBlacklist
                                                        Surface(
                                                            onClick = {
                                                                val updated = if (isBlocked) {
                                                                    settings.extensionBlacklist - ext
                                                                } else {
                                                                    settings.extensionBlacklist + ext
                                                                }
                                                                onUpdateExtensionBlacklist(updated)
                                                            },
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (isBlocked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                                            border = BorderStroke(
                                                                width = 1.dp,
                                                                color = if (isBlocked) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                            )
                                                        ) {
                                                            Text(
                                                                text = if (isBlocked) ".$ext ×" else "+ .$ext",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = if (isBlocked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(MikaIcons.Clock, null, tint = accent, modifier = Modifier.size(22.dp))
                                                    Text("Minimum Track Duration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                }
                                                Text(
                                                    text = if (settings.minDurationSec == 0) "Off" else "${settings.minDurationSec}s",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = accent
                                                )
                                            }
                                            CompactSlimSlider(
                                                value = settings.minDurationSec.toFloat(),
                                                onValueChange = { onSetMinDurationSec(it.toInt()) },
                                                valueRange = 0f..180f,
                                                accentColor = accent,
                                                modifier = Modifier.testTag("min_duration_slider")
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(listOf(0, 10, 30, 60, 120, 180)) { sec ->
                                                    FilterChip(
                                                        selected = settings.minDurationSec == sec,
                                                        onClick = { onSetMinDurationSec(sec) },
                                                        label = {
                                                            Text(
                                                                text = when (sec) {
                                                                    0 -> "Off"
                                                                    120 -> "2m"
                                                                    180 -> "3m"
                                                                    else -> "${sec}s"
                                                                },
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(MikaIcons.AudioFile, null, tint = accent, modifier = Modifier.size(22.dp))
                                                    Text("Minimum File Size", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                }
                                                Text(
                                                    text = formatSizeFilterLabel(settings.minFileSizeKb),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = accent
                                                )
                                            }
                                            CompactSlimSlider(
                                                value = settings.minFileSizeKb.toFloat(),
                                                onValueChange = { onSetMinFileSizeKb((it / 50f).toInt() * 50) },
                                                valueRange = 0f..5120f,
                                                accentColor = accent,
                                                modifier = Modifier.testTag("min_filesize_slider")
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(listOf(0, 100, 500, 1024, 2048, 5120)) { kb ->
                                                    FilterChip(
                                                        selected = settings.minFileSizeKb == kb,
                                                        onClick = { onSetMinFileSizeKb(kb) },
                                                        label = { Text(formatSizeFilterLabel(kb), fontWeight = FontWeight.Bold) }
                                                    )
                                                }
                                            }
                                        }

                                        SettingsSwitchRow(
                                            title = "Show Lyrics Badges in Lists",
                                            checked = settings.showLyricsBadges,
                                            onCheckedChange = onSetShowLyricsBadges
                                        )
                                    }
                                }

                                item {
                                    SettingsSectionCard(
                                        title = "Duplicate File Detector",
                                        highlighted = activeHighlightKey == "duplicate_detector"
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (duplicateGroups.isEmpty()) "Find identical files" else "${duplicateGroups.size} duplicate groups",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (duplicateGroups.isNotEmpty()) {
                                                    val reclaimTotal = duplicateGroups.sumOf { it.reclaimableBytes }
                                                    Text(
                                                        text = "${Formatters.formatFileSize(reclaimTotal)} reclaimable",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = accent
                                                    )
                                                }
                                            }
                                            FilledTonalButton(
                                                onClick = onScanDuplicates,
                                                enabled = !isScanningDuplicates,
                                                modifier = Modifier.testTag("scan_duplicates_button")
                                            ) {
                                                Text(if (isScanningDuplicates) "Scanning..." else "Scan", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (duplicateGroups.isNotEmpty()) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                duplicateGroups.take(6).forEach { group ->
                                                    Surface(
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(10.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = group.displayName,
                                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            group.songs.forEachIndexed { idx, dupSong ->
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                                ) {
                                                                    Text(
                                                                        text = dupSong.filePath.ifBlank { dupSong.folderName },
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f)
                                                                    )
                                                                    if (idx == 0) {
                                                                        Text(
                                                                            text = "Keep",
                                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                            color = accent
                                                                        )
                                                                    } else {
                                                                        TextButton(
                                                                            onClick = { onDeleteDuplicateSong(dupSong, false) },
                                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                                        ) {
                                                                            Text("Trash", fontWeight = FontWeight.Bold)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsCategory.STORAGE -> {
                                item {
                                    SettingsSectionCard(
                                        title = "Cache & History",
                                        highlighted = activeHighlightKey == "cache_history"
                                    ) {
                                        SettingsActionRow(
                                            icon = MikaIcons.BroomBold,
                                            title = "Clear All App Cache",
                                            subtitle = "Free ${Formatters.formatFileSize(cacheSizeBytes)} across artwork, video & waveform caches",
                                            onClick = { pendingClearAction = ConfirmClearAction.ALL_APP_CACHE }
                                        )
                                        SettingsActionRow(
                                            icon = MikaIcons.Cleaning,
                                            title = "Clear Artwork Cache",
                                            subtitle = "Remove cached track covers only",
                                            onClick = { pendingClearAction = ConfirmClearAction.ARTWORK_CACHE }
                                        )
                                        SettingsActionRow(
                                            icon = MikaIcons.Trash,
                                            title = "Clear Playback History",
                                            subtitle = "Reset recently played and play counts",
                                            onClick = { pendingClearAction = ConfirmClearAction.PLAYBACK_HISTORY }
                                        )
                                        SettingsActionRow(
                                            icon = MikaIcons.Trash,
                                            title = "Clear Search History",
                                            subtitle = "Remove saved recent search queries",
                                            onClick = { pendingClearAction = ConfirmClearAction.SEARCH_HISTORY }
                                        )
                                    }
                                }
                                item {
                                    SettingsSectionCard(
                                        title = "Reset & Data Management",
                                        highlighted = activeHighlightKey == "reset_data"
                                    ) {
                                        SettingsActionRow(
                                            icon = MikaIcons.Refresh,
                                            title = "Reset All Settings",
                                            subtitle = "Restore theme, player styles, and preferences to defaults",
                                            onClick = { pendingClearAction = ConfirmClearAction.RESET_SETTINGS }
                                        )
                                        SettingsActionRow(
                                            icon = MikaIcons.Trash,
                                            title = "Clear All App Data",
                                            subtitle = "Wipe playlists, favorites, history, overrides, and settings",
                                            onClick = { pendingClearAction = ConfirmClearAction.CLEAR_ALL_DATA }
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
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    categoryBadge: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(24.dp))
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!categoryBadge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Text(
                    text = categoryBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Icon(
            imageVector = MikaIcons.ArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(18.dp))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExcludedFoldersSheet(
    availableFolders: List<MediaScanner.DeviceFolderSummary>,
    excludedFolders: Set<String>,
    onToggleFolder: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val mergedFolders = remember(availableFolders, excludedFolders) {
        val knownPaths = availableFolders.map { it.path }.toSet()
        val extraExcluded = excludedFolders
            .filter { it !in knownPaths }
            .map { path ->
                MediaScanner.DeviceFolderSummary(
                    path = path,
                    name = path.substringAfterLast('/').ifBlank { path },
                    trackCount = 0
                )
            }
        (availableFolders + extraExcluded).sortedBy { it.name.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
                .testTag("excluded_folders_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Excluded Folders",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Checked folders are skipped during library indexing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (excludedFolders.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear All", fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (mergedFolders.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.FolderExclude,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No device audio folders detected yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(mergedFolders, key = { it.path }) { folder ->
                        val isExcluded = folder.path in excludedFolders
                        Surface(
                            onClick = { onToggleFolder(folder.path) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isExcluded) {
                                accent.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isExcluded,
                                    onCheckedChange = { onToggleFolder(folder.path) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${folder.path} · ${folder.trackCount} files",
                                        style = MaterialTheme.typography.bodySmall,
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

private fun formatSizeFilterLabel(kb: Int): String {
    return when {
        kb <= 0 -> "Off"
        kb >= 1024 -> {
            val mb = kb / 1024.0
            if (mb % 1.0 == 0.0) "${mb.toInt()} MB" else String.format(Locale.US, "%.1f MB", mb)
        }
        else -> "$kb KB"
    }
}

@Composable
private fun LibraryTabStyleMiniPreview(
    style: LibraryTabStyle,
    accent: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (style) {
            LibraryTabStyle.PILLS -> {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surface)
                )
            }
            LibraryTabStyle.UNDERLINE -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Abc", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = accent)
                    Box(modifier = Modifier.width(18.dp).height(2.5.dp).clip(RoundedCornerShape(50)).background(accent))
                }
                Text("Def", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LibraryTabStyle.GLASS_CHIPS -> {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                )
            }
            LibraryTabStyle.SEGMENTED -> {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 20.dp, height = 12.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 12.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }
            LibraryTabStyle.OUTLINE_CHIPS -> {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.5.dp, accent, RoundedCornerShape(50))
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
private fun PlayingHighlightMiniPreview(
    style: PlayingTrackHighlightStyle,
    accent: Color
) {
    val borderColor = when (style) {
        PlayingTrackHighlightStyle.AURORA_GLOW -> accent.copy(alpha = 0.55f)
        PlayingTrackHighlightStyle.GLASS_PILL -> accent.copy(alpha = 0.45f)
        PlayingTrackHighlightStyle.NEON_BORDER -> accent
        else -> Color.Transparent
    }
    val bgColor = when (style) {
        PlayingTrackHighlightStyle.AURORA_GLOW -> accent.copy(alpha = 0.22f)
        PlayingTrackHighlightStyle.LEFT_ACCENT_BAR -> accent.copy(alpha = 0.14f)
        PlayingTrackHighlightStyle.GLASS_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh
        PlayingTrackHighlightStyle.NEON_BORDER -> accent.copy(alpha = 0.10f)
        PlayingTrackHighlightStyle.SUBTLE_TINT -> accent.copy(alpha = 0.12f)
    }
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 20.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.2.dp, borderColor, RoundedCornerShape(7.dp))
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        if (style == PlayingTrackHighlightStyle.LEFT_ACCENT_BAR) {
            Box(
                modifier = Modifier
                    .padding(start = 3.dp)
                    .size(width = 3.dp, height = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
        Box(
            modifier = Modifier
                .padding(start = if (style == PlayingTrackHighlightStyle.LEFT_ACCENT_BAR) 10.dp else 7.dp, end = 7.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(accent.copy(alpha = 0.85f))
        )
    }
}

@Composable
private fun SongTileMiniPreview(
    style: SongTileStyle,
    accent: Color
) {
    val bgColor = when (style) {
        SongTileStyle.CLASSIC_ROW,
        SongTileStyle.COMPACT_DENSE -> Color.Transparent
        SongTileStyle.ELEVATED_CARD -> MaterialTheme.colorScheme.surfaceContainerHigh
        SongTileStyle.GLASS_TILE -> accent.copy(alpha = 0.14f)
        SongTileStyle.SHOWCASE_META -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when (style) {
        SongTileStyle.ELEVATED_CARD -> MaterialTheme.colorScheme.outlineVariant
        SongTileStyle.GLASS_TILE -> accent.copy(alpha = 0.45f)
        SongTileStyle.SHOWCASE_META -> accent.copy(alpha = 0.30f)
        else -> Color.Transparent
    }
    val heightDp = when (style) {
        SongTileStyle.COMPACT_DENSE -> 20.dp
        SongTileStyle.SHOWCASE_META -> 28.dp
        else -> 24.dp
    }
    val thumbDp = when (style) {
        SongTileStyle.COMPACT_DENSE -> 12.dp
        SongTileStyle.SHOWCASE_META -> 18.dp
        else -> 14.dp
    }
    Row(
        modifier = Modifier
            .size(width = 50.dp, height = heightDp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(8.dp))
                } else Modifier
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(thumbDp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent.copy(alpha = 0.72f))
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (style == SongTileStyle.SHOWCASE_META) 0.85f else 0.65f)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (style == SongTileStyle.SHOWCASE_META) accent.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
            )
        }
    }
}

@Composable
private fun HighlightableSectionWrapper(
    highlighted: Boolean,
    content: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "section_highlight_border"
    )
    val glowColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "section_highlight_bg"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glowColor)
            .then(
                if (highlighted) {
                    Modifier.border(2.dp, borderColor, RoundedCornerShape(20.dp))
                } else Modifier
            )
    ) {
        content()
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    highlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "card_highlight_border"
    )
    MikaGlassSurface(
        shape = RoundedCornerShape(20.dp),
        tintStrength = if (highlighted) 0.16f else 0.08f,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (highlighted) {
                    Modifier.border(2.dp, borderColor, RoundedCornerShape(20.dp))
                } else Modifier
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsSwitchRowWithSubtitle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun AccentColorPickerCard(
    initialColorInt: Int,
    onApplyColor: (Long) -> Unit
) {
    val initialHsv = remember(initialColorInt) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColorInt, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.08f, 1f)) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.28f, 1f)) }

    val pickedColor = Color.hsv(hue, saturation, brightness)
    val hexString = remember(pickedColor) {
        String.format(Locale.US, "#%06X", pickedColor.toArgb() and 0xFFFFFF)
    }
    var hexInput by remember(hexString) { mutableStateOf(hexString) }
    val quickSwatches = remember {
        listOf(
            Color(0xFF1E88FF),
            Color(0xFF06B6D4),
            Color(0xFF8B5CF6),
            Color(0xFFF43F5E),
            Color(0xFFF59E0B),
            Color(0xFF10B981),
            Color(0xFFEC4899)
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        border = BorderStroke(1.2.dp, pickedColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("accent_color_picker_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pickedColor)
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw
                        val clean = raw.trim().removePrefix("#")
                        if (clean.length == 6) {
                            runCatching { AndroidColor.parseColor("#$clean") }.getOrNull()?.let { parsed ->
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(parsed, hsv)
                                hue = hsv[0]
                                saturation = hsv[1].coerceIn(0.05f, 1f)
                                brightness = hsv[2].coerceIn(0.25f, 1f)
                            }
                        }
                    },
                    label = { Text("Hex Color") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val argb = pickedColor.toArgb().toLong() and 0xFFFFFFFFL
                        onApplyColor(argb)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = pickedColor,
                        contentColor = if (pickedColor.luminance() > 0.45f) Color.Black else Color.White
                    ),
                    modifier = Modifier.testTag("apply_custom_color_button")
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }

            // Interactive 2D Saturation / Value gradient square
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            saturation = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                            brightness = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0.25f, 1f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            saturation = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                            brightness = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0.25f, 1f)
                        }
                    }
            ) {
                val pureHue = Color.hsv(hue, 1f, 1f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, pureHue)),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                val cx = saturation * size.width
                val cy = (1f - brightness) * size.height
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx())
                )
                drawCircle(
                    color = pickedColor,
                    radius = 6.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }

            HueSpectrumBar(
                hue = hue,
                onHueChange = { hue = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickSwatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            .clickable {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(swatch.toArgb(), hsv)
                                hue = hsv[0]
                                saturation = hsv[1].coerceIn(0.08f, 1f)
                                brightness = hsv[2].coerceIn(0.28f, 1f)
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun HueSpectrumBar(
    hue: Float,
    onHueChange: (Float) -> Unit
) {
    val latestOnHueChange by rememberUpdatedState(onHueChange)
    val density = LocalDensity.current
    val rainbowColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val totalW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val padPx = with(density) { 10.dp.toPx() }
        val usableW = (totalW - padPx * 2f).coerceAtLeast(1f)

        fun hueFromX(x: Float): Float {
            return (((x - padPx) / usableW).coerceIn(0f, 1f) * 360f)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        latestOnHueChange(hueFromX(offset.x))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { start -> latestOnHueChange(hueFromX(start.x)) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            latestOnHueChange(hueFromX(change.position.x))
                        }
                    )
                }
        ) {
            val barH = 14.dp.toPx()
            val top = (size.height - barH) / 2f
            val left = padPx
            val width = (size.width - padPx * 2f).coerceAtLeast(1f)

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = rainbowColors,
                    startX = left,
                    endX = left + width
                ),
                topLeft = Offset(left, top),
                size = Size(width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )

            val thumbX = left + width * (hue / 360f).coerceIn(0f, 1f)
            val center = Offset(thumbX, size.height / 2f)
            drawCircle(
                color = Color.White,
                radius = 11.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.hsv(hue.coerceIn(0f, 360f), 0.9f, 1f),
                radius = 7.5.dp.toPx(),
                center = center
            )
        }
    }
}
