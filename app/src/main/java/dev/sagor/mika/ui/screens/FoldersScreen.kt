package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import dev.sagor.mika.ui.components.MikaDropdownDivider
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoItem
import androidx.compose.ui.input.nestedscroll.nestedScroll
import dev.sagor.mika.ui.components.MikaAutoHideHeaderContainer
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaGlobalHeader
import dev.sagor.mika.ui.components.MikaSecondaryTabRow
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.components.SongSortDropdownMenu
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.rememberMikaAutoHideHeaderState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.viewmodel.FolderBrowserState
import dev.sagor.mika.util.Formatters

private enum class FolderMediaFilter(val label: String) {
    ALL("All"),
    AUDIO("Audio"),
    VIDEOS("Video")
}

private fun FolderItem.countForFilter(filter: FolderMediaFilter): Int = when (filter) {
    FolderMediaFilter.ALL -> totalCount
    FolderMediaFilter.AUDIO -> songCount
    FolderMediaFilter.VIDEOS -> videoCount
}

@Composable
fun FoldersScreen(
    browserState: FolderBrowserState,
    allFolders: List<FolderItem>,
    currentSongId: Long?,
    isPlaying: Boolean,
    showLyricsBadges: Boolean,
    sortField: SortField,
    sortDirection: SortDirection,
    folderSortField: FolderSortField = FolderSortField.NAME,
    folderSortDirection: SortDirection = SortDirection.ASCENDING,
    onNavigateFolder: (String?) -> Unit,
    onNavigateUp: () -> Boolean,
    onUpdateFolderSort: (SortField, SortDirection) -> Unit,
    onUpdateFolderListSort: ((FolderSortField, SortDirection) -> Unit)? = null,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayFolder: (List<Song>) -> Unit,
    onPlayFolderByPath: (String) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onLyricsBadgeLongClick: ((Song) -> Unit)? = null,
    onShuffleFolder: ((List<Song>) -> Unit)? = null,
    enableFoldersHierarchy: Boolean = false,
    skipSingleSubfolder: Boolean = true,
    onUpdateHierarchyOptions: (Boolean, Boolean) -> Unit = { _, _ -> },
    videos: List<VideoItem> = emptyList(),
    onPlayVideo: (VideoItem) -> Unit = {},
    onToggleVideoFavorite: (VideoItem) -> Unit = {},
    onRateAndMoodVideo: ((VideoItem) -> Unit)? = null,
    onCopyVideos: (List<VideoItem>) -> Unit = {},
    onMoveVideos: (List<VideoItem>) -> Unit = {},
    onHideVideos: (List<VideoItem>) -> Unit = {},
    onShareVideos: (List<VideoItem>) -> Unit = {},
    onDeleteVideos: (List<VideoItem>) -> Unit = {},
    onVideoMoreClick: ((VideoItem) -> Unit)? = null,
    onExcludeFolder: (String) -> Unit = {},
    pinnedFolders: Set<String> = emptySet(),
    onTogglePinFolder: (String) -> Unit = {},
    onRefreshLibrary: () -> Unit = {},
    bottomNavVisible: Boolean = true,
    onOpenDrawer: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    showStatisticsFeature: Boolean = true,
    onOpenSort: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    scrollToTopTrigger: Int = 0,
    showLikeButton: Boolean = false,
    swipeLeftAction: TrackSwipeAction = TrackSwipeAction.NONE,
    swipeRightAction: TrackSwipeAction = TrackSwipeAction.NONE,
    onToggleFavorite: (Song) -> Unit = {},
    onExecuteSwipeAction: (Song, TrackSwipeAction) -> Unit = { _, _ -> },
    onRateAndMood: (Song) -> Unit = {},
    isDrawerOpen: Boolean = false,
    selectedSongIds: Set<Long> = emptySet(),
    onToggleSongSelection: (Long) -> Unit = {},
    onSelectAllVisible: (List<Song>) -> Unit = {},
    onInvertSelection: (List<Song>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBulkFavorite: () -> Unit = {},
    onBulkEditTags: () -> Unit = {},
    onBulkAddToQueue: () -> Unit = {},
    onBulkAddToPlaylist: () -> Unit = {},
    onBulkCopyOrMove: () -> Unit = {},
    onBulkHide: () -> Unit = {},
    onBulkMoveToTrash: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isSelectionMode = selectedSongIds.isNotEmpty()
    var showInnerSortSheet by remember { mutableStateOf(false) }
    var showFolderSortMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var flatViewMode by remember { mutableStateOf(!enableFoldersHierarchy) }
    var mediaFilter by remember { mutableStateOf(FolderMediaFilter.ALL) }
    var selectedVideoFolder by remember { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var folderQuery by remember { mutableStateOf("") }

    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val secondary = mikaColors.accentSecondary

    LaunchedEffect(enableFoldersHierarchy, browserState.currentPath) {
        flatViewMode = !enableFoldersHierarchy
    }

    BackHandler(
        enabled = !isDrawerOpen && (isSelectionMode || searchExpanded || folderQuery.isNotEmpty() || selectedVideoFolder != null || browserState.currentPath != null)
    ) {
        when {
            isSelectionMode -> onClearSelection()
            searchExpanded || folderQuery.isNotEmpty() -> {
                searchExpanded = false
                folderQuery = ""
            }
            selectedVideoFolder != null -> selectedVideoFolder = null
            else -> onNavigateUp()
        }
    }

    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    infoVideo?.let { target ->
        VideoInfoDialog(video = target, onDismiss = { infoVideo = null })
    }



    val rawFolders = if (!enableFoldersHierarchy) {
        if (browserState.currentPath == null) allFolders else emptyList()
    } else {
        browserState.subfolders
    }
    val hasPreMergedVideos = remember(rawFolders) {
        rawFolders.any { it.videoCount > 0 || it.representativeVideo != null }
    }
    val mergedRootFolders = remember(
        rawFolders,
        videos,
        hasPreMergedVideos,
        browserState.currentPath,
        enableFoldersHierarchy
    ) {
        fun relStorageKey(raw: String): String {
            val lower = dev.sagor.mika.model.normalizeFolderPath(raw).lowercase(java.util.Locale.ROOT)
            return when {
                lower.startsWith("/storage/emulated/0/") -> lower.removePrefix("/storage/emulated/0/")
                else -> lower.trimStart('/')
            }.trimEnd('/')
        }

        val byKey = linkedMapOf<String, FolderItem>()
        val keyByRel = mutableMapOf<String, String>()
        val uniqueAudioByName = mutableMapOf<String, MutableSet<String>>()
        rawFolders.forEach { folder ->
            val norm = dev.sagor.mika.model.normalizeFolderPath(folder.path)
            val directKey = norm.lowercase(java.util.Locale.ROOT)
            val relKey = relStorageKey(norm)
            val targetKey = if (byKey.containsKey(directKey)) directKey else keyByRel[relKey] ?: directKey
            val existing = byKey[targetKey]
            if (existing != null) {
                byKey[targetKey] = existing.copy(
                    songCount = existing.songCount + folder.songCount,
                    subfolderCount = maxOf(existing.subfolderCount, folder.subfolderCount),
                    representativeSong = existing.representativeSong ?: folder.representativeSong,
                    totalDurationMs = existing.totalDurationMs + folder.totalDurationMs,
                    totalSizeBytes = existing.totalSizeBytes + folder.totalSizeBytes,
                    videoCount = existing.videoCount + folder.videoCount,
                    representativeVideo = existing.representativeVideo ?: folder.representativeVideo
                )
            } else {
                byKey[targetKey] = folder.copy(path = norm)
                if (relKey.isNotEmpty()) keyByRel.putIfAbsent(relKey, targetKey)
            }
            if (folder.songCount > 0) {
                uniqueAudioByName.getOrPut(folder.name.trim().lowercase(java.util.Locale.ROOT)) { mutableSetOf() }.add(byKey[targetKey]!!.path)
            }
        }
        if (!hasPreMergedVideos && !(enableFoldersHierarchy && browserState.currentPath != null) && videos.isNotEmpty()) {
            val uniqueNameMap = uniqueAudioByName.mapNotNull { (k, v) -> if (v.size == 1) k to v.first() else null }.toMap()
            videos.groupBy { dev.sagor.mika.model.resolveUnifiedVideoFolderPath(it, uniqueNameMap) }
                .forEach { (normPath, items) ->
                    val directKey = normPath.lowercase(java.util.Locale.ROOT)
                    val relKey = relStorageKey(normPath)
                    val targetKey = if (byKey.containsKey(directKey)) directKey else keyByRel[relKey] ?: directKey
                    val existing = byKey[targetKey]
                    if (existing != null) {
                        byKey[targetKey] = existing.copy(
                            videoCount = existing.videoCount + items.size,
                            representativeVideo = existing.representativeVideo ?: items.firstOrNull(),
                            totalDurationMs = existing.totalDurationMs + items.sumOf { it.durationMs },
                            totalSizeBytes = existing.totalSizeBytes + items.sumOf { it.sizeBytes }
                        )
                    } else {
                        val name = items.firstOrNull()?.folderName?.trim().takeIf { !it.isNullOrEmpty() }
                            ?: normPath.substringAfterLast('/').ifBlank { "Videos" }
                        byKey[targetKey] = FolderItem(
                            name = name,
                            path = normPath,
                            songCount = 0,
                            subfolderCount = 0,
                            representativeSong = null,
                            totalDurationMs = items.sumOf { it.durationMs },
                            totalSizeBytes = items.sumOf { it.sizeBytes },
                            videoCount = items.size,
                            representativeVideo = items.firstOrNull()
                        )
                        if (relKey.isNotEmpty()) keyByRel.putIfAbsent(relKey, targetKey)
                    }
                }
        }
        byKey.values.toList()
    }

    val displayedSongs = remember(browserState.songs, folderQuery) {
        val q = folderQuery.trim()
        if (q.isEmpty()) browserState.songs
        else browserState.songs.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }

    val displayedVideos = remember(browserState.videos, browserState.currentPath, videos, folderQuery) {
        val base = if (browserState.videos.isNotEmpty() || browserState.currentPath == null) {
            browserState.videos
        } else {
            val targetKey = dev.sagor.mika.model.folderPathCanonicalKey(browserState.currentPath)
            videos.filter { video ->
                dev.sagor.mika.model.folderPathCanonicalKey(
                    dev.sagor.mika.model.resolveUnifiedVideoFolderPath(video)
                ) == targetKey
            }
        }
        val q = folderQuery.trim()
        if (q.isEmpty()) base
        else base.filter { it.title.contains(q, ignoreCase = true) }
    }

    val fallbackVideoOnlyItems = remember(selectedVideoFolder, videos, folderQuery) {
        val target = selectedVideoFolder ?: return@remember emptyList()
        val targetKey = dev.sagor.mika.model.folderPathCanonicalKey(target)
        val q = folderQuery.trim()
        videos.filter { video ->
            val vPath = dev.sagor.mika.model.resolveUnifiedVideoFolderPath(video)
            (dev.sagor.mika.model.folderPathCanonicalKey(vPath) == targetKey ||
                video.folderName.equals(target, ignoreCase = true)) &&
                (q.isEmpty() || video.title.contains(q, ignoreCase = true))
        }
    }

    val isInsideVideoFolder = selectedVideoFolder != null
    val isInsideAudioFolder = browserState.currentPath != null
    val isAtRoot = !isInsideVideoFolder && !isInsideAudioFolder

    val unifiedRootFolders = remember(
        mergedRootFolders,
        folderQuery,
        mediaFilter,
        folderSortField,
        folderSortDirection,
        pinnedFolders
    ) {
        val q = folderQuery.trim()
        val filtered = mergedRootFolders.filter { folder ->
            val matchesFilter = when (mediaFilter) {
                FolderMediaFilter.ALL -> folder.totalCount > 0 || folder.subfolderCount > 0
                FolderMediaFilter.AUDIO -> folder.songCount > 0
                FolderMediaFilter.VIDEOS -> folder.videoCount > 0
            }
            val matchesQuery = q.isEmpty() ||
                folder.name.contains(q, ignoreCase = true) ||
                folder.path.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        val baseComparator = when (folderSortField) {
            FolderSortField.NAME -> compareBy<FolderItem, String>(dev.sagor.mika.util.NaturalSort) { it.name }
            FolderSortField.TRACK_COUNT -> compareBy<FolderItem> { it.countForFilter(mediaFilter) }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.name }
            FolderSortField.SUBFOLDER_COUNT -> compareBy<FolderItem> { it.subfolderCount }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.name }
            FolderSortField.SIZE -> compareBy<FolderItem> { it.totalSizeBytes }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.name }
            FolderSortField.DURATION -> compareBy<FolderItem> { it.totalDurationMs }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.name }
        }
        val directionalComparator = if (folderSortDirection == SortDirection.DESCENDING) {
            baseComparator.reversed()
        } else {
            baseComparator
        }
        filtered.sortedWith(
            compareByDescending<FolderItem> { folder ->
                folder.path in pinnedFolders || "video:${folder.name}" in pinnedFolders
            }.then(directionalComparator)
        )
    }

    val totalFolderCount = unifiedRootFolders.size
    val currentScrollKey = remember(browserState.currentPath, selectedVideoFolder) {
        "folders_path_${browserState.currentPath ?: "root"}_${selectedVideoFolder.orEmpty()}"
    }
    val listState = dev.sagor.mika.ui.components.rememberPersistentLazyListState(currentScrollKey)
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val headerState = rememberMikaAutoHideHeaderState()
    LaunchedEffect(isSelectionMode) {
        if (isSelectionMode) headerState.show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        mikaColors.gradientStart.copy(alpha = if (mikaColors.isDark) 0.36f else 0.28f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .nestedScroll(headerState.nestedScrollConnection)
            .testTag("folders_page_root")
    ) {
        if (isSelectionMode) {
            MikaSelectionTopBar(
                selectedCount = selectedSongIds.size,
                onClearSelection = onClearSelection,
                onSelectAllVisible = { onSelectAllVisible(displayedSongs) },
                onInvertSelection = { onInvertSelection(displayedSongs) },
                onBulkFavorite = onBulkFavorite,
                onBulkEditTags = onBulkEditTags,
                onBulkAddToQueue = onBulkAddToQueue,
                onBulkAddToPlaylist = onBulkAddToPlaylist,
                onBulkCopyOrMove = onBulkCopyOrMove,
                onBulkHide = onBulkHide,
                onBulkMoveToTrash = onBulkMoveToTrash,
                applyStatusBarsPadding = false
            )
        } else {
            MikaAutoHideHeaderContainer(state = headerState) {
                MikaGlobalHeader(
                    onOpenDrawer = onOpenDrawer,
                    onOpenSearch = onOpenSearch,
                    onOpenSettings = onOpenSettings,
                    drawerButtonTestTag = "folders_drawer_button",
                    searchButtonTestTag = "folders_top_search_button",
                    settingsButtonTestTag = "folders_top_settings_button",
                    searchDescription = "Search music"
                )
            }
            if (isAtRoot) {
                val selectedFilterIndex = FolderMediaFilter.entries.indexOf(mediaFilter).coerceAtLeast(0)
                val tabIndicatorProgress by animateFloatAsState(
                    targetValue = selectedFilterIndex.toFloat(),
                    animationSpec = tween(durationMillis = 200),
                    label = "folders_tab_indicator_progress"
                )
                MikaSecondaryTabRow(
                    tabs = FolderMediaFilter.entries.map { it.label },
                    selectedTabIndex = selectedFilterIndex,
                    tabScrollProgress = tabIndicatorProgress,
                    onSelectTab = { index ->
                        FolderMediaFilter.entries.getOrNull(index)?.let { filter ->
                            mediaFilter = filter
                            selectedVideoFolder = null
                        }
                    },
                    tabTestTagProvider = { index, _ ->
                        when (FolderMediaFilter.entries.getOrNull(index)) {
                            FolderMediaFilter.ALL -> "folders_tab_all"
                            FolderMediaFilter.AUDIO -> "folders_tab_audio"
                            FolderMediaFilter.VIDEOS -> "folders_tab_video"
                            null -> "folders_tab_$index"
                        }
                    },
                    indicatorTestTag = "folders_tab_indicator"
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        when {
                            selectedVideoFolder != null -> selectedVideoFolder = null
                            browserState.currentPath != null -> {
                                onNavigateUp()
                            }
                            else -> searchExpanded = !searchExpanded
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("folders_count_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isAtRoot) MikaIcons.Folder else MikaIcons.ArrowLeft,
                            contentDescription = if (isAtRoot) "Folders" else "Back",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                selectedVideoFolder != null -> selectedVideoFolder ?: "Video Folder"
                                browserState.currentPath != null -> browserState.currentPath.substringAfterLast('/').ifBlank { "Folder" }
                                else -> "$totalFolderCount Folders"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // Sort Icon Button (icon only)
                Box {
                    val sortLabel = when {
                        isInsideAudioFolder -> sortField.label
                        folderSortField == FolderSortField.NAME -> "Title"
                        else -> folderSortField.label
                    }
                    IconButton(
                        onClick = {
                            if (isInsideAudioFolder) {
                                showInnerSortSheet = true
                            } else {
                                showFolderSortMenu = true
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("folders_sort_btn")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Sort,
                            contentDescription = "Sort folders ($sortLabel)",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    MikaDropdownMenu(
                        expanded = showFolderSortMenu,
                        onDismissRequest = { showFolderSortMenu = false }
                    ) {
                        FolderSortField.entries
                            .filter { enableFoldersHierarchy || it != FolderSortField.SUBFOLDER_COUNT }
                            .forEach { field ->
                            val active = folderSortField == field
                            MikaDropdownMenuItem(
                                selected = active,
                                text = {
                                    Text(
                                        text = if (field == FolderSortField.NAME) "Title" else field.label
                                    )
                                },
                                trailingIcon = if (active) {
                                    {
                                        Icon(
                                            imageVector = if (folderSortDirection == SortDirection.ASCENDING) MikaIcons.ArrowUp else MikaIcons.ArrowDown,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showFolderSortMenu = false
                                    val nextDir = if (active) {
                                        if (folderSortDirection == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING
                                    } else {
                                        SortDirection.ASCENDING
                                    }
                                    if (onUpdateFolderListSort != null) {
                                        onUpdateFolderListSort(field, nextDir)
                                    } else {
                                        onOpenSort()
                                    }
                                }
                            )
                        }
                    }

                    SongSortDropdownMenu(
                        expanded = showInnerSortSheet,
                        onDismissRequest = { showInnerSortSheet = false },
                        currentField = sortField,
                        currentDirection = sortDirection,
                        onSelect = onUpdateFolderSort
                    )
                }

                // Filter & Actions Button
                Box {
                    MikaTooltipIconButton(
                        description = "Filter & actions",
                        onClick = { showFilterMenu = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("folders_filter_btn")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Filter,
                            contentDescription = "Filter folders",
                            tint = if (mediaFilter != FolderMediaFilter.ALL || searchExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    MikaDropdownMenu(
                        expanded = showFilterMenu,
                        onDismissRequest = { showFilterMenu = false }
                    ) {
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.Search, null, modifier = Modifier.size(18.dp)) },
                            text = { Text(if (searchExpanded) "Hide filter bar" else "Search folders") },
                            onClick = {
                                showFilterMenu = false
                                if (searchExpanded) {
                                    searchExpanded = false
                                    folderQuery = ""
                                } else {
                                    searchExpanded = true
                                }
                            }
                        )
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.Refresh, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Rescan media") },
                            onClick = {
                                showFilterMenu = false
                                onRefreshLibrary()
                            }
                        )
                        MikaDropdownMenuItem(
                            leadingIcon = { Icon(MikaIcons.Settings, null, modifier = Modifier.size(18.dp)) },
                            text = { Text("Folder settings") },
                            onClick = {
                                showFilterMenu = false
                                onOpenSettings()
                            }
                        )
                        val activeExcludablePath = when {
                            isInsideAudioFolder && !browserState.currentPath.isNullOrBlank() -> browserState.currentPath
                            selectedVideoFolder != null -> fallbackVideoOnlyItems.firstOrNull()?.folderPath
                                ?.takeIf { it.isNotBlank() } ?: selectedVideoFolder
                            else -> null
                        }
                        if (!activeExcludablePath.isNullOrBlank()) {
                            MikaDropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        MikaIcons.EyeSlash,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = "Exclude this folder",
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                onClick = {
                                    showFilterMenu = false
                                    onExcludeFolder(activeExcludablePath)
                                    if (selectedVideoFolder != null) {
                                        selectedVideoFolder = null
                                    } else {
                                        onNavigateUp()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = searchExpanded) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .height(42.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Search,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (folderQuery.isEmpty()) {
                            Text(
                                text = "Filter audio & video folders...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val folderSearchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                        val folderKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                        LaunchedEffect(Unit) {
                            runCatching { folderSearchFocus.requestFocus() }
                            folderKeyboard?.show()
                        }
                        BasicTextField(
                            value = folderQuery,
                            onValueChange = { folderQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(folderSearchFocus)
                                .testTag("folders_search_input")
                        )
                    }
                    if (folderQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { folderQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.Close,
                                contentDescription = "Clear filter",
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        MikaVerticalFastScroller(
            listState = listState,
            totalItems = unifiedRootFolders.size + displayedSongs.size + displayedVideos.size + 3,
            sectionLabelProvider = { idx ->
                unifiedRootFolders.getOrNull(idx.coerceAtLeast(0))?.name?.trim()?.firstOrNull()?.uppercase()
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("folders_screen"),
                contentPadding = PaddingValues(
                    start = 10.dp,
                    end = 10.dp,
                    top = 4.dp,
                    bottom = if (bottomNavVisible) 180.dp else 120.dp
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Breadcrumbs inside audio folder (only when Folder Hierarchy is enabled)
                if (enableFoldersHierarchy && isInsideAudioFolder && selectedVideoFolder == null) {
                    item(key = "folders_breadcrumbs") {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                count = browserState.breadcrumbs.size,
                                key = { index -> "${index}_${browserState.breadcrumbs[index].second ?: "root"}" },
                                contentType = { "folder_breadcrumb" }
                            ) { index ->
                                val (label, path) = browserState.breadcrumbs[index]
                                val isLast = index == browserState.breadcrumbs.lastIndex
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        onClick = {
                                            flatViewMode = (path == null)
                                            onNavigateFolder(path)
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = if (isLast) {
                                            accent.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLast) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    if (!isLast) {
                                        Icon(
                                            imageVector = MikaIcons.ArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Video-only fallback folder contents page
                val activeVidFolder = selectedVideoFolder
                if (activeVidFolder != null) {
                    if (fallbackVideoOnlyItems.isEmpty()) {
                        item(key = "folder_video_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No videos in this folder",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(
                            items = fallbackVideoOnlyItems,
                            key = { "v_${it.id}_${it.contentUri}" },
                            contentType = { "video_item" }
                        ) { video ->
                            FolderVideoItemRow(
                                video = video,
                                accent = accent,
                                showLikeButton = showLikeButton,
                                onPlay = { onPlayVideo(video) },
                                onToggleFavorite = { onToggleVideoFavorite(video) },
                                onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                onCopy = { onCopyVideos(listOf(video)) },
                                onMove = { onMoveVideos(listOf(video)) },
                                onHide = { onHideVideos(listOf(video)) },
                                onShare = { onShareVideos(listOf(video)) },
                                onInfo = { infoVideo = video },
                                onRemove = { onDeleteVideos(listOf(video)) },
                                onMoreClick = onVideoMoreClick?.let { cb -> { cb(video) } },
                                modifier = Modifier.testTag("folder_video_row_${video.id}")
                            )
                        }
                    }
                } else if (isAtRoot) {
                    // Dedicated root folders view (All / Audio / Video tabs)
                    if (unifiedRootFolders.isEmpty()) {
                        item(key = "folders_root_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (mediaFilter) {
                                        FolderMediaFilter.ALL -> "No folders found"
                                        FolderMediaFilter.AUDIO -> "No audio folders found"
                                        FolderMediaFilter.VIDEOS -> "No video folders found"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(
                            items = unifiedRootFolders,
                            key = { folder -> "uf_${dev.sagor.mika.model.folderPathCanonicalKey(folder.path)}" },
                            contentType = { "unified_folder" }
                        ) { folder ->
                            val isPinned = folder.path in pinnedFolders || "video:${folder.name}" in pinnedFolders
                            val hasSongs = folder.songCount > 0
                            val hasVideos = folder.videoCount > 0
                            val isMixed = hasSongs && hasVideos
                            val frameAccent = when {
                                isPinned -> if (hasSongs) accent else secondary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            }
                            var showFolderMenu by remember(folder.path) { mutableStateOf(false) }
                            Surface(
                                onClick = {
                                    if (enableFoldersHierarchy) {
                                        flatViewMode = false
                                    }
                                    onNavigateFolder(folder.path)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isPinned) {
                                    (if (hasSongs) accent else secondary).copy(alpha = 0.08f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                },
                                border = if (isPinned) {
                                    BorderStroke(1.dp, (if (hasSongs) accent else secondary).copy(alpha = 0.35f))
                                } else null,
                                tonalElevation = if (isPinned) 2.dp else 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(
                                        if (hasSongs || isMixed) "audio_folder_card_${folder.path}"
                                        else "video_folder_card_${folder.name}"
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FolderSilhouetteArtBox(
                                        frameColor = frameAccent,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        when {
                                            folder.representativeSong != null -> {
                                                TrackArtwork(
                                                    song = folder.representativeSong,
                                                    cornerRadius = 9.dp,
                                                    bitmapSizePx = 140,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            folder.representativeVideo != null -> {
                                                FolderVideoThumbnailBox(
                                                    video = folder.representativeVideo,
                                                    accent = secondary,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            else -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (hasVideos && !hasSongs) MikaIcons.VideoLinear else MikaIcons.MusicNote,
                                                        contentDescription = folder.name,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isPinned) {
                                                Icon(
                                                    imageVector = MikaIcons.Pin,
                                                    contentDescription = "Pinned folder",
                                                    tint = if (hasSongs) accent else secondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            val displayCount = folder.countForFilter(mediaFilter)
                                            if (isMixed && mediaFilter == FolderMediaFilter.ALL) {
                                                Icon(
                                                    imageVector = MikaIcons.MusicNote,
                                                    contentDescription = "Audio files",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "${folder.songCount}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                                Icon(
                                                    imageVector = MikaIcons.VideoLinear,
                                                    contentDescription = "Video files",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "${folder.videoCount}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "· $displayCount total",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            } else {
                                                val icon = if (mediaFilter == FolderMediaFilter.VIDEOS || (hasVideos && !hasSongs)) {
                                                    MikaIcons.VideoLinear
                                                } else {
                                                    MikaIcons.MusicNote
                                                }
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                val subSuffix = if (enableFoldersHierarchy && folder.subfolderCount > 0) " · ${folder.subfolderCount} sub" else ""
                                                Text(
                                                    text = "$displayCount$subSuffix",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { showFolderMenu = true },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.MoreVert,
                                                contentDescription = "Folder options",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        MikaDropdownMenu(
                                            expanded = showFolderMenu,
                                            onDismissRequest = { showFolderMenu = false }
                                        ) {
                                            MikaDropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (isPinned) MikaIcons.PinBold else MikaIcons.Pin,
                                                        contentDescription = null,
                                                        tint = if (isPinned) accent else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                text = {
                                                    Text(
                                                        text = if (isPinned) "Unpin folder" else "Pin folder",
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                },
                                                onClick = {
                                                    showFolderMenu = false
                                                    onTogglePinFolder(folder.path)
                                                }
                                            )
                                            if (hasSongs) {
                                                MikaDropdownMenuItem(
                                                    leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
                                                    text = { Text("Play folder", fontWeight = FontWeight.Bold) },
                                                    onClick = {
                                                        showFolderMenu = false
                                                        onPlayFolderByPath(folder.path)
                                                    }
                                                )
                                                MikaDropdownMenuItem(
                                                    leadingIcon = { Icon(MikaIcons.EyeSlash, null, modifier = Modifier.size(18.dp)) },
                                                    text = { Text("Exclude folder", fontWeight = FontWeight.Bold) },
                                                    onClick = {
                                                        showFolderMenu = false
                                                        onExcludeFolder(folder.path)
                                                    }
                                                )
                                            } else {
                                                MikaDropdownMenuItem(
                                                    leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
                                                    text = { Text("Open folder", fontWeight = FontWeight.Bold) },
                                                    onClick = {
                                                        showFolderMenu = false
                                                        onNavigateFolder(folder.path)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Dedicated opened folder contents view (no root folder list!)
                    if (enableFoldersHierarchy && unifiedRootFolders.isNotEmpty()) {
                        items(
                            items = unifiedRootFolders,
                            key = { folder -> "sub_${dev.sagor.mika.model.folderPathCanonicalKey(folder.path)}" },
                            contentType = { "unified_folder" }
                        ) { folder ->
                            val hasSongs = folder.songCount > 0
                            val hasVideos = folder.videoCount > 0
                            val frameAccent = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            Surface(
                                onClick = {
                                    flatViewMode = false
                                    onNavigateFolder(folder.path)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audio_folder_card_${folder.path}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FolderSilhouetteArtBox(
                                        frameColor = frameAccent,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        when {
                                            folder.representativeSong != null -> {
                                                TrackArtwork(
                                                    song = folder.representativeSong,
                                                    cornerRadius = 9.dp,
                                                    bitmapSizePx = 140,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            folder.representativeVideo != null -> {
                                                FolderVideoThumbnailBox(
                                                    video = folder.representativeVideo,
                                                    accent = secondary,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            else -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (hasVideos && !hasSongs) MikaIcons.VideoLinear else MikaIcons.Folder,
                                                        contentDescription = folder.name,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${folder.countForFilter(mediaFilter)} items",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    Icon(
                                        imageVector = MikaIcons.ArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    val showSongsInFolder = mediaFilter != FolderMediaFilter.VIDEOS
                    val showVideosInFolder = mediaFilter != FolderMediaFilter.AUDIO
                    val visibleSongsCount = if (showSongsInFolder) displayedSongs.size else 0
                    val visibleVideosCount = if (showVideosInFolder) displayedVideos.size else 0

                    if (visibleSongsCount == 0 && visibleVideosCount == 0 && (!enableFoldersHierarchy || unifiedRootFolders.isEmpty())) {
                        item(key = "folder_contents_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No matching media in this folder",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (showSongsInFolder) {
                        items(displayedSongs, key = { it.id }, contentType = { "folder_song" }) { song ->
                            SongRow(
                                song = song,
                                isCurrentTrack = song.id == currentSongId,
                                isPlaying = isPlaying,
                                isSelectionMode = isSelectionMode,
                                isSelected = song.id in selectedSongIds,
                                showLyricsBadge = showLyricsBadges,
                                onClick = {
                                    if (isSelectionMode) onToggleSongSelection(song.id)
                                    else onPlaySong(song, displayedSongs)
                                },
                                onLongClick = { onToggleSongSelection(song.id) },
                                onMoreClick = { onSongMoreClick(song) },
                                onLyricsBadgeLongClick = onLyricsBadgeLongClick?.let { cb -> { cb(song) } },
                                showLikeButton = showLikeButton,
                                swipeLeftAction = swipeLeftAction,
                                swipeRightAction = swipeRightAction,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood
                            )
                        }
                    }

                    if (showVideosInFolder && displayedVideos.isNotEmpty()) {
                        items(
                            items = displayedVideos,
                            key = { "fv_${it.id}_${it.contentUri}" },
                            contentType = { "folder_video" }
                        ) { video ->
                            FolderVideoItemRow(
                                video = video,
                                accent = accent,
                                showLikeButton = showLikeButton,
                                onPlay = { onPlayVideo(video) },
                                onToggleFavorite = { onToggleVideoFavorite(video) },
                                onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                onCopy = { onCopyVideos(listOf(video)) },
                                onMove = { onMoveVideos(listOf(video)) },
                                onHide = { onHideVideos(listOf(video)) },
                                onShare = { onShareVideos(listOf(video)) },
                                onInfo = { infoVideo = video },
                                onRemove = { onDeleteVideos(listOf(video)) },
                                onMoreClick = onVideoMoreClick?.let { cb -> { cb(video) } },
                                modifier = Modifier.testTag("folder_video_row_${video.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderVideoItemRow(
    video: VideoItem,
    accent: Color,
    showLikeButton: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRateAndMood: (() -> Unit)?,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showVideoMenu by remember(video.contentUri) { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(54.dp)) {
                FolderVideoThumbnailBox(
                    video = video,
                    accent = accent,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(11.dp))
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add("Video")
                    if (video.durationMs > 0L) add(Formatters.formatDuration(video.durationMs))
                    if (video.sizeBytes > 0L) add(Formatters.formatFileSize(video.sizeBytes))
                    if (video.rating > 0) add("★${video.rating}")
                    if (video.mood.isNotBlank()) add(video.mood)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showLikeButton) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_folder_like_${video.id}")
                ) {
                    Icon(
                        imageVector = if (video.isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                        contentDescription = if (video.isFavorite) "Unlike video" else "Like video",
                        tint = if (video.isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = {
                        if (onMoreClick != null) onMoreClick() else showVideoMenu = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_folder_more_${video.id}")
                ) {
                    Icon(
                        imageVector = MikaIcons.MoreVert,
                        contentDescription = "Video options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (onMoreClick == null) {
                    VideoItemDropdownMenu(
                        expanded = showVideoMenu,
                        onDismiss = { showVideoMenu = false },
                        onPlay = onPlay,
                        isFavorite = video.isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onRateAndMood = onRateAndMood,
                        onCopy = onCopy,
                        onMove = onMove,
                        onHide = onHide,
                        onShare = onShare,
                        onInfo = onInfo,
                        onRemove = onRemove
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderSilhouetteArtBox(
    frameColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.1.dp.toPx()
            val inset = strokePx / 2f
            val w = size.width - strokePx
            val h = size.height - strokePx
            val r = 10.dp.toPx()
            val tabWidth = w * 0.36f
            val tabDrop = 3.2.dp.toPx()

            val folderPath = Path().apply {
                moveTo(inset + r, inset)
                lineTo(inset + tabWidth, inset)
                cubicTo(
                    inset + tabWidth + 2.5.dp.toPx(), inset,
                    inset + tabWidth + 2.5.dp.toPx(), inset + tabDrop,
                    inset + tabWidth + 6.5.dp.toPx(), inset + tabDrop
                )
                lineTo(inset + w - r, inset + tabDrop)
                cubicTo(
                    inset + w, inset + tabDrop,
                    inset + w, inset + tabDrop + r * 0.45f,
                    inset + w, inset + tabDrop + r
                )
                lineTo(inset + w, inset + h - r)
                cubicTo(
                    inset + w, inset + h,
                    inset + w - r, inset + h,
                    inset + w - r, inset + h
                )
                lineTo(inset + r, inset + h)
                cubicTo(
                    inset, inset + h,
                    inset, inset + h - r,
                    inset, inset + h - r
                )
                lineTo(inset, inset + r)
                cubicTo(
                    inset, inset,
                    inset + r, inset,
                    inset + r, inset
                )
            }
            drawPath(
                path = folderPath,
                color = frameColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val innerPad = 4.5.dp.toPx()
            drawRoundRect(
                color = frameColor.copy(alpha = 0.16f),
                topLeft = Offset(innerPad, innerPad + 1.5.dp.toPx()),
                size = Size(size.width - innerPad * 2f, size.height - innerPad * 2f - 1.5.dp.toPx()),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 5.5.dp, end = 5.5.dp, top = 7.dp, bottom = 5.5.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun FolderVideoThumbnailBox(
    video: VideoItem?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thumbBitmap by remember(video?.contentUri) {
        mutableStateOf(video?.let { VideoScanner.getCachedMemoryThumbnail(it.contentUri) })
    }
    LaunchedEffect(video?.contentUri) {
        if (video != null && thumbBitmap == null) {
            thumbBitmap = VideoScanner.getOrLoadThumbnail(context, video)
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumbBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = video?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = MikaIcons.VideoLinear,
                contentDescription = video?.title,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
