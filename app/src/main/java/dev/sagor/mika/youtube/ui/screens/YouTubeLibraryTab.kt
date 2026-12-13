package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.ui.components.YouTubeVideoCompactRow

@Composable
fun YouTubeLibraryTab(
    listState: LazyListState,
    history: List<HistoryEntry>,
    library: YouTubeLibrarySnapshot,
    playlists: List<Playlist>,
    onOpenVideo: (Video) -> Unit,
    onRemoveHistoryEntry: (HistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    onToggleLike: (Video) -> Unit,
    onToggleWatchLater: (Video) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    var expandHistory by remember { mutableStateOf(false) }
    var expandLiked by remember { mutableStateOf(false) }
    var expandWatchLater by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("youtube_library_tab")
    ) {
        item(key = "lib_history_header") {
            LibrarySectionHeader(
                title = "History",
                count = history.size,
                actionText = when {
                    history.isEmpty() -> null
                    expandHistory -> "Show less"
                    else -> "View all"
                },
                onAction = { expandHistory = !expandHistory },
                secondaryActionText = if (history.isNotEmpty()) "Clear" else null,
                onSecondaryAction = onClearHistory
            )
        }
        if (history.isEmpty()) {
            item(key = "lib_history_empty") {
                LibraryEmptyHint("Videos you watch will appear here for offline access.")
            }
        } else if (expandHistory) {
            items(history, key = { "hist_exp_${it.video.id}" }) { entry ->
                YouTubeVideoCompactRow(
                    video = entry.video,
                    onClick = { onOpenVideo(entry.video) },
                    trailingContent = {
                        IconButton(
                            onClick = { onRemoveHistoryEntry(entry) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.Close, contentDescription = "Remove from history", modifier = Modifier.size(18.dp))
                        }
                    }
                )
            }
        } else {
            item(key = "lib_history_preview") {
                LibraryVideoPreviewStrip(
                    videos = history.take(8).map { it.video },
                    onOpenVideo = onOpenVideo
                )
            }
        }

        item(key = "lib_liked_header") {
            LibrarySectionHeader(
                title = "Liked videos",
                count = library.likedVideos.size,
                actionText = if (library.likedVideos.isNotEmpty()) {
                    if (expandLiked) "Show less" else "View all"
                } else null,
                onAction = { expandLiked = !expandLiked }
            )
        }
        if (library.likedVideos.isEmpty()) {
            item(key = "lib_liked_empty") {
                LibraryEmptyHint("Videos you like will appear here.")
            }
        } else if (expandLiked) {
            items(library.likedVideos, key = { "liked_exp_${it.id}" }) { vid ->
                YouTubeVideoCompactRow(
                    video = vid,
                    onClick = { onOpenVideo(vid) },
                    trailingContent = {
                        IconButton(
                            onClick = { onToggleLike(vid) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.Close, contentDescription = "Unlike", modifier = Modifier.size(18.dp))
                        }
                    }
                )
            }
        } else {
            item(key = "lib_liked_preview") {
                LibraryVideoPreviewStrip(
                    videos = library.likedVideos.take(8),
                    onOpenVideo = onOpenVideo
                )
            }
        }

        item(key = "lib_wl_header") {
            LibrarySectionHeader(
                title = "Watch later",
                count = library.watchLaterVideos.size,
                actionText = if (library.watchLaterVideos.isNotEmpty()) {
                    if (expandWatchLater) "Show less" else "View all"
                } else null,
                onAction = { expandWatchLater = !expandWatchLater }
            )
        }
        if (library.watchLaterVideos.isEmpty()) {
            item(key = "lib_wl_empty") {
                LibraryEmptyHint("Save videos from the 3-dot menu or watch page.")
            }
        } else if (expandWatchLater) {
            items(library.watchLaterVideos, key = { "wl_exp_${it.id}" }) { vid ->
                YouTubeVideoCompactRow(
                    video = vid,
                    onClick = { onOpenVideo(vid) },
                    trailingContent = {
                        IconButton(
                            onClick = { onToggleWatchLater(vid) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.Close, contentDescription = "Remove from Watch later", modifier = Modifier.size(18.dp))
                        }
                    }
                )
            }
        } else {
            item(key = "lib_wl_preview") {
                LibraryVideoPreviewStrip(
                    videos = library.watchLaterVideos.take(8),
                    onOpenVideo = onOpenVideo
                )
            }
        }

        item(key = "lib_playlists_header") {
            LibrarySectionHeader(
                title = "Your playlists",
                count = playlists.size,
                actionText = null,
                onAction = {}
            )
        }
        if (playlists.isEmpty()) {
            item(key = "lib_playlists_empty") {
                LibraryEmptyHint("No playlists created yet.")
            }
        } else {
            item(key = "lib_playlists_preview_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("yt_library_playlists_preview")
                ) {
                    items(playlists, key = { "lib_pl_${it.id}" }) { pl ->
                        Surface(
                            onClick = { onOpenPlaylist(pl.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.width(168.dp)
                        ) {
                            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                YouTubeImage(
                                    url = pl.coverUrl,
                                    contentDescription = pl.title,
                                    fallbackTitle = pl.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = pl.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Text(
                                    text = "${pl.videoCount} videos · ${pl.privacy.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySectionHeader(
    title: String,
    count: Int,
    actionText: String?,
    onAction: () -> Unit,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$title ($count)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (secondaryActionText != null && onSecondaryAction != null) {
                TextButton(onClick = onSecondaryAction) {
                    Text(secondaryActionText)
                }
            }
            if (actionText != null) {
                TextButton(onClick = onAction) {
                    Text(actionText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LibraryVideoPreviewStrip(
    videos: List<Video>,
    onOpenVideo: (Video) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(videos, key = { it.id }) { vid ->
            Surface(
                onClick = { onOpenVideo(vid) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.width(164.dp)
            ) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    YouTubeImage(
                        url = vid.thumbnailUrl,
                        contentDescription = vid.title,
                        fallbackTitle = vid.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = vid.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Text(
                        text = vid.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyHint(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
