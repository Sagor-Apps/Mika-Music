package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.PlaylistsTabSortOrder
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeLoadingSkeletonList
import dev.sagor.mika.youtube.ui.components.YouTubeStateMessageCard
import dev.sagor.mika.youtube.ui.components.YouTubeVideoCard

private enum class ChannelsTabFilter {
    ALL,
    NEW,
    UPDATES
}

@Composable
fun YouTubeChannelsTab(
    listState: LazyListState,
    channels: List<Channel>,
    onChannelClick: (String) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    channelUpdatesState: YouTubeUiState<List<Video>> = YouTubeUiState.Empty("Subscribe to channels to see updates."),
    isRefreshingUpdates: Boolean = false,
    onRequestUpdates: (Boolean) -> Unit = {},
    onOpenVideo: (Video) -> Unit = {},
    onWatchLater: (Video) -> Unit = {},
    onAddToPlaylist: (Video) -> Unit = {},
    onShareVideo: (Video) -> Unit = {}
) {
    var filterQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ChannelsTabFilter.ALL) }

    val newCount = remember(channels) { channels.count { it.hasNewVideo } }
    val filteredChannels = remember(channels, filterQuery, selectedFilter) {
        channels.filter { ch ->
            val matchesNew = selectedFilter != ChannelsTabFilter.NEW || ch.hasNewVideo
            val q = filterQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                ch.name.lowercase().contains(q) ||
                ch.handle.lowercase().contains(q)
            matchesNew && matchesQuery
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("youtube_channels_tab")
    ) {
        if (channels.isNotEmpty()) {
            item(key = "channels_filter_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedFilter == ChannelsTabFilter.ALL,
                            onClick = { selectedFilter = ChannelsTabFilter.ALL },
                            label = { Text("All (${channels.size})", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("yt_channels_filter_all")
                        )
                        FilterChip(
                            selected = selectedFilter == ChannelsTabFilter.NEW,
                            onClick = { selectedFilter = ChannelsTabFilter.NEW },
                            label = { Text("New ($newCount)", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("yt_channels_filter_new")
                        )
                        FilterChip(
                            selected = selectedFilter == ChannelsTabFilter.UPDATES,
                            onClick = {
                                selectedFilter = ChannelsTabFilter.UPDATES
                                onRequestUpdates(false)
                            },
                            label = { Text("Updates", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("yt_channels_filter_updates")
                        )
                        if (selectedFilter == ChannelsTabFilter.UPDATES) {
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { onRequestUpdates(true) },
                                enabled = !isRefreshingUpdates,
                                modifier = Modifier.testTag("yt_channels_updates_refresh")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Refresh,
                                    contentDescription = "Refresh updates",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (selectedFilter != ChannelsTabFilter.UPDATES && channels.size > 3) {
                        OutlinedTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            placeholder = { Text("Filter subscribed channels") },
                            singleLine = true,
                            leadingIcon = { Icon(MikaIcons.Search, null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (filterQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { filterQuery = "" }) {
                                        Icon(MikaIcons.Close, contentDescription = "Clear filter", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (channels.isEmpty()) {
            item(key = "empty_channels") {
                YouTubeStateMessageCard(
                    title = "No subscribed channels",
                    message = "Subscribe to channels from videos or search to keep track of new uploads."
                )
            }
        } else if (selectedFilter == ChannelsTabFilter.UPDATES) {
            when (val u = channelUpdatesState) {
                is YouTubeUiState.Loading -> {
                    item(key = "updates_loading") {
                        YouTubeLoadingSkeletonList(count = 3)
                    }
                }
                is YouTubeUiState.Empty -> {
                    item(key = "updates_empty") {
                        YouTubeStateMessageCard(
                            title = "No updates yet",
                            message = u.message,
                            actionLabel = "Refresh",
                            onAction = { onRequestUpdates(true) }
                        )
                    }
                }
                is YouTubeUiState.Error -> {
                    item(key = "updates_error") {
                        YouTubeStateMessageCard(
                            title = "Couldn't load updates",
                            message = u.message,
                            actionLabel = "Retry",
                            onAction = { onRequestUpdates(true) }
                        )
                    }
                }
                is YouTubeUiState.OfflineNoCache -> {
                    item(key = "updates_offline") {
                        YouTubeStateMessageCard(
                            title = "Offline",
                            message = u.message,
                            actionLabel = "Retry",
                            onAction = { onRequestUpdates(true) }
                        )
                    }
                }
                is YouTubeUiState.Success -> {
                    items(u.data, key = { "upd_${it.id}" }) { video ->
                        YouTubeVideoCard(
                            video = video,
                            onClick = { onOpenVideo(video) },
                            onChannelClick = { if (video.channelId.isNotBlank()) onChannelClick(video.channelId) },
                            onWatchLaterClick = { onWatchLater(video) },
                            onAddToPlaylistClick = { onAddToPlaylist(video) },
                            onShareClick = { onShareVideo(video) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        } else if (filteredChannels.isEmpty()) {
            item(key = "empty_filtered_channels") {
                YouTubeStateMessageCard(
                    title = "No matching channels",
                    message = "No channels match your current filter.",
                    actionLabel = "Show all",
                    onAction = {
                        filterQuery = ""
                        selectedFilter = ChannelsTabFilter.ALL
                    }
                )
            }
        } else {
            items(filteredChannels, key = { it.id }) { channel ->
                Surface(
                    onClick = { onChannelClick(channel.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("yt_channel_row_${channel.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        YouTubeImage(
                            url = channel.avatarUrl,
                            contentDescription = channel.name,
                            fallbackTitle = channel.name,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (channel.hasNewVideo) {
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .testTag("yt_channel_new_dot_${channel.id}")
                                    )
                                }
                            }
                            val metaLine = listOf(channel.handle, channel.subscriberCountText, channel.videoCountText)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (metaLine.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
    }
}

@Composable
fun YouTubePlaylistsTab(
    listState: LazyListState,
    playlists: List<Playlist>,
    sortOrder: PlaylistsTabSortOrder,
    onChangeSortOrder: (PlaylistsTabSortOrder) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onDuplicatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    val totalVideos = remember(playlists) { playlists.sumOf { it.videoCount } }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("youtube_playlists_tab")
    ) {
        item(key = "playlists_sort_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${playlists.size} playlists · $totalVideos videos",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box {
                    androidx.compose.material3.IconButton(
                        onClick = { sortMenuOpen = true },
                        modifier = Modifier.testTag("yt_playlists_sort_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Sort,
                            contentDescription = "Sort playlists",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    MikaDropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        PlaylistsTabSortOrder.entries.forEach { order ->
                            val isSelected = sortOrder == order
                            MikaDropdownMenuItem(
                                text = { Text(order.label) },
                                selected = isSelected,
                                trailingIcon = if (isSelected) {
                                    { Icon(MikaIcons.Check, contentDescription = "Selected", modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    sortMenuOpen = false
                                    onChangeSortOrder(order)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (playlists.isEmpty()) {
            item(key = "empty_playlists") {
                YouTubeStateMessageCard(
                    title = "No playlists yet",
                    message = "Tap New playlist to organize your favorite videos."
                )
            }
        } else {
            items(playlists, key = { it.id }) { pl ->
                YouTubePlaylistRowCard(
                    playlist = pl,
                    onClick = { onOpenPlaylist(pl.id) },
                    onDuplicate = { onDuplicatePlaylist(pl.id) },
                    onDelete = { onDeletePlaylist(pl.id) }
                )
            }
        }
    }
}

@Composable
fun YouTubePlaylistRowCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("yt_playlist_card_${playlist.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            YouTubeImage(
                url = playlist.coverUrl,
                contentDescription = playlist.title,
                fallbackTitle = playlist.title,
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when (playlist.privacy) {
                            PlaylistPrivacy.PUBLIC -> Icons.Rounded.Public
                            PlaylistPrivacy.UNLISTED -> MikaIcons.Link
                            PlaylistPrivacy.PRIVATE -> Icons.Rounded.Lock
                        },
                        contentDescription = playlist.privacy.label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${playlist.videoCount} videos · ${playlist.totalDurationText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onDuplicate != null || onDelete != null) {
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(MikaIcons.MoreVert, contentDescription = "Playlist options", modifier = Modifier.size(18.dp))
                    }
                    MikaDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (onDuplicate != null) {
                            MikaDropdownMenuItem(
                                leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(18.dp)) },
                                text = { Text("Duplicate") },
                                onClick = {
                                    menuOpen = false
                                    onDuplicate()
                                }
                            )
                        }
                        if (onDelete != null) {
                            MikaDropdownMenuItem(
                                leadingIcon = { Icon(MikaIcons.Trash, null, modifier = Modifier.size(18.dp)) },
                                text = { Text("Delete") },
                                destructive = true,
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
