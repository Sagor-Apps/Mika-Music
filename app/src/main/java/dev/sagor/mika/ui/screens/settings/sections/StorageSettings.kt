package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.ui.components.AllFilesAccessRationaleDialog
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.ConfirmClearAction
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.AppStorageManager
import dev.sagor.mika.util.Formatters

private data class StorageCacheCategoryRow(
    val title: String,
    val subtitle: String,
    val bytes: Long,
    val icon: ImageVector,
    val dotColor: Color,
    val rowTestTag: String,
    val clearTestTag: String,
    val onClear: () -> Unit
)

internal fun LazyListScope.settingsStorageCategoryItems(
    cacheSizeBytes: Long,
    cacheBreakdown: CacheBreakdown,
    isCacheLoading: Boolean,
    accent: Color,
    activeHighlightKey: String?,
    onRefreshCacheBreakdown: () -> Unit,
    onClearArtworkCache: () -> Unit,
    onClearVideoThumbCache: () -> Unit,
    onClearWaveformCache: () -> Unit,
    onClearLyricsCache: () -> Unit,
    onClearMetadataCache: () -> Unit,
    onClearCoilDiskCache: () -> Unit,
    onRequestClearAction: (ConfirmClearAction) -> Unit,
    autoPurgeTrash30Days: Boolean = false,
    onSetAutoPurgeTrash30Days: (Boolean) -> Unit = {},
    enableArtworkCache: Boolean = true,
    groupArtworkByAlbum: Boolean = false,
    uniqueArtworkHash: Boolean = true,
    onSetEnableArtworkCache: (Boolean) -> Unit = {},
    onSetGroupArtworkByAlbum: (Boolean) -> Unit = {},
    onSetUniqueArtworkHash: (Boolean) -> Unit = {}
) {
    val totalCacheBytes = maxOf(cacheSizeBytes, cacheBreakdown.totalBytes).coerceAtLeast(0L)

    item(key = "storage_root_folder") {
        StorageRootFolderCard(
            accent = accent,
            highlighted = activeHighlightKey == "storage_root_folder"
        )
    }

    item(key = "artwork_cache") {
        ArtworkCacheSettingsCard(
            enableArtworkCache = enableArtworkCache,
            groupArtworkByAlbum = groupArtworkByAlbum,
            uniqueArtworkHash = uniqueArtworkHash,
            activeHighlightKey = activeHighlightKey,
            onSetEnableArtworkCache = onSetEnableArtworkCache,
            onSetGroupArtworkByAlbum = onSetGroupArtworkByAlbum,
            onSetUniqueArtworkHash = onSetUniqueArtworkHash
        )
    }

    item {
        val mikaColors = LocalMikaColors.current
        val scheme = MaterialTheme.colorScheme
        val breakdownEntries = listOf(
            StorageCacheCategoryRow(
                title = "Artwork Cache",
                subtitle = "Full-size cached track covers & embedded artwork",
                bytes = cacheBreakdown.artworkBytes,
                icon = MikaIcons.Palette,
                dotColor = accent,
                rowTestTag = "cache_row_artwork",
                clearTestTag = "clear_cache_row_artwork",
                onClear = onClearArtworkCache
            ),
            StorageCacheCategoryRow(
                title = "Video Thumbnails",
                subtitle = "Extracted video posters & previews",
                bytes = cacheBreakdown.videoThumbBytes,
                icon = MikaIcons.VideoLinear,
                dotColor = mikaColors.accentSecondary,
                rowTestTag = "cache_row_video_thumbs",
                clearTestTag = "clear_cache_row_video_thumbs",
                onClear = onClearVideoThumbCache
            ),
            StorageCacheCategoryRow(
                title = "Waveform Cache",
                subtitle = "Precomputed audio waveform samples",
                bytes = cacheBreakdown.waveformBytes,
                icon = MikaIcons.Waveform,
                dotColor = scheme.tertiary,
                rowTestTag = "cache_row_waveforms",
                clearTestTag = "clear_cache_row_waveforms",
                onClear = onClearWaveformCache
            ),
            StorageCacheCategoryRow(
                title = "Lyrics Cache",
                subtitle = "Synced LRC & cached lyric files",
                bytes = cacheBreakdown.lyricsBytes,
                icon = MikaIcons.Lyrics,
                dotColor = scheme.secondary,
                rowTestTag = "cache_row_lyrics",
                clearTestTag = "clear_cache_row_lyrics",
                onClear = onClearLyricsCache
            ),
            StorageCacheCategoryRow(
                title = "Metadata Cache",
                subtitle = "Indexed tag & track info cache",
                bytes = cacheBreakdown.metadataBytes,
                icon = MikaIcons.InfoCircle,
                dotColor = scheme.onPrimaryContainer,
                rowTestTag = "cache_row_metadata",
                clearTestTag = "clear_cache_row_metadata",
                onClear = onClearMetadataCache
            ),
            StorageCacheCategoryRow(
                title = "Coil Disk Cache",
                subtitle = "Async image decoding disk cache",
                bytes = cacheBreakdown.coilDiskBytes,
                icon = MikaIcons.Cpu,
                dotColor = scheme.onSecondaryContainer,
                rowTestTag = "cache_row_coil_disk",
                clearTestTag = "clear_cache_row_coil_disk",
                onClear = onClearCoilDiskCache
            )
        )

        SettingsSectionCard(
            title = "Cache Breakdown",
            highlighted = activeHighlightKey == "cache_breakdown" || activeHighlightKey == "cache_viewer",
            modifier = Modifier.testTag("cache_viewer_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Database,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Total App Cache",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                isCacheLoading && totalCacheBytes == 0L -> "Calculating…"
                                totalCacheBytes <= 0L -> "0 B"
                                else -> Formatters.formatFileSize(totalCacheBytes)
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.testTag("cache_viewer_total")
                        )
                    }
                }
                if (isCacheLoading) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("cache_viewer_loading"),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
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
            }

            if (isCacheLoading) {
                LinearProgressIndicator(
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            } else if (totalCacheBytes > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    breakdownEntries.forEach { entry ->
                        if (entry.bytes > 0L) {
                            val weight = (entry.bytes.toFloat() / totalCacheBytes.toFloat())
                                .coerceAtLeast(0.02f)
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .height(8.dp)
                                    .background(entry.dotColor)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                breakdownEntries.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(entry.rowTestTag)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(entry.dotColor)
                            )
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(mikaScaledIcon(18.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (entry.bytes <= 0L) "0 B" else Formatters.formatFileSize(entry.bytes),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = entry.onClear,
                                enabled = !isCacheLoading,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(entry.clearTestTag)
                            ) {
                                Text(
                                    text = "Clear",
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { onRequestClearAction(ConfirmClearAction.ALL_APP_CACHE) },
                enabled = !isCacheLoading,
                shape = RoundedCornerShape(12.dp),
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
                    text = "Clear All Cache",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "History",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "clear_playback_history") {
                SettingsActionRow(
                    icon = MikaIcons.Trash,
                    title = "Clear Playback History",
                    subtitle = "Reset recently played and play counts",
                    modifier = Modifier.testTag("storage_clear_playback_history"),
                    onClick = { onRequestClearAction(ConfirmClearAction.PLAYBACK_HISTORY) }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "clear_search_history") {
                SettingsActionRow(
                    icon = MikaIcons.Trash,
                    title = "Clear Search History",
                    subtitle = "Remove saved recent search queries",
                    modifier = Modifier.testTag("storage_clear_search_history"),
                    onClick = { onRequestClearAction(ConfirmClearAction.SEARCH_HISTORY) }
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Trash Retention",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "trash_retention") {
                SettingsSwitchRowWithSubtitle(
                    title = "Auto-empty Trash after 30 days",
                    subtitle = "Automatically permanently remove trashed items older than 30 days",
                    checked = autoPurgeTrash30Days,
                    onCheckedChange = onSetAutoPurgeTrash30Days,
                    modifier = Modifier.testTag("storage_auto_purge_trash_switch")
                )
            }
        }
    }
}

@Composable
private fun ArtworkCacheSettingsCard(
    enableArtworkCache: Boolean,
    groupArtworkByAlbum: Boolean,
    uniqueArtworkHash: Boolean,
    activeHighlightKey: String?,
    onSetEnableArtworkCache: (Boolean) -> Unit,
    onSetGroupArtworkByAlbum: (Boolean) -> Unit,
    onSetUniqueArtworkHash: (Boolean) -> Unit
) {
    val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artwork_cache_settings_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "storage_enable_artwork_cache") {
                ArtworkCacheToggleRow(
                    icon = MikaIcons.GalleryCache,
                    title = "Enable Artwork Cache",
                    subtitle = "Faster loading and improved performance, but uses more storage",
                    checked = enableArtworkCache,
                    enabled = true,
                    onCheckedChange = onSetEnableArtworkCache,
                    switchTestTag = "enable_artwork_cache_switch"
                )
            }
            IndentedGuideColumn(
                guideColor = guideColor,
                startIndentDp = 12f,
                contentGapDp = 14f,
                modifier = Modifier.alpha(if (enableArtworkCache) 1f else 0.45f)
            ) {
                SettingsHighlightableRow(highlighted = activeHighlightKey == "storage_group_artworks_album") {
                    ArtworkCacheToggleRow(
                        icon = MikaIcons.Hierarchy,
                        title = "Group Artworks by Album",
                        subtitle = "Requires clearing image cache and re indexing",
                        checked = groupArtworkByAlbum,
                        enabled = enableArtworkCache,
                        onCheckedChange = onSetGroupArtworkByAlbum,
                        switchTestTag = "storage_group_artwork_album_switch"
                    )
                }
                SettingsHighlightableRow(highlighted = activeHighlightKey == "storage_unique_artwork_hash") {
                    ArtworkCacheToggleRow(
                        icon = MikaIcons.GalleryCache,
                        title = "Unique Artwork Hash",
                        subtitle = "Might affect performance. Requires clearing image cache and re indexing",
                        checked = uniqueArtworkHash,
                        enabled = enableArtworkCache,
                        onCheckedChange = onSetUniqueArtworkHash,
                        switchTestTag = "unique_artwork_hash_switch"
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtworkCacheToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(22.dp))
        )
        Column(
            modifier = Modifier.weight(1f),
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
        MikaSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}

@Composable
private fun StorageRootFolderCard(
    accent: Color,
    highlighted: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasAccess by remember { mutableStateOf(AppStorageManager.hasAllFilesAccess()) }
    var folderExists by remember { mutableStateOf(hasAccess && AppStorageManager.appRootFolder().isDirectory) }
    var showRationale by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = AppStorageManager.hasAllFilesAccess()
                hasAccess = granted
                if (granted) {
                    AppStorageManager.ensureDefaultSubfolders()
                }
                folderExists = granted && AppStorageManager.appRootFolder().isDirectory
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showRationale) {
        AllFilesAccessRationaleDialog(
            isRegrant = false,
            onOpenSettings = {
                showRationale = false
                val activity = context as? Activity
                if (activity != null) {
                    AppStorageManager.requestAllFilesAccess(activity)
                } else {
                    runCatching {
                        context.startActivity(AppStorageManager.createManageAllFilesIntent(context))
                    }
                }
            },
            onDismiss = { showRationale = false }
        )
    }

    SettingsSectionCard(
        title = "Storage Root Folder",
        highlighted = highlighted,
        modifier = Modifier.testTag("storage_root_folder_card")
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
                    .background(
                        if (hasAccess) accent.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = MikaIcons.Folder,
                    contentDescription = null,
                    tint = if (hasAccess) accent else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = AppStorageManager.APP_ROOT_DISPLAY_PATH,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        hasAccess && folderExists -> "Active · Backups, Artworks, Lyrics & Backgrounds"
                        hasAccess -> "Permission granted · Tap below to create folder"
                        else -> "All Files Access required to create root folder"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = if (hasAccess) {
                    accent.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
            ) {
                Text(
                    text = if (hasAccess) "Granted" else "Off",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (hasAccess) accent else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                if (hasAccess) {
                    AppStorageManager.ensureDefaultSubfolders()
                    folderExists = AppStorageManager.appRootFolder().isDirectory
                } else {
                    showRationale = true
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("storage_root_folder_action_button")
        ) {
            Text(
                text = when {
                    !hasAccess -> "Grant All Files Access"
                    folderExists -> "Verify Root Folder"
                    else -> "Create Root Folder"
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

