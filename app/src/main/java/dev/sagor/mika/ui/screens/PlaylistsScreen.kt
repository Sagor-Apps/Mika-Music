package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import dev.sagor.mika.model.CollectionType
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.ui.components.CreateOrRenamePlaylistDialog
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.components.MikaReorderHandle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSelectionTopBar
import dev.sagor.mika.ui.components.MikaSortDropdownMenu
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.PlaylistCollageArtwork
import dev.sagor.mika.ui.components.SubpageHeader
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.mikaGlassBorderBrush
import dev.sagor.mika.ui.components.mikaGlassFillBrush
import dev.sagor.mika.ui.components.mikaReorderLongPressDrag
import dev.sagor.mika.ui.components.rememberMikaReorderableState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaSubpageHeaderStyles
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.viewmodel.UnifiedPlaylistEntry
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
    modifier: Modifier = Modifier,
    unifiedEntries: List<UnifiedPlaylistEntry>? = null,
    existingNamesLowercase: Set<String> = emptySet(),
    currentSortField: PlaylistSortField? = null,
    currentSortDirection: SortDirection = SortDirection.DESCENDING,
    onSelectSort: ((PlaylistSortField, SortDirection) -> Unit)? = null
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRandomDialog by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var deletingSmartPlaylist by remember { mutableStateOf<SmartPlaylist?>(null) }
    var selectedPlaylistsTab by remember { mutableStateOf(0) } // 0 = All, 1 = Normal, 2 = Smart

    val allTakenNames = remember(existingNamesLowercase, playlists, smartPlaylists) {
        existingNamesLowercase +
            playlists.map { it.name.trim().lowercase() } +
            smartPlaylists.map { it.smartPlaylist.name.trim().lowercase() }
    }

    val effectiveUnifiedEntries = remember(unifiedEntries, playlists, smartPlaylists) {
        unifiedEntries ?: (
            smartPlaylists.map { UnifiedPlaylistEntry.Smart(it) } +
                playlists.map { UnifiedPlaylistEntry.Normal(it) }
            )
    }

    if (showCreateDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Create Playlist",
            confirmLabel = "Create",
            existingNamesLowercase = allTakenNames,
            onConfirm = onCreatePlaylist,
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showRandomDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Random Playlist",
            initialName = "",
            confirmLabel = "Generate",
            existingNamesLowercase = allTakenNames,
            onConfirm = onCreateRandomPlaylist,
            onDismiss = { showRandomDialog = false }
        )
    }

    renamingPlaylist?.let { pl ->
        CreateOrRenamePlaylistDialog(
            title = "Rename Playlist",
            initialName = pl.name,
            confirmLabel = "Rename",
            existingNamesLowercase = allTakenNames,
            excludeOriginalName = pl.name,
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

    val activeItemCount = when (selectedPlaylistsTab) {
        0 -> effectiveUnifiedEntries.size
        1 -> playlists.size
        else -> smartPlaylists.size
    }
    val totalScrollItems = activeItemCount + 3
    MikaVerticalFastScroller(
        listState = listState,
        totalItems = totalScrollItems,
        sectionLabelProvider = { idx ->
            val adjusted = (idx - 3).coerceAtLeast(0)
            when (selectedPlaylistsTab) {
                0 -> effectiveUnifiedEntries.getOrNull(adjusted)?.name?.firstOrNull()?.uppercase()
                1 -> playlists.getOrNull(adjusted)?.name?.firstOrNull()?.uppercase()
                else -> smartPlaylists.getOrNull(adjusted)?.smartPlaylist?.name?.firstOrNull()?.uppercase()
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
            // Quick Collections Grid (ALWAYS visible above the tabs across All / Normal / Smart)
            item(key = "quick_collections_grid") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartPlaylistGridCard(
                            title = "Favorites",
                            subtitle = "$favoritesCount tracks",
                            icon = MikaIcons.HeartBold,
                            tint = MaterialTheme.colorScheme.error,
                            onCardClick = { onOpenCollection(CollectionType.FAVORITES) },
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
                            modifier = Modifier
                                .weight(1f)
                                .testTag("default_playlist_lyrics")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartPlaylistGridCard(
                            title = "Most Played",
                            subtitle = "$mostPlayedCount tracks",
                            icon = MikaIcons.Chart,
                            tint = MaterialTheme.colorScheme.secondary,
                            onCardClick = { onOpenCollection(CollectionType.MOST_PLAYED) },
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
                            modifier = Modifier
                                .weight(1f)
                                .testTag("default_playlist_recently_played")
                        )
                    }
                }
            }

            // Segmented All | Normal | Smart switcher with crisp 12.dp/10.dp radius and animated indicator
            item(key = "playlists_tabs_row") {
                val tabs = remember {
                    listOf(
                        Triple("All", 0, MikaIcons.GridView),
                        Triple("Normal", 1, MikaIcons.Playlist),
                        Triple("Smart", 2, MikaIcons.MagicPen)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlists_tabs_row")
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                    ) {
                        val segmentGap = 4.dp
                        val segmentWidth = ((maxWidth - segmentGap * 2) / 3f).coerceAtLeast(1.dp)
                        val indicatorOffset by animateDpAsState(
                            targetValue = (segmentWidth + segmentGap) * selectedPlaylistsTab,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            ),
                            label = "playlistsTabIndicatorOffset"
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = indicatorOffset)
                                .width(segmentWidth)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(segmentGap)
                        ) {
                            tabs.forEach { (label, index, iconVec) ->
                                val isSelected = selectedPlaylistsTab == index
                                val contentColor by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(180),
                                    label = "playlistTabContent_$index"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedPlaylistsTab = index }
                                        .testTag("playlists_tab_${label.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = label,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = contentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "playlists_section_header") {
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val visibleCount = when (selectedPlaylistsTab) {
                        0 -> effectiveUnifiedEntries.size
                        1 -> playlists.size
                        else -> smartPlaylists.size
                    }
                    val sectionLabel = when (selectedPlaylistsTab) {
                        0 -> "Playlists"
                        1 -> "Normal Playlists"
                        else -> "Smart Playlists"
                    }
                    Text(
                        text = if (visibleCount == 0) "Your $sectionLabel" else "$visibleCount $sectionLabel",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onSelectSort != null && currentSortField != null) {
                            Box {
                                Surface(
                                    onClick = { showSortMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("playlists_inline_sort_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.Sort,
                                            contentDescription = "Sort playlists",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = currentSortField.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = if (currentSortDirection == SortDirection.ASCENDING) MikaIcons.ArrowUp else MikaIcons.ArrowDown,
                                            contentDescription = currentSortDirection.label,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                MikaSortDropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    fields = PlaylistSortField.entries,
                                    currentField = currentSortField,
                                    currentDirection = currentSortDirection,
                                    labelProvider = { it.label },
                                    iconProvider = { field ->
                                        when (field) {
                                            PlaylistSortField.NAME -> MikaIcons.Playlist
                                            PlaylistSortField.TRACK_COUNT -> MikaIcons.MusicNote
                                            PlaylistSortField.CREATED_AT -> MikaIcons.Calendar
                                            PlaylistSortField.UPDATED_AT -> MikaIcons.Edit
                                            PlaylistSortField.LAST_PLAYED -> MikaIcons.Clock
                                            PlaylistSortField.DURATION -> MikaIcons.Clock
                                            PlaylistSortField.AVG_DURATION -> MikaIcons.SliderHorizontal
                                        }
                                    },
                                    onSelect = onSelectSort
                                )
                            }
                        }
                        Box {
                            Surface(
                                onClick = { showCreateMenu = true },
                                shape = RoundedCornerShape(12.dp),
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
            }

            val currentTabIsEmpty = when (selectedPlaylistsTab) {
                0 -> effectiveUnifiedEntries.isEmpty()
                1 -> playlists.isEmpty()
                else -> smartPlaylists.isEmpty()
            }
            if (currentTabIsEmpty) {
                item(key = "playlists_empty_state") {
                    val primary = MaterialTheme.colorScheme.primary
                    Surface(
                        shape = RoundedCornerShape(14.dp),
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
                                    imageVector = if (selectedPlaylistsTab == 2) MikaIcons.MagicPen else MikaIcons.Playlist,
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
                                    text = when (selectedPlaylistsTab) {
                                        2 -> stringResource(R.string.playlists_smart_empty_title)
                                        1 -> "No normal playlists yet"
                                        else -> "No playlists yet"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = if (selectedPlaylistsTab == 2) {
                                        stringResource(R.string.playlists_smart_empty_subtitle)
                                    } else {
                                        "Tap New to build your own mix"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    if (selectedPlaylistsTab == 2) onCreateSmartPlaylist()
                                    else showCreateDialog = true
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
            } else {
                when (selectedPlaylistsTab) {
                    0 -> {
                        // Unified mixed tab (no separate Smart / Normal section headers)
                        items(
                            items = effectiveUnifiedEntries,
                            key = { entry ->
                                when (entry) {
                                    is UnifiedPlaylistEntry.Normal -> "normal_${entry.playlist.id}"
                                    is UnifiedPlaylistEntry.Smart -> "smart_${entry.item.smartPlaylist.id}"
                                }
                            },
                            contentType = { entry ->
                                when (entry) {
                                    is UnifiedPlaylistEntry.Normal -> "playlist_row"
                                    is UnifiedPlaylistEntry.Smart -> "smart_playlist_row"
                                }
                            }
                        ) { entry ->
                            when (entry) {
                                is UnifiedPlaylistEntry.Smart -> SmartPlaylistCardRow(
                                    item = entry.item,
                                    onOpen = { onOpenSmartPlaylist(entry.item.smartPlaylist.id) },
                                    onEditRules = { onEditSmartPlaylist(entry.item.smartPlaylist) },
                                    onDuplicate = { onDuplicateSmartPlaylist(entry.item.smartPlaylist) },
                                    onQuickDelete = { deletingSmartPlaylist = entry.item.smartPlaylist }
                                )
                                is UnifiedPlaylistEntry.Normal -> NormalPlaylistCardRow(
                                    pl = entry.playlist,
                                    onOpen = { onOpenPlaylist(entry.playlist.id) },
                                    onRename = { renamingPlaylist = entry.playlist },
                                    onDelete = { deletingPlaylist = entry.playlist }
                                )
                            }
                        }
                    }
                    1 -> {
                        items(playlists, key = { "normal_${it.id}" }, contentType = { "playlist_row" }) { pl ->
                            NormalPlaylistCardRow(
                                pl = pl,
                                onOpen = { onOpenPlaylist(pl.id) },
                                onRename = { renamingPlaylist = pl },
                                onDelete = { deletingPlaylist = pl }
                            )
                        }
                    }
                    else -> {
                        items(smartPlaylists, key = { "smart_${it.smartPlaylist.id}" }, contentType = { "smart_playlist_row" }) { item ->
                            SmartPlaylistCardRow(
                                item = item,
                                onOpen = { onOpenSmartPlaylist(item.smartPlaylist.id) },
                                onEditRules = { onEditSmartPlaylist(item.smartPlaylist) },
                                onDuplicate = { onDuplicateSmartPlaylist(item.smartPlaylist) },
                                onQuickDelete = { deletingSmartPlaylist = item.smartPlaylist }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartPlaylistCardRow(
    item: SmartPlaylistWithSongs,
    onOpen: () -> Unit,
    onEditRules: () -> Unit,
    onDuplicate: () -> Unit,
    onQuickDelete: () -> Unit
) {
    val spl = item.smartPlaylist
    var menuExpanded by remember { mutableStateOf(false) }
    val cardAccent = if (spl.accentArgb != 0L) Color(spl.accentArgb) else MaterialTheme.colorScheme.primary

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = cardAccent)),
        modifier = Modifier.testTag("smart_playlist_card_${spl.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(mikaGlassFillBrush(tintColor = cardAccent, tintStrength = 0.09f))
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
                        .background(cardAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = smartPlaylistIconVector(spl.iconKey),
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
                        color = cardAccent.copy(alpha = 0.18f),
                        border = BorderStroke(0.75.dp, cardAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("smart_playlist_badge_${spl.id}")
                    ) {
                        Text(
                            text = if (spl.isAutoUpdate) stringResource(R.string.smart_playlist_badge) else "MANUAL",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = cardAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                val ruleCount = spl.totalRuleCount()
                Text(
                    text = "${item.matchingCount} tracks · ${Formatters.formatDuration(item.totalDurationMs)} · $ruleCount ${if (ruleCount == 1) "rule" else "rules"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onQuickDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("smart_playlist_quick_delete_${spl.id}")
            ) {
                Icon(
                    imageVector = MikaIcons.Trash,
                    contentDescription = "Delete smart playlist",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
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
                            onEditRules()
                        }
                    )
                    MikaDropdownMenuItem(
                        text = { Text(stringResource(R.string.smart_playlist_duplicate)) },
                        leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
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
                            onQuickDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NormalPlaylistCardRow(
    pl: Playlist,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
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
                            onRename()
                        }
                    )
                    MikaDropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(MikaIcons.Trash, null, modifier = Modifier.size(20.dp)) },
                        destructive = true,
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

internal fun smartPlaylistIconVector(iconKey: String): ImageVector = when (iconKey) {
    "clock" -> MikaIcons.Clock
    "chart" -> MikaIcons.Chart
    "sparkle" -> MikaIcons.Star
    "disc" -> MikaIcons.Disc
    "heart" -> MikaIcons.HeartBold
    "music" -> MikaIcons.MusicNote
    "shuffle" -> MikaIcons.Shuffle
    else -> MikaIcons.MagicPen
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
    onSongMoreClick: ((Song) -> Unit)? = null,
    existingNamesLowercase: Set<String> = emptySet()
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
            existingNamesLowercase = existingNamesLowercase,
            excludeOriginalName = playlist.name,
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
        val disambiguatedEntries = remember(playlist.songs) {
            val songKeyOccurrence = HashMap<Long, Int>(playlist.songs.size)
            playlist.songs.map { song ->
                val count = (songKeyOccurrence[song.id] ?: 0) + 1
                songKeyOccurrence[song.id] = count
                "${song.id}_$count" to song
            }
        }
        val reorderState = rememberMikaReorderableState(
            items = disambiguatedEntries,
            keySelector = { it.first },
            spacing = 8.dp,
            lazyListState = detailListState,
            onCommitOrder = { ordered, _, _ ->
                onReorderSongs(ordered.map { it.second.id })
            }
        )
        MikaVerticalFastScroller(
            listState = detailListState,
            totalItems = playlist.songs.size + 1,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = detailListState,
                userScrollEnabled = reorderState.draggingKey == null,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            item(key = "playlist_detail_header") {
                val representative = playlist.songs.firstOrNull { it.hasArtwork } ?: playlist.songs.firstOrNull()
                SubpageHeader(
                    style = LocalMikaSubpageHeaderStyles.current.playlist,
                    title = playlist.name,
                    subtitle = "${playlist.songCount} tracks · ${Formatters.formatDuration(playlist.totalDurationMs)}",
                    backdropSong = representative,
                    onPlayAll = { onPlayAll(playlist.songs, false) },
                    onShuffle = { onPlayAll(playlist.songs, true) },
                    actionsEnabled = playlist.songs.isNotEmpty(),
                    artworkContent = { artModifier, radius ->
                        PlaylistCollageArtwork(
                            songs = playlist.songs,
                            cornerRadius = radius,
                            modifier = artModifier
                        )
                    }
                )
            }

            if (reorderState.items.isEmpty()) {
                item(key = "playlist_detail_empty") {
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
                itemsIndexed(reorderState.items, key = { _, entry -> entry.first }, contentType = { _, _ -> "playlist_song_row" }) { _, entry ->
                    val entryKey = entry.first
                    val song = entry.second
                    val isCurrent = song.id == currentSongId
                    val isSelected = song.id in selectedSongIds
                    val isDragging = isReorderMode && reorderState.isDraggingKey(entryKey)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isDragging) Modifier
                                else Modifier.animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = Spring.DampingRatioNoBouncy
                                    )
                                )
                            )
                            .zIndex(if (isDragging) 10f else 0f)
                            .onSizeChanged { size ->
                                if (size.height > 0) {
                                    reorderState.itemHeights[entryKey] = size.height
                                    reorderState.fallbackItemHeightPx = size.height.toFloat()
                                }
                            }
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = reorderState.dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    shadowElevation = 12f
                                }
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    else -> Color.Transparent
                                }
                            )
                            .then(
                                when {
                                    isDragging -> Modifier.border(
                                        width = 1.5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    isSelected -> Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    else -> Modifier
                                }
                            )
                            .mikaReorderLongPressDrag(
                                state = reorderState,
                                itemKey = entryKey,
                                enabled = isReorderMode && !isSelectionMode
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode) onToggleSongSelection(song.id)
                                    else if (!isReorderMode) onPlaySong(song, playlist.songs)
                                },
                                onLongClick = {
                                    if (!isReorderMode) onToggleSongSelection(song.id)
                                }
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
                            MikaReorderHandle(
                                state = reorderState,
                                itemKey = entryKey,
                                contentDescription = "Drag to reorder ${song.title}",
                                modifier = Modifier.testTag("playlist_drag_handle_${song.id}")
                            )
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
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onCardClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, mikaGlassBorderBrush(accentTint = tint)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(mikaGlassFillBrush(tintColor = tint, tintStrength = 0.14f))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(mikaScaledIcon(17.dp))
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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

