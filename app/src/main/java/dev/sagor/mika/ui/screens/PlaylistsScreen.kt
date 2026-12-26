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
import androidx.compose.ui.unit.sp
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
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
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
    onSelectSort: ((PlaylistSortField, SortDirection) -> Unit)? = null,
    pinnedPlaylistKeys: Set<String> = emptySet(),
    onTogglePinPlaylist: ((String) -> Unit)? = null,
    resumeUiEnabled: Boolean = false,
    lastPlayedPlaylistKey: String = "",
    onResumePlaylist: ((UnifiedPlaylistEntry) -> Unit)? = null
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

    val effectiveUnifiedEntries = remember(unifiedEntries, playlists, smartPlaylists, pinnedPlaylistKeys) {
        val raw = unifiedEntries ?: (
            smartPlaylists.map { UnifiedPlaylistEntry.Smart(it) } +
                playlists.map { UnifiedPlaylistEntry.Normal(it) }
            )
        if (pinnedPlaylistKeys.isEmpty()) raw
        else raw.sortedByDescending { entry ->
            when (entry) {
                is UnifiedPlaylistEntry.Normal -> "normal_${entry.playlist.id}" in pinnedPlaylistKeys
                is UnifiedPlaylistEntry.Smart -> "smart_${entry.item.smartPlaylist.id}" in pinnedPlaylistKeys
            }
        }
    }
    val orderedNormalPlaylists = remember(playlists, pinnedPlaylistKeys) {
        if (pinnedPlaylistKeys.isEmpty()) playlists
        else playlists.sortedByDescending { "normal_${it.id}" in pinnedPlaylistKeys }
    }
    val orderedSmartPlaylists = remember(smartPlaylists, pinnedPlaylistKeys) {
        if (pinnedPlaylistKeys.isEmpty()) smartPlaylists
        else smartPlaylists.sortedByDescending { "smart_${it.smartPlaylist.id}" in pinnedPlaylistKeys }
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
        val miniInset = LocalMikaMiniPlayerBottomInset.current
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("playlists_screen"),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 164.dp + miniInset),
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

            val resumeEntry = if (!resumeUiEnabled || lastPlayedPlaylistKey.isBlank()) null
            else effectiveUnifiedEntries.firstOrNull { entry ->
                when (entry) {
                    is UnifiedPlaylistEntry.Normal -> "normal_${entry.playlist.id}" == lastPlayedPlaylistKey
                    is UnifiedPlaylistEntry.Smart -> "smart_${entry.item.smartPlaylist.id}" == lastPlayedPlaylistKey
                }
            }
            if (resumeEntry != null) {
                item(key = "playlists_resume_banner") {
                    val accent = MaterialTheme.colorScheme.primary
                    val resumeSongs = when (resumeEntry) {
                        is UnifiedPlaylistEntry.Normal -> resumeEntry.playlist.songs
                        is UnifiedPlaylistEntry.Smart -> resumeEntry.item.songs
                    }
                    val resumeName = resumeEntry.name
                    val resumeMeta = when (resumeEntry) {
                        is UnifiedPlaylistEntry.Normal -> "${resumeEntry.playlist.songCount} tracks · Normal Playlist"
                        is UnifiedPlaylistEntry.Smart -> "${resumeEntry.item.matchingCount} tracks · Smart Playlist"
                    }
                    dev.sagor.mika.ui.components.MikaGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = accent,
                        tintStrength = 0.14f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlists_resume_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PlaylistCollageArtwork(
                                songs = resumeSongs,
                                cornerRadius = 10.dp,
                                modifier = Modifier.size(48.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "LAST PLAYED PLAYLIST",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = accent
                                )
                                Text(
                                    text = resumeName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = resumeMeta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    if (onResumePlaylist != null) {
                                        onResumePlaylist(resumeEntry)
                                    } else when (resumeEntry) {
                                        is UnifiedPlaylistEntry.Normal -> {
                                            if (onPlayPlaylist != null) onPlayPlaylist(resumeEntry.playlist)
                                            else onOpenPlaylist(resumeEntry.playlist.id)
                                        }
                                        is UnifiedPlaylistEntry.Smart -> onPlaySmartPlaylist(resumeEntry.item)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("playlists_resume_button")
                            ) {
                                Icon(MikaIcons.PlayBold, contentDescription = "Resume playlist", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Resume", fontWeight = FontWeight.Bold)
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
                                MikaTooltipIconButton(
                                    description = "Sort playlists (${currentSortField.label}, ${currentSortDirection.label})",
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("playlists_inline_sort_button")
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = MikaIcons.Sort,
                                                contentDescription = "Sort playlists",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(mikaScaledIcon(18.dp))
                                            )
                                        }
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
                                is UnifiedPlaylistEntry.Smart -> {
                                    val pinKey = "smart_${entry.item.smartPlaylist.id}"
                                    SmartPlaylistCardRow(
                                        item = entry.item,
                                        isPinned = pinKey in pinnedPlaylistKeys,
                                        isLastPlayed = resumeUiEnabled && lastPlayedPlaylistKey == pinKey,
                                        onTogglePin = onTogglePinPlaylist?.let { cb -> { cb(pinKey) } },
                                        onOpen = { onOpenSmartPlaylist(entry.item.smartPlaylist.id) },
                                        onEditRules = { onEditSmartPlaylist(entry.item.smartPlaylist) },
                                        onDuplicate = { onDuplicateSmartPlaylist(entry.item.smartPlaylist) },
                                        onQuickDelete = { deletingSmartPlaylist = entry.item.smartPlaylist }
                                    )
                                }
                                is UnifiedPlaylistEntry.Normal -> {
                                    val pinKey = "normal_${entry.playlist.id}"
                                    NormalPlaylistCardRow(
                                        pl = entry.playlist,
                                        isPinned = pinKey in pinnedPlaylistKeys,
                                        isLastPlayed = resumeUiEnabled && lastPlayedPlaylistKey == pinKey,
                                        onTogglePin = onTogglePinPlaylist?.let { cb -> { cb(pinKey) } },
                                        onOpen = { onOpenPlaylist(entry.playlist.id) },
                                        onRename = { renamingPlaylist = entry.playlist },
                                        onDelete = { deletingPlaylist = entry.playlist }
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        items(orderedNormalPlaylists, key = { "normal_${it.id}" }, contentType = { "playlist_row" }) { pl ->
                            val pinKey = "normal_${pl.id}"
                            NormalPlaylistCardRow(
                                pl = pl,
                                isPinned = pinKey in pinnedPlaylistKeys,
                                isLastPlayed = resumeUiEnabled && lastPlayedPlaylistKey == pinKey,
                                onTogglePin = onTogglePinPlaylist?.let { cb -> { cb(pinKey) } },
                                onOpen = { onOpenPlaylist(pl.id) },
                                onRename = { renamingPlaylist = pl },
                                onDelete = { deletingPlaylist = pl }
                            )
                        }
                    }
                    else -> {
                        items(orderedSmartPlaylists, key = { "smart_${it.smartPlaylist.id}" }, contentType = { "smart_playlist_row" }) { item ->
                            val pinKey = "smart_${item.smartPlaylist.id}"
                            SmartPlaylistCardRow(
                                item = item,
                                isPinned = pinKey in pinnedPlaylistKeys,
                                isLastPlayed = resumeUiEnabled && lastPlayedPlaylistKey == pinKey,
                                onTogglePin = onTogglePinPlaylist?.let { cb -> { cb(pinKey) } },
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
    isPinned: Boolean = false,
    isLastPlayed: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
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
        border = if (isLastPlayed) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(if (isPinned) 1.3.dp else 1.dp, mikaGlassBorderBrush(accentTint = cardAccent))
        },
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
                    if (isPinned) {
                        Icon(
                            imageVector = MikaIcons.PinBold,
                            contentDescription = "Pinned playlist",
                            tint = cardAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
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
                    if (isLastPlayed) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "LAST PLAYED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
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
                    if (onTogglePin != null) {
                        MikaDropdownMenuItem(
                            text = { Text(if (isPinned) "Unpin" else "Pin to top") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isPinned) MikaIcons.PinBold else MikaIcons.Pin,
                                    contentDescription = null,
                                    tint = if (isPinned) cardAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )
                    }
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
    isPinned: Boolean = false,
    isLastPlayed: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = if (isLastPlayed) {
            BorderStroke(2.dp, primary)
        } else {
            BorderStroke(if (isPinned) 1.3.dp else 0.9.dp, mikaGlassBorderBrush(accentTint = if (isPinned) primary else Color.Transparent))
        },
        modifier = Modifier.testTag("playlist_card_${pl.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(mikaGlassFillBrush(tintColor = primary, tintStrength = if (isPinned) 0.10f else 0.06f))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isPinned) {
                        Icon(
                            imageVector = MikaIcons.PinBold,
                            contentDescription = "Pinned playlist",
                            tint = primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = pl.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLastPlayed) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = primary
                        ) {
                            Text(
                                text = "LAST PLAYED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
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
                    if (onTogglePin != null) {
                        MikaDropdownMenuItem(
                            text = { Text(if (isPinned) "Unpin" else "Pin to top") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isPinned) MikaIcons.PinBold else MikaIcons.Pin,
                                    contentDescription = null,
                                    tint = if (isPinned) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )
                    }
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

