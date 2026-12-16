package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.viewmodel.YouTubeSettingsViewModel

private enum class ClearTarget(val title: String, val body: String) {
    IMAGES("Clear cached images?", "Deletes cached thumbnails and channel images in youtube/images/."),
    METADATA("Clear metadata cache?", "Deletes saved feeds, video metadata, channel info, and search caches."),
    HISTORY("Clear history?", "Deletes watch history, resume positions, and search history."),
    EVERYTHING("Clear all YouTube data?", "Removes all cached images, metadata, playlists, and history under youtube/.")
}

@Composable
fun YouTubeCacheSettingsScreen(
    viewModel: YouTubeSettingsViewModel,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val breakdown by viewModel.storageBreakdown.collectAsStateWithLifecycle()
    var pendingClear by remember { mutableStateOf<ClearTarget?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageBreakdown()
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    pendingClear?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingClear = null },
            title = { Text(target.title, fontWeight = FontWeight.Bold) },
            text = { Text(target.body) },
            confirmButton = {
                Button(
                    onClick = {
                        when (target) {
                            ClearTarget.IMAGES -> viewModel.clearImagesCache()
                            ClearTarget.METADATA -> viewModel.clearMetadataCache()
                            ClearTarget.HISTORY -> viewModel.clearAllHistory()
                            ClearTarget.EVERYTHING -> viewModel.clearEverything()
                        }
                        pendingClear = null
                    },
                    modifier = Modifier.testTag("yt_cache_confirm_clear")
                ) { Text("Clear", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingClear = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MikaScreenHeader(
                title = "YouTube Cache & Storage",
                onNavigationClick = onBack
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("youtube_cache_settings_screen")
    ) { padding ->
        val miniInset = LocalMikaMiniPlayerBottomInset.current
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 28.dp + miniInset
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item(key = "yt_storage_breakdown") {
                SettingsSectionCard(title = "Storage Breakdown") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total YouTube Storage",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatFileSize(breakdown.totalBytes),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("yt_storage_total_text")
                            )
                            Text(
                                text = if (breakdown.isUsingExternalStorage) "App external folder · youtube/" else "App internal fallback · youtube/",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MikaTooltipIconButton(
                            description = "Refresh storage sizes",
                            onClick = viewModel::refreshStorageBreakdown,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    val limitBytes = settings.maxCacheSize.bytes.coerceAtLeast(1L)
                    val totalRatio = (breakdown.totalBytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
                    val usedPct = (totalRatio * 100f).toInt().coerceIn(0, 100)
                    val denomBytes = maxOf(limitBytes, breakdown.totalBytes).coerceAtLeast(1L).toFloat()
                    val imgWeight = (breakdown.imagesBytes.toFloat() / denomBytes).coerceAtLeast(0f)
                    val metaWeight = (breakdown.metadataBytes.toFloat() / denomBytes).coerceAtLeast(0f)
                    val histWeight = (breakdown.historyBytes.toFloat() / denomBytes).coerceAtLeast(0f)
                    val freeWeight = (1f - imgWeight - metaWeight - histWeight).coerceAtLeast(0f)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (imgWeight > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .weight(imgWeight)
                                        .fillMaxHeight()
                                        .background(Color(0xFF06B6D4))
                                )
                            }
                            if (metaWeight > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .weight(metaWeight)
                                        .fillMaxHeight()
                                        .background(Color(0xFFF59E0B))
                                )
                            }
                            if (histWeight > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .weight(histWeight)
                                        .fillMaxHeight()
                                        .background(Color(0xFF10B981))
                                )
                            }
                            if (freeWeight > 0.004f) {
                                Spacer(modifier = Modifier.weight(freeWeight))
                            }
                        }
                        Text(
                            text = "$usedPct% of ${settings.maxCacheSize.label} quota used",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val limitBytes = settings.maxCacheSize.bytes.coerceAtLeast(1L)
                    val totalRatio = (breakdown.totalBytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
                    val usedPct = (totalRatio * 100f).toInt().coerceIn(0, 100)
                    val denomBytes = maxOf(limitBytes, breakdown.totalBytes).coerceAtLeast(1L).toFloat()
                    val imgWeight = (breakdown.imagesBytes.toFloat() / denomBytes).coerceAtLeast(0f)
                    val metaWeight = (breakdown.metadataBytes.toFloat() / denomBytes).coerceAtLeast(0f)
                    val histWeight = (breakdown.historyBytes.toFloat() / denomBytes).coerceAtLeast(0f)
                    val freeWeight = (1f - imgWeight - metaWeight - histWeight).coerceAtLeast(0f)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (imgWeight > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .weight(imgWeight)
                                        .fillMaxHeight()
                                        .background(Color(0xFF06B6D4))
                                )
                            }
                            if (metaWeight > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .weight(metaWeight)
                                        .fillMaxHeight()
                                        .background(Color(0xFFF59E0B))
                                )
                            }
                            if (histWeight > 0.004f) {
                                Box(
                                    modifier = Modifier
                                        .weight(histWeight)
                                        .fillMaxHeight()
                                        .background(Color(0xFF10B981))
                                )
                            }
                            if (freeWeight > 0.004f) {
                                Spacer(modifier = Modifier.weight(freeWeight))
                            }
                        }
                        Text(
                            text = "$usedPct% of ${settings.maxCacheSize.label} quota used",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    StorageBreakdownRow("Images", Color(0xFF06B6D4), breakdown.imagesBytes, "yt_storage_images")
                    StorageBreakdownRow("Metadata", Color(0xFFF59E0B), breakdown.metadataBytes, "yt_storage_metadata")
                    StorageBreakdownRow("History & Library", Color(0xFF10B981), breakdown.historyBytes, "yt_storage_history")
                }
            }

            item(key = "yt_cache_limits") {
                SettingsSectionCard(title = "Cache Limits & Policy") {
                    SettingsDropdownRow(
                        title = "Max cache size",
                        selectedValue = settings.maxCacheSize,
                        options = CacheLimitOption.entries.map { opt ->
                            SettingsDropdownOption(
                                value = opt,
                                label = opt.label,
                                testTag = "yt_limit_${opt.name.lowercase()}"
                            )
                        },
                        onSelect = viewModel::setMaxCacheSize,
                        rowTestTag = "yt_limit_dropdown",
                        popupTestTag = "yt_limit_popup"
                    )
                    SettingsDropdownRow(
                        title = "Auto-clear unused cache after",
                        selectedValue = settings.autoClearOption,
                        options = AutoClearOption.entries.map { opt ->
                            SettingsDropdownOption(
                                value = opt,
                                label = opt.label,
                                testTag = "yt_autoclear_${opt.name.lowercase()}"
                            )
                        },
                        onSelect = viewModel::setAutoClearOption,
                        rowTestTag = "yt_autoclear_dropdown",
                        popupTestTag = "yt_autoclear_popup"
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "Cache images only on Wi-Fi",
                        subtitle = "Skip downloading uncached thumbnails on metered connections",
                        checked = settings.cacheImagesOnlyOnWifi,
                        onCheckedChange = viewModel::setCacheImagesOnlyOnWifi,
                        modifier = Modifier.testTag("yt_wifi_only_images_switch")
                    )
                }
            }

            item(key = "yt_cache_actions") {
                SettingsSectionCard(title = "Clear Data") {
                    SettingsActionRow(
                        icon = MikaIcons.Cleaning,
                        title = "Clear images",
                        subtitle = Formatters.formatFileSize(breakdown.imagesBytes),
                        onClick = { pendingClear = ClearTarget.IMAGES },
                        modifier = Modifier.testTag("yt_clear_images_btn")
                    )
                    SettingsActionRow(
                        icon = MikaIcons.Cleaning,
                        title = "Clear metadata cache",
                        subtitle = Formatters.formatFileSize(breakdown.metadataBytes),
                        onClick = { pendingClear = ClearTarget.METADATA },
                        modifier = Modifier.testTag("yt_clear_metadata_btn")
                    )
                    SettingsActionRow(
                        icon = MikaIcons.Trash,
                        title = "Clear history",
                        subtitle = Formatters.formatFileSize(breakdown.historyBytes),
                        onClick = { pendingClear = ClearTarget.HISTORY },
                        modifier = Modifier.testTag("yt_clear_history_btn")
                    )
                    SettingsActionRow(
                        icon = MikaIcons.Trash,
                        title = "Clear everything",
                        subtitle = "Delete all cached YouTube files (${Formatters.formatFileSize(breakdown.totalBytes)})",
                        onClick = { pendingClear = ClearTarget.EVERYTHING },
                        modifier = Modifier.testTag("yt_clear_everything_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageBreakdownRow(
    label: String,
    color: Color,
    bytes: Long,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = Formatters.formatFileSize(bytes),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
