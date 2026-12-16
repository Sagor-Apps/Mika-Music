package dev.sagor.mika.youtube.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.PlaylistSortOrder
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeLoadingSkeletonList
import dev.sagor.mika.youtube.ui.components.YouTubeOfflineBanner
import dev.sagor.mika.youtube.ui.components.YouTubePlaylistCreateDialog
import dev.sagor.mika.youtube.ui.components.YouTubeStateMessageCard
import dev.sagor.mika.youtube.viewmodel.YouTubePlaylistDetailViewModel

@Composable
fun YouTubePlaylistDetailScreen(
    viewModel: YouTubePlaylistDetailViewModel,
    onBack: () -> Unit,
    onOpenWatch: (String) -> Unit
) {
    val context = LocalContext.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.playlistState.collectAsStateWithLifecycle()
    val visibleItems by viewModel.visibleItems.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedItemIds.collectAsStateWithLifecycle()
    val allPlaylists by viewModel.allUserPlaylists.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    val isSelectionMode = selectedIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { viewModel.clearSelection() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var transferMode by remember { mutableStateOf<String?>(null) } // "move" or "copy"

    val listState = rememberLazyListState()
    val reorderBuffer = remember { mutableStateListOf<PlaylistItem>() }
    LaunchedEffect(visibleItems) {
        reorderBuffer.clear()
        reorderBuffer.addAll(visibleItems)
    }

    var draggingIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val res = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.undoActionLabel,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                event.onUndo?.invoke()
            }
        }
    }

    val currentPlaylist = (state as? YouTubeUiState.Success)?.data

    if (showEditDialog && currentPlaylist != null) {
        YouTubePlaylistCreateDialog(
            initialTitle = currentPlaylist.title,
            initialDescription = currentPlaylist.description,
            initialPrivacy = currentPlaylist.privacy,
            dialogTitle = "Edit playlist",
            confirmLabel = "Save",
            onConfirm = { title, desc, privacy ->
                viewModel.rename(title)
                viewModel.updateDescription(desc)
                viewModel.updatePrivacy(privacy)
            },
            onDismiss = { showEditDialog = false }
        )
    }

    if (showDeleteConfirm && currentPlaylist != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete playlist?", fontWeight = FontWeight.Bold) },
            text = { Text("\"${currentPlaylist.title}\" will be deleted from your YouTube playlists.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePlaylist(onDeleted = onBack)
                    },
                    modifier = Modifier.testTag("yt_pl_delete_confirm")
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showMergeDialog && currentPlaylist != null) {
        val mergeCandidates = allPlaylists.filter { it.id != currentPlaylist.id }
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("Merge playlist into ${currentPlaylist.title}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mergeCandidates.isEmpty()) {
                        Text("No other user playlists available to merge.")
                    } else {
                        mergeCandidates.forEach { candidate ->
                            Surface(
                                onClick = {
                                    viewModel.mergeFrom(candidate.id)
                                    showMergeDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${candidate.title} (${candidate.videoCount} videos)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMergeDialog = false }) { Text("Close") }
            }
        )
    }

    if (transferMode != null && currentPlaylist != null) {
        val targetCandidates = allPlaylists.filter { it.id != currentPlaylist.id }
        val isMove = transferMode == "move"
        AlertDialog(
            onDismissRequest = { transferMode = null },
            title = { Text(if (isMove) "Move selected to..." else "Copy selected to...", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (targetCandidates.isEmpty()) {
                        Text("Create another playlist first to move or copy videos.")
                    } else {
                        targetCandidates.forEach { target ->
                            Surface(
                                onClick = {
                                    if (isMove) viewModel.moveSelectedTo(target.id)
                                    else viewModel.copySelectedTo(target.id)
                                    transferMode = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = target.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { transferMode = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                MikaScreenHeader(
                    title = if (isSelectionMode) "${selectedIds.size} selected" else (currentPlaylist?.title ?: "Playlist"),
                    onNavigationClick = {
                        if (isSelectionMode) viewModel.clearSelection() else onBack()
                    },
                    actions = {
                        if (isSelectionMode) {
                            TextButton(onClick = viewModel::selectAllVisible) {
                                Text("All", fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { transferMode = "move" }) {
                                Text("Move", fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { transferMode = "copy" }) {
                                Text("Copy", fontWeight = FontWeight.Bold)
                            }
                            MikaTooltipIconButton(
                                description = "Remove selected",
                                onClick = { viewModel.removeItems(selectedIds) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(MikaIcons.Trash, contentDescription = "Remove selected", modifier = Modifier.size(20.dp))
                            }
                        } else if (currentPlaylist?.isUserOwned == true) {
                            Box {
                                MikaTooltipIconButton(
                                    description = "Playlist options",
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("yt_pl_more_menu")
                                ) {
                                    Icon(MikaIcons.MoreVert, contentDescription = "Playlist options", modifier = Modifier.size(22.dp))
                                }
                                MikaDropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.Edit, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Rename / Edit & Privacy") },
                                        onClick = {
                                            showMoreMenu = false
                                            showEditDialog = true
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Duplicate playlist") },
                                        onClick = {
                                            showMoreMenu = false
                                            viewModel.duplicate()
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.PlaylistAdd, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Merge from playlist") },
                                        onClick = {
                                            showMoreMenu = false
                                            showMergeDialog = true
                                        }
                                    )
                                    MikaDropdownMenuItem(
                                        leadingIcon = { Icon(MikaIcons.Trash, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Delete playlist") },
                                        destructive = true,
                                        onClick = {
                                            showMoreMenu = false
                                            showDeleteConfirm = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
                YouTubeOfflineBanner(visible = !isOnline)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("youtube_playlist_detail_screen")
    ) { padding ->
        when (val s = state) {
            is YouTubeUiState.Loading -> {
                YouTubeLoadingSkeletonList(count = 3, modifier = Modifier.padding(padding).padding(16.dp))
            }
            is YouTubeUiState.Empty -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard("Playlist not found", s.message)
                }
            }
            is YouTubeUiState.Error -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard("Could not load playlist", s.message, "Retry", viewModel::retry)
                }
            }
            is YouTubeUiState.OfflineNoCache -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard("Offline", s.message, "Retry", viewModel::retry)
                }
            }
            is YouTubeUiState.Success -> {
                val pl = s.data
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    item(key = "pl_header") {
                        PlaylistHeaderBlock(
                            playlist = pl,
                            onPlayAll = {
                                reorderBuffer.firstOrNull()?.video?.let { onOpenWatch(it.id) }
                            },
                            onShuffleAll = {
                                reorderBuffer.shuffled().firstOrNull()?.video?.let { onOpenWatch(it.id) }
                            },
                            onSharePlaylist = {
                                val tracksText = reorderBuffer.take(15).mapIndexed { index, item ->
                                    "${index + 1}. ${item.video.title} — https://youtube.com/watch?v=${item.video.id}"
                                }.joinToString("\n")
                                val shareBody = buildString {
                                    append("${pl.title} (${pl.videoCount} videos)")
                                    if (tracksText.isNotBlank()) {
                                        append("\n\n")
                                        append(tracksText)
                                    }
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, pl.title)
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share playlist"))
                            }
                        )
                    }

                    item(key = "pl_filter_and_sort") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                placeholder = { Text("Filter in playlist") },
                                singleLine = true,
                                leadingIcon = { Icon(MikaIcons.Search, null, modifier = Modifier.size(18.dp)) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("yt_pl_search_input")
                            )
                            Box {
                                FilterChip(
                                    selected = sortOrder != PlaylistSortOrder.MANUAL,
                                    onClick = { showSortMenu = true },
                                    label = { Text(sortOrder.label) },
                                    leadingIcon = { Icon(MikaIcons.Sort, null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("yt_pl_sort_chip")
                                )
                                MikaDropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    PlaylistSortOrder.entries.forEach { order ->
                                        val isSelected = sortOrder == order
                                        MikaDropdownMenuItem(
                                            text = { Text(order.label) },
                                            selected = isSelected,
                                            trailingIcon = if (isSelected) {
                                                { Icon(MikaIcons.Check, contentDescription = "Selected", modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                showSortMenu = false
                                                viewModel.setSortOrder(order)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (reorderBuffer.isEmpty()) {
                        item(key = "pl_empty") {
                            YouTubeStateMessageCard(
                                title = "Playlist is empty",
                                message = if (searchQuery.isNotBlank()) "No videos match \"$searchQuery\"." else "Add videos from the feed or watch page."
                            )
                        }
                    } else {
                        itemsIndexed(reorderBuffer, key = { _, item -> item.id }) { idx, item ->
                            val isSelected = item.id in selectedIds
                            val isDragging = draggingIdx == idx
                            Surface(
                                onClick = {
                                    if (isSelectionMode) viewModel.toggleSelection(item.id)
                                    else onOpenWatch(item.video.id)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        if (isDragging) {
                                            translationY = dragOffsetY
                                            scaleX = 1.02f
                                            scaleY = 1.02f
                                        }
                                    }
                                    .testTag("yt_pl_item_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { viewModel.toggleSelection(item.id) }
                                    )
                                    YouTubeImage(
                                        url = item.video.thumbnailUrl,
                                        contentDescription = item.video.title,
                                        fallbackTitle = item.video.title,
                                        modifier = Modifier
                                            .width(96.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.video.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.video.channelName} · ${item.video.durationText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (pl.isUserOwned && searchQuery.isBlank()) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .pointerInput(item.id, reorderBuffer.size) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            draggingIdx = reorderBuffer.indexOfFirst { it.id == item.id }
                                                            dragOffsetY = 0f
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetY += dragAmount.y
                                                            val currentIdx = draggingIdx
                                                            val rowStepPx = 180f
                                                            if (currentIdx >= 0 && dragOffsetY > rowStepPx && currentIdx < reorderBuffer.lastIndex) {
                                                                val moved = reorderBuffer.removeAt(currentIdx)
                                                                reorderBuffer.add(currentIdx + 1, moved)
                                                                draggingIdx = currentIdx + 1
                                                                dragOffsetY -= rowStepPx
                                                            } else if (currentIdx > 0 && dragOffsetY < -rowStepPx) {
                                                                val moved = reorderBuffer.removeAt(currentIdx)
                                                                reorderBuffer.add(currentIdx - 1, moved)
                                                                draggingIdx = currentIdx - 1
                                                                dragOffsetY += rowStepPx
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            draggingIdx = -1
                                                            dragOffsetY = 0f
                                                            viewModel.persistReorder(reorderBuffer.map { it.id })
                                                        },
                                                        onDragCancel = {
                                                            draggingIdx = -1
                                                            dragOffsetY = 0f
                                                        }
                                                    )
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DragHandle,
                                                contentDescription = "Reorder",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeItems(setOf(item.id)) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(MikaIcons.Close, contentDescription = "Remove from playlist", modifier = Modifier.size(18.dp))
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
private fun PlaylistHeaderBlock(
    playlist: Playlist,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSharePlaylist: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                YouTubeImage(
                    url = playlist.coverUrl,
                    contentDescription = playlist.title,
                    fallbackTitle = playlist.title,
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = when (playlist.privacy) {
                                PlaylistPrivacy.PUBLIC -> Icons.Rounded.Public
                                PlaylistPrivacy.UNLISTED -> MikaIcons.Link
                                PlaylistPrivacy.PRIVATE -> Icons.Rounded.Lock
                            },
                            contentDescription = playlist.privacy.label,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${playlist.privacy.label} · ${playlist.videoCount} videos · ${playlist.totalDurationText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (playlist.description.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = playlist.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPlayAll,
                    enabled = playlist.items.isNotEmpty(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yt_pl_play_all")
                ) {
                    Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play all", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onShuffleAll,
                    enabled = playlist.items.isNotEmpty(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yt_pl_shuffle_all")
                ) {
                    Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle", fontWeight = FontWeight.Bold)
                }
                FilledTonalIconButton(
                    onClick = onSharePlaylist,
                    enabled = playlist.items.isNotEmpty(),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("yt_pl_share_btn")
                ) {
                    Icon(
                        imageVector = MikaIcons.Share,
                        contentDescription = "Share playlist",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
