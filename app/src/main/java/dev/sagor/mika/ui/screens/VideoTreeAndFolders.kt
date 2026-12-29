package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.rememberPersistentLazyGridState
import dev.sagor.mika.ui.components.rememberPersistentLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.media.toArtworkRequest
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.model.toLibrarySong
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.mikaDragSelectVertical
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters

@Immutable
data class VideoFolderSummary(
    val path: String,
    val displayName: String,
    val parentSubtitle: String,
    val videos: List<VideoItem>,
    val totalSizeBytes: Long,
    val totalDurationMs: Long,
    val latestDateAddedSec: Long
)

fun buildVideoFolderSummaries(
    videos: List<VideoItem>,
    sortField: VideoSortField,
    sortDirection: SortDirection
): List<VideoFolderSummary> {
    if (videos.isEmpty()) return emptyList()
    val grouped = videos.groupBy { video ->
        video.folderPath.ifBlank { video.folderName.ifBlank { "Videos" } }
    }
    val summaries = grouped.map { (path, items) ->
        val segments = path.split('/').filter { it.isNotBlank() }
        val display = segments.lastOrNull() ?: items.firstOrNull()?.folderName?.ifBlank { "Videos" } ?: "Videos"
        val parent = if (segments.size > 1) segments.dropLast(1).joinToString(" / ") else ""
        VideoFolderSummary(
            path = path,
            displayName = display,
            parentSubtitle = parent,
            videos = items,
            totalSizeBytes = items.sumOf { it.sizeBytes },
            totalDurationMs = items.sumOf { it.durationMs },
            latestDateAddedSec = items.maxOfOrNull { it.dateAddedSec } ?: 0L
        )
    }
    val cmp: Comparator<VideoFolderSummary> = when (sortField) {
        VideoSortField.TITLE, VideoSortField.FOLDER -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        VideoSortField.DATE_ADDED -> compareBy<VideoFolderSummary> { it.latestDateAddedSec }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        VideoSortField.SIZE -> compareBy<VideoFolderSummary> { it.totalSizeBytes }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        VideoSortField.DURATION -> compareBy<VideoFolderSummary> { it.totalDurationMs }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        VideoSortField.RESOLUTION -> compareBy<VideoFolderSummary> { it.videos.size }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
    }
    val sorted = summaries.sortedWith(cmp)
    return if (sortDirection == SortDirection.DESCENDING && sortField != VideoSortField.TITLE) {
        sorted.reversed()
    } else if (sortDirection == SortDirection.DESCENDING) {
        sorted.reversed()
    } else {
        sorted
    }
}

@Composable
fun VideoThumbnailBox(
    video: VideoItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val watchProgress = remember(video.lastPositionMs, video.durationMs) {
        if (video.lastPositionMs > 0L && video.durationMs > 0L) {
            (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0.02f, 1f)
        } else {
            0f
        }
    }

    var isLoadingThumb by remember(video.contentUri) { mutableStateOf(true) }
    var thumbFailed by remember(video.contentUri) { mutableStateOf(false) }

    val imageRequest = remember(video.contentUri, video.thumbnailPath, video.dateAddedSec) {
        val diskThumb = VideoScanner.getValidCachedThumbnailFile(context, video.contentUri)
        if (diskThumb != null) {
            ImageRequest.Builder(context)
                .data(diskThumb)
                .allowHardware(false)
                .memoryCacheKey("vthumb_${video.contentUri}_${video.dateAddedSec}")
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .size(Size(360, 220))
                .crossfade(false)
                .build()
        } else {
            ImageRequest.Builder(context)
                .data(video.toLibrarySong().toArtworkRequest())
                .allowHardware(false)
                .memoryCacheKey("vthumb_req_${video.contentUri}_${video.dateAddedSec}")
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .size(Size(360, 220))
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            onLoading = {
                isLoadingThumb = true
                thumbFailed = false
            },
            onSuccess = {
                isLoadingThumb = false
                thumbFailed = false
            },
            onError = {
                isLoadingThumb = false
                thumbFailed = true
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isLoadingThumb) {
            ShimmerRect(modifier = Modifier.fillMaxSize())
        } else if (thumbFailed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = MikaIcons.VideoLinear,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.copy(alpha = 0.24f))
            )
        }

        if (isSelectionMode || isSelected) {
            Surface(
                shape = CircleShape,
                color = if (isSelected) accent else Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSelected) MikaIcons.TickCircle else MikaIcons.Check,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (video.durationMs > 0L) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.74f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        start = 5.dp,
                        end = 5.dp,
                        top = 5.dp,
                        bottom = if (watchProgress > 0f) 7.dp else 5.dp
                    )
            ) {
                Text(
                    text = Formatters.formatDuration(video.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        if (watchProgress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .semantics(mergeDescendants = true) {}
                    .testTag("video_progress_${video.id}")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(watchProgress)
                        .fillMaxHeight()
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun ShimmerRect(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "video_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(shift - 300f, 0f),
                end = Offset(shift, 300f)
            )
        )
    )
}

@Composable
fun VideosSkeletonLoader(
    isGridView: Boolean,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    if (isGridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            userScrollEnabled = false,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier
                .fillMaxSize()
                .testTag("videos_skeleton_loader")
        ) {
            items(6) {
                MikaGlassSurface(
                    shape = RoundedCornerShape(12.dp),
                    tintStrength = 0.04f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        ShimmerRect(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        ShimmerRect(
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        ShimmerRect(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            userScrollEnabled = false,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier
                .fillMaxSize()
                .testTag("videos_skeleton_loader")
        ) {
            items(6) {
                MikaGlassSurface(
                    shape = RoundedCornerShape(12.dp),
                    tintStrength = 0.04f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShimmerRect(
                            modifier = Modifier
                                .width(120.dp)
                                .height(70.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShimmerRect(
                                modifier = Modifier
                                    .fillMaxWidth(0.82f)
                                    .height(15.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            ShimmerRect(
                                modifier = Modifier
                                    .fillMaxWidth(0.5f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoFoldersTabContent(
    folders: List<VideoFolderSummary>,
    selectedFolderPath: String?,
    onSelectFolderPath: (String?) -> Unit,
    isGridView: Boolean,
    currentVideoId: String?,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    selectedVideoUris: Set<String>,
    dragSelectActive: Boolean,
    onSelectionChange: (Set<String>) -> Unit,
    onToggleVideoSelection: (String) -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onToggleVideoFavorite: (VideoItem) -> Unit,
    onRateAndMoodVideo: ((VideoItem) -> Unit)?,
    onEditVideoTags: ((VideoItem) -> Unit)? = null,
    onAddToPlaylist: ((VideoItem) -> Unit)? = null,
    onCopyVideos: (List<VideoItem>) -> Unit,
    onMoveVideos: (List<VideoItem>) -> Unit,
    onHideVideos: (List<VideoItem>) -> Unit,
    onShareVideos: (List<VideoItem>) -> Unit,
    onInfoVideo: (VideoItem) -> Unit,
    onDeleteVideos: (List<VideoItem>) -> Unit,
    onExcludeFolder: (String) -> Unit = {},
    bottomPadding: Dp,
    scrollToTopTrigger: Int,
    onVideoMoreClick: ((VideoItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeFolder = remember(folders, selectedFolderPath) {
        if (selectedFolderPath == null) null else folders.firstOrNull { it.path == selectedFolderPath }
    }
    BackHandler(enabled = activeFolder != null && !isSelectionMode) {
        onSelectFolderPath(null)
    }

    val folderListState = rememberPersistentLazyListState("video_folders_root_list")
    val folderGridState = rememberPersistentLazyGridState("video_folders_root_grid")
    val activeFolderScrollKey = remember(activeFolder?.path) {
        "video_folder_detail_${activeFolder?.path.orEmpty()}"
    }
    val videoListState = rememberPersistentLazyListState("${activeFolderScrollKey}_list")
    val videoGridState = rememberPersistentLazyGridState("${activeFolderScrollKey}_grid")

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            if (activeFolder != null) {
                if (isGridView) videoGridState.animateScrollToItem(0) else videoListState.animateScrollToItem(0)
            } else {
                if (isGridView) folderGridState.animateScrollToItem(0) else folderListState.animateScrollToItem(0)
            }
        }
    }

    if (activeFolder != null) {
        val folderVideos = activeFolder.videos
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { onSelectFolderPath(null) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("video_folder_back_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.ArrowLeft,
                            contentDescription = "Back to folders",
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeFolder.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onExcludeFolder(activeFolder.path)
                        onSelectFolderPath(null)
                    },
                    modifier = Modifier.testTag("video_folder_detail_exclude_btn")
                ) {
                    Icon(
                        imageVector = MikaIcons.EyeSlash,
                        contentDescription = "Exclude folder",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedContent(
                targetState = isGridView,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "folder_videos_layout_switch",
                modifier = Modifier.weight(1f)
            ) { grid ->
                if (grid) {
                    LazyVerticalGrid(
                        state = videoGridState,
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 4.dp,
                            bottom = bottomPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        gridItems(
                            items = folderVideos,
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
                                    if (isSelectionMode) onToggleVideoSelection(video.contentUri)
                                    else onPlayVideo(video)
                                },
                                onLongClick = { onToggleVideoSelection(video.contentUri) },
                                onToggleFavorite = { onToggleVideoFavorite(video) },
                                onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                onEditTags = onEditVideoTags?.let { cb -> { cb(video) } },
                                onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(video) } },
                                onCopy = { onCopyVideos(listOf(video)) },
                                onMove = { onMoveVideos(listOf(video)) },
                                onHide = { onHideVideos(listOf(video)) },
                                onShare = { onShareVideos(listOf(video)) },
                                onInfo = { onInfoVideo(video) },
                                onRemove = { onDeleteVideos(listOf(video)) },
                                onMoreClick = onVideoMoreClick?.let { cb -> { cb(video) } }
                            )
                        }
                    }
                } else {
                    val orderedUris = remember(folderVideos) { folderVideos.map { it.contentUri } }
                    MikaVerticalFastScroller(
                        listState = videoListState,
                        totalItems = folderVideos.size + 1,
                        sectionLabelProvider = { idx ->
                            folderVideos.getOrNull((idx - 1).coerceAtLeast(0))?.title?.trim()?.firstOrNull()?.uppercase()
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = videoListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .mikaDragSelectVertical(
                                    listState = videoListState,
                                    orderedKeys = orderedUris,
                                    selectedKeys = selectedVideoUris,
                                    isSelectionMode = isSelectionMode,
                                    dragSelectModeEnabled = dragSelectActive,
                                    onSelectionChange = onSelectionChange
                                ),
                            contentPadding = PaddingValues(
                                start = 10.dp,
                                end = 10.dp,
                                top = 4.dp,
                                bottom = bottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = folderVideos,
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
                                        if (isSelectionMode) onToggleVideoSelection(video.contentUri)
                                        else onPlayVideo(video)
                                    },
                                    onLongClick = { onToggleVideoSelection(video.contentUri) },
                                    onToggleFavorite = { onToggleVideoFavorite(video) },
                                    onRateAndMood = onRateAndMoodVideo?.let { cb -> { cb(video) } },
                                    onEditTags = onEditVideoTags?.let { cb -> { cb(video) } },
                                    onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(video) } },
                                    onCopy = { onCopyVideos(listOf(video)) },
                                    onMove = { onMoveVideos(listOf(video)) },
                                    onHide = { onHideVideos(listOf(video)) },
                                    onShare = { onShareVideos(listOf(video)) },
                                    onInfo = { onInfoVideo(video) },
                                    onRemove = { onDeleteVideos(listOf(video)) },
                                    onMoreClick = onVideoMoreClick?.let { cb -> { cb(video) } }
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    if (folders.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No video folders found",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    AnimatedContent(
        targetState = isGridView,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
        label = "folders_layout_switch",
        modifier = modifier.fillMaxSize()
    ) { grid ->
        if (grid) {
            LazyVerticalGrid(
                state = folderGridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 10.dp,
                    end = 10.dp,
                    top = 8.dp,
                    bottom = bottomPadding
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                gridItems(
                    items = folders,
                    key = { "folder_grid_${it.path}" },
                    contentType = { "video_folder_grid" }
                ) { folder ->
                    VideoFolderCard(
                        folder = folder,
                        isGrid = true,
                        onClick = { onSelectFolderPath(folder.path) },
                        onExcludeFolder = { onExcludeFolder(folder.path) }
                    )
                }
            }
        } else {
            LazyColumn(
                state = folderListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 10.dp,
                    end = 10.dp,
                    top = 8.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = folders,
                    key = { "folder_list_${it.path}" },
                    contentType = { "video_folder_list" }
                ) { folder ->
                    VideoFolderCard(
                        folder = folder,
                        isGrid = false,
                        onClick = { onSelectFolderPath(folder.path) },
                        onExcludeFolder = { onExcludeFolder(folder.path) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoFolderCard(
    folder: VideoFolderSummary,
    isGrid: Boolean,
    onClick: () -> Unit,
    onExcludeFolder: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val countLabel = if (folder.videos.size == 1) "1 video" else "${folder.videos.size} videos"
    val sizeLabel = Formatters.formatFileSize(folder.totalSizeBytes)
    var showFolderMenu by remember { mutableStateOf(false) }

    MikaGlassSurface(
        shape = RoundedCornerShape(12.dp),
        tintStrength = 0.05f,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("video_folder_item_${folder.displayName}")
    ) {
        if (isGrid) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Folder,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showFolderMenu = true },
                            modifier = Modifier.testTag("video_folder_menu_${folder.displayName}")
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
                                        imageVector = MikaIcons.EyeSlash,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = "Exclude folder",
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                onClick = {
                                    showFolderMenu = false
                                    onExcludeFolder()
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = folder.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$countLabel · $sizeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MikaIcons.Folder,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (folder.parentSubtitle.isNotBlank()) {
                        Text(
                            text = folder.parentSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$countLabel · $sizeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(
                        onClick = { showFolderMenu = true },
                        modifier = Modifier.testTag("video_folder_menu_${folder.displayName}")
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
                                    imageVector = MikaIcons.EyeSlash,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = "Exclude folder",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                showFolderMenu = false
                                onExcludeFolder()
                            }
                        )
                    }
                }
            }
        }
    }
}
