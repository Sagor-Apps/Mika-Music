package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.AddToYouTubePlaylistSheet
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeLoadingSkeletonList
import dev.sagor.mika.youtube.ui.components.YouTubeOfflineBanner
import dev.sagor.mika.youtube.ui.components.YouTubePlaylistCreateDialog
import dev.sagor.mika.youtube.ui.components.YouTubeStateMessageCard
import dev.sagor.mika.youtube.ui.components.YouTubeVideoCard
import dev.sagor.mika.youtube.ui.components.shareYouTubeVideoLink
import dev.sagor.mika.youtube.viewmodel.YouTubeSearchViewModel

private enum class YouTubeDurationFilter(val label: String) {
    ANY("All lengths"),
    SHORT("Under 4m"),
    MEDIUM("4–20m"),
    LONG("Over 20m"),
    LIVE("Live")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeSearchTabContent(
    viewModel: YouTubeSearchViewModel,
    onOpenWatch: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val query by viewModel.query.collectAsStateWithLifecycle()
    val submittedQuery by viewModel.submittedQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    var confirmClearHistory by remember { mutableStateOf(false) }
    var playlistTargetVideo by remember { mutableStateOf<Video?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingNewPlaylistVideo by remember { mutableStateOf<Video?>(null) }
    var durationFilter by remember { mutableStateOf(YouTubeDurationFilter.ANY) }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear YouTube Search History?", fontWeight = FontWeight.Bold) },
            text = { Text("Saved YouTube search queries will be cleared.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        viewModel.clearSearchHistory()
                    }
                ) { Text("Clear", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }

    playlistTargetVideo?.let { target ->
        AddToYouTubePlaylistSheet(
            video = target,
            playlists = userPlaylists,
            onToggleAddToPlaylist = { pl -> viewModel.addVideoToPlaylist(pl.id, target) },
            onRequestNewPlaylist = {
                pendingNewPlaylistVideo = target
                showCreatePlaylistDialog = true
            },
            onDismiss = { playlistTargetVideo = null }
        )
    }

    if (showCreatePlaylistDialog) {
        YouTubePlaylistCreateDialog(
            onConfirm = { title, desc, privacy ->
                val v = pendingNewPlaylistVideo
                if (v != null) {
                    viewModel.createPlaylistAndAdd(title, desc, privacy, v)
                }
                pendingNewPlaylistVideo = null
            },
            onDismiss = {
                showCreatePlaylistDialog = false
                pendingNewPlaylistVideo = null
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("youtube_search_tab_content")
    ) {
        YouTubeOfflineBanner(visible = !isOnline)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("youtube_search_filters"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            YouTubeSearchFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { viewModel.selectFilter(filter) },
                    label = { Text(filter.label, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("yt_search_filter_${filter.name.lowercase()}")
                )
            }
        }

        val showSuggestions = query.isNotBlank() &&
            !query.trim().equals(submittedQuery.trim(), ignoreCase = true) &&
            suggestions.isNotEmpty()

        if (query.isBlank() && submittedQuery.isBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                if (history.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent YouTube Searches",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = { confirmClearHistory = true },
                            modifier = Modifier.testTag("yt_clear_search_history")
                        ) {
                            Text("Clear all")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        history.forEach { item ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.submitQuery(item) },
                                label = { Text(item) },
                                leadingIcon = {
                                    Icon(MikaIcons.Clock, null, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = MikaIcons.Close,
                                        contentDescription = "Remove $item",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { viewModel.removeHistoryItem(item) }
                                    )
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }

                Text(
                    text = if (isOnline) "Explore Topics" else "Saved Topics",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Lofi", "Ambient", "Coding", "Live", "Acoustic", "Podcasts").forEach { topic ->
                        SuggestionChip(
                            onClick = { viewModel.submitQuery(topic) },
                            label = { Text(topic, fontWeight = FontWeight.Medium) },
                            icon = { Icon(MikaIcons.Search, null, modifier = Modifier.size(15.dp)) }
                        )
                    }
                }

                if (history.isEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    YouTubeStateMessageCard(
                        title = if (isOnline) "Search YouTube" else "Search Saved YouTube Content",
                        message = if (isOnline) {
                            "Find videos, channels, and playlists or tap a topic above."
                        } else {
                            "You're offline. Search cached videos, channels, and playlists."
                        }
                    )
                }
            }
        } else if (showSuggestions) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("yt_search_suggestions_list")
            ) {
                items(suggestions, key = { "sug_$it" }) { sug ->
                    Surface(
                        onClick = { viewModel.submitQuery(sug) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = MikaIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = sug,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            when (val s = searchState) {
                is YouTubeUiState.Loading -> {
                    YouTubeLoadingSkeletonList(
                        count = 3,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                is YouTubeUiState.Empty -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        YouTubeStateMessageCard(
                            title = "No results",
                            message = s.message
                        )
                    }
                }

                is YouTubeUiState.Error -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        YouTubeStateMessageCard(
                            title = "Search error",
                            message = s.message,
                            actionLabel = "Retry",
                            onAction = viewModel::retrySearch
                        )
                    }
                }

                is YouTubeUiState.OfflineNoCache -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        YouTubeStateMessageCard(
                            title = "Offline",
                            message = s.message,
                            actionLabel = "Retry",
                            onAction = viewModel::retrySearch
                        )
                    }
                }

                is YouTubeUiState.Success -> {
                    val bundle = s.data
                    val filteredVideos = remember(bundle.videos, durationFilter) {
                        bundle.videos.filter { video ->
                            val sec = if (video.durationSec > 0) video.durationSec
                            else (YouTubeSessionController.parseDurationMs(video.durationText) / 1000L).toInt()
                            when (durationFilter) {
                                YouTubeDurationFilter.ANY -> true
                                YouTubeDurationFilter.SHORT -> !video.isLive && sec in 1 until 240
                                YouTubeDurationFilter.MEDIUM -> !video.isLive && sec in 240..1200
                                YouTubeDurationFilter.LONG -> !video.isLive && sec > 1200
                                YouTubeDurationFilter.LIVE -> video.isLive
                            }
                        }
                    }

                    val miniInset = LocalMikaMiniPlayerBottomInset.current
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp + miniInset),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("yt_search_results_list")
                    ) {
                        if (bundle.videos.isNotEmpty() &&
                            (activeFilter == YouTubeSearchFilter.ALL || activeFilter == YouTubeSearchFilter.VIDEOS)
                        ) {
                            item(key = "yt_res_duration_filters") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    YouTubeDurationFilter.entries.forEach { df ->
                                        FilterChip(
                                            selected = durationFilter == df,
                                            onClick = { durationFilter = df },
                                            label = { Text(df.label) }
                                        )
                                    }
                                }
                            }
                        }

                        if (bundle.channels.isNotEmpty()) {
                            item(key = "yt_res_ch_hdr") {
                                Text(
                                    text = "Channels (${bundle.channels.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(bundle.channels, key = { "yt_res_ch_${it.id}" }) { ch ->
                                Surface(
                                    onClick = { onOpenChannel(ch.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        YouTubeImage(
                                            url = ch.avatarUrl,
                                            contentDescription = ch.name,
                                            fallbackTitle = ch.name,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ch.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            Text(
                                                "${ch.handle} · ${ch.subscriberCountText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (bundle.playlists.isNotEmpty()) {
                            item(key = "yt_res_pl_hdr") {
                                Text(
                                    text = "Playlists (${bundle.playlists.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(bundle.playlists, key = { "yt_res_pl_${it.id}" }) { pl ->
                                YouTubePlaylistRowCard(
                                    playlist = pl,
                                    onClick = { onOpenPlaylist(pl.id) }
                                )
                            }
                        }

                        if (filteredVideos.isNotEmpty()) {
                            item(key = "yt_res_vid_hdr") {
                                Text(
                                    text = "Videos (${filteredVideos.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(filteredVideos, key = { "yt_res_v_${it.id}" }) { vid ->
                                YouTubeVideoCard(
                                    video = vid,
                                    onClick = { onOpenWatch(vid.id) },
                                    onChannelClick = { onOpenChannel(vid.channelId) },
                                    onWatchLaterClick = { viewModel.toggleWatchLater(vid) },
                                    onAddToPlaylistClick = { playlistTargetVideo = vid },
                                    onShareClick = { shareYouTubeVideoLink(context, vid) },
                                    showSavedBadge = !isOnline || bundle.isStale
                                )
                            }
                        } else if (bundle.videos.isNotEmpty()) {
                            item(key = "yt_res_vid_empty_filter") {
                                YouTubeStateMessageCard(
                                    title = "No videos match ${durationFilter.label}",
                                    message = "Clear the duration filter to see all ${bundle.videos.size} matching videos.",
                                    actionLabel = "Show all",
                                    onAction = { durationFilter = YouTubeDurationFilter.ANY }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
