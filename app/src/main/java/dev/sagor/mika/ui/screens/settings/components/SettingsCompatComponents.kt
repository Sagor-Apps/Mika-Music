package dev.sagor.mika.ui.screens.settings

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.icons.MikaIcons
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExcludedFoldersSheet(
    availableFolders: List<MediaScanner.DeviceFolderSummary>,
    excludedFolders: Set<String>,
    onToggleFolder: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var searchQuery by remember { mutableStateOf("") }
    val mergedFolders = remember(availableFolders, excludedFolders) {
        val knownPaths = availableFolders.map { it.path }.toSet()
        val extraExcluded = excludedFolders
            .filter { it !in knownPaths }
            .map { path ->
                MediaScanner.DeviceFolderSummary(
                    path = path,
                    name = path.substringAfterLast('/').ifBlank { path },
                    trackCount = 0
                )
            }
        (availableFolders + extraExcluded).sortedWith(
            compareByDescending<MediaScanner.DeviceFolderSummary> { it.path in excludedFolders }
                .thenBy { it.name.lowercase() }
        )
    }
    val filteredFolders = remember(mergedFolders, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) mergedFolders
        else mergedFolders.filter { it.name.lowercase().contains(q) || it.path.lowercase().contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
                .testTag("excluded_folders_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.14f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MikaIcons.FolderExclude,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Excluded Folders",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (excludedFolders.isEmpty()) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    accent.copy(alpha = 0.16f)
                                }
                            ) {
                                Text(
                                    text = "${excludedFolders.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (excludedFolders.isEmpty()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        accent
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Excluded folders are skipped during library scans",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (excludedFolders.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.testTag("excluded_folders_clear_all")
                    ) {
                        Text("Clear All", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (mergedFolders.size > 4 || searchQuery.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Search folders or paths...") },
                    leadingIcon = {
                        Icon(MikaIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            androidx.compose.material3.IconButton(onClick = { searchQuery = "" }) {
                                Icon(MikaIcons.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("excluded_folders_search")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            if (mergedFolders.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.FolderExclude,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "No device folders detected yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Scan your library first to pick folders to exclude.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (filteredFolders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No folders match \"$searchQuery\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredFolders, key = { it.path }) { folder ->
                        val isExcluded = folder.path in excludedFolders
                        Surface(
                            onClick = { onToggleFolder(folder.path) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isExcluded) {
                                accent.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isExcluded) 1.5.dp else 1.dp,
                                color = if (isExcluded) {
                                    accent.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isExcluded) {
                                        accent.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isExcluded) MikaIcons.FolderExclude else MikaIcons.Folder,
                                            contentDescription = null,
                                            tint = if (isExcluded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExcluded) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = folder.path,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (folder.trackCount > 0 || isExcluded) {
                                        Text(
                                            text = buildString {
                                                if (folder.trackCount > 0) append("${folder.trackCount} files")
                                                if (folder.trackCount > 0 && isExcluded) append(" · ")
                                                if (isExcluded) append("Excluded")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isExcluded) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                            fontWeight = if (isExcluded) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = isExcluded,
                                    onCheckedChange = { onToggleFolder(folder.path) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatSizeFilterLabel(kb: Int): String {
    return when {
        kb <= 0 -> "Off"
        kb >= 1024 -> {
            val mb = kb / 1024.0
            if (mb % 1.0 == 0.0) "${mb.toInt()} MB" else String.format(Locale.US, "%.1f MB", mb)
        }
        else -> "$kb KB"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsHighlightableRow(
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            kotlinx.coroutines.delay(140L)
            runCatching { bringIntoViewRequester.bringIntoView() }
        }
    }
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "row_highlight_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "row_highlight_bg"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (highlighted) {
                    Modifier.border(1.75.dp, borderColor, RoundedCornerShape(12.dp))
                } else Modifier
            )
    ) {
        content()
    }
}

@Composable
internal fun HighlightableSectionWrapper(
    highlighted: Boolean,
    content: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "section_highlight_border"
    )
    val glowColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(durationMillis = 260),
        label = "section_highlight_bg"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(glowColor)
            .then(
                if (highlighted) {
                    Modifier.border(2.dp, borderColor, RoundedCornerShape(12.dp))
                } else Modifier
            )
    ) {
        content()
    }
}

@Composable
internal fun SettingsSectionCard(
    title: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        animationSpec = tween(durationMillis = 260),
        label = "card_highlight_border"
    )
    Surface(
        shape = dev.sagor.mika.ui.theme.mikaRoundedShape(),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = borderColor
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = androidx.compose.ui.unit.TextUnit(0.85f, androidx.compose.ui.unit.TextUnitType.Sp)
                ),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        MikaSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun SettingsSwitchRowWithSubtitle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MikaSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
}

@Composable
internal fun SettingsCollapsibleGroupCard(
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    groupKey: String,
    pendingExpandGroupKey: String? = null,
    onConsumedExpandKey: () -> Unit = {},
    defaultExpanded: Boolean = false,
    testTag: String = "collapsible_group_$groupKey",
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(groupKey) { mutableStateOf(defaultExpanded) }
    LaunchedEffect(pendingExpandGroupKey, groupKey) {
        if (pendingExpandGroupKey == groupKey) {
            expanded = true
            onConsumedExpandKey()
        }
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "collapsible_chevron_$groupKey"
    )
    val accent = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag(testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                headerAction?.invoke()
                Icon(
                    imageVector = MikaIcons.ArrowDown,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
internal fun PlaybackValueBadge(
    text: String,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun ExtrasSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        MikaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
internal fun ColorSwatchSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    swatchColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
    }
}

@Composable
internal fun AccentColorPickerCard(
    initialColorInt: Int,
    onApplyColor: (Long) -> Unit
) {
    val initialHsv = remember(initialColorInt) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColorInt, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.08f, 1f)) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.28f, 1f)) }

    val pickedColor = Color.hsv(hue, saturation, brightness)
    val hexString = remember(pickedColor) {
        String.format(Locale.US, "#%06X", pickedColor.toArgb() and 0xFFFFFF)
    }
    var hexInput by remember(hexString) { mutableStateOf(hexString) }
    val quickSwatches = remember {
        listOf(
            Color(0xFF1E88FF),
            Color(0xFF06B6D4),
            Color(0xFF8B5CF6),
            Color(0xFFF43F5E),
            Color(0xFFF59E0B),
            Color(0xFF10B981),
            Color(0xFFEC4899)
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        border = BorderStroke(1.2.dp, pickedColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("accent_color_picker_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pickedColor)
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw
                        val clean = raw.trim().removePrefix("#")
                        if (clean.length == 6) {
                            runCatching { AndroidColor.parseColor("#$clean") }.getOrNull()?.let { parsed ->
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(parsed, hsv)
                                hue = hsv[0]
                                saturation = hsv[1].coerceIn(0.05f, 1f)
                                brightness = hsv[2].coerceIn(0.25f, 1f)
                            }
                        }
                    },
                    label = { Text("Hex Color") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val argb = pickedColor.toArgb().toLong() and 0xFFFFFFFFL
                        onApplyColor(argb)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = pickedColor,
                        contentColor = if (pickedColor.luminance() > 0.45f) Color.Black else Color.White
                    ),
                    modifier = Modifier.testTag("apply_custom_color_button")
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            saturation = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                            brightness = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0.25f, 1f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            saturation = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                            brightness = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0.25f, 1f)
                        }
                    }
            ) {
                val pureHue = Color.hsv(hue, 1f, 1f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, pureHue)),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                val cx = saturation * size.width
                val cy = (1f - brightness) * size.height
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                drawCircle(color = pickedColor, radius = 6.dp.toPx(), center = Offset(cx, cy))
            }

            HueSpectrumBar(hue = hue, onHueChange = { hue = it })

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickSwatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            .clickable {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(swatch.toArgb(), hsv)
                                hue = hsv[0]
                                saturation = hsv[1].coerceIn(0.08f, 1f)
                                brightness = hsv[2].coerceIn(0.28f, 1f)
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun HueSpectrumBar(
    hue: Float,
    onHueChange: (Float) -> Unit
) {
    val latestOnHueChange by rememberUpdatedState(onHueChange)
    val density = LocalDensity.current
    val rainbowColors = remember {
        listOf(
            Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
            Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val totalW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val padPx = with(density) { 10.dp.toPx() }
        val usableW = (totalW - padPx * 2f).coerceAtLeast(1f)
        fun hueFromX(x: Float): Float = (((x - padPx) / usableW).coerceIn(0f, 1f) * 360f)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset -> latestOnHueChange(hueFromX(offset.x)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { start -> latestOnHueChange(hueFromX(start.x)) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            latestOnHueChange(hueFromX(change.position.x))
                        }
                    )
                }
        ) {
            val barH = 14.dp.toPx()
            val top = (size.height - barH) / 2f
            val left = padPx
            val width = (size.width - padPx * 2f).coerceAtLeast(1f)
            drawRoundRect(
                brush = Brush.horizontalGradient(colors = rainbowColors, startX = left, endX = left + width),
                topLeft = Offset(left, top),
                size = Size(width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f)
            )
            val thumbX = left + width * (hue / 360f).coerceIn(0f, 1f)
            val center = Offset(thumbX, size.height / 2f)
            drawCircle(color = Color.White, radius = 11.dp.toPx(), center = center)
            drawCircle(color = Color.hsv(hue.coerceIn(0f, 360f), 0.9f, 1f), radius = 7.5.dp.toPx(), center = center)
        }
    }
}

@Composable
internal fun SimpleHueColorPickerDialog(
    title: String,
    initialArgb: Long,
    onSelectArgb: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val initialColor = if (initialArgb != 0L) Color(initialArgb.toInt()) else MaterialTheme.colorScheme.primary
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.05f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.25f, 1f)) }
    val previewColor = Color.hsv(hue, sat, value)
    val hexString = remember(previewColor) {
        String.format(Locale.US, "#%06X", previewColor.toArgb() and 0xFFFFFF)
    }
    var hexInput by remember(hexString) { mutableStateOf(hexString) }
    val quickPresets = remember {
        listOf(
            Color(0xFF1E88FF), Color(0xFF00BCD4), Color(0xFF6366F1),
            Color(0xFF8B5CF6), Color(0xFFF43F5E), Color(0xFFF59E0B), Color(0xFF10B981)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(previewColor)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            hexInput = raw
                            val clean = raw.trim().removePrefix("#")
                            if (clean.length == 6) {
                                runCatching { AndroidColor.parseColor("#$clean") }.getOrNull()?.let { parsed ->
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(parsed, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1].coerceIn(0.05f, 1f)
                                    value = hsv[2].coerceIn(0.25f, 1f)
                                }
                            }
                        },
                        label = { Text("Hex Color") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                HueSpectrumBar(hue = hue, onHueChange = { hue = it })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickPresets.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .clickable {
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(swatch.toArgb(), hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    value = hsv[2]
                                }
                        )
                    }
                }
                val contrastText = if (previewColor.luminance() > 0.35f) "Dark text contrast OK" else "Light text contrast OK"
                Text(
                    text = contrastText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSelectArgb(previewColor.toArgb().toLong() and 0xFFFFFFFFL)
                onDismiss()
            }) { Text("Apply", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
