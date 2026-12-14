package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.AddToYouTubePlaylistSheet
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeLoadingSkeletonList
import dev.sagor.mika.youtube.ui.components.YouTubeOfflineBanner
import dev.sagor.mika.youtube.ui.components.YouTubePlayerHost
import dev.sagor.mika.youtube.ui.components.YouTubePlaylistCreateDialog
import dev.sagor.mika.youtube.ui.components.YouTubeStaleBadge
import dev.sagor.mika.youtube.ui.components.YouTubeStateMessageCard
import dev.sagor.mika.youtube.ui.components.YouTubeVideoCompactRow
import dev.sagor.mika.youtube.ui.components.shareYouTubeVideoLink
import dev.sagor.mika.youtube.viewmodel.YouTubeWatchViewModel

@Composable
fun YouTubeWatchScreen(
    viewModel: YouTubeWatchViewModel,
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.watchState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()

    var descriptionExpanded by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingPlaylistVideo by remember { mutableStateOf<Video?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.flushPendingWrites()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flushPendingWrites()
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { ev ->
            snackbarHostState.showSnackbar(ev.message)
        }
    }

    val currentDetail = (state as? YouTubeUiState.Success)?.data
    if (showAddToPlaylistSheet && currentDetail != null) {
        AddToYouTubePlaylistSheet(
            video = currentDetail.video,
            playlists = userPlaylists,
            onToggleAddToPlaylist = { pl -> viewModel.addVideoToPlaylist(pl.id, currentDetail.video) },
            onRequestNewPlaylist = {
                pendingPlaylistVideo = currentDetail.video
                showCreatePlaylistDialog = true
            },
            onDismiss = { showAddToPlaylistSheet = false }
        )
    }

    if (showCreatePlaylistDialog) {
        YouTubePlaylistCreateDialog(
            onConfirm = { title, _, privacy ->
                val v = pendingPlaylistVideo ?: currentDetail?.video
                if (v != null) {
                    viewModel.createPlaylistAndAdd(title, privacy, v)
                }
                pendingPlaylistVideo = null
            },
            onDismiss = {
                showCreatePlaylistDialog = false
                pendingPlaylistVideo = null
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                MikaScreenHeader(
                    title = "Watch",
                    onNavigationClick = {
                        viewModel.flushPendingWrites()
                        onBack()
                    }
                )
                YouTubeOfflineBanner(visible = !isOnline)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("youtube_watch_screen")
    ) { padding ->
        when (val s = state) {
            is YouTubeUiState.Loading -> {
                YouTubeLoadingSkeletonList(
                    count = 2,
                    modifier = Modifier.padding(padding).padding(16.dp)
                )
            }

            is YouTubeUiState.Empty -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard("Unavailable", s.message)
                }
            }

            is YouTubeUiState.Error -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard("Failed to load video", s.message, "Retry", viewModel::retry)
                }
            }

            is YouTubeUiState.OfflineNoCache -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard(
                        title = "Internet required to play",
                        message = s.message,
                        actionLabel = "Retry",
                        onAction = viewModel::retry
                    )
                }
            }

            is YouTubeUiState.Success -> {
                val detail = s.data
                val video = detail.video
                val channel = detail.channel

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    item(key = "player_host") {
                        val sessionMatches = activeSession?.video?.id == video.id
                        val livePos = if (sessionMatches) activeSession!!.positionMs else detail.resumePositionMs
                        val livePlaying = sessionMatches && activeSession!!.isPlaying
                        YouTubePlayerHost(
                            videoId = video.id,
                            thumbnailUrl = video.thumbnailUrl,
                            title = video.title,
                            durationText = video.durationText,
                            resumePositionMs = livePos,
                            isOnline = isOnline,
                            isPlaying = livePlaying,
                            onRetry = {
                                if (isOnline) {
                                    viewModel.togglePlayerPlayPause()
                                } else {
                                    viewModel.retry()
                                }
                            }
                        )
                    }

                    item(key = "watch_meta") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                                if (!isOnline || detail.isStale) {
                                    YouTubeStaleBadge()
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${video.viewCountText} · ${video.timeAgoText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    item(key = "watch_channel_row") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenChannel(video.channelId) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                YouTubeImage(
                                    url = channel?.avatarUrl ?: video.channelAvatarUrl,
                                    contentDescription = video.channelName,
                                    fallbackTitle = video.channelName,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = channel?.name ?: video.channelName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (channel != null) {
                                        Text(
                                            text = channel.subscriberCountText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (channel != null) {
                                    if (channel.isSubscribed) {
                                        OutlinedButton(
                                            onClick = viewModel::toggleSubscribe,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("yt_watch_subscribe_btn")
                                        ) {
                                            Text("Subscribed", fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Button(
                                            onClick = viewModel::toggleSubscribe,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("yt_watch_subscribe_btn")
                                        ) {
                                            Text("Subscribe", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "watch_action_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = detail.isLiked,
                                onClick = viewModel::toggleLike,
                                label = { Text(if (detail.isLiked) "Liked" else "Like") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (detail.isLiked) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("yt_watch_like_btn")
                            )
                            FilterChip(
                                selected = detail.isInWatchLater,
                                onClick = viewModel::toggleWatchLater,
                                label = { Text("Watch later") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.WatchLater, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_later_btn")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { showAddToPlaylistSheet = true },
                                label = { Text("Save") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PlaylistAdd, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_save_playlist_btn")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { shareYouTubeVideoLink(context, video) },
                                label = { Text("Share") },
                                leadingIcon = {
                                    Icon(MikaIcons.Share, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_share_btn")
                            )
                        }
                    }

                    item(key = "watch_description") {
                        Surface(
                            onClick = { descriptionExpanded = !descriptionExpanded },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("yt_watch_description_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (descriptionExpanded) "Description (tap to collapse)" else "Description (tap to expand)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = video.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (detail.relatedVideos.isNotEmpty()) {
                        item(key = "watch_related_header") {
                            Text(
                                text = "Up next",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        items(detail.relatedVideos, key = { "rel_${it.id}" }) { rel ->
                            YouTubeVideoCompactRow(
                                video = rel,
                                onClick = { viewModel.openRelatedVideo(rel.id) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
