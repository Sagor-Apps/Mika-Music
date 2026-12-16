package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.LibraryFabAction
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.ui.components.MikaDropdownMenu
import dev.sagor.mika.ui.components.MikaDropdownMenuItem
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsCollapsibleGroupCard
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.mikaScaledIcon

internal fun LazyListScope.settingsNavigationCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    onSetShowBottomNavBar: (Boolean) -> Unit,
    onSetBottomNavMode: (BottomNavMode) -> Unit,
    onSetBottomNavStyle: (BottomNavStyle) -> Unit,
    onToggleBottomNavDestHidden: (BottomNavDest) -> Unit,
    onMoveBottomNavDest: (BottomNavDest, Int) -> Unit,
    onSetHideTopLibraryTabs: (Boolean) -> Unit,
    onToggleTabEnabled: (MainTab) -> Unit,
    onMoveTab: (MainTab, Int) -> Unit,
    onSetDefaultTab: (MainTab) -> Unit,
    onSetTabActions: (TabTapAction?, TabLongPressAction?) -> Unit,
    onSetLibraryFabAction: (LibraryFabAction) -> Unit = {},
    onTogglePipContentMode: (PipContentMode) -> Unit = {}
) {
    item {
        SettingsSectionCard(
            title = "Navigation & Controls",
            highlighted = activeHighlightKey == "bottom_nav" ||
                activeHighlightKey == "pip_modes" ||
                activeHighlightKey == "floating_action_button"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Enable Bottom Navigation Bar",
                subtitle = "Items are inside the drawer bothways",
                checked = settings.showBottomNavBar,
                onCheckedChange = onSetShowBottomNavBar,
                modifier = Modifier.testTag("bottom_nav_bar_switch")
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            var pipExpanded by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { pipExpanded = !pipExpanded }
                        .padding(horizontal = 2.dp, vertical = 8.dp)
                        .testTag("pip_modes_dropdown"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.PictureInPicture,
                        contentDescription = null,
                        tint = if (settings.enabledPipModes.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(mikaScaledIcon(21.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Enable Picture-in-Picture",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (settings.enabledPipModes.isNotEmpty()) {
                            Text(
                                text = settings.enabledPipModes.joinToString(", ") { it.label },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "${settings.enabledPipModes.size}/${PipContentMode.entries.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (settings.enabledPipModes.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                MikaDropdownMenu(
                    expanded = pipExpanded,
                    onDismissRequest = { pipExpanded = false },
                    offset = DpOffset(0.dp, 4.dp),
                    minWidth = 176.dp,
                    maxWidth = 260.dp,
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.testTag("pip_modes_popup")
                ) {
                    PipContentMode.entries.forEach { mode ->
                        val isEnabled = mode in settings.enabledPipModes
                        val modeIcon = when (mode) {
                            PipContentMode.VIDEO -> MikaIcons.VideoLinear
                            PipContentMode.LYRICS -> MikaIcons.Lyrics
                            PipContentMode.ARTWORK -> MikaIcons.ArtworkImage
                        }
                        MikaDropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = modeIcon,
                                    contentDescription = null,
                                    tint = if (isEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(19.dp))
                                )
                            },
                            text = { Text(mode.label, maxLines = 1) },
                            trailingIcon = if (isEnabled) {
                                {
                                    Icon(
                                        imageVector = MikaIcons.Check,
                                        contentDescription = "Enabled",
                                        tint = accent,
                                        modifier = Modifier.size(mikaScaledIcon(17.dp))
                                    )
                                }
                            } else null,
                            selected = isEnabled,
                            onClick = { onTogglePipContentMode(mode) },
                            modifier = Modifier.testTag("pip_mode_option_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsDropdownRow(
                title = "Floating Action Button",
                leadingIcon = MikaIcons.AddCircle,
                selectedValue = settings.libraryFabAction,
                options = LibraryFabAction.entries.map { action ->
                    val icon = when (action) {
                        LibraryFabAction.NONE -> MikaIcons.Remove
                        LibraryFabAction.PLAY -> MikaIcons.PlayLinear
                        LibraryFabAction.SHUFFLE -> MikaIcons.Shuffle
                        LibraryFabAction.PLAY_NEXT -> MikaIcons.PlayNext
                        LibraryFabAction.PLAY_LAST -> MikaIcons.PlayLast
                        LibraryFabAction.SEARCH -> MikaIcons.Search
                    }
                    SettingsDropdownOption(
                        value = action,
                        label = action.label,
                        icon = icon,
                        testTag = "library_fab_option_${action.name.lowercase()}"
                    )
                },
                onSelect = onSetLibraryFabAction,
                rowTestTag = "library_fab_action_dropdown",
                popupTestTag = "library_fab_action_popup"
            )

            AnimatedVisibility(visible = settings.showBottomNavBar) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Text("Bottom Bar Items", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BottomNavMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.bottomNavMode == mode,
                                onClick = { onSetBottomNavMode(mode) },
                                label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("bottom_nav_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = if (settings.bottomNavMode == BottomNavMode.LIBRARY_TABS) {
                            "Shows your visible Library tabs directly in the bottom navigation bar."
                        } else {
                            "Shows app sections (Home, Folders, Library & Videos) in the bottom navigation bar."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    val styleDesc = when (settings.bottomNavStyle) {
                        BottomNavStyle.CAPSULE_DOCK -> "Docked frosted pill bar anchored above the navigation bar."
                        BottomNavStyle.FLOATING_PILL -> "Compact floating glass capsule hovering over content."
                        BottomNavStyle.CLASSIC_BAR -> "Full-width classic Material navigation bar."
                        BottomNavStyle.MINIMAL_LINE -> "Sleek borderless icon dock with crisp active indicators."
                    }
                    SettingsDropdownRow(
                        title = "Navigation Bar Style",
                        subtitle = styleDesc,
                        selectedValue = settings.bottomNavStyle,
                        options = BottomNavStyle.entries.map { style ->
                            SettingsDropdownOption(
                                value = style,
                                label = style.label,
                                testTag = "bottom_nav_style_${style.name.lowercase()}"
                            )
                        },
                        onSelect = onSetBottomNavStyle,
                        rowTestTag = "bottom_nav_style_dropdown",
                        popupTestTag = "bottom_nav_style_popup"
                    )

                    if (settings.bottomNavMode == BottomNavMode.DESTINATIONS) {
                        val orderedBottomDests = remember(settings.bottomNavOrder) {
                            (settings.bottomNavOrder + BottomNavDest.entries).distinct()
                        }
                        val visibleBottomCount = orderedBottomDests.count { it !in settings.hiddenBottomNavItems }
                        SettingsCollapsibleGroupCard(
                            title = "Bottom Destinations",
                            subtitle = "Show, hide, or reorder items in the bottom bar",
                            badgeText = "$visibleBottomCount / ${orderedBottomDests.size}",
                            groupKey = "bottom_destinations",
                            pendingExpandGroupKey = pendingExpandGroupKey,
                            onConsumedExpandKey = onConsumedExpandKey,
                            defaultExpanded = false,
                            testTag = "bottom_destinations_collapsible_header"
                        ) {
                            orderedBottomDests.forEachIndexed { idx, dest ->
                                val isVisible = dest !in settings.hiddenBottomNavItems
                                val isLastVisible = isVisible && visibleBottomCount <= 1
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                        alpha = if (isVisible) 0.55f else 0.25f
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setting_bottom_dest_${dest.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isLastVisible) { onToggleBottomNavDestHidden(dest) }
                                            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isVisible,
                                            enabled = !isLastVisible,
                                            onCheckedChange = { if (!isLastVisible) onToggleBottomNavDestHidden(dest) }
                                        )
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onMoveBottomNavDest(dest, -1) },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.ArrowUp,
                                                contentDescription = "Move ${dest.label} up",
                                                tint = if (idx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveBottomNavDest(dest, 1) },
                                            enabled = idx < orderedBottomDests.lastIndex,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.ArrowDown,
                                                contentDescription = "Move ${dest.label} down",
                                                tint = if (idx < orderedBottomDests.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                modifier = Modifier.size(18.dp)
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

    item {
        val orderedTabs = remember(settings.enabledTabs) {
            (settings.enabledTabs + MainTab.entries).distinct()
        }
        SettingsSectionCard(
            title = "Visible Tabs & Order",
            highlighted = activeHighlightKey == "visible_tabs"
        ) {
            SettingsSwitchRowWithSubtitle(
                title = "Hide Top Library Tabs",
                subtitle = "Hide Library tabs from the top navigation bar",
                checked = settings.hideTopLibraryTabs,
                onCheckedChange = onSetHideTopLibraryTabs,
                modifier = Modifier.testTag("hide_top_library_tabs_switch")
            )

            SettingsCollapsibleGroupCard(
                title = "Visible Library Tabs",
                subtitle = "Show, hide, or reorder Library tabs",
                badgeText = "${settings.enabledTabs.size} / ${MainTab.entries.size}",
                groupKey = "visible_tabs_list",
                pendingExpandGroupKey = pendingExpandGroupKey,
                onConsumedExpandKey = onConsumedExpandKey,
                defaultExpanded = false,
                testTag = "visible_tabs_collapsible_header"
            ) {
                orderedTabs.forEach { tab ->
                    val isEnabled = tab in settings.enabledTabs
                    val isDefault = settings.defaultTab == tab
                    val isLastRemaining = isEnabled && settings.enabledTabs.size <= 1
                    val enabledIdx = settings.enabledTabs.indexOf(tab)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isEnabled) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isDefault && isEnabled) accent.copy(alpha = 0.55f) else Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_visible_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLastRemaining) { onToggleTabEnabled(tab) }
                                .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isEnabled,
                                enabled = !isLastRemaining,
                                onCheckedChange = { if (!isLastRemaining) onToggleTabEnabled(tab) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isDefault && isEnabled) {
                                    Text(
                                        text = "Default startup tab",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (isEnabled) {
                                IconButton(
                                    onClick = { onMoveTab(tab, -1) },
                                    enabled = enabledIdx > 0,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("move_tab_up_${tab.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.ArrowUp,
                                        contentDescription = "Move ${tab.label} up",
                                        tint = if (enabledIdx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveTab(tab, 1) },
                                    enabled = enabledIdx in 0 until settings.enabledTabs.lastIndex,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("move_tab_down_${tab.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.ArrowDown,
                                        contentDescription = "Move ${tab.label} down",
                                        tint = if (enabledIdx in 0 until settings.enabledTabs.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            SettingsDropdownRow(
                title = "Default Startup Tab",
                selectedValue = settings.defaultTab,
                options = settings.enabledTabs.map { tab ->
                    SettingsDropdownOption(
                        value = tab,
                        label = tab.label,
                        testTag = "setting_default_tab_${tab.name.lowercase()}"
                    )
                },
                onSelect = onSetDefaultTab,
                rowTestTag = "setting_default_tab_dropdown",
                popupTestTag = "setting_default_tab_popup"
            )
        }
    }

    item {
        SettingsSectionCard(
            title = "Tab Interaction Actions",
            highlighted = activeHighlightKey == "tab_actions"
        ) {
            SettingsDropdownRow(
                title = "Tab Tap Action",
                selectedValue = settings.tabTapAction,
                options = TabTapAction.entries.map { action ->
                    SettingsDropdownOption(
                        value = action,
                        label = action.label,
                        testTag = "tab_tap_action_${action.name.lowercase()}"
                    )
                },
                onSelect = { onSetTabActions(it, null) },
                rowTestTag = "tab_tap_action_dropdown",
                popupTestTag = "tab_tap_action_popup"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsDropdownRow(
                title = "Tab Long-Press Action",
                selectedValue = settings.tabLongPressAction,
                options = TabLongPressAction.entries.map { action ->
                    SettingsDropdownOption(
                        value = action,
                        label = action.label,
                        testTag = "tab_long_press_action_${action.name.lowercase()}"
                    )
                },
                onSelect = { onSetTabActions(null, it) },
                rowTestTag = "tab_long_press_action_dropdown",
                popupTestTag = "tab_long_press_action_popup"
            )
        }
    }
}
