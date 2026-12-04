package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.model.Song
import com.example.model.TrashedVideoRecord
import com.example.model.VideoItem
import com.example.ui.components.MikaScreenHeader
import com.example.ui.components.MikaTooltipIconButton
import com.example.ui.components.TrackArtwork
import com.example.ui.icons.MikaIcons
import com.example.util.Formatters

private enum class TrashTab(val label: String) {
    AUDIO("Audio"),
    VIDEOS("Videos")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    trashedSongs: List<Song>,
    trashedVideos: List<TrashedVideoRecord> = emptyList(),
    onBack: () -> Unit,
    onRestoreSong: (Song) -> Unit,
    onRestoreSongs: (List<Song>) -> Unit = { list -> list.forEach(onRestoreSong) },
    onRestoreAll: () -> Unit,
    onPermanentDeleteSongs: (List<Song>) -> Unit,
    onRestoreVideo: (VideoItem) -> Unit = {},
    onRestoreVideos: (List<VideoItem>) -> Unit = { list -> list.forEach(onRestoreVideo) },
    onRestoreAllVideos: () -> Unit = {},
    onPermanentDeleteVideos: (List<VideoItem>) -> Unit = {}
) {
    var activeTab by remember {
        mutableStateOf(
            if (trashedSongs.isEmpty() && trashedVideos.isNotEmpty()) TrashTab.VIDEOS else TrashTab.AUDIO
        )
    }
    var pendingDeleteSongs by remember { mutableStateOf<List<Song>?>(null) }
    var pendingDeleteVideos by remember { mutableStateOf<List<VideoItem>?>(null) }
    var selectedSongIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedVideoUris by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(trashedSongs) {
        val validIds = trashedSongs.mapTo(HashSet()) { it.id }
        selectedSongIds = selectedSongIds.intersect(validIds)
    }
    LaunchedEffect(trashedVideos) {
        val validUris = trashedVideos.mapTo(HashSet()) { it.video.contentUri }
        selectedVideoUris = selectedVideoUris.intersect(validUris)
    }

    val isSelectionActive = when (activeTab) {
        TrashTab.AUDIO -> selectedSongIds.isNotEmpty()
        TrashTab.VIDEOS -> selectedVideoUris.isNotEmpty()
    }

    BackHandler(enabled = isSelectionActive) {
        selectedSongIds = emptySet()
        selectedVideoUris = emptySet()
    }

    val accent = MaterialTheme.colorScheme.primary
    val dangerColor = MaterialTheme.colorScheme.error

    pendingDeleteSongs?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSongs = null },
            title = {
                Text(
                    text = if (targets.size == 1) "Delete Permanently?" else "Delete ${targets.size} Tracks Forever?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val msg = if (targets.size == 1) {
                    "\"${targets.first().title}\" will be permanently removed from Mika Player and your device storage. This cannot be undone."
                } else {
                    "${targets.size} tracks in Trash will be permanently deleted from Mika Player and device storage. This cannot be undone."
                }
                Text(msg)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSongs = null
                        selectedSongIds = emptySet()
                        onPermanentDeleteSongs(targets)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = dangerColor)
                ) {
                    Text("Delete Forever", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSongs = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteVideos?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVideos = null },
            title = {
                Text(
                    text = if (targets.size == 1) "Delete Video Forever?" else "Delete ${targets.size} Videos Forever?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val msg = if (targets.size == 1) {
                    "\"${targets.first().title}\" will be permanently removed from Mika Player and your device storage. This cannot be undone."
                } else {
                    "${targets.size} videos in Trash will be permanently deleted from Mika Player and device storage. This cannot be undone."
                }
                Text(msg)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteVideos = null
                        selectedVideoUris = emptySet()
                        onPermanentDeleteVideos(targets)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = dangerColor)
                ) {
                    Text("Delete Forever", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVideos = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = if (isSelectionActive) {
                    val count = if (activeTab == TrashTab.AUDIO) selectedSongIds.size else selectedVideoUris.size
                    "$count selected"
                } else {
                    "Trash Bin"
                },
                onNavigationClick = {
                    if (isSelectionActive) {
                        selectedSongIds = emptySet()
                        selectedVideoUris = emptySet()
                    } else {
                        onBack()
                    }
                },
                actions = {
                    if (isSelectionActive) {
                        if (activeTab == TrashTab.AUDIO) {
                            IconButton(
                                onClick = {
                                    val all = trashedSongs.map { it.id }.toSet()
                                    selectedSongIds = all - selectedSongIds
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("trash_invert_selection_button")
                            ) {
                                Icon(MikaIcons.SelectAll, contentDescription = "Invert selection")
                            }
                            IconButton(
                                onClick = {
                                    val targets = trashedSongs.filter { it.id in selectedSongIds }
                                    selectedSongIds = emptySet()
                                    onRestoreSongs(targets)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(MikaIcons.Restore, contentDescription = "Restore selected", tint = accent)
                            }
                            IconButton(
                                onClick = {
                                    pendingDeleteSongs = trashedSongs.filter { it.id in selectedSongIds }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(MikaIcons.Trash, contentDescription = "Delete selected permanently", tint = dangerColor)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val all = trashedVideos.map { it.video.contentUri }.toSet()
                                    selectedVideoUris = all - selectedVideoUris
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("trash_invert_selection_button")
                            ) {
                                Icon(MikaIcons.SelectAll, contentDescription = "Invert selection")
                            }
                            IconButton(
                                onClick = {
                                    val targets = trashedVideos.map { it.video }.filter { it.contentUri in selectedVideoUris }
                                    selectedVideoUris = emptySet()
                                    onRestoreVideos(targets)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(MikaIcons.Restore, contentDescription = "Restore selected", tint = accent)
                            }
                            IconButton(
                                onClick = {
                                    pendingDeleteVideos = trashedVideos.map { it.video }.filter { it.contentUri in selectedVideoUris }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(MikaIcons.Trash, contentDescription = "Delete selected permanently", tint = dangerColor)
                            }
                        }
                    } else if (activeTab == TrashTab.AUDIO && trashedSongs.isNotEmpty()) {
                        TextButton(onClick = onRestoreAll) {
                            Text("Restore All", fontWeight = FontWeight.Bold)
                        }
                        MikaTooltipIconButton(
                            description = "Empty audio trash",
                            onClick = { pendingDeleteSongs = trashedSongs },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("empty_trash_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Trash,
                                contentDescription = "Empty audio trash",
                                tint = dangerColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else if (activeTab == TrashTab.VIDEOS && trashedVideos.isNotEmpty()) {
                        TextButton(onClick = onRestoreAllVideos) {
                            Text("Restore All", fontWeight = FontWeight.Bold)
                        }
                        MikaTooltipIconButton(
                            description = "Empty video trash",
                            onClick = { pendingDeleteVideos = trashedVideos.map { it.video } },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("empty_video_trash_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Trash,
                                contentDescription = "Empty video trash",
                                tint = dangerColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Audio / Videos Segmented Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrashTab.entries.forEach { tab ->
                    val count = if (tab == TrashTab.AUDIO) trashedSongs.size else trashedVideos.size
                    val selected = activeTab == tab
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        onClick = {
                            if (activeTab != tab) {
                                activeTab = tab
                                selectedSongIds = emptySet()
                                selectedVideoUris = emptySet()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trash_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (tab == TrashTab.AUDIO) MikaIcons.MusicNote else MikaIcons.VideoLinear,
                                contentDescription = null,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "${tab.label} ($count)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (activeTab == TrashTab.AUDIO) {
                if (trashedSongs.isEmpty()) {
                    EmptyTrashPlaceholder(
                        title = "Audio Trash is Empty",
                        subtitle = "Audio tracks you move to Trash appear here so you can restore or permanently delete them.",
                        testTagName = "trash_screen_empty",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("trash_screen"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onRestoreAll,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(MikaIcons.Restore, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore All", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { pendingDeleteSongs = trashedSongs },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(MikaIcons.Trash, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Empty Trash", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        items(trashedSongs, key = { it.id }, contentType = { "trash_song_row" }) { song ->
                            val isSelected = song.id in selectedSongIds
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                border = if (isSelected) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (selectedSongIds.isNotEmpty()) {
                                                selectedSongIds = if (isSelected) selectedSongIds - song.id else selectedSongIds + song.id
                                            }
                                        },
                                        onLongClick = {
                                            selectedSongIds = if (isSelected) selectedSongIds - song.id else selectedSongIds + song.id
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selectedSongIds.isNotEmpty()) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedSongIds = if (checked) selectedSongIds + song.id else selectedSongIds - song.id
                                            }
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    TrackArtwork(
                                        song = song,
                                        cornerRadius = 12.dp,
                                        bitmapSizePx = 150,
                                        modifier = Modifier.size(50.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${song.artist} · ${Formatters.formatDuration(song.durationMs)} · ${Formatters.formatFileSize(song.sizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selectedSongIds.isEmpty()) {
                                        IconButton(
                                            onClick = { onRestoreSong(song) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Restore,
                                                contentDescription = "Restore ${song.title}",
                                                tint = accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDeleteSongs = listOf(song) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Trash,
                                                contentDescription = "Delete ${song.title} permanently",
                                                tint = dangerColor,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (trashedVideos.isEmpty()) {
                    EmptyTrashPlaceholder(
                        title = "Video Trash is Empty",
                        subtitle = "Videos you move to Trash appear here so you can restore them or permanently free up storage.",
                        testTagName = "trash_videos_empty",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("trash_videos_list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onRestoreAllVideos,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(MikaIcons.Restore, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore All", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { pendingDeleteVideos = trashedVideos.map { it.video } },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(MikaIcons.Trash, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Empty Trash", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        items(trashedVideos, key = { it.video.contentUri }, contentType = { "trash_video_row" }) { record ->
                            val video = record.video
                            val isSelected = video.contentUri in selectedVideoUris
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                border = if (isSelected) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (selectedVideoUris.isNotEmpty()) {
                                                selectedVideoUris = if (isSelected) {
                                                    selectedVideoUris - video.contentUri
                                                } else {
                                                    selectedVideoUris + video.contentUri
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            selectedVideoUris = if (isSelected) {
                                                selectedVideoUris - video.contentUri
                                            } else {
                                                selectedVideoUris + video.contentUri
                                            }
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selectedVideoUris.isNotEmpty()) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedVideoUris = if (checked) {
                                                    selectedVideoUris + video.contentUri
                                                } else {
                                                    selectedVideoUris - video.contentUri
                                                }
                                            }
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.VideoLinear,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = video.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${video.folderName.ifBlank { "Videos" }} · ${Formatters.formatDuration(video.durationMs)} · ${Formatters.formatFileSize(video.sizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selectedVideoUris.isEmpty()) {
                                        IconButton(
                                            onClick = { onRestoreVideo(video) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Restore,
                                                contentDescription = "Restore ${video.title}",
                                                tint = accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDeleteVideos = listOf(video) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.Trash,
                                                contentDescription = "Delete ${video.title} permanently",
                                                tint = dangerColor,
                                                modifier = Modifier.size(22.dp)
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

@Composable
private fun EmptyTrashPlaceholder(
    title: String,
    subtitle: String,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.testTag(testTagName),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MikaIcons.Trash,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

