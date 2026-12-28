package dev.sagor.mika.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import dev.sagor.mika.data.backup.LocalBackupFileInfo
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.ui.components.AllFilesAccessRationaleDialog
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.viewmodel.PendingBackupPreview
import dev.sagor.mika.util.AppStorageManager
import dev.sagor.mika.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val autoBackupIntervals = listOf(
    0 to "Off",
    1 to "Daily",
    3 to "3 Days",
    7 to "7 Days",
    14 to "14 Days",
    30 to "30 Days"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    settings: AppSettings,
    stats: LibraryStats,
    localBackups: List<LocalBackupFileInfo>,
    pendingBackupPreview: PendingBackupPreview?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCreateLocalBackup: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onInspectLocalBackup: (LocalBackupFileInfo) -> Unit,
    onDeleteLocalBackup: (LocalBackupFileInfo) -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissRestore: () -> Unit,
    onSetAutoBackupIntervalDays: (Int) -> Unit,
    onPickDefaultBackupLocation: () -> Unit = {},
    onResetDefaultBackupLocation: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    var pendingDeleteSnapshot by remember { mutableStateOf<LocalBackupFileInfo?>(null) }

    pendingBackupPreview?.let { preview ->
        val p = preview.payload
        AlertDialog(
            onDismissRequest = onDismissRestore,
            title = { Text("Restore Backup?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Source: ${preview.sourceLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Created: ${formatBackupDate(p.createdAtMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    val playlistUnit = if (p.playlists.size == 1) "playlist" else "playlists"
                    val stateUnit = if (p.songUserStates.size == 1) "track record" else "track records"
                    val historyUnit = if (p.playHistory.size == 1) "listening history item" else "listening history items"
                    Text(
                        text = "• ${p.playlists.size} $playlistUnit\n" +
                            "• ${p.songUserStates.size} $stateUnit (${p.songUserStates.count { it.isFavorite }} favorites)\n" +
                            "• ${p.playHistory.size} $historyUnit\n" +
                            "• Settings & Equalizer profile",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmRestore,
                    modifier = Modifier.testTag("confirm_backup_restore_button")
                ) {
                    Text("Restore Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRestore) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteSnapshot?.let { snap ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSnapshot = null },
            title = { Text("Delete Snapshot?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove local backup snapshot \"${snap.name}\"? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSnapshot = null
                        onDeleteLocalBackup(snap)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSnapshot = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Backup & Restore",
                onNavigationClick = onBack
            )
        }
    ) { padding ->
        val miniInset = LocalMikaMiniPlayerBottomInset.current
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("backup_screen"),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 28.dp + miniInset),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isBusy) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            // SS3 Backup & Restore Grouped Card
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.testTag("backup_restore_main_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Restore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Backup & Restore",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "↳ Backup your database and settings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val backupContext = LocalContext.current
                        var showStoragePrompt by remember { mutableStateOf(false) }
                        if (showStoragePrompt) {
                            AllFilesAccessRationaleDialog(
                                isRegrant = true,
                                secondaryActionLabel = "Save Inside App",
                                onSecondaryAction = {
                                    showStoragePrompt = false
                                    onCreateLocalBackup()
                                },
                                onOpenSettings = {
                                    showStoragePrompt = false
                                    val activity = backupContext as? Activity
                                    if (activity != null) {
                                        AppStorageManager.requestAllFilesAccess(activity)
                                    } else {
                                        runCatching {
                                            backupContext.startActivity(AppStorageManager.createManageAllFilesIntent(backupContext))
                                        }
                                    }
                                },
                                onDismiss = { showStoragePrompt = false }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy) {
                                    if (AppStorageManager.hasAllFilesAccess()) {
                                        AppStorageManager.ensureDefaultSubfolders()
                                        onCreateLocalBackup()
                                    } else {
                                        showStoragePrompt = true
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("backup_card_create"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.BackupUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Manual Backup",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Save ZIP snapshot to ${settings.backupLocationLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy, onClick = onExportBackup)
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("backup_card_export"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Export Backup Archive",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Choose any custom folder or share .zip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy, onClick = onImportBackup)
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("backup_card_restore"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.BackupDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = "Restore Backup",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy, onClick = onPickDefaultBackupLocation)
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("backup_card_location"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Default Backup Location",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = settings.backupLocationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (settings.backupLocationUri.isNotBlank()) {
                                TextButton(onClick = onResetDefaultBackupLocation) {
                                    Text("Reset", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Scheduled Auto-Backup Section
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val subtitleText = if (settings.autoBackupIntervalDays == 0) {
                            "Off · Automatic snapshots disabled"
                        } else {
                            val dayUnit = if (settings.autoBackupIntervalDays == 1) "day" else "days"
                            "Every ${settings.autoBackupIntervalDays} $dayUnit on launch"
                        }
                        val selectedLabel = autoBackupIntervals.firstOrNull { it.first == settings.autoBackupIntervalDays }?.second
                            ?: "${settings.autoBackupIntervalDays}d"
                        SettingsDropdownRow(
                            title = "Auto Backup",
                            subtitle = subtitleText,
                            selectedValue = settings.autoBackupIntervalDays,
                            options = autoBackupIntervals.map { (days, label) ->
                                SettingsDropdownOption(
                                    value = days,
                                    label = label,
                                    testTag = "autobackup_interval_$days"
                                )
                            },
                            onSelect = onSetAutoBackupIntervalDays,
                            selectedLabelOverride = selectedLabel,
                            rowTestTag = "autobackup_interval_dropdown",
                            popupTestTag = "autobackup_interval_popup",
                            contentPadding = PaddingValues(vertical = 2.dp)
                        )

                        if (settings.lastAutoBackupAtMs > 0L) {
                            Text(
                                text = "Last local snapshot: ${formatBackupDate(settings.lastAutoBackupAtMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Local Rolling Snapshots List
            item {
                Text(
                    text = "Local Snapshots (${localBackups.size}/5)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (localBackups.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(MikaIcons.Clock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
                            Text("No local snapshots yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Tap Create Backup above to store rolling .zip backups inside Mika Backups.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(localBackups, key = { it.name }) { info ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(MikaIcons.BackupDownload, null, tint = accent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatBackupDate(info.createdAtMs),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${info.playlistsCount} playlists · ${info.favoritesCount} favorites · ${Formatters.formatFileSize(info.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            MikaTooltipIconButton(
                                description = "Restore backup",
                                onClick = { onInspectLocalBackup(info) },
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Restore,
                                    contentDescription = "Restore ${info.name}",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            MikaTooltipIconButton(
                                description = "Delete backup",
                                onClick = { pendingDeleteSnapshot = info },
                                enabled = !isBusy,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Trash,
                                    contentDescription = "Delete ${info.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBackupDate(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(millis))
}
