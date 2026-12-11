package dev.sagor.mika.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters

private data class CacheCategoryDisplayItem(
    val title: String,
    val subtitle: String,
    val bytes: Long,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String
)

private fun formatCacheSize(bytes: Long): String =
    if (bytes <= 0L) "0 B" else Formatters.formatFileSize(bytes)

@Composable
fun CacheViewerScreen(
    cacheSizeBytes: Long,
    cacheBreakdown: CacheBreakdown,
    onBack: () -> Unit,
    onRefreshCacheBreakdown: () -> Unit,
    onClearAllAppCaches: () -> Unit
) {
    LaunchedEffect(Unit) {
        onRefreshCacheBreakdown()
    }

    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val sumFromBreakdown = cacheBreakdown.artworkBytes +
        cacheBreakdown.videoThumbBytes +
        cacheBreakdown.waveformBytes +
        cacheBreakdown.lyricsBytes +
        cacheBreakdown.metadataBytes +
        cacheBreakdown.coilDiskBytes
    val totalCacheBytes = when {
        sumFromBreakdown > 0L -> sumFromBreakdown
        cacheBreakdown.totalBytes > 0L -> cacheBreakdown.totalBytes
        else -> cacheSizeBytes.coerceAtLeast(0L)
    }

    val cacheItems = remember(cacheBreakdown, accent) {
        listOf(
            CacheCategoryDisplayItem(
                title = "Artwork Cache",
                subtitle = "Cached track covers & embedded artwork",
                bytes = cacheBreakdown.artworkBytes,
                icon = MikaIcons.Palette,
                tint = accent,
                testTag = "cache_viewer_item_artwork"
            ),
            CacheCategoryDisplayItem(
                title = "Video Thumbnail Cache",
                subtitle = "Extracted video posters & previews",
                bytes = cacheBreakdown.videoThumbBytes,
                icon = MikaIcons.VideoLinear,
                tint = Color(0xFF06B6D4),
                testTag = "cache_viewer_item_video_thumbs"
            ),
            CacheCategoryDisplayItem(
                title = "Waveform Cache",
                subtitle = "Precomputed audio waveform samples",
                bytes = cacheBreakdown.waveformBytes,
                icon = MikaIcons.Waveform,
                tint = Color(0xFF8B5CF6),
                testTag = "cache_viewer_item_waveforms"
            ),
            CacheCategoryDisplayItem(
                title = "Lyrics Cache",
                subtitle = "Synced LRC & cached lyric files",
                bytes = cacheBreakdown.lyricsBytes,
                icon = MikaIcons.Lyrics,
                tint = Color(0xFF10B981),
                testTag = "cache_viewer_item_lyrics"
            ),
            CacheCategoryDisplayItem(
                title = "Metadata Cache",
                subtitle = "Indexed tag & track info cache",
                bytes = cacheBreakdown.metadataBytes,
                icon = MikaIcons.InfoCircle,
                tint = Color(0xFFF59E0B),
                testTag = "cache_viewer_item_metadata"
            ),
            CacheCategoryDisplayItem(
                title = "Coil Disk Cache",
                subtitle = "Async image decoding disk cache",
                bytes = cacheBreakdown.coilDiskBytes,
                icon = MikaIcons.Cpu,
                tint = Color(0xFFF43F5E),
                testTag = "cache_viewer_item_coil_disk"
            )
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Text(
                    text = "Clear Cache?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This removes all cached artwork, video thumbnails, waveforms, lyrics, metadata, and Coil disk cache (${formatCacheSize(totalCacheBytes)}). Your songs and videos are never deleted."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearAllAppCaches()
                        onRefreshCacheBreakdown()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_cache_button")
                ) {
                    Text("Clear Cache", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_clear_cache_button")
                ) {
                    Text("Cancel")
                }
            },
            modifier = Modifier.testTag("cache_viewer_confirm_dialog")
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Cache Viewer",
                subtitle = "Persistent app cache breakdown",
                onNavigationClick = onBack,
                navigationTestTag = "cache_viewer_back",
                actions = {
                    MikaTooltipIconButton(
                        description = "Refresh cache sizes",
                        onClick = onRefreshCacheBreakdown,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cache_viewer_screen_refresh")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Refresh cache sizes",
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { showClearConfirmDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("cache_viewer_screen_clear_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Cleaning,
                            contentDescription = null,
                            modifier = Modifier.size(mikaScaledIcon(20.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Clear Cache",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("cache_viewer_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "total_cache_card") {
                MikaGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    tintStrength = 0.12f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.Database,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(mikaScaledIcon(24.dp))
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Total Cache Size",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatCacheSize(totalCacheBytes),
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = accent,
                                        modifier = Modifier.testTag("cache_viewer_screen_total")
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "6 Caches",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (totalCacheBytes > 0L) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f))
                            ) {
                                cacheItems.forEach { item ->
                                    if (item.bytes > 0L) {
                                        val weight = (item.bytes.toFloat() / totalCacheBytes.toFloat())
                                            .coerceAtLeast(0.02f)
                                        Box(
                                            modifier = Modifier
                                                .weight(weight)
                                                .height(10.dp)
                                                .background(item.tint)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(cacheItems, key = { it.testTag }) { item ->
                val share = if (totalCacheBytes > 0L) {
                    (item.bytes.toFloat() / totalCacheBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(item.testTag)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(item.tint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = item.tint,
                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatCacheSize(item.bytes),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = item.tint
                            )
                        }
                        LinearProgressIndicator(
                            progress = { share },
                            color = item.tint,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                        )
                    }
                }
            }
        }
    }
}
