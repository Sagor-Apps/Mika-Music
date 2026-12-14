package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaSelectionAction
import dev.sagor.mika.ui.components.MikaSelectionBottomBar
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.TypedSortBottomSheet
import dev.sagor.mika.ui.components.VideoLibraryHeader
import dev.sagor.mika.ui.components.mikaDragSelectVertical
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosScreen(
    videos: List<VideoItem>,
    currentVideoId: String?,
    isPlaying: Boolean,
    isLoading: Boolean,
    sortField: VideoSortField,
    sortDirection: SortDirection,
    bottomNavVisible: Boolean,
    onPlayVideo: (VideoItem) -> Unit,
    onRemoveVideo: (VideoItem) -> Unit,
    onSetSort: (VideoSortField, SortDirection) -> Unit,
    onRefresh: () -> Unit,
    onDeepScan: () -> Unit = {},
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickVideos: () -> Unit = {},
    onPickVideoFolder: () -> Unit = {},
    isGridView: Boolean = false,
    onToggleGridView: (Boolean) -> Unit = {},
    onCopyVideos: (List<VideoItem>) -> Unit = {},
    onMoveVideos: (List<VideoItem>) -> Unit = {},
    onDeleteVideos: ((List<VideoItem>) -> Unit)? = null,
    onHideVideos: (List<VideoItem>) -> Unit = {},
    onShareVideos: (List<VideoItem>) -> Unit = {},
    onToggleVideoFavorite: (VideoItem) -> Unit = {},
    onBulkFavoriteVideos: (List<VideoItem>, Boolean) -> Unit = { _, _ -> },
    onRateAndMoodVideo: ((VideoItem) -> Unit)? = null,
    onSelectionModeChange: (Boolean) -> Unit = {},
    scrollToTopTrigger: Int = 0,
    hasStoragePermission: Boolean = true,
    onRequestStoragePermission: () -> Unit = {},
    onAddVideosToPlaylist: (List<VideoItem>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var pullRefreshing by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }
    var selectedTreePath by remember { mutableStateOf("") }
    var selectedVideoUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dragSelectActive by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }

    val bottomContentPadding = if (bottomNavVisible || selectedVideoUris.isNotEmpty()) 184.dp else 124.dp

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0 && pagerState.currentPage == 0) {
            if (isGridView) {
                gridState.animateScrollToItem(0)
            } else {
                listState.animateScrollToItem(0)
            }
        }
    }

    LaunchedEffect(isLoading) {
        if (!isLoading) {
            pullRefreshing = false
        }
    }

    LaunchedEffect(videos) {
        val valid = videos.mapTo(HashSet()) { it.contentUri }
        selectedVideoUris = selectedVideoUris.filterTo(LinkedHashSet()) { it in valid }
        if (selectedVideoUris.isEmpty()) dragSelectActive = false
    }

    val isSelectionMode = selectedVideoUris.isNotEmpty()
    LaunchedEffect(isSelectionMode) {
        onSelectionModeChange(isSelectionMode)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionModeChange(false) }
    }
    BackHandler(enabled = isSelectionMode) {
        selectedVideoUris = emptySet()
        dragSelectActive = false
    }

    val filteredVideos = remember(videos, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            videos
        } else {
            videos.filter { video ->
                video.title.contains(q, ignoreCase = true) ||
                    video.folderName.contains(q, ignoreCase = true) ||
                    video.folderPath.contains(q, ignoreCase = true)
            }
        }
    }

    val folderSummaries = remember(filteredVideos, sortField, sortDirection) {
        buildVideoFolderSummaries(
            videos = filteredVideos,
            sortField = sortField,
            sortDirection = sortDirection
        )
    }

    LaunchedEffect(folderSummaries) {
        if (selectedFolderPath != null && folderSummaries.none { it.path == selectedFolderPath }) {
            selectedFolderPath = null
        }
    }

    val activeFolderSummary = remember(folderSummaries, selectedFolderPath) {
        selectedFolderPath?.let { path -> folderSummaries.firstOrNull { it.path == path } }
    }

    val videoTreeRoot = remember(filteredVideos) {
        buildVideoFolderTree(filteredVideos)
    }

    LaunchedEffect(videoTreeRoot) {
        if (selectedTreePath.isNotEmpty() && findTreeNode(videoTreeRoot, selectedTreePath) == null) {
            selectedTreePath = ""
        }
    }

    val focusedTreeNode = remember(videoTreeRoot, selectedTreePath) {
        findTreeNode(videoTreeRoot, selectedTreePath) ?: videoTreeRoot
    }

    val activeVisibleVideos = remember(
        pagerState.currentPage,
        filteredVideos,
        activeFolderSummary,
        focusedTreeNode
    ) {
        when (pagerState.currentPage) {
            1 -> activeFolderSummary?.videos ?: filteredVideos
            2 -> collectTreeVideos(focusedTreeNode)
            else -> filteredVideos
        }
    }

    val selectedVideos = remember(selectedVideoUris, videos) {
        videos.filter { it.contentUri in selectedVideoUris }
    }

    val countLabel = when (pagerState.currentPage) {
        1 -> {
            val drilled = activeFolderSummary
            if (drilled != null) {
                formatVideoCountLabel(drilled.videos.size)
            } else {
                formatFolderCountLabel(folderSummaries.size)
            }
        }
        2 -> formatVideoCountLabel(focusedTreeNode.totalVideoCount)
        else -> formatVideoCountLabel(filteredVideos.size)
    }

    fun toggleVideoSelection(uri: String) {
        val next = selectedVideoUris.toMutableSet()
        if (!next.add(uri)) next.remove(uri)
        selectedVideoUris = next
        if (next.isEmpty()) dragSelectActive = false
    }

    fun deleteTargetVideos(targets: List<VideoItem>) {
        if (targets.isEmpty()) return
        if (onDeleteVideos != null) {
            onDeleteVideos(targets)
        } else {
            targets.forEach(onRemoveVideo)
        }
    }

    infoVideo?.let { target ->
        VideoInfoDialog(video = target, onDismiss = { infoVideo = null })
    }

    val sortFields = remember {
        listOf(
            VideoSortField.TITLE,
            VideoSortField.DATE_ADDED,
            VideoSortField.SIZE,
            VideoSortField.DURATION
        )
    }

    if (showSortMenu) {
        val effectiveField = if (sortField in sortFields) sortField else VideoSortField.DATE_ADDED
        TypedSortBottomSheet(
            title = "Sort Videos",
            fields = sortFields,
            currentField = effectiveField,
            currentDirection = sortDirection,
            labelProvider = { field ->
                when (field) {
                    VideoSortField.TITLE -> "Name"
                    VideoSortField.DATE_ADDED -> "Date added"
                    VideoSortField.SIZE -> "Size"
                    VideoSortField.DURATION -> "Duration"
                    else -> field.label
                }
            },
            iconProvider = { field ->
                when (field) {
                    VideoSortField.TITLE -> MikaIcons.VideoLinear
                    VideoSortField.DURATION -> MikaIcons.Clock
                    VideoSortField.DATE_ADDED -> MikaIcons.Calendar
                    VideoSortField.SIZE -> MikaIcons.AudioSquare
                    VideoSortField.FOLDER -> MikaIcons.Folder
                    VideoSortField.RESOLUTION -> MikaIcons.AspectRatio
                }
            },
            onSelect = onSetSort,
            onDismiss = { showSortMenu = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        mikaColors.gradientStart.copy(alpha = if (mikaColors.isDark) 0.45f else 0.35f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .testTag("videos_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isSelectionMode) Modifier.statusBarsPadding() else Modifier)
        ) {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedVideoUris.size,
                    totalVisibleCount = activeVisibleVideos.size,
                    dragSelectActive = if (!isGridView && pagerState.currentPage == 0) dragSelectActive else false,
                    onToggleDragSelect = if (!isGridView && pagerState.currentPage == 0) {
                        { dragSelectActive = !dragSelectActive }
                    } else null,
                    showQuickActionsInTopBar = false,
                    onClearSelection = {
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                    },
                    onSelectAllVisible = {
                        selectedVideoUris = activeVisibleVideos.mapTo(LinkedHashSet()) { it.contentUri }
                    },
                    onInvertSelection = {
                        val visibleUris = activeVisibleVideos.map { it.contentUri }
                        selectedVideoUris = visibleUris.filterTo(LinkedHashSet()) { it !in selectedVideoUris }
                    },
                    applyStatusBarsPadding = true
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Open menu",
                        onClick = onOpenDrawer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.DrawerMenu,
                            contentDescription = "Open menu",
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = "Videos",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = LocalMikaHeadingFontFamily.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedVisibility(visible = isLoading) {
                            Text(
                                text = "Updating…",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.testTag("videos_updating_indicator")
                            )
                        }
                    }
                    MikaTooltipIconButton(
                        description = if (searchExpanded) "Close search" else "Search videos",
                        onClick = {
                            if (searchExpanded) {
                                searchExpanded = false
                                query = ""
                            } else {
                                searchExpanded = true
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (searchExpanded) MikaIcons.Close else MikaIcons.Search,
                            contentDescription = "Search videos",
                            tint = if (searchExpanded) accent else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                    }
                    MikaTooltipIconButton(
                        description = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Settings,
                            contentDescription = "Settings",
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                    }
                    Box {
                        MikaTooltipIconButton(
                            description = "More options",
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("videos_more_menu")
                        ) {
                            Icon(
                                imageVector = MikaIcons.MoreVert,
                                contentDescription = "More options",
                                modifier = Modifier.size(mikaScaledIcon(24.dp))
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh") },
                                leadingIcon = {
                                    Icon(MikaIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onRefresh()
                                },
                                modifier = Modifier.testTag("videos_refresh_action")
                            )
                            DropdownMenuItem(
                                text = { Text("Deep scan") },
                                leadingIcon = {
                                    Icon(MikaIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onDeepScan()
                                },
                                modifier = Modifier.testTag("videos_deep_scan_action")
                            )
                            DropdownMenuItem(
                                text = { Text("Add Folder") },
                                leadingIcon = {
                                    Icon(MikaIcons.FolderAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onPickVideoFolder()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Pick Videos") },
                                leadingIcon = {
                                    Icon(MikaIcons.VideoLinear, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onPickVideos()
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = searchExpanded && !isSelectionMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .height(42.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(MikaIcons.Search, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search video title or folder...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("videos_search_input")
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable { query = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(MikaIcons.Close, contentDescription = "Clear search", modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }

            VideoLibraryHeader(
                selectedTabIndex = pagerState.currentPage,
                tabScrollProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 2f),
                onSelectTab = { targetPage ->
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(targetPage)
                    }
                },
                countLabel = countLabel,
                isGridView = isGridView,
                onToggleGridView = { onToggleGridView(!isGridView) },
                onOpenSort = { showSortMenu = true }
            )

            if (isLoading && videos.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            PullToRefreshBox(
                isRefreshing = pullRefreshing,
                onRefresh = {
                    pullRefreshing = true
                    onRefresh()
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("videos_horizontal_pager")
                ) { page ->
                    when {
                        !hasStoragePermission && videos.isEmpty() && !isLoading -> {
                            VideosMissingPermissionState(
                                onRequestPermission = onRequestStoragePermission,
                                onPickVideoFolder = onPickVideoFolder,
                                onPickVideos = onPickVideos
                            )
                        }
                        videos.isEmpty() && isLoading -> {
                            VideosSkeletonLoader(
                                isGridView = isGridView,
                                bottomPadding = bottomContentPadding
                            )
                        }
                        videos.isEmpty() -> {
                            VideosEmptyLibraryState(
                                onRefresh = onRefresh,
                                onDeepScan = onDeepScan,
                                onPickVideoFolder = onPickVideoFolder
                            )
                        }
                        filteredVideos.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No matching videos",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Clear your search or pull down to refresh.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        page == 0 -> {
                            AnimatedContent(
                                targetState = isGridView,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                label = "videos_tab_layout_switch",
                                modifier = Modifier.fillMaxSize()
                            ) { grid ->
                                if (grid) {
                                    LazyVerticalGrid(
                                        state = gridState,
                                        columns = GridCells.Fixed(2),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 14.dp,
                                            end = 14.dp,
                                            top = 8.dp,
                                            bottom = bottomContentPadding
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        gridItems(
                                            items = filteredVideos,
                                            key = { "${it.id}_${it.contentUri}" },
                                            contentType = { "video_grid_card" }
                                        ) { video ->
                                            val isActive = video.id == currentVideoId
                                            val isSelected = video.contentUri in selectedVideoUris
                                            VideoGridCard(
                                                video = video,
                                                isActive = isActive,
                                                isPlaying = isActive && isPlaying,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = isSelected,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        toggleVideoSelection(video.contentUri)
                                                    } else {
                                                        onPlayVideo(video)
                                                    }
                                                },
                                                onLongClick = { toggleVideoSelection(video.contentUri) },
                                                onToggleFavorite = { onToggleVideoFavorite(video) },
                                                onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                                onAddToPlaylist = { onAddVideosToPlaylist(listOf(video)) },
                                                onCopy = { onCopyVideos(listOf(video)) },
                                                onMove = { onMoveVideos(listOf(video)) },
                                                onHide = { onHideVideos(listOf(video)) },
                                                onShare = { onShareVideos(listOf(video)) },
                                                onInfo = { infoVideo = video },
                                                onRemove = { deleteTargetVideos(listOf(video)) }
                                            )
                                        }
                                    }
                                } else {
                                    val orderedUris = remember(filteredVideos) { filteredVideos.map { it.contentUri } }
                                    MikaVerticalFastScroller(
                                        listState = listState,
                                        totalItems = filteredVideos.size + 1,
                                        sectionLabelProvider = { idx ->
                                            filteredVideos.getOrNull((idx - 1).coerceAtLeast(0))
                                                ?.title?.trim()?.firstOrNull()?.uppercase()
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .mikaDragSelectVertical(
                                                    listState = listState,
                                                    orderedKeys = orderedUris,
                                                    selectedKeys = selectedVideoUris,
                                                    isSelectionMode = isSelectionMode,
                                                    dragSelectModeEnabled = dragSelectActive,
                                                    onSelectionChange = { selectedVideoUris = it }
                                                ),
                                            contentPadding = PaddingValues(
                                                start = 14.dp,
                                                end = 14.dp,
                                                top = 8.dp,
                                                bottom = bottomContentPadding
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(
                                                items = filteredVideos,
                                                key = { "${it.id}_${it.contentUri}" },
                                                contentType = { "video_list_card" }
                                            ) { video ->
                                                val isActive = video.id == currentVideoId
                                                val isSelected = video.contentUri in selectedVideoUris
                                                VideoListCard(
                                                    video = video,
                                                    isActive = isActive,
                                                    isPlaying = isActive && isPlaying,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isSelected,
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            toggleVideoSelection(video.contentUri)
                                                        } else {
                                                            onPlayVideo(video)
                                                        }
                                                    },
                                                    onLongClick = { toggleVideoSelection(video.contentUri) },
                                                    onToggleFavorite = { onToggleVideoFavorite(video) },
                                                    onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                                    onAddToPlaylist = { onAddVideosToPlaylist(listOf(video)) },
                                                    onCopy = { onCopyVideos(listOf(video)) },
                                                    onMove = { onMoveVideos(listOf(video)) },
                                                    onHide = { onHideVideos(listOf(video)) },
                                                    onShare = { onShareVideos(listOf(video)) },
                                                    onInfo = { infoVideo = video },
                                                    onRemove = { deleteTargetVideos(listOf(video)) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        page == 1 -> {
                            VideoFoldersTabContent(
                                folders = folderSummaries,
                                selectedFolderPath = selectedFolderPath,
                                onSelectFolderPath = { selectedFolderPath = it },
                                isGridView = isGridView,
                                currentVideoId = currentVideoId,
                                isPlaying = isPlaying,
                                isSelectionMode = isSelectionMode,
                                selectedVideoUris = selectedVideoUris,
                                dragSelectActive = dragSelectActive,
                                onSelectionChange = { selectedVideoUris = it },
                                onToggleVideoSelection = ::toggleVideoSelection,
                                onPlayVideo = onPlayVideo,
                                onToggleVideoFavorite = onToggleVideoFavorite,
                                onRateAndMoodVideo = onRateAndMoodVideo,
                                onAddToPlaylist = { video -> onAddVideosToPlaylist(listOf(video)) },
                                onCopyVideos = onCopyVideos,
                                onMoveVideos = onMoveVideos,
                                onHideVideos = onHideVideos,
                                onShareVideos = onShareVideos,
                                onInfoVideo = { infoVideo = it },
                                onDeleteVideos = ::deleteTargetVideos,
                                bottomPadding = bottomContentPadding,
                                scrollToTopTrigger = if (pagerState.currentPage == 1) scrollToTopTrigger else 0
                            )
                        }
                        else -> {
                            VideoFolderTreeTabContent(
                                rootNode = videoTreeRoot,
                                selectedTreePath = selectedTreePath,
                                onSelectTreePath = { selectedTreePath = it },
                                currentVideoId = currentVideoId,
                                isPlaying = isPlaying,
                                isSelectionMode = isSelectionMode,
                                selectedVideoUris = selectedVideoUris,
                                onToggleVideoSelection = ::toggleVideoSelection,
                                onPlayVideo = onPlayVideo,
                                onToggleVideoFavorite = onToggleVideoFavorite,
                                onRateAndMoodVideo = onRateAndMoodVideo,
                                onAddToPlaylist = { video -> onAddVideosToPlaylist(listOf(video)) },
                                onCopyVideos = onCopyVideos,
                                onMoveVideos = onMoveVideos,
                                onHideVideos = onHideVideos,
                                onShareVideos = onShareVideos,
                                onInfoVideo = { infoVideo = it },
                                onDeleteVideos = ::deleteTargetVideos,
                                bottomPadding = bottomContentPadding,
                                scrollToTopTrigger = if (pagerState.currentPage == 2) scrollToTopTrigger else 0
                            )
                        }
                    }
                }
            }
        }

        MikaSelectionBottomBar(
            visible = isSelectionMode,
            actions = listOf(
                MikaSelectionAction(
                    id = "playlist",
                    label = "Playlist",
                    icon = MikaIcons.PlaylistAdd,
                    onClick = {
                        val targets = selectedVideos
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                        onAddVideosToPlaylist(targets)
                    }
                ),
                MikaSelectionAction(
                    id = "share",
                    label = "Share",
                    icon = MikaIcons.Share,
                    onClick = {
                        val targets = selectedVideos
                        onShareVideos(targets)
                    }
                ),
                MikaSelectionAction(
                    id = "delete",
                    label = "Delete",
                    icon = MikaIcons.Trash,
                    isDestructive = true,
                    onClick = {
                        val targets = selectedVideos
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                        deleteTargetVideos(targets)
                    }
                ),
                MikaSelectionAction(
                    id = "all",
                    label = "All",
                    icon = MikaIcons.SelectAll,
                    onClick = { selectedVideoUris = activeVisibleVideos.mapTo(LinkedHashSet()) { it.contentUri } }
                ),
                MikaSelectionAction(
                    id = "invert",
                    label = "Invert",
                    icon = MikaIcons.InvertSelection,
                    onClick = {
                        val visibleUris = activeVisibleVideos.map { it.contentUri }
                        selectedVideoUris = visibleUris.filterTo(LinkedHashSet()) { it !in selectedVideoUris }
                    }
                ),
                MikaSelectionAction(
                    id = "favorite",
                    label = "Favorite",
                    icon = MikaIcons.HeartLinear,
                    onClick = {
                        val targets = selectedVideos
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                        onBulkFavoriteVideos(targets, true)
                    }
                ),
                MikaSelectionAction(
                    id = "copy",
                    label = "Copy",
                    icon = MikaIcons.Copy,
                    onClick = {
                        val targets = selectedVideos
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                        onCopyVideos(targets)
                    }
                ),
                MikaSelectionAction(
                    id = "move",
                    label = "Move",
                    icon = MikaIcons.FolderMove,
                    onClick = {
                        val targets = selectedVideos
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                        onMoveVideos(targets)
                    }
                ),
                MikaSelectionAction(
                    id = "hide",
                    label = "Hide",
                    icon = MikaIcons.EyeSlash,
                    onClick = {
                        val targets = selectedVideos
                        selectedVideoUris = emptySet()
                        dragSelectActive = false
                        onHideVideos(targets)
                    }
                )
            ),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

private fun formatVideoCountLabel(count: Int): String =
    if (count == 1) "1 Video" else "$count Videos"

private fun formatFolderCountLabel(count: Int): String =
    if (count == 1) "1 Folder" else "$count Folders"

private fun collectTreeVideos(node: VideoTreeNode): List<VideoItem> = buildList {
    addAll(node.directVideos)
    node.children.forEach { addAll(collectTreeVideos(it)) }
}

@Composable
private fun VideosMissingPermissionState(
    onRequestPermission: () -> Unit,
    onPickVideoFolder: () -> Unit,
    onPickVideos: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("videos_missing_permission_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MikaIcons.VideoLinear,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Storage Permission Required",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Allow media access so Mika can display your device videos, folders, and watch progress.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onRequestPermission,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("videos_permission_button")
        ) {
            Text("Grant Permission", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = onPickVideoFolder,
                leadingIcon = { Icon(MikaIcons.FolderAdd, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Add Folder", fontWeight = FontWeight.Bold) }
            )
            FilterChip(
                selected = false,
                onClick = onPickVideos,
                leadingIcon = { Icon(MikaIcons.VideoLinear, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Pick Videos", fontWeight = FontWeight.Bold) }
            )
        }
    }
}

@Composable
private fun VideosEmptyLibraryState(
    onRefresh: () -> Unit,
    onDeepScan: () -> Unit,
    onPickVideoFolder: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("videos_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MikaIcons.VideoLinear,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No Videos Found Yet",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Pull down to refresh, run Deep Scan, or add a video folder.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onRefresh,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("videos_empty_rescan_button")
            ) {
                Icon(MikaIcons.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Refresh", fontWeight = FontWeight.Bold)
            }
            FilterChip(
                selected = false,
                onClick = onDeepScan,
                leadingIcon = { Icon(MikaIcons.Search, null, modifier = Modifier.size(16.dp)) },
                label = { Text("Deep scan", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("videos_empty_deep_scan_button")
            )
        }
        Spacer(Modifier.height(10.dp))
        FilterChip(
            selected = false,
            onClick = onPickVideoFolder,
            leadingIcon = { Icon(MikaIcons.FolderAdd, null, modifier = Modifier.size(16.dp)) },
            label = { Text("Add Folder", fontWeight = FontWeight.Bold) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VideoGridCard(
    video: VideoItem,
    isActive: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRateAndMood: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var showMenu by remember { mutableStateOf(false) }

    MikaGlassSurface(
        shape = RoundedCornerShape(12.dp),
        tintColor = if (isSelected || isActive) accent else Color.Transparent,
        tintStrength = when {
            isSelected -> 0.18f
            isActive -> 0.13f
            else -> 0.04f
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(1.5.dp, accent, RoundedCornerShape(12.dp)) else Modifier
            )
            .testTag("video_grid_card_${video.id}")
    ) {
        Column(
            modifier = Modifier
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                VideoThumbnailBox(
                    video = video,
                    isSelected = isSelected,
                    isSelectionMode = isSelectionMode,
                    showResolutionBadge = true,
                    modifier = Modifier.fillMaxSize()
                )
                if (video.rating > 0 || video.mood.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 5.dp, bottom = if (video.lastPositionMs > 0L) 7.dp else 5.dp)
                    ) {
                        Text(
                            text = buildList {
                                if (video.rating > 0) add("★${video.rating}")
                                if (video.mood.isNotBlank()) add(video.mood)
                            }.joinToString(" "),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFBBF24),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildList {
                            if (isPlaying) add("Active")
                            if (video.folderName.isNotBlank()) add(video.folderName)
                            if (video.sizeBytes > 0L) add(Formatters.formatFileSize(video.sizeBytes))
                        }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isSelectionMode) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_more_${video.id}")
                        ) {
                            Icon(MikaIcons.MoreVert, contentDescription = "Video options", modifier = Modifier.size(20.dp))
                        }
                        VideoItemDropdownMenu(
                            expanded = showMenu,
                            onDismiss = { showMenu = false },
                            onPlay = onClick,
                            isFavorite = video.isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onRateAndMood = onRateAndMood,
                            onAddToPlaylist = onAddToPlaylist,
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VideoListCard(
    video: VideoItem,
    isActive: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRateAndMood: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var showMenu by remember { mutableStateOf(false) }

    MikaGlassSurface(
        shape = RoundedCornerShape(12.dp),
        tintColor = if (isSelected || isActive) accent else Color.Transparent,
        tintStrength = when {
            isSelected -> 0.16f
            isActive -> 0.12f
            else -> 0.04f
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(1.5.dp, accent, RoundedCornerShape(12.dp)) else Modifier
            )
            .testTag("video_list_card_${video.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) accent else MaterialTheme.colorScheme.surfaceContainerHighest
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) MikaIcons.TickCircle else MikaIcons.Check,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            VideoThumbnailBox(
                video = video,
                isSelected = isSelected,
                isSelectionMode = false,
                showResolutionBadge = false,
                modifier = Modifier
                    .width(120.dp)
                    .height(70.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val resLabel = when {
                        video.height >= 2160 -> "4K"
                        video.height > 0 -> "${video.height}p"
                        else -> null
                    }
                    if (resLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = resLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (video.rating > 0) {
                        Text(
                            text = "★${video.rating}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF59E0B),
                            maxLines = 1
                        )
                    }
                    if (video.mood.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = video.mood,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    val meta = buildList {
                        if (video.folderName.isNotBlank()) add(video.folderName)
                        if (video.sizeBytes > 0L) add(Formatters.formatFileSize(video.sizeBytes))
                    }.joinToString(" · ")
                    Text(
                        text = if (isPlaying) "Active · $meta" else meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isSelectionMode) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_more_${video.id}")
                    ) {
                        Icon(
                            imageVector = MikaIcons.MoreVert,
                            contentDescription = "Video options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    VideoItemDropdownMenu(
                        expanded = showMenu,
                        onDismiss = { showMenu = false },
                        onPlay = onClick,
                        isFavorite = video.isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onRateAndMood = onRateAndMood,
                        onAddToPlaylist = onAddToPlaylist,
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
fun VideoItemDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onRateAndMood: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onHide: (() -> Unit)? = null,
    hideLabel: String = "Hide",
    onShare: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            leadingIcon = { Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp)) },
            text = { Text("Play", fontWeight = FontWeight.Bold) },
            onClick = { onDismiss(); onPlay() }
        )
        if (onToggleFavorite != null) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = if (isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                        contentDescription = null,
                        tint = if (isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = { Text(if (isFavorite) "Unlike" else "Like", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onToggleFavorite() }
            )
        }
        if (onAddToPlaylist != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.PlaylistAdd, null, modifier = Modifier.size(18.dp)) },
                text = { Text("Add to Playlist", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onAddToPlaylist() }
            )
        }
        if (onRateAndMood != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.Mood, null, modifier = Modifier.size(18.dp)) },
                text = { Text("Mood & Rating", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onRateAndMood() }
            )
        }
        if (onCopy != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(18.dp)) },
                text = { Text("Copy to Folder", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onCopy() }
            )
        }
        if (onMove != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.FolderMove, null, modifier = Modifier.size(18.dp)) },
                text = { Text("Move to Folder", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onMove() }
            )
        }
        if (onHide != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.EyeSlash, null, modifier = Modifier.size(18.dp)) },
                text = { Text(hideLabel, fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onHide() }
            )
        }
        if (onShare != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.Share, null, modifier = Modifier.size(18.dp)) },
                text = { Text("Share", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onShare() }
            )
        }
        if (onInfo != null) {
            DropdownMenuItem(
                leadingIcon = { Icon(MikaIcons.InfoCircle, null, modifier = Modifier.size(18.dp)) },
                text = { Text("Video Info", fontWeight = FontWeight.Bold) },
                onClick = { onDismiss(); onInfo() }
            )
        }
        if (onRemove != null) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        MikaIcons.Trash,
                        null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                },
                onClick = { onDismiss(); onRemove() }
            )
        }
    }
}

@Composable
fun VideoInfoDialog(
    video: VideoItem,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = MikaIcons.VideoLinear,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier.widthIn(min = 240.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VideoInfoRow("Duration", Formatters.formatDuration(video.durationMs))
                if (video.width > 0 && video.height > 0) {
                    VideoInfoRow("Resolution", "${video.width} × ${video.height}")
                }
                if (video.sizeBytes > 0L) {
                    VideoInfoRow("Size", Formatters.formatFileSize(video.sizeBytes))
                }
                if (video.mimeType.isNotBlank()) {
                    VideoInfoRow("Format", video.mimeType)
                }
                if (video.folderName.isNotBlank()) {
                    VideoInfoRow("Folder", video.folderName)
                }
                VideoInfoRow("Source", video.contentUri)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun VideoInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(78.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
