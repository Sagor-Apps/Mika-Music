package dev.sagor.mika.youtube.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeWatchScreen(
    viewModel: YouTubeWatchViewModel,
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenSoundControl: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.watchState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val ytSettings by viewModel.settingsState.collectAsStateWithLifecycle()
    val localSpeed by viewModel.localPlaybackSpeed.collectAsStateWithLifecycle()
    val localLooping by viewModel.localLooping.collectAsStateWithLifecycle()

    var descriptionExpanded by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingPlaylistVideo by remember { mutableStateOf<Video?>(null) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.pauseIfNotBackground()
        }
    }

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

    LaunchedEffect(activeSession?.skippedSponsorEvent) {
        val msg = activeSession?.skippedSponsorEvent ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSkippedSponsorBanner()
    }

    val currentDetail = (state as? YouTubeUiState.Success)?.data
    val sessionMatchesCurrent = currentDetail != null && activeSession?.video?.id == currentDetail.video.id
    val currentSpeed = if (sessionMatchesCurrent) activeSession!!.playbackSpeed else localSpeed
    val currentQuality = if (sessionMatchesCurrent) activeSession!!.selectedQuality else ytSettings.defaultQuality
    val currentLooping = if (sessionMatchesCurrent) activeSession!!.isLooping else localLooping
    val currentAutoplay = if (sessionMatchesCurrent) activeSession!!.autoplayNext else ytSettings.autoplayNext
    val currentSleepMinutes = activeSession?.sleepTimerMinutes
    val currentSleepRemaining = activeSession?.sleepTimerRemainingSec ?: 0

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

    if (showSpeedSheet) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.25f, 2.5f)
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playback Speed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (onOpenSoundControl != null) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                showSpeedSheet = false
                                onOpenSoundControl()
                            },
                            modifier = Modifier.testTag("yt_speed_open_sound_control")
                        ) {
                            Icon(
                                imageVector = MikaIcons.SoundControl,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Sound Control", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                speeds.forEach { spd ->
                    val selected = kotlin.math.abs(currentSpeed - spd) < 0.02f
                    Surface(
                        onClick = {
                            viewModel.setPlaybackSpeed(spd)
                            showSpeedSheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (spd == 1.0f) "Normal (1.0x)" else "${spd}x",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                            if (selected) {
                                Icon(MikaIcons.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showQualitySheet) {
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Video Quality",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                YouTubeVideoQuality.entries.forEach { quality ->
                    val selected = currentQuality == quality
                    Surface(
                        onClick = {
                            viewModel.setQuality(quality)
                            showQualitySheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                            if (selected) {
                                Icon(MikaIcons.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSleepTimerSheet) {
        val options = listOf<Int?>(null, 5, 15, 30, 45, 60)
        ModalBottomSheet(onDismissRequest = { showSleepTimerSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                options.forEach { mins ->
                    val selected = currentSleepMinutes == mins
                    Surface(
                        onClick = {
                            viewModel.setSleepTimer(mins)
                            showSleepTimerSheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (mins == null) "Off" else "$mins minutes",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                            if (selected) {
                                Icon(MikaIcons.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showQueueSheet) {
        val queueItems = activeSession?.queue.orEmpty()
        val currentIdx = activeSession?.currentIndex ?: 0
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Playing Queue (${queueItems.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (queueItems.isEmpty()) {
                    Text(
                        text = "Play a video to build the active queue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(queueItems, key = { idx, v -> "q_${idx}_${v.id}" }) { idx, qVideo ->
                            val isCurrent = idx == currentIdx
                            Surface(
                                onClick = {
                                    viewModel.playQueueIndex(idx)
                                    showQueueSheet = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("yt_watch_queue_item_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = qVideo.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${qVideo.channelName} · ${qVideo.durationText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = MikaIcons.PlayBold,
                                            contentDescription = "Now playing",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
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
                val sessionMatches = activeSession?.video?.id == video.id
                val livePos = if (sessionMatches) activeSession!!.positionMs else detail.resumePositionMs
                val livePlaying = sessionMatches && activeSession!!.isPlaying
                val totalMs = YouTubeSessionController.parseDurationMs(video.durationText)
                val chapters = remember(video.id, video.description, totalMs) {
                    YouTubeSessionController.parseChapters(video.description, totalMs)
                }

                val miniInset = LocalMikaMiniPlayerBottomInset.current
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 32.dp + miniInset),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    item(key = "player_host") {
                        YouTubePlayerHost(
                            videoId = video.id,
                            thumbnailUrl = video.thumbnailUrl,
                            title = video.title,
                            durationText = video.durationText,
                            resumePositionMs = livePos,
                            isOnline = isOnline,
                            isPlaying = livePlaying,
                            playbackSpeed = currentSpeed,
                            qualityLabel = currentQuality.label,
                            isLooping = currentLooping,
                            hasNext = detail.relatedVideos.isNotEmpty(),
                            adFreeEnabled = ytSettings.adFreeEnabled,
                            sponsorBlockEnabled = ytSettings.sponsorBlockEnabled,
                            onSeekTo = viewModel::seekTo,
                            onSeekBy = viewModel::seekBy,
                            onSkipNext = viewModel::skipNext,
                            onOpenSpeedPicker = { showSpeedSheet = true },
                            onOpenQualityPicker = { showQualitySheet = true },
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
                                text = "${video.viewCountText} · ${video.timeAgoText} · ${video.category}",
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
                                .horizontalScroll(rememberScrollState())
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
                            if (livePos > 0L) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val sec = (livePos / 1000L).coerceAtLeast(1L)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, video.title)
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "${video.title} (${Formatters.formatDuration(livePos)})\nhttps://youtube.com/watch?v=${video.id}&t=${sec}s"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share timestamped link"))
                                    },
                                    label = { Text("Share @ ${Formatters.formatDuration(livePos)}") },
                                    leadingIcon = {
                                        Icon(MikaIcons.Link, null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.testTag("yt_watch_share_timestamp_btn")
                                )
                            }
                            FilterChip(
                                selected = kotlin.math.abs(currentSpeed - 1.0f) >= 0.02f,
                                onClick = { showSpeedSheet = true },
                                label = { Text("Speed ${currentSpeed}x") },
                                leadingIcon = {
                                    Icon(MikaIcons.Speedometer, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_speed_btn")
                            )
                            if (onOpenSoundControl != null) {
                                FilterChip(
                                    selected = false,
                                    onClick = onOpenSoundControl,
                                    label = { Text("Sound control") },
                                    leadingIcon = {
                                        Icon(MikaIcons.SoundControl, null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.testTag("yt_watch_sound_control_btn")
                                )
                            }
                            FilterChip(
                                selected = currentLooping,
                                onClick = viewModel::toggleLooping,
                                label = { Text(if (currentLooping) "Looping" else "Loop") },
                                leadingIcon = {
                                    Icon(MikaIcons.RepeatOne, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_loop_btn")
                            )
                            FilterChip(
                                selected = currentSleepMinutes != null,
                                onClick = { showSleepTimerSheet = true },
                                label = {
                                    Text(
                                        if (currentSleepMinutes != null) {
                                            val mins = currentSleepRemaining / 60
                                            val secs = currentSleepRemaining % 60
                                            "Timer %d:%02d".format(mins, secs)
                                        } else {
                                            "Sleep timer"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(MikaIcons.SleepTimer, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_sleep_timer_btn")
                            )
                            FilterChip(
                                selected = showQueueSheet,
                                onClick = { showQueueSheet = true },
                                label = {
                                    val count = activeSession?.queue?.size ?: (detail.relatedVideos.size + 1)
                                    Text("Queue ($count)")
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.QueueMusic, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("yt_watch_queue_btn")
                            )
                        }
                    }

                    if (chapters.isNotEmpty()) {
                        item(key = "watch_chapters") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Chapters (${chapters.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(chapters.size, key = { idx -> "chap_${chapters[idx].startMs}" }) { idx ->
                                        val chapter = chapters[idx]
                                        val nextStart = chapters.getOrNull(idx + 1)?.startMs ?: Long.MAX_VALUE
                                        val isActive = livePos in chapter.startMs until nextStart
                                        Surface(
                                            onClick = { viewModel.seekTo(chapter.startMs) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(
                                                0.75.dp,
                                                if (isActive) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                Text(
                                                    text = chapter.timestampLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = chapter.title,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Up next (${detail.relatedVideos.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Autoplay",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = currentAutoplay,
                                        onCheckedChange = viewModel::setAutoplayNext,
                                        modifier = Modifier.testTag("yt_watch_autoplay_switch")
                                    )
                                }
                            }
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
