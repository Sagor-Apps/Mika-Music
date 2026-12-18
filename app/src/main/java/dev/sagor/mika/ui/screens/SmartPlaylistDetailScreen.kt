package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.formatSmartRuleSummary
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaGlassBorderBrush
import dev.sagor.mika.ui.components.mikaGlassFillBrush
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistDetailScreen(
    smartPlaylistWithSongs: SmartPlaylistWithSongs?,
    currentSongId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: (SmartPlaylistWithSongs, Boolean) -> Unit,
    onPlaySong: (SmartPlaylistWithSongs, Int) -> Unit,
    onEditRules: (SmartPlaylist) -> Unit,
    onDuplicate: (SmartPlaylist) -> Unit = {},
    onDelete: (String) -> Unit = {},
    selectedSongIds: Set<Long> = emptySet(),
    onToggleSongSelection: (Long) -> Unit = {},
    onSelectAllVisible: (List<Song>) -> Unit = {},
    onInvertSelection: (List<Song>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBulkFavorite: () -> Unit = {},
    onBulkEditTags: () -> Unit = {},
    onBulkAddToQueue: () -> Unit = {},
    onBulkAddToPlaylist: () -> Unit = {},
    onBulkCopyOrMove: () -> Unit = {},
    onBulkHide: () -> Unit = {},
    onBulkMoveToTrash: () -> Unit = {},
    onSongMoreClick: ((Song) -> Unit)? = null,
    onRefresh: (String) -> Unit = {}
) {
    LaunchedEffect(smartPlaylistWithSongs == null) {
        if (smartPlaylistWithSongs == null) onBack()
    }
    if (smartPlaylistWithSongs == null) return

    val smartPlaylist = smartPlaylistWithSongs.smartPlaylist
    val detailAccent = if (smartPlaylist.accentArgb != 0L) Color(smartPlaylist.accentArgb) else MaterialTheme.colorScheme.primary
    val songs = smartPlaylistWithSongs.songs
    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.smart_playlist_delete_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.smart_playlist_delete_message,
                        smartPlaylist.name
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(smartPlaylist.id)
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        text = stringResource(R.string.smart_playlist_delete_confirm),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(
                        text = stringResource(R.string.smart_playlist_cancel),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    val totalRulesCount = smartPlaylist.groups.sumOf { it.rules.size }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(songs) },
                    onInvertSelection = { onInvertSelection(songs) },
                    onBulkFavorite = onBulkFavorite,
                    onBulkEditTags = onBulkEditTags,
                    onBulkAddToQueue = onBulkAddToQueue,
                    onBulkAddToPlaylist = onBulkAddToPlaylist,
                    onBulkCopyOrMove = onBulkCopyOrMove,
                    onBulkHide = onBulkHide,
                    onBulkMoveToTrash = onBulkMoveToTrash,
                    applyStatusBarsPadding = true
                )
            } else {
                MikaScreenHeader(
                    title = smartPlaylist.name,
                    onNavigationClick = onBack,
                    actions = {
                        if (!smartPlaylist.isAutoUpdate) {
                            MikaTooltipIconButton(
                                description = "Refresh playlist tracks",
                                onClick = { onRefresh(smartPlaylist.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("smart_detail_refresh_btn")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Refresh,
                                    contentDescription = "Refresh playlist tracks",
                                    tint = detailAccent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        MikaTooltipIconButton(
                            description = stringResource(R.string.smart_playlist_edit_rules),
                            onClick = { onEditRules(smartPlaylist) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("smart_detail_edit_rules_btn")
                        ) {
                            Icon(
                                imageVector = MikaIcons.MagicPen,
                                contentDescription = stringResource(R.string.smart_playlist_edit_rules),
                                tint = detailAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box {
                            MikaTooltipIconButton(
                                description = "More options",
                                onClick = { showMoreMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("smart_detail_more_btn")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MoreVert,
                                    contentDescription = "More options",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            MikaDropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                MikaDropdownMenuItem(
                                    leadingIcon = {
                                        Icon(MikaIcons.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                                    },
                                    text = { Text("Refresh Tracks") },
                                    onClick = {
                                        showMoreMenu = false
                                        onRefresh(smartPlaylist.id)
                                    }
                                )
                                MikaDropdownMenuItem(
                                    leadingIcon = {
                                        Icon(MikaIcons.MagicPen, contentDescription = null, modifier = Modifier.size(20.dp))
                                    },
                                    text = { Text(stringResource(R.string.smart_playlist_edit_rules)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onEditRules(smartPlaylist)
                                    }
                                )
                                MikaDropdownMenuItem(
                                    leadingIcon = {
                                        Icon(MikaIcons.Copy, contentDescription = null, modifier = Modifier.size(20.dp))
                                    },
                                    text = { Text(stringResource(R.string.smart_playlist_duplicate)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onDuplicate(smartPlaylist)
                                    }
                                )
                                MikaDropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            MikaIcons.Trash,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = stringResource(R.string.smart_playlist_delete_confirm),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    destructive = true,
                                    onClick = {
                                        showMoreMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        val detailListState = rememberLazyListState()
        MikaVerticalFastScroller(
            listState = detailListState,
            totalItems = songs.size + 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = detailListState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("smart_playlist_detail_screen"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp + LocalMikaMiniPlayerBottomInset.current),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            PlaylistCollageArtwork(
                                songs = songs,
                                cornerRadius = 16.dp,
                                modifier = Modifier.size(164.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = detailAccent,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.background),
                                modifier = Modifier
                                    .padding(8.dp)
                                    .testTag("smart_detail_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = smartPlaylistIconVector(smartPlaylist.iconKey),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (smartPlaylist.isAutoUpdate) stringResource(R.string.smart_playlist_badge) else "MANUAL",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = smartPlaylist.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center
                        )
                        if (smartPlaylist.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = smartPlaylist.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val limitLabel = buildList {
                            smartPlaylist.limit?.let { add("Max $it") }
                            smartPlaylist.maxDurationMinutes?.let { add("Max ${it}m") }
                        }.joinToString(" · ").let { if (it.isNotEmpty()) " · $it" else "" }
                        Text(
                            text = "${songs.size} tracks · ${Formatters.formatDuration(smartPlaylistWithSongs.totalDurationMs)} · $totalRulesCount ${if (totalRulesCount == 1) "rule" else "rules"}$limitLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        val previewRules = smartPlaylist.groups.flatMap { it.allRulesRecursive() }.take(3)
                        val infoChips = buildList {
                            previewRules.forEach { rule ->
                                add("${rule.field.displayName} ${formatSmartRuleSummary(rule)}")
                            }
                            smartPlaylist.secondarySortBy?.let { sec ->
                                add("Then by: ${sec.shortName}")
                            }
                            if (smartPlaylist.includeFolders.isNotEmpty()) {
                                add("${smartPlaylist.includeFolders.size} folder(s)")
                            }
                            if (smartPlaylist.excludeFolders.isNotEmpty()) {
                                add("${smartPlaylist.excludeFolders.size} excluded")
                            }
                            if (smartPlaylist.includeAlbums.isNotEmpty()) {
                                add("${smartPlaylist.includeAlbums.size} album(s)")
                            }
                            if (smartPlaylist.includeArtists.isNotEmpty()) {
                                add("${smartPlaylist.includeArtists.size} artist(s)")
                            }
                        }
                        if (infoChips.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                infoChips.forEach { chipText ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = chipText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { onPlayAll(smartPlaylistWithSongs, false) },
                                enabled = songs.isNotEmpty(),
                                modifier = Modifier.testTag("smart_detail_play_all")
                            ) {
                                Icon(MikaIcons.PlayBold, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play All", fontWeight = FontWeight.Bold)
                            }
                            FilledTonalButton(
                                onClick = { onPlayAll(smartPlaylistWithSongs, true) },
                                enabled = songs.isNotEmpty(),
                                modifier = Modifier.testTag("smart_detail_shuffle")
                            ) {
                                Icon(MikaIcons.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (songs.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = MaterialTheme.colorScheme.primary)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .testTag("smart_playlist_empty_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(mikaGlassFillBrush(tintColor = MaterialTheme.colorScheme.primary, tintStrength = 0.08f))
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MagicPen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.smart_playlist_empty_message),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = { onEditRules(smartPlaylist) },
                                    modifier = Modifier.testTag("smart_detail_edit_rules_empty")
                                ) {
                                    Icon(MikaIcons.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.smart_playlist_edit_rules),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = songs,
                        key = { index, song -> "${song.id}_$index" },
                        contentType = { _, _ -> "smart_playlist_song_row" }
                    ) { index, song ->
                        val isCurrent = song.id == currentSongId
                        val isSelected = song.id in selectedSongIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) onToggleSongSelection(song.id)
                                        else onPlaySong(smartPlaylistWithSongs, index)
                                    },
                                    onLongClick = { onToggleSongSelection(song.id) }
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("smart_playlist_song_row_${song.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                song = song,
                                cornerRadius = 10.dp,
                                isCurrentTrack = isCurrent,
                                isPlaying = isPlaying,
                                modifier = Modifier.size(50.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artist} · ${Formatters.formatDuration(song.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelectionMode) {
                                IconButton(
                                    onClick = { onToggleSongSelection(song.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) MikaIcons.TickCircle else MikaIcons.Check,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                onSongMoreClick?.let { moreClick ->
                                    IconButton(
                                        onClick = { moreClick(song) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("smart_playlist_song_more_${song.id}")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.MoreVert,
                                            contentDescription = "Track options",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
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
