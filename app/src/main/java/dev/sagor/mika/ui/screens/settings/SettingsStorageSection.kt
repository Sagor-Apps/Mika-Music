package dev.sagor.mika.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters

internal fun LazyListScope.settingsStorageCategoryItems(
    cacheSizeBytes: Long,
    cacheBreakdown: CacheBreakdown,
    accent: Color,
    activeHighlightKey: String?,
    onRefreshCacheBreakdown: () -> Unit,
    onRequestClearAction: (ConfirmClearAction) -> Unit,
    onOpenCacheViewer: () -> Unit = {}
) {
    val totalCacheBytes = if (cacheBreakdown.totalBytes > 0L) {
        cacheBreakdown.totalBytes
    } else {
        cacheSizeBytes
    }
    item {
        val breakdownEntries = listOf(
            Triple("Artwork Cache", MikaIcons.Palette, cacheBreakdown.artworkBytes) to
                (accent to "cache_row_artwork"),
            Triple("Video Thumbnail Cache", MikaIcons.VideoLinear, cacheBreakdown.videoThumbBytes) to
                (Color(0xFF06B6D4) to "cache_row_video_thumbs"),
            Triple("Waveform Cache", MikaIcons.Waveform, cacheBreakdown.waveformBytes) to
                (Color(0xFF8B5CF6) to "cache_row_waveforms"),
            Triple("Lyrics Cache", MikaIcons.Lyrics, cacheBreakdown.lyricsBytes) to
                (Color(0xFF10B981) to "cache_row_lyrics"),
            Triple("Metadata Cache", MikaIcons.InfoCircle, cacheBreakdown.metadataBytes) to
                (Color(0xFFF59E0B) to "cache_row_metadata"),
            Triple("Coil Disk Cache", MikaIcons.Cpu, cacheBreakdown.coilDiskBytes) to
                (Color(0xFFF43F5E) to "cache_row_coil_disk")
        )
        SettingsSectionCard(
            title = "Cache Viewer",
            highlighted = activeHighlightKey == "cache_viewer",
            modifier = Modifier.testTag("cache_viewer_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Total Cache Size",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatFileSize(totalCacheBytes),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.testTag("cache_viewer_total")
                    )
                }
                MikaTooltipIconButton(
                    description = "Refresh cache sizes",
                    onClick = onRefreshCacheBreakdown,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cache_viewer_refresh")
                ) {
                    Icon(
                        imageVector = MikaIcons.Refresh,
                        contentDescription = "Refresh cache sizes",
                        tint = accent,
                        modifier = Modifier.size(mikaScaledIcon(20.dp))
                    )
                }
            }

            if (totalCacheBytes > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    breakdownEntries.forEach { (item, meta) ->
                        val bytes = item.third
                        if (bytes > 0L) {
                            val weight = (bytes.toFloat() / totalCacheBytes.toFloat())
                                .coerceAtLeast(0.02f)
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .height(8.dp)
                                    .background(meta.first)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            breakdownEntries.forEach { (item, meta) ->
                val (label, icon, bytes) = item
                val (dotColor, rowTag) = meta
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag(rowTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatFileSize(bytes),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { onRequestClearAction(ConfirmClearAction.ALL_APP_CACHE) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("cache_viewer_clear_button")
            ) {
                Icon(
                    imageVector = MikaIcons.Cleaning,
                    contentDescription = null,
                    modifier = Modifier.size(mikaScaledIcon(18.dp))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Clear Cache",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
    item {
        SettingsSectionCard(
            title = "Cache & History",
            highlighted = activeHighlightKey == "cache_history"
        ) {
            SettingsActionRow(
                icon = MikaIcons.Database,
                title = "Open Cache Viewer",
                subtitle = "Inspect detailed size breakdown across all 6 caches",
                modifier = Modifier.testTag("open_cache_viewer_button"),
                trailing = {
                    Icon(
                        imageVector = MikaIcons.ArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = onOpenCacheViewer
            )
            SettingsActionRow(
                icon = MikaIcons.Cleaning,
                title = "Clear All App Cache",
                subtitle = "Free ${Formatters.formatFileSize(totalCacheBytes)} across artwork, video & waveform caches",
                onClick = { onRequestClearAction(ConfirmClearAction.ALL_APP_CACHE) }
            )
            SettingsActionRow(
                icon = MikaIcons.Cleaning,
                title = "Clear Artwork Cache",
                subtitle = "Remove cached track covers only",
                onClick = { onRequestClearAction(ConfirmClearAction.ARTWORK_CACHE) }
            )
            SettingsActionRow(
                icon = MikaIcons.Trash,
                title = "Clear Playback History",
                subtitle = "Reset recently played and play counts",
                onClick = { onRequestClearAction(ConfirmClearAction.PLAYBACK_HISTORY) }
            )
            SettingsActionRow(
                icon = MikaIcons.Trash,
                title = "Clear Search History",
                subtitle = "Remove saved recent search queries",
                onClick = { onRequestClearAction(ConfirmClearAction.SEARCH_HISTORY) }
            )
        }
    }
    item {
        SettingsSectionCard(
            title = "Reset & Data Management",
            highlighted = activeHighlightKey == "reset_data"
        ) {
            SettingsActionRow(
                icon = MikaIcons.Refresh,
                title = "Reset All Settings",
                subtitle = "Restore theme, player styles, and preferences to defaults",
                onClick = { onRequestClearAction(ConfirmClearAction.RESET_SETTINGS) }
            )
            SettingsActionRow(
                icon = MikaIcons.Trash,
                title = "Clear All App Data",
                subtitle = "Wipe playlists, favorites, history, overrides, and settings",
                onClick = { onRequestClearAction(ConfirmClearAction.CLEAR_ALL_DATA) }
            )
        }
    }
}
