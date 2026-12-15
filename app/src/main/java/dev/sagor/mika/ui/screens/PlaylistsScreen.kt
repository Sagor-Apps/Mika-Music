package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.Song
import androidx.compose.foundation.layout.heightIn
import dev.sagor.mika.ui.components.CreateOrRenamePlaylistDialog
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaGlassBorderBrush
import dev.sagor.mika.ui.components.mikaGlassFillBrush
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters

@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    favoritesCount: Int,
    lyricsCount: Int,
    mostPlayedCount: Int,
    recentlyPlayedCount: Int,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenCollection: (CollectionType) -> Unit,
    onPlayCollection: (CollectionType) -> Unit = {},
    smartPlaylists: List<SmartPlaylistWithSongs> = emptyList(),
    onCreateSmartPlaylist: () -> Unit = {},
    onEditSmartPlaylist: (SmartPlaylist) -> Unit = {},
    onDeleteSmartPlaylist: (String) -> Unit = {},
    onDuplicateSmartPlaylist: (SmartPlaylist) -> Unit = {},
    onOpenSmartPlaylist: (String) -> Unit = {},
    onPlaySmartPlaylist: (SmartPlaylistWithSongs) -> Unit = {},
    onCreateRandomPlaylist: (String) -> Unit = {},
    onPlayPlaylist: ((Playlist) -> Unit)? = null,
    scrollToTopTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRandomDialog by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletingSmartPlaylist by remember { mutableStateOf<SmartPlaylist?>(null) }
    var selectedPlaylistsTab by remember { mutableStateOf(0) } // 0 = Playlists, 1 = Smart

    if (showCreateDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Create Playlist",
            confirmLabel = "Create",
            onConfirm = onCreatePlaylist,
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showRandomDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Random Playlist",
            initialName = "Random Mix",
            confirmLabel = "Generate",
            onConfirm = onCreateRandomPlaylist,
            onDismiss = { showRandomDialog = false }
        )
    }

    renamingPlaylist?.let { pl ->
        CreateOrRenamePlaylistDialog(
            title = "Rename Playlist",
            initialName = pl.name,
            confirmLabel = "Rename",
            onConfirm = { newName -> onRenamePlaylist(pl.id, newName) },
            onDismiss = { renamingPlaylist = null }
        )
    }

    deletingPlaylist?.let { pl ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text("Delete Playlist?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete playlist \"${pl.name}\"? Your audio files will remain safely in your library.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingPlaylist = null
                        onDeletePlaylist(pl.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    deletingSmartPlaylist?.let { spl ->
        AlertDialog(
            onDismissRequest = { deletingSmartPlaylist = null },
            title = { Text(stringResource(R.string.smart_playlist_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.smart_playlist_delete_message, spl.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingSmartPlaylist = null
                        onDeleteSmartPlaylist(spl.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.smart_playlist_delete_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSmartPlaylist = null }) {
                    Text(stringResource(R.string.smart_playlist_cancel), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val totalScrollItems = playlists.size + smartPlaylists.size + 4
    MikaVerticalFastScroller(
        listState = listState,
        totalItems = totalScrollItems,
        sectionLabelProvider = { idx ->
            val adjusted = (idx - 3).coerceAtLeast(0)
            if (adjusted < smartPlaylists.size) {
                smartPlaylists.getOrNull(adjusted)?.smartPlaylist?.name?.firstOrNull()?.uppercase()
            } else {
                val plIdx = (adjusted - smartPlaylists.size).coerceAtLeast(0)
                playlists.getOrNull(plIdx)?.name?.firstOrNull()?.uppercase()
            }
        },
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("playlists_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Overview Hero Card
            item {
                val primary = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = primary)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlists_overview_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(mikaGlassFillBrush(tintColor = primary, tintStrength = 0.14f))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.PlaylistBold,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(mikaScaledIcon(22.dp))
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.playlists_overview_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.playlists_overview_subtitle_fmt,
                                    playlists.size,
                                    smartPlaylists.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { selectedPlaylistsTab = if (selectedPlaylistsTab == 0) 1 else 0 },
                            shape = RoundedCornerShape(50),
                            color = primary.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, primary.copy(alpha = 0.35f)),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedPlaylistsTab == 0) MikaIcons.MagicPen else MikaIcons.Playlist,
                                    contentDescription = null,
                                    tint = primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (selectedPlaylistsTab == 0) "Smart" else "All",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primary
                                )
                            }
                        }
                    }
                }
            }

            // Compact 2-Column Quick Collections Grid (only on the Playlists tab)
            if (selectedPlaylistsTab == 0) {
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("default_playlists_grid")
                    ) {
                        Text(
                            text = stringResource(R.string.playlists_collections_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SmartPlaylistGridCard(
                                title = "Favorites",
                                subtitle = "$favoritesCount tracks",
                                icon = MikaIcons.HeartBold,
                                tint = MaterialTheme.colorScheme.error,
                                onCardClick = { onOpenCollection(CollectionType.FAVORITES) },
                                onPlayClick = { onPlayCollection(CollectionType.FAVORITES) },
                                canPlay = favoritesCount > 0,
                                playButtonTestTag = "default_playlist_play_favorites",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("default_playlist_favorites")
                            )
                            SmartPlaylistGridCard(
                                title = "Lyrics List",
                                subtitle = "$lyricsCount tracks",
                                icon = MikaIcons.Lyrics,
                                tint = MaterialTheme.colorScheme.tertiary,
                                onCardClick = { onOpenCollection(CollectionType.LYRICS) },
                                onPlayClick = { onPlayCollection(CollectionType.LYRICS) },
                                canPlay = lyricsCount > 0,
                                playButtonTestTag = "default_playlist_play_lyrics",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("default_playlist_lyrics")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SmartPlaylistGridCard(
                                title = "Most Played",
                                subtitle = "$mostPlayedCount tracks",
                                icon = MikaIcons.Chart,
                                tint = MaterialTheme.colorScheme.secondary,
                                onCardClick = { onOpenCollection(CollectionType.MOST_PLAYED) },
                                onPlayClick = { onPlayCollection(CollectionType.MOST_PLAYED) },
                                canPlay = mostPlayedCount > 0,
                                playButtonTestTag = "default_playlist_play_most_played",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("default_playlist_most_played")
                            )
                            SmartPlaylistGridCard(
                                title = "Recently Played",
                                subtitle = "$recentlyPlayedCount tracks",
                                icon = MikaIcons.Clock,
                                tint = MaterialTheme.colorScheme.primary,
                                onCardClick = { onOpenCollection(CollectionType.RECENTLY_PLAYED) },
                                onPlayClick = { onPlayCollection(CollectionType.RECENTLY_PLAYED) },
                                canPlay = recentlyPlayedCount > 0,
                                playButtonTestTag = "default_playlist_play_recently_played",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("default_playlist_recently_played")
                            )
                        }
                    }
                }
            }

            // Animated Playlists | Smart segmented switcher
            item {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlists_tabs_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Triple("Playlists", 0, MikaIcons.Playlist),
                            Triple("Smart", 1, MikaIcons.MagicPen)
                        ).forEach { (label, index, iconVec) ->
                            val isSelected = selectedPlaylistsTab == index
                            val pillColor by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = tween(200),
                                label = "playlistTabPill"
                            )
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(200),
                                label = "playlistTabContent"
                            )
                            Surface(
                                onClick = { selectedPlaylistsTab = index },
                                shape = RoundedCornerShape(50),
                                color = pillColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("playlists_tab_${label.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = contentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

        item {
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val visibleCount = if (selectedPlaylistsTab == 0) playlists.size else smartPlaylists.size
                val sectionLabel = if (selectedPlaylistsTab == 0) "Playlists" else "Smart Playlists"
                Text(
                    text = if (visibleCount == 0) "Your $sectionLabel" else "$visibleCount $sectionLabel",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Box {
                    Surface(
                        onClick = { showCreateMenu = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("create_playlist_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Add,
                                contentDescription = "New playlist",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(mikaScaledIcon(20.dp))
                            )
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    MikaDropdownMenu(
                        expanded = showCreateMenu,
                        onDismissRequest = { showCreateMenu = false }
                    ) {
                        MikaDropdownMenuItem(
                            text = { Text("Random Playlist") },
                            leadingIcon = { Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                showCreateMenu = false
                                showRandomDialog = true
                            },
                            modifier = Modifier.testTag("create_menu_random")
                        )
                        MikaDropdownMenuItem(
                            text = { Text("Create Playlist") },
                            leadingIcon = { Icon(MikaIcons.Add, null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                showCreateMenu = false
                                showCreateDialog = true
                            },
                            modifier = Modifier.testTag("create_menu_playlist")
                        )
                        MikaDropdownMenuItem(
                            text = { Text("Create Smart Playlist") },
                            leadingIcon = { Icon(MikaIcons.MagicPen, null, modifier = Modifier.size(20.dp)) },
                            onClick = {
                                showCreateMenu = false
                                onCreateSmartPlaylist()
                            },
                            modifier = Modifier.testTag("create_menu_smart")
                        )
                    }
                }
            }
        }

        if (selectedPlaylistsTab == 1 && smartPlaylists.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.smart_playlist_section_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(smartPlaylists, key = { "smart_${it.smartPlaylist.id}" }, contentType = { "smart_playlist_row" }) { item ->
                val spl = item.smartPlaylist
                var menuExpanded by remember { mutableStateOf(false) }

                Surface(
                    onClick = { onOpenSmartPlaylist(spl.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = MaterialTheme.colorScheme.primary)),
                    modifier = Modifier.testTag("smart_playlist_card_${spl.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(mikaGlassFillBrush(tintColor = MaterialTheme.colorScheme.primary, tintStrength = 0.09f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            PlaylistCollageArtwork(
                                songs = item.songs,
                                cornerRadius = 12.dp,
                                modifier = Modifier.size(56.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MagicPen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = spl.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("smart_playlist_badge_${spl.id}")
                                ) {
                                    Text(
                                        text = stringResource(R.string.smart_playlist_badge),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            val ruleCount = spl.groups.sumOf { it.rules.size }
                            Text(
                                text = "${item.matchingCount} tracks · ${Formatters.formatDuration(item.totalDurationMs)} · $ruleCount ${if (ruleCount == 1) "rule" else "rules"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.songs.isNotEmpty()) {
                            IconButton(
                                onClick = { onPlaySmartPlaylist(item) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("smart_playlist_play_${spl.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.PlayBold,
                                        contentDescription = "Play ${spl.name}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("smart_playlist_more_${spl.id}")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MoreVert,
                                    contentDescription = "Smart playlist options",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            MikaDropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                MikaDropdownMenuItem(
                                    text = { Text(stringResource(R.string.smart_playlist_edit_rules)) },
                                    leadingIcon = { Icon(MikaIcons.MagicPen, null, modifier = Modifier.size(20.dp)) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditSmartPlaylist(spl)
                                    }
                                )
                                MikaDropdownMenuItem(
                                    text = { Text(stringResource(R.string.smart_playlist_duplicate)) },
                                    leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(20.dp)) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicateSmartPlaylist(spl)
                                    }
                                )
                                MikaDropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.smart_playlist_delete_confirm),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            MikaIcons.Trash,
                                            null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    destructive = true,
                                    onClick = {
                                        menuExpanded = false
                                        deletingSmartPlaylist = spl
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        val currentTabIsEmpty = if (selectedPlaylistsTab == 0) playlists.isEmpty() else smartPlaylists.isEmpty()
        if (currentTabIsEmpty) {
            item {
                val primary = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = primary))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(mikaGlassFillBrush(tintColor = primary, tintStrength = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selectedPlaylistsTab == 0) MikaIcons.Playlist else MikaIcons.MagicPen,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (selectedPlaylistsTab == 0) "No custom playlists yet" else stringResource(R.string.playlists_smart_empty_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (selectedPlaylistsTab == 0) "Tap New to build your own mix" else stringResource(R.string.playlists_smart_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (selectedPlaylistsTab == 0) showCreateDialog = true
                                else onCreateSmartPlaylist()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Create",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        if (selectedPlaylistsTab == 0) {
        items(playlists, key = { it.id }, contentType = { "playlist_row" }) { pl ->
            var menuExpanded by remember { mutableStateOf(false) }

            Surface(
                onClick = { onOpenPlaylist(pl.id) },
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(0.9.dp, mikaGlassBorderBrush()),
                modifier = Modifier.testTag("playlist_card_${pl.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(mikaGlassFillBrush(tintColor = MaterialTheme.colorScheme.primary, tintStrength = 0.06f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlaylistCollageArtwork(
                        songs = pl.songs,
                        cornerRadius = 12.dp,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = pl.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${pl.songCount} tracks · ${Formatters.formatDuration(pl.totalDurationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onPlayPlaylist != null && pl.songs.isNotEmpty()) {
                        IconButton(
                            onClick = { onPlayPlaylist(pl) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("playlist_play_${pl.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.PlayBold,
                                    contentDescription = stringResource(R.string.playlists_quick_play_desc, pl.name),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.MoreVert,
                                contentDescription = "Playlist options",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        MikaDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            MikaDropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(MikaIcons.Edit, null, modifier = Modifier.size(20.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    renamingPlaylist = pl
                                }
                            )
                            MikaDropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = { Icon(MikaIcons.Trash, null, modifier = Modifier.size(20.dp)) },
                                destructive = true,
                                onClick = {
                                    menuExpanded = false
                                    deletingPlaylist = pl
                                }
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist?,
    allSongs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>, Boolean) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onAddSongs: (List<Long>) -> Unit,
    onRemoveSong: (Long) -> Unit,
    onReorderSongs: (List<Long>) -> Unit,
    onRenamePlaylist: (String) -> Unit,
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
    onSongMoreClick: ((Song) -> Unit)? = null
) {
    androidx.compose.runtime.LaunchedEffect(playlist == null) {
        if (playlist == null) onBack()
    }
    if (playlist == null) return

    val isSelectionMode = selectedSongIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { onClearSelection() }

    var showAddPicker by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }

    if (showRename) {
        CreateOrRenamePlaylistDialog(
            title = "Rename Playlist",
            initialName = playlist.name,
            confirmLabel = "Save",
            onConfirm = onRenamePlaylist,
            onDismiss = { showRename = false }
        )
    }

    if (showAddPicker) {
        var pickedIds by remember { mutableStateOf(emptySet<Long>()) }
        ModalBottomSheet(onDismissRequest = { showAddPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Songs (${pickedIds.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = {
                            onAddSongs(pickedIds.toList())
                            showAddPicker = false
                        },
                        enabled = pickedIds.isNotEmpty()
                    ) {
                        Text("Add")
                    }
                }
                LazyColumn(modifier = Modifier.height(380.dp)) {
                    items(allSongs, key = { it.id }, contentType = { "song_pick_row" }) { song ->
                        val checked = song.id in pickedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pickedIds = if (checked) pickedIds - song.id else pickedIds + song.id
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Spacer(Modifier.width(10.dp))
                            TrackArtwork(song = song, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    song.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                MikaSelectionTopBar(
                    selectedCount = selectedSongIds.size,
                    onClearSelection = onClearSelection,
                    onSelectAllVisible = { onSelectAllVisible(playlist.songs) },
                    onInvertSelection = { onInvertSelection(playlist.songs) },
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
                    title = playlist.name,
                    onNavigationClick = onBack,
                    actions = {
                        TextButton(onClick = { isReorderMode = !isReorderMode }) {
                            Text(if (isReorderMode) "Done" else "Reorder")
                        }
                        MikaTooltipIconButton(description = "Rename playlist", onClick = { showRename = true }, modifier = Modifier.size(48.dp)) {
                            Icon(MikaIcons.Edit, contentDescription = "Rename playlist", modifier = Modifier.size(22.dp))
                        }
                        MikaTooltipIconButton(description = "Add songs", onClick = { showAddPicker = true }, modifier = Modifier.size(48.dp)) {
                            Icon(MikaIcons.Add, contentDescription = "Add songs", modifier = Modifier.size(24.dp))
                        }
                    }
                )
            }
        }
    ) { padding ->
        val detailListState = rememberLazyListState()
        MikaVerticalFastScroller(
            listState = detailListState,
            totalItems = playlist.songs.size + 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = detailListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlaylistCollageArtwork(
                        songs = playlist.songs,
                        cornerRadius = 12.dp,
                        modifier = Modifier.size(164.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${playlist.songCount} tracks · ${Formatters.formatDuration(playlist.totalDurationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onPlayAll(playlist.songs, false) },
                            enabled = playlist.songs.isNotEmpty()
                        ) {
                            Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play All", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { onPlayAll(playlist.songs, true) },
                            enabled = playlist.songs.isNotEmpty()
                        ) {
                            Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (playlist.songs.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("This playlist is empty", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { showAddPicker = true }) {
                            Text("Add Songs")
                        }
                    }
                }
            } else {
                val songKeyOccurrence = HashMap<Long, Int>(playlist.songs.size)
                val disambiguatedKeys = playlist.songs.map { song ->
                    val count = (songKeyOccurrence[song.id] ?: 0) + 1
                    songKeyOccurrence[song.id] = count
                    "${song.id}_$count"
                }
                itemsIndexed(playlist.songs, key = { idx, _ -> disambiguatedKeys[idx] }, contentType = { _, _ -> "playlist_song_row" }) { index, song ->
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
                                } else Modifier
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode) onToggleSongSelection(song.id)
                                    else onPlaySong(song, playlist.songs)
                                },
                                onLongClick = { onToggleSongSelection(song.id) }
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                text = song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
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
                        } else if (isReorderMode) {
                            IconButton(
                                enabled = index > 0,
                                modifier = Modifier.size(48.dp),
                                onClick = {
                                    val ids = playlist.songs.map { it.id }.toMutableList()
                                    val moved = ids.removeAt(index)
                                    ids.add(index - 1, moved)
                                    onReorderSongs(ids)
                                }
                            ) {
                                Icon(MikaIcons.ArrowUp, contentDescription = "Move up", modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                enabled = index < playlist.songs.lastIndex,
                                modifier = Modifier.size(48.dp),
                                onClick = {
                                    val ids = playlist.songs.map { it.id }.toMutableList()
                                    val moved = ids.removeAt(index)
                                    ids.add(index + 1, moved)
                                    onReorderSongs(ids)
                                }
                            ) {
                                Icon(MikaIcons.ArrowDown, contentDescription = "Move down", modifier = Modifier.size(20.dp))
                            }
                        } else {
                            IconButton(onClick = { onRemoveSong(song.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = MikaIcons.Remove,
                                    contentDescription = "Remove from playlist",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            onSongMoreClick?.let { moreClick ->
                                IconButton(
                                    onClick = { moreClick(song) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("playlist_song_more_${song.id}")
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

@Composable
private fun SmartPlaylistGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onCardClick: () -> Unit,
    onPlayClick: (() -> Unit)? = null,
    canPlay: Boolean = false,
    playButtonTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onCardClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, mikaGlassBorderBrush(accentTint = tint)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(mikaGlassFillBrush(tintColor = tint, tintStrength = 0.16f))
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(mikaScaledIcon(20.dp))
                    )
                }
                if (onPlayClick != null) {
                    IconButton(
                        onClick = onPlayClick,
                        enabled = canPlay,
                        modifier = Modifier
                            .size(48.dp)
                            .then(
                                if (playButtonTestTag != null) Modifier.testTag(playButtonTestTag)
                                else Modifier
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    tint.copy(alpha = if (canPlay) 0.22f else 0.08f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.PlayBold,
                                contentDescription = stringResource(R.string.playlists_quick_play_desc, title),
                                tint = if (canPlay) {
                                    tint
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                },
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

