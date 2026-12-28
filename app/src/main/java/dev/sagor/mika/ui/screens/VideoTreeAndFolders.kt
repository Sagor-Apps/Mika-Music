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

@Immutable
data class VideoTreeNode(
    val path: String,
    val name: String,
    val depth: Int,
    val children: List<VideoTreeNode>,
    val directVideos: List<VideoItem>,
    val totalVideoCount: Int,
    val totalSizeBytes: Long
)

private class MutableTreeNode(
    val path: String,
    val name: String,
    val depth: Int
) {
    val children = linkedMapOf<String, MutableTreeNode>()
    val directVideos = mutableListOf<VideoItem>()

    fun freeze(): VideoTreeNode {
        val frozenChildren = children.values
            .map { it.freeze() }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        val totalCount = directVideos.size + frozenChildren.sumOf { it.totalVideoCount }
        val totalSize = directVideos.sumOf { it.sizeBytes } + frozenChildren.sumOf { it.totalSizeBytes }
        return VideoTreeNode(
            path = path,
            name = name,
            depth = depth,
            children = frozenChildren,
            directVideos = directVideos.toList(),
            totalVideoCount = totalCount,
            totalSizeBytes = totalSize
        )
    }
}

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

fun buildVideoFolderTree(videos: List<VideoItem>): VideoTreeNode {
    val root = MutableTreeNode(path = "", name = "All Videos", depth = 0)
    for (video in videos) {
        val normalizedPath = video.folderPath
            .ifBlank { video.folderName.ifBlank { "Videos" } }
            .replace('\\', '/')
            .trim('/')
        val segments = normalizedPath.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) {
            root.directVideos.add(video)
            continue
        }
        var curr = root
        var accPath = ""
        segments.forEachIndexed { idx, seg ->
            accPath = if (accPath.isEmpty()) seg else "$accPath/$seg"
            val child = curr.children.getOrPut(seg) {
                MutableTreeNode(path = accPath, name = seg, depth = idx + 1)
            }
            curr = child
        }
        curr.directVideos.add(video)
    }
    return root.freeze()
}

fun findTreeNode(root: VideoTreeNode, path: String): VideoTreeNode? {
    if (path.isBlank()) return root
    if (root.path == path) return root
    for (child in root.children) {
        if (path == child.path || path.startsWith("${child.path}/")) {
            return findTreeNode(child, path)
        }
    }
    return null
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
                                onRemove = { onDeleteVideos(listOf(video)) }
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
                                    onRemove = { onDeleteVideos(listOf(video)) }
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

@Composable
fun VideoFolderTreeTabContent(
    rootNode: VideoTreeNode,
    selectedTreePath: String,
    onSelectTreePath: (String) -> Unit,
    currentVideoId: String?,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    selectedVideoUris: Set<String>,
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
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val listState = rememberPersistentLazyListState("video_tree_${selectedTreePath.ifBlank { "root" }}")
    var expandedPaths by remember(rootNode) {
        mutableStateOf<Set<String>>(
            rootNode.children.take(3).mapTo(linkedSetOf()) { it.path }
        )
    }

    val focusedNode = remember(rootNode, selectedTreePath) {
        findTreeNode(rootNode, selectedTreePath) ?: rootNode
    }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    BackHandler(enabled = selectedTreePath.isNotEmpty() && !isSelectionMode) {
        val parent = selectedTreePath.substringBeforeLast('/', "")
        onSelectTreePath(parent)
    }

    val breadcrumbSegments = remember(focusedNode.path) {
        if (focusedNode.path.isBlank()) {
            emptyList()
        } else {
            val parts = focusedNode.path.split('/').filter { it.isNotBlank() }
            parts.mapIndexed { idx, label ->
                label to parts.take(idx + 1).joinToString("/")
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Breadcrumb path bar on top
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("videos_tree_breadcrumb_bar")
        ) {
            item(key = "crumb_root") {
                val isCurrent = focusedNode.path.isEmpty()
                Surface(
                    onClick = { onSelectTreePath("") },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isCurrent) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (isCurrent) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null,
                    modifier = Modifier.testTag("videos_tree_breadcrumb_root")
                ) {
                    Text(
                        text = "Root",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            itemsIndexed(breadcrumbSegments, key = { _, pair -> "crumb_${pair.second}" }) { index, (label, fullPath) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = MikaIcons.ArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    val isLast = index == breadcrumbSegments.lastIndex
                    Surface(
                        onClick = { onSelectTreePath(fullPath) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isLast) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isLast) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null,
                        modifier = Modifier.testTag("videos_tree_breadcrumb_$fullPath")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isLast) accent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (focusedNode.children.isEmpty() && focusedNode.directVideos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No videos in this folder",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 10.dp,
                    end = 10.dp,
                    top = 4.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = focusedNode.children,
                    key = { "tree_node_${it.path}" },
                    contentType = { "tree_folder_node" }
                ) { childNode ->
                    TreeFolderNodeView(
                        node = childNode,
                        indentLevel = 0,
                        expandedPaths = expandedPaths,
                        onToggleExpand = { path ->
                            expandedPaths = if (path in expandedPaths) {
                                expandedPaths - path
                            } else {
                                expandedPaths + path
                            }
                        },
                        onFocusFolder = { path ->
                            expandedPaths = expandedPaths + path
                            onSelectTreePath(path)
                        },
                        currentVideoId = currentVideoId,
                        isPlaying = isPlaying,
                        isSelectionMode = isSelectionMode,
                        selectedVideoUris = selectedVideoUris,
                        onToggleVideoSelection = onToggleVideoSelection,
                        onPlayVideo = onPlayVideo,
                        onToggleVideoFavorite = onToggleVideoFavorite,
                        onRateAndMoodVideo = onRateAndMoodVideo,
                        onEditVideoTags = onEditVideoTags,
                        onAddToPlaylist = onAddToPlaylist,
                        onCopyVideos = onCopyVideos,
                        onMoveVideos = onMoveVideos,
                        onHideVideos = onHideVideos,
                        onShareVideos = onShareVideos,
                        onInfoVideo = onInfoVideo,
                        onDeleteVideos = onDeleteVideos,
                        onExcludeFolder = onExcludeFolder
                    )
                }
                items(
                    items = focusedNode.directVideos,
                    key = { "tree_vid_${it.id}_${it.contentUri}" },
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
                        onRemove = { onDeleteVideos(listOf(video)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TreeFolderNodeView(
    node: VideoTreeNode,
    indentLevel: Int,
    expandedPaths: Set<String>,
    onToggleExpand: (String) -> Unit,
    onFocusFolder: (String) -> Unit,
    currentVideoId: String?,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    selectedVideoUris: Set<String>,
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
    onExcludeFolder: (String) -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val isExpanded = node.path in expandedPaths
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(200),
        label = "tree_chevron_rotation"
    )
    val indentPadding = (indentLevel * 16).dp
    val countLabel = if (node.totalVideoCount == 1) "1 video" else "${node.totalVideoCount} videos"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MikaGlassSurface(
            shape = RoundedCornerShape(12.dp),
            tintColor = if (isExpanded) accent else Color.Transparent,
            tintStrength = if (isExpanded) 0.08f else 0.04f,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand(node.path) }
                .testTag("videos_tree_node_${node.path}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onToggleExpand(node.path) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.ArrowRight,
                        contentDescription = if (isExpanded) "Collapse ${node.name}" else "Expand ${node.name}",
                        tint = if (isExpanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronRotation)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MikaIcons.Folder,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$countLabel · ${Formatters.formatFileSize(node.totalSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (node.children.isNotEmpty()) {
                    IconButton(
                        onClick = { onFocusFolder(node.path) }
                    ) {
                        Icon(
                            imageVector = MikaIcons.ArrowRight,
                            contentDescription = "Focus ${node.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val realPath = node.directVideos.firstOrNull()?.folderPath
                            ?.takeIf { it.isNotBlank() } ?: node.path
                        onExcludeFolder(realPath)
                    },
                    modifier = Modifier.testTag("videos_tree_exclude_${node.path}")
                ) {
                    Icon(
                        imageVector = MikaIcons.EyeSlash,
                        contentDescription = "Exclude ${node.name}",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                node.children.forEach { sub ->
                    TreeFolderNodeView(
                        node = sub,
                        indentLevel = indentLevel + 1,
                        expandedPaths = expandedPaths,
                        onToggleExpand = onToggleExpand,
                        onFocusFolder = onFocusFolder,
                        currentVideoId = currentVideoId,
                        isPlaying = isPlaying,
                        isSelectionMode = isSelectionMode,
                        selectedVideoUris = selectedVideoUris,
                        onToggleVideoSelection = onToggleVideoSelection,
                        onPlayVideo = onPlayVideo,
                        onToggleVideoFavorite = onToggleVideoFavorite,
                        onRateAndMoodVideo = onRateAndMoodVideo,
                        onEditVideoTags = onEditVideoTags,
                        onAddToPlaylist = onAddToPlaylist,
                        onCopyVideos = onCopyVideos,
                        onMoveVideos = onMoveVideos,
                        onHideVideos = onHideVideos,
                        onShareVideos = onShareVideos,
                        onInfoVideo = onInfoVideo,
                        onDeleteVideos = onDeleteVideos,
                        onExcludeFolder = onExcludeFolder
                    )
                }
                node.directVideos.forEach { video ->
                    val isActive = video.id == currentVideoId
                    val isSelected = video.contentUri in selectedVideoUris
                    Box(modifier = Modifier.padding(start = 16.dp)) {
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
                            onRemove = { onDeleteVideos(listOf(video)) }
                        )
                    }
                }
            }
        }
    }
}
