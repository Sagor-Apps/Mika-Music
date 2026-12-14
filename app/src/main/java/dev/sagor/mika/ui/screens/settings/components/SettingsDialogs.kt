package dev.sagor.mika.ui.screens.settings.components

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.util.MikaLogManager

internal enum class ConfirmClearAction {
    ARTWORK_CACHE,
    ALL_APP_CACHE,
    PLAYBACK_HISTORY,
    SEARCH_HISTORY,
    RESET_APPEARANCE,
    RESET_SETTINGS,
    CLEAR_ALL_DATA
}

@Composable
internal fun SettingsConfirmActionDialog(
    action: ConfirmClearAction,
    totalCacheBytes: Long,
    onConfirm: (ConfirmClearAction) -> Unit,
    onDismiss: () -> Unit
) {
    val (dialogTitle, dialogBody, confirmLabel) = when (action) {
        ConfirmClearAction.ARTWORK_CACHE -> Triple(
            "Clear Artwork Cache?",
            "Cached individual track covers will be removed and re-extracted automatically as needed.",
            "Clear"
        )
        ConfirmClearAction.ALL_APP_CACHE -> Triple(
            "Clear All Cache?",
            "Removes cached artwork, video thumbnails, waveforms, lyrics, YouTube cache, metadata, and Coil disk cache (${Formatters.formatFileSize(totalCacheBytes)}). Your songs and videos are never deleted.",
            "Clear Cache"
        )
        ConfirmClearAction.PLAYBACK_HISTORY -> Triple(
            "Clear Playback History?",
            "All recently played timestamps and song play counts will be reset to zero. Your tracks and playlists remain untouched.",
            "Clear"
        )
        ConfirmClearAction.SEARCH_HISTORY -> Triple(
            "Clear Search History?",
            "All saved recent search queries will be permanently deleted.",
            "Clear"
        )
        ConfirmClearAction.RESET_APPEARANCE -> Triple(
            "Reset Layout & Appearance?",
            "Theme colors, gradients, typography, corner radius, Home layout, and player styling will return to defaults. Audio, Video, Navigation, and Library filters stay untouched.",
            "Reset Appearance"
        )
        ConfirmClearAction.RESET_SETTINGS -> Triple(
            "Reset All Settings?",
            "Appearance, player styles, playback options, and tab layouts will be restored to defaults. Your library and playlists stay safe.",
            "Reset"
        )
        ConfirmClearAction.CLEAR_ALL_DATA -> Triple(
            "Clear All App Data?",
            "Playlists, favorites, playback history, custom tags, lyrics overrides, and settings will be wiped. Audio files on storage are NOT deleted.",
            "Clear All"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = { Text(dialogBody) },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(action) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_clear_action_button")
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("settings_confirm_dialog")
    )
}

@Composable
internal fun DiagnosticsLogDialog(
    context: Context,
    settings: AppSettings,
    onDismiss: () -> Unit
) {
    val report = remember(settings) {
        MikaLogManager.buildDiagnosticReport(
            context = context,
            stats = null,
            settings = settings
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Diagnostics & Logs", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = report,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("diagnostics_report_text")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    MikaLogManager.shareLogs(context, null, settings).onFailure {
                        Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.testTag("diagnostics_share_button")
            ) {
                Text("Share", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    val copied = MikaLogManager.copyLogsToClipboard(context, null, settings)
                    Toast.makeText(
                        context,
                        if (copied) "Diagnostics copied to clipboard" else "Copy failed",
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismiss()
                },
                modifier = Modifier.testTag("diagnostics_copy_button")
            ) {
                Text("Copy & Close", fontWeight = FontWeight.Bold)
            }
        },
        modifier = Modifier.testTag("diagnostics_log_dialog")
    )
}
