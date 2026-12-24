package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.NavBarPosition
import dev.sagor.mika.ui.components.MikaReorderableColumn
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsCollapsibleGroupCard
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.mikaScaledIcon

/**
 * Rebuilt Navigation settings page containing ONLY:
 * 1. Tabs (select visible destinations and reorder them)
 * 2. Navigation Bar Style
 * 3. Position (Top / Bottom)
 */
internal fun LazyListScope.settingsNavigationCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    pendingExpandGroupKey: String?,
    onConsumedExpandKey: () -> Unit,
    onSetBottomNavStyle: (BottomNavStyle) -> Unit,
    onSetNavBarPosition: (NavBarPosition) -> Unit,
    onToggleBottomNavDestHidden: (BottomNavDest) -> Unit,
    onReorderBottomNavDest: (List<BottomNavDest>) -> Unit = {}
) {
    item {
        SettingsSectionCard(
            title = "Navigation",
            highlighted = false
        ) {
            val orderedBottomDests = remember(settings.bottomNavOrder) {
                (settings.bottomNavOrder + BottomNavDest.entries).distinct()
            }
            val visibleBottomCount = orderedBottomDests.count { it !in settings.hiddenBottomNavItems }
            SettingsHighlightableRow(
                highlighted = activeHighlightKey == "bottom_destinations_list" || activeHighlightKey == "bottom_destinations" || activeHighlightKey == "nav_tabs"
            ) {
                SettingsCollapsibleGroupCard(
                    title = "Tabs",
                    subtitle = "Choose which tabs appear and drag to reorder",
                    badgeText = "$visibleBottomCount / ${orderedBottomDests.size}",
                    groupKey = "bottom_destinations",
                    pendingExpandGroupKey = pendingExpandGroupKey,
                    onConsumedExpandKey = onConsumedExpandKey,
                    defaultExpanded = true,
                    testTag = "bottom_destinations_collapsible_header"
                ) {
                    MikaReorderableColumn(
                        items = orderedBottomDests,
                        keySelector = { it.name },
                        accent = accent,
                        spacing = 6.dp,
                        allowLongPressDrag = true,
                        rowShape = RoundedCornerShape(12.dp),
                        onReorder = onReorderBottomNavDest,
                        rowContainerColor = { dest, isDragging ->
                            val isVisible = dest !in settings.hiddenBottomNavItems
                            when {
                                isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                isVisible -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            }
                        },
                        rowModifier = { dest, _ ->
                            Modifier.testTag("setting_bottom_dest_${dest.name.lowercase()}")
                        }
                    ) { dest, _, isDragging, handleModifier ->
                        val isVisible = dest !in settings.hiddenBottomNavItems
                        val isLastVisible = isVisible && visibleBottomCount <= 1
                        val canEnableMore = visibleBottomCount < dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS
                        val canToggle = if (isVisible) !isLastVisible else canEnableMore
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canToggle) { onToggleBottomNavDestHidden(dest) }
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isVisible,
                                enabled = canToggle,
                                onCheckedChange = { if (canToggle) onToggleBottomNavDestHidden(dest) }
                            )
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .then(handleModifier)
                                    .testTag("bottom_dest_drag_${dest.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.DragHandle,
                                    contentDescription = "Drag to reorder ${dest.label}",
                                    tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            val styleDesc = when (settings.bottomNavStyle) {
                BottomNavStyle.CAPSULE_DOCK -> "Docked frosted pill bar anchored cleanly along the edge."
                BottomNavStyle.FLOATING_PILL -> "Compact floating glass capsule hovering over content."
                BottomNavStyle.CLASSIC_BAR -> "Full-width classic Material navigation bar."
                BottomNavStyle.MINIMAL_LINE -> "Sleek borderless icon dock with crisp active indicators."
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "bottom_nav_style") {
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
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            SettingsHighlightableRow(highlighted = activeHighlightKey == "nav_bar_position") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Position",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Choose whether the navigation bar appears at the top or bottom",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NavBarPosition.entries.forEach { position ->
                            FilterChip(
                                selected = settings.navBarPosition == position,
                                onClick = { onSetNavBarPosition(position) },
                                label = {
                                    Text(
                                        text = position.label,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nav_bar_position_${position.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}
