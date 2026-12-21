package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.youtube.model.ChannelTab
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.AddToYouTubePlaylistSheet
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeLoadingSkeletonList
import dev.sagor.mika.youtube.ui.components.YouTubeOfflineBanner
import dev.sagor.mika.youtube.ui.components.YouTubePlaylistCreateDialog
import dev.sagor.mika.youtube.ui.components.YouTubeStateMessageCard
import dev.sagor.mika.youtube.ui.components.YouTubeVideoCard
import dev.sagor.mika.youtube.ui.components.shareYouTubeVideoLink
import dev.sagor.mika.youtube.viewmodel.YouTubeChannelViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeChannelScreen(
    viewModel: YouTubeChannelViewModel,
    onBack: () -> Unit,
    onOpenWatch: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()

    var playlistTargetVideo by remember { mutableStateOf<Video?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingNewPlVideo by remember { mutableStateOf<Video?>(null) }

    playlistTargetVideo?.let { target ->
        AddToYouTubePlaylistSheet(
            video = target,
            playlists = userPlaylists,
            onToggleAddToPlaylist = { pl -> viewModel.addVideoToPlaylist(pl.id, target) },
            onRequestNewPlaylist = {
                pendingNewPlVideo = target
                showCreatePlaylistDialog = true
            },
            onDismiss = { playlistTargetVideo = null }
        )
    }

    if (showCreatePlaylistDialog) {
        YouTubePlaylistCreateDialog(
            onConfirm = { title, _, privacy ->
                val v = pendingNewPlVideo
                if (v != null) {
                    viewModel.createPlaylistAndAdd(title, privacy, v)
                }
                pendingNewPlVideo = null
            },
            onDismiss = {
                showCreatePlaylistDialog = false
                pendingNewPlVideo = null
            }
        )
    }

    val channelTitle = (state as? YouTubeUiState.Success)?.data?.channel?.name ?: "Channel"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                MikaScreenHeader(
                    title = channelTitle,
                    onNavigationClick = onBack,
                    actions = {
                        MikaTooltipIconButton(
                            description = "Refresh channel",
                            onClick = viewModel::retry,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("yt_channel_refresh_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Refresh channel",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
                YouTubeOfflineBanner(visible = !isOnline)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("youtube_channel_screen")
    ) { padding ->
        when (val s = state) {
            is YouTubeUiState.Loading -> {
                YouTubeLoadingSkeletonList(
                    count = 3,
                    modifier = Modifier
                        .padding(padding)
                        .padding(16.dp)
                )
            }

            is YouTubeUiState.Empty -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard(title = "Channel unavailable", message = s.message)
                }
            }

            is YouTubeUiState.Error -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard(
                        title = "Error loading channel",
                        message = s.message,
                        actionLabel = "Retry",
                        onAction = viewModel::retry
                    )
                }
            }

            is YouTubeUiState.OfflineNoCache -> {
                Box(modifier = Modifier.padding(padding).padding(16.dp)) {
                    YouTubeStateMessageCard(
                        title = "Offline",
                        message = s.message,
                        actionLabel = "Retry",
                        onAction = viewModel::retry
                    )
                }
            }

            is YouTubeUiState.Success -> {
                val data = s.data
                val ch = data.channel
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    if (ch.bannerUrl.isNotBlank()) {
                        item(key = "channel_banner") {
                            YouTubeImage(
                                url = ch.bannerUrl,
                                contentDescription = "${ch.name} banner",
                                fallbackTitle = ch.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 5f)
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }

                    item(key = "channel_profile") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            YouTubeImage(
                                url = ch.avatarUrl,
                                contentDescription = ch.name,
                                fallbackTitle = ch.name,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.name,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val metaLine = listOf(ch.handle, ch.subscriberCountText, ch.videoCountText)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (ch.isSubscribed) {
                                OutlinedButton(
                                    onClick = viewModel::toggleSubscribe,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("yt_channel_subscribe_btn")
                                ) {
                                    Text("Subscribed", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = viewModel::toggleSubscribe,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("yt_channel_subscribe_btn")
                                ) {
                                    Text("Subscribe", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item(key = "channel_quick_actions") {
                        var allAlerts by remember(ch.id) { mutableStateOf(true) }
                        if (data.videos.isNotEmpty() || ch.isSubscribed) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp)
                            ) {
                                if (data.videos.isNotEmpty()) {
                                    Surface(
                                        onClick = { data.videos.firstOrNull()?.let { onOpenWatch(it.id) } },
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.testTag("yt_channel_play_latest")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.PlayBold,
                                                contentDescription = "Play latest video",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Play latest",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { data.videos.randomOrNull()?.let { onOpenWatch(it.id) } },
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.testTag("yt_channel_shuffle")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Shuffle,
                                                contentDescription = "Shuffle channel videos",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Shuffle",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                        }
                                    }
                                }
                                if (ch.isSubscribed) {
                                    Surface(
                                        onClick = { allAlerts = !allAlerts },
                                        shape = RoundedCornerShape(50),
                                        color = if (allAlerts) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.NotificationBell,
                                                contentDescription = "Toggle upload alerts",
                                                tint = if (allAlerts) MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (allAlerts) "Alerts: All" else "Alerts: Digest",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (allAlerts) MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "channel_tabs") {
                        val tabs = ChannelTab.entries
                        SecondaryTabRow(
                            selectedTabIndex = tabs.indexOf(selectedTab),
                            containerColor = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            tabs.forEach { tab ->
                                val label = when (tab) {
                                    ChannelTab.VIDEOS -> if (data.videos.isNotEmpty()) "${tab.label} (${data.videos.size})" else tab.label
                                    ChannelTab.PLAYLISTS -> if (data.playlists.isNotEmpty()) "${tab.label} (${data.playlists.size})" else tab.label
                                    ChannelTab.ABOUT -> tab.label
                                }
                                Tab(
                                    selected = selectedTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    text = { Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                                    modifier = Modifier.testTag("yt_channel_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    when (selectedTab) {
                        ChannelTab.VIDEOS -> {
                            if (data.videos.isEmpty()) {
                                item(key = "ch_no_videos") {
                                    YouTubeStateMessageCard(
                                        title = "No videos found",
                                        message = "Couldn't load videos for this channel right now.",
                                        actionLabel = "Reload",
                                        onAction = viewModel::retry,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            } else {
                                items(data.videos, key = { "ch_v_${it.id}" }) { vid ->
                                    YouTubeVideoCard(
                                        video = vid,
                                        onClick = { onOpenWatch(vid.id) },
                                        onChannelClick = {},
                                        onWatchLaterClick = { viewModel.toggleWatchLater(vid) },
                                        onAddToPlaylistClick = { playlistTargetVideo = vid },
                                        onShareClick = { shareYouTubeVideoLink(context, vid) },
                                        showSavedBadge = !isOnline || data.isStale,
                                        modifier = Modifier
                                            .animateItem()
                                            .padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }

                        ChannelTab.PLAYLISTS -> {
                            if (data.playlists.isEmpty()) {
                                item(key = "ch_no_playlists") {
                                    YouTubeStateMessageCard(
                                        title = "No playlists",
                                        message = "This channel has no public playlists.",
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            } else {
                                items(data.playlists, key = { "ch_pl_${it.id}" }) { pl ->
                                    YouTubePlaylistRowCard(
                                        playlist = pl,
                                        onClick = { onOpenPlaylist(pl.id) },
                                        modifier = Modifier
                                            .animateItem()
                                            .padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }

                        ChannelTab.ABOUT -> {
                            item(key = "ch_about_card") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Text(
                                            text = "About ${ch.name}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = ch.description.ifBlank { "No channel description." },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val aboutMeta = listOf(ch.joinedText, ch.totalViewsText)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                        if (aboutMeta.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = aboutMeta,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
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
}
