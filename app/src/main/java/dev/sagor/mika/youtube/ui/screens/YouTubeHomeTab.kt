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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeLoadingSkeletonList
import dev.sagor.mika.youtube.ui.components.YouTubeStateMessageCard
import dev.sagor.mika.youtube.ui.components.YouTubeVideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeHomeTab(
    listState: LazyListState,
    categories: List<String>,
    selectedCategory: String,
    feedState: YouTubeUiState<List<Video>>,
    recentlyPlayed: List<HistoryEntry>,
    isRefreshing: Boolean,
    isOnline: Boolean,
    onSelectCategory: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenVideo: (Video) -> Unit,
    onOpenChannel: (String) -> Unit,
    onWatchLater: (Video) -> Unit,
    onAddToPlaylist: (Video) -> Unit,
    onShareVideo: (Video) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("youtube_home_tab")
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("youtube_home_feed_list")
        ) {
            if (recentlyPlayed.isNotEmpty()) {
                item(key = "recently_played_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "Continue & Recently played",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${recentlyPlayed.size} watched",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item(key = "recently_played_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("youtube_recently_played_row")
                    ) {
                        items(recentlyPlayed.take(10), key = { "rp_${it.video.id}" }) { entry ->
                            RecentlyPlayedCard(
                                entry = entry,
                                onClick = { onOpenVideo(entry.video) }
                            )
                        }
                    }
                }
            }

            item(key = "category_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("youtube_category_chips")
                ) {
                    items(categories, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("youtube_cat_chip_${cat.lowercase()}")
                        )
                    }
                }
            }

            when (feedState) {
                is YouTubeUiState.Loading -> {
                    item(key = "loading_skeletons") {
                        YouTubeLoadingSkeletonList(
                            count = 3,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                is YouTubeUiState.Empty -> {
                    item(key = "empty_feed") {
                        YouTubeStateMessageCard(
                            title = "Nothing here yet",
                            message = feedState.message,
                            actionLabel = if (isOnline) "Refresh" else null,
                            onAction = if (isOnline) onRetry else null,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }

                is YouTubeUiState.Error -> {
                    item(key = "error_feed") {
                        YouTubeStateMessageCard(
                            title = "Could not load feed",
                            message = feedState.message,
                            actionLabel = "Retry",
                            onAction = onRetry,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }

                is YouTubeUiState.OfflineNoCache -> {
                    item(key = "offline_empty_feed") {
                        YouTubeStateMessageCard(
                            title = "You're offline",
                            message = feedState.message,
                            actionLabel = "Retry",
                            onAction = onRetry,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }

                is YouTubeUiState.Success -> {
                    if (feedState.data.isNotEmpty()) {
                        item(key = "home_feed_quick_actions") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = "${feedState.data.size} videos in $selectedCategory",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = { feedState.data.firstOrNull()?.let(onOpenVideo) },
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.testTag("yt_home_play_first_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.PlayBold,
                                                contentDescription = "Play feed",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Play",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { feedState.data.randomOrNull()?.let(onOpenVideo) },
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.testTag("yt_home_shuffle_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Shuffle,
                                                contentDescription = "Shuffle feed",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Shuffle",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(feedState.data, key = { it.id }) { video ->
                        YouTubeVideoCard(
                            video = video,
                            onClick = { onOpenVideo(video) },
                            onChannelClick = { onOpenChannel(video.channelId) },
                            onWatchLaterClick = { onWatchLater(video) },
                            onAddToPlaylistClick = { onAddToPlaylist(video) },
                            onShareClick = { onShareVideo(video) },
                            showSavedBadge = !isOnline || feedState.isStale,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentlyPlayedCard(
    entry: HistoryEntry,
    onClick: () -> Unit
) {
    val totalMs = remember(entry.video.durationText) {
        YouTubeSessionController.parseDurationMs(entry.video.durationText)
    }
    val progressFraction = if (totalMs > 0L && entry.resumePositionMs > 0L) {
        (entry.resumePositionMs.toFloat() / totalMs.toFloat()).coerceIn(0.05f, 1f)
    } else 0f

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(172.dp)
            .testTag("yt_recent_card_${entry.video.id}")
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            ) {
                YouTubeImage(
                    url = entry.video.thumbnailUrl,
                    contentDescription = entry.video.title,
                    fallbackTitle = entry.video.title,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = entry.video.durationText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                if (progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = entry.video.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Text(
                text = entry.video.channelName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
