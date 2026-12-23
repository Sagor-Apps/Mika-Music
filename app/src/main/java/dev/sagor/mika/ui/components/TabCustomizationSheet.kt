package dev.sagor.mika.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTabsCustomizationSheet(
    settings: AppSettings,
    onToggleTabEnabled: (MainTab) -> Unit,
    onMoveTab: (MainTab, Int) -> Unit,
    onSetDefaultTab: (MainTab) -> Unit,
    onDismiss: () -> Unit,
    onReorderEnabledTabs: ((List<MainTab>) -> Unit)? = null,
    onSetTabActions: ((TabTapAction?, TabLongPressAction?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val listState = rememberLazyListState()

    val canonicalTabs = remember(settings.enabledTabs) {
        (settings.enabledTabs + MainTab.entries).distinct()
    }
    val latestEnabledTabs by rememberUpdatedState(settings.enabledTabs)
    val latestOnReorderTabs by rememberUpdatedState(onReorderEnabledTabs)
    val latestOnMoveTab by rememberUpdatedState(onMoveTab)

    val reorderState = rememberMikaReorderableState(
        items = canonicalTabs,
        keySelector = { it.name },
        spacing = 8.dp,
        lazyListState = listState,
        maxMovableIndex = {
            canonicalTabs.indexOfLast { it in latestEnabledTabs }.coerceAtLeast(0)
        },
        onCommitOrder = { ordered, _, endIdx ->
            val nextEnabled = ordered.filter { it in latestEnabledTabs }
            val movedTab = ordered.getOrNull(endIdx)
            if (nextEnabled.isNotEmpty()) {
                val reorderCb = latestOnReorderTabs
                if (reorderCb != null) {
                    reorderCb(nextEnabled)
                } else if (movedTab != null) {
                    val startEnabledIdx = latestEnabledTabs.indexOf(movedTab)
                    val endEnabledIdx = nextEnabled.indexOf(movedTab)
                    if (startEnabledIdx >= 0 && endEnabledIdx >= 0 && startEnabledIdx != endEnabledIdx) {
                        latestOnMoveTab(movedTab, endEnabledIdx - startEnabledIdx)
                    }
                }
            }
        }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        modifier = Modifier.testTag("library_tab_customizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Library Tabs",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Drag handles to reorder or pick tap & hold actions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("library_tab_customizer_done")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            if (onSetTabActions != null) {
                Spacer(Modifier.height(8.dp))
                SettingsDropdownRow(
                    title = "Tab Tap Action",
                    selectedValue = settings.tabTapAction,
                    options = TabTapAction.entries.map { action ->
                        SettingsDropdownOption(
                            value = action,
                            label = action.label,
                            testTag = "customizer_tab_tap_${action.name.lowercase()}"
                        )
                    },
                    onSelect = { onSetTabActions(it, null) },
                    rowTestTag = "customizer_tab_tap_dropdown",
                    popupTestTag = "customizer_tab_tap_popup",
                    contentPadding = PaddingValues(vertical = 4.dp)
                )
                Spacer(Modifier.height(8.dp))
                SettingsDropdownRow(
                    title = "Tab Long-Press Action",
                    selectedValue = settings.tabLongPressAction,
                    options = TabLongPressAction.entries.map { action ->
                        SettingsDropdownOption(
                            value = action,
                            label = action.label,
                            testTag = "customizer_tab_long_press_${action.name.lowercase()}"
                        )
                    },
                    onSelect = { onSetTabActions(null, it) },
                    rowTestTag = "customizer_tab_long_press_dropdown",
                    popupTestTag = "customizer_tab_long_press_popup",
                    contentPadding = PaddingValues(vertical = 4.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                userScrollEnabled = reorderState.draggingKey == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(reorderState.items, key = { _, tab -> tab.name }) { _, tab ->
                    val enabled = tab in settings.enabledTabs
                    val isDefault = settings.defaultTab == tab
                    val isDragging = reorderState.isDraggingKey(tab.name)

                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = if (isDragging || enabled) accent else MaterialTheme.colorScheme.outline,
                        tintStrength = if (isDragging) 0.22f else if (isDefault) 0.14f else 0.05f,
                        frostedAlpha = if (enabled) 0.96f else 0.72f,
                        modifier = Modifier
                            .then(
                                if (isDragging) {
                                    Modifier
                                } else {
                                    Modifier.animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = null,
                                        placementSpec = spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioNoBouncy
                                        )
                                    )
                                }
                            )
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = reorderState.dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    shadowElevation = 12f
                                }
                            }
                            .onSizeChanged { s ->
                                if (s.height > 0) {
                                    reorderState.itemHeights[tab.name] = s.height
                                    reorderState.fallbackItemHeightPx = s.height.toFloat()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = enabled,
                                onCheckedChange = { onToggleTabEnabled(tab) },
                                enabled = !enabled || settings.enabledTabs.size > 1,
                                colors = CheckboxDefaults.colors(checkedColor = accent),
                                modifier = Modifier.testTag("customizer_tab_toggle_${tab.name.lowercase()}")
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isDefault -> "Default tab"
                                        enabled -> "Visible · drag handle to reorder"
                                        else -> "Hidden (in drawer)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDefault) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (enabled) {
                                Surface(
                                    onClick = { onSetDefaultTab(tab) },
                                    shape = RoundedCornerShape(50),
                                    color = if (isDefault) accent else mikaColors.surfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDefault) accent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.testTag("customizer_tab_default_${tab.name.lowercase()}")
                                ) {
                                    Text(
                                        text = if (isDefault) "Default" else "Set",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDefault) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                MikaReorderHandle(
                                    state = reorderState,
                                    itemKey = tab.name,
                                    contentDescription = "Drag to reorder ${tab.label}",
                                    accent = accent,
                                    modifier = Modifier.testTag("customizer_tab_drag_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomNavCustomizationSheet(
    settings: AppSettings,
    onToggleShowBar: (Boolean) -> Unit,
    onMoveDest: (BottomNavDest, Int) -> Unit,
    onToggleDestHidden: (BottomNavDest) -> Unit,
    onDismiss: () -> Unit,
    onReorderDests: ((List<BottomNavDest>) -> Unit)? = null,
    onSetBottomNavMode: (BottomNavMode) -> Unit = {},
    onSetHideTopLibraryTabs: (Boolean) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = MaterialTheme.colorScheme.primary
    val destListState = rememberLazyListState()

    val canonicalDests = remember(settings.bottomNavOrder) {
        (settings.bottomNavOrder + BottomNavDest.entries).distinct()
    }
    val latestOnReorderDests by rememberUpdatedState(onReorderDests)
    val latestOnMoveDest by rememberUpdatedState(onMoveDest)
    val visibleCount = remember(settings.hiddenBottomNavItems) {
        BottomNavDest.entries.count { it !in settings.hiddenBottomNavItems }
    }

    val reorderState = rememberMikaReorderableState(
        items = canonicalDests,
        keySelector = { it.name },
        spacing = 10.dp,
        lazyListState = destListState,
        onCommitOrder = { ordered, startIdx, endIdx ->
            val reorderCb = latestOnReorderDests
            if (reorderCb != null) {
                reorderCb(ordered)
            } else {
                ordered.getOrNull(endIdx)?.let { moved ->
                    latestOnMoveDest(moved, endIdx - startIdx)
                }
            }
        }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = Modifier.testTag("bottom_nav_customizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState(), enabled = reorderState.draggingKey == null)
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Navigation Bar",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (settings.bottomNavMode == BottomNavMode.LIBRARY_TABS) {
                            "Showing your Library tabs in the bottom bar"
                        } else {
                            "Drag handles to reorder destinations"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (visibleCount >= dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS) {
                            accent.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.testTag("bottom_nav_visible_count_badge")
                    ) {
                        Text(
                            text = "$visibleCount/${dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (visibleCount >= dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS) {
                                accent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("bottom_nav_customizer_done")
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }

            MikaGlassSurface(
                shape = RoundedCornerShape(12.dp),
                tintStrength = 0.08f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Bottom Navigation Bar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.bottomNavMode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    MikaSwitch(
                        checked = settings.showBottomNavBar,
                        onCheckedChange = onToggleShowBar,
                        modifier = Modifier.testTag("bottom_nav_show_bar_switch")
                    )
                }
            }

            MikaGlassSurface(
                shape = RoundedCornerShape(12.dp),
                tintStrength = 0.06f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Bottom Bar Items",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BottomNavMode.entries.forEach { mode ->
                            val selected = settings.bottomNavMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetBottomNavMode(mode) },
                                label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sheet_bottom_nav_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hide Top Library Tabs",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Remove Library tabs from the top bar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        MikaSwitch(
                            checked = settings.hideTopLibraryTabs,
                            onCheckedChange = onSetHideTopLibraryTabs,
                            modifier = Modifier.testTag("sheet_hide_top_library_tabs_switch")
                        )
                    }
                }
            }

            if (settings.bottomNavMode == BottomNavMode.DESTINATIONS) {
                Text(
                    text = if (visibleCount >= dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS) {
                        "Maximum ${dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS} tabs selected. Uncheck one to add another."
                    } else {
                        "Choose up to ${dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS} tabs to show in the bottom bar."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (visibleCount >= dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                LazyColumn(
                    state = destListState,
                    userScrollEnabled = reorderState.draggingKey == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .testTag("bottom_nav_dest_list"),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(reorderState.items, key = { _, dest -> dest.name }) { _, dest ->
                        val isVisible = dest !in settings.hiddenBottomNavItems
                        val canToggle = if (isVisible) visibleCount > 1 else visibleCount < dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS
                        val isDragging = reorderState.isDraggingKey(dest.name)

                        val destIcon = when (dest) {
                            BottomNavDest.HOME -> MikaIcons.HomeLinear
                            BottomNavDest.FOLDERS -> MikaIcons.Folder
                            BottomNavDest.LIBRARY -> MikaIcons.MusicNote
                            BottomNavDest.PLAYLISTS -> MikaIcons.Playlist
                            BottomNavDest.VIDEOS -> MikaIcons.VideoLinear
                            BottomNavDest.YOUTUBE -> MikaIcons.Youtube
                            BottomNavDest.ALBUMS -> MikaIcons.Disc
                            BottomNavDest.ARTISTS -> MikaIcons.User
                            BottomNavDest.GENRES -> MikaIcons.Category
                            BottomNavDest.QUEUES -> MikaIcons.Queue
                            BottomNavDest.FAVOURITES -> MikaIcons.HeartLinear
                            BottomNavDest.HISTORY -> MikaIcons.Clock
                            BottomNavDest.MOST_PLAYED -> MikaIcons.TrendUp
                            BottomNavDest.MOODS -> MikaIcons.Mood
                            BottomNavDest.TAGS -> MikaIcons.TagEdit
                            BottomNavDest.RATING -> MikaIcons.Star
                            BottomNavDest.STATISTICS -> MikaIcons.Chart
                        }

                        MikaGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            tintColor = if (isDragging || isVisible) accent else MaterialTheme.colorScheme.outline,
                            tintStrength = if (isDragging) 0.22f else if (isVisible) 0.08f else 0.03f,
                            frostedAlpha = if (isVisible) 0.96f else 0.72f,
                            modifier = Modifier
                                .then(
                                    if (isDragging) {
                                        Modifier
                                    } else {
                                        Modifier.animateItem(
                                            fadeInSpec = null,
                                            fadeOutSpec = null,
                                            placementSpec = spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioNoBouncy
                                            )
                                        )
                                    }
                                )
                                .zIndex(if (isDragging) 10f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = reorderState.dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        shadowElevation = 12f
                                    }
                                }
                                .onSizeChanged { s ->
                                    if (s.height > 0) {
                                        reorderState.itemHeights[dest.name] = s.height
                                        reorderState.fallbackItemHeightPx = s.height.toFloat()
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isVisible,
                                    onCheckedChange = { onToggleDestHidden(dest) },
                                    enabled = canToggle,
                                    colors = CheckboxDefaults.colors(checkedColor = accent),
                                    modifier = Modifier.testTag("customizer_bnav_toggle_${dest.name.lowercase()}")
                                )
                                Box(
                                    modifier = Modifier.padding(end = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = destIcon,
                                        contentDescription = null,
                                        tint = if (isVisible) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(mikaScaledIcon(20.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (dest) {
                                            BottomNavDest.HOME -> "Global Audio & Video hub"
                                            BottomNavDest.FOLDERS -> "Device folders & hierarchy"
                                            BottomNavDest.LIBRARY -> "All tracks in your library"
                                            BottomNavDest.PLAYLISTS -> "Your playlists & smart lists"
                                            BottomNavDest.VIDEOS -> "Offline video player hub"
                                            BottomNavDest.YOUTUBE -> "YouTube videos, channels & playlists"
                                            BottomNavDest.ALBUMS -> "Browse music by album"
                                            BottomNavDest.ARTISTS -> "Browse music by artist"
                                            BottomNavDest.GENRES -> "Browse music by genre"
                                            BottomNavDest.QUEUES -> "Open the current playback queue"
                                            BottomNavDest.FAVOURITES -> "Your liked tracks"
                                            BottomNavDest.HISTORY -> "Recently played listening log"
                                            BottomNavDest.MOST_PLAYED -> "Your top repeat tracks"
                                            BottomNavDest.MOODS -> "Browse tracks by mood"
                                            BottomNavDest.TAGS -> "Browse tracks by metadata tags"
                                            BottomNavDest.RATING -> "Browse tracks by star rating"
                                            BottomNavDest.STATISTICS -> "Listening stats & insights"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                MikaReorderHandle(
                                    state = reorderState,
                                    itemKey = dest.name,
                                    contentDescription = "Drag to reorder ${dest.label}",
                                    accent = accent,
                                    modifier = Modifier.testTag("customizer_bnav_drag_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
