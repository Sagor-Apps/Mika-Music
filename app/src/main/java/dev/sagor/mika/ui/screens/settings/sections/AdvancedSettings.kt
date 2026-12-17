package dev.sagor.mika.ui.screens.settings.sections

import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsHighlightableRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.components.ConfirmClearAction
import dev.sagor.mika.ui.screens.settings.components.DiagnosticsLogDialog
import dev.sagor.mika.util.MikaLogManager

internal fun LazyListScope.settingsAdvancedCategoryItems(
    settings: AppSettings,
    activeHighlightKey: String?,
    onRequestClearAction: (ConfirmClearAction) -> Unit
) {
    item {
        SettingsSectionCard(
            title = "Reset Options",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "reset_appearance") {
                SettingsActionRow(
                    icon = MikaIcons.Brush,
                    title = "Reset Layout & Appearance Only",
                    subtitle = "Restore theme, fonts, corner radius, Home layout & player styles",
                    modifier = Modifier.testTag("advanced_reset_appearance_row"),
                    onClick = { onRequestClearAction(ConfirmClearAction.RESET_APPEARANCE) }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "reset_data") {
                SettingsActionRow(
                    icon = MikaIcons.Refresh,
                    title = "Reset All Settings",
                    subtitle = "Restore every preference to defaults while keeping playlists and stats",
                    modifier = Modifier.testTag("advanced_reset_all_row"),
                    onClick = { onRequestClearAction(ConfirmClearAction.RESET_SETTINGS) }
                )
            }
        }
    }

    item {
        val context = LocalContext.current
        var showDiagnosticsDialog by remember { mutableStateOf(false) }
        val breadcrumbCount = MikaLogManager.recentCount()
        val hasCrashTrace = remember(context) { MikaLogManager.readLastCrashTrace(context) != null }

        if (showDiagnosticsDialog) {
            DiagnosticsLogDialog(
                context = context,
                settings = settings,
                onDismiss = { showDiagnosticsDialog = false }
            )
        }

        SettingsSectionCard(
            title = "Diagnostics & Experiments",
            highlighted = false
        ) {
            val diagSubtitle = buildString {
                append("$breadcrumbCount session breadcrumbs")
                if (hasCrashTrace) append(" · crash trace recorded")
            }
            SettingsHighlightableRow(highlighted = activeHighlightKey == "diagnostics_logs") {
                SettingsActionRow(
                    icon = MikaIcons.Advanced,
                    title = "Diagnostics & Logs",
                    subtitle = diagSubtitle,
                    modifier = Modifier.testTag("advanced_diagnostics_row"),
                    trailing = {
                        Icon(
                            imageVector = MikaIcons.ArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = { showDiagnosticsDialog = true }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SettingsHighlightableRow(highlighted = activeHighlightKey == "export_diagnostic_report") {
                SettingsActionRow(
                    icon = MikaIcons.Share,
                    title = "Export Diagnostic Report",
                    subtitle = "Share runtime breadcrumbs and system telemetry",
                    modifier = Modifier.testTag("advanced_share_logs_row"),
                    onClick = {
                        MikaLogManager.shareLogs(context, null, settings).onFailure {
                            Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    item {
        SettingsSectionCard(
            title = "Danger Zone",
            highlighted = false
        ) {
            SettingsHighlightableRow(highlighted = activeHighlightKey == "clear_all_app_data") {
                SettingsActionRow(
                    icon = MikaIcons.Trash,
                    title = "Clear All App Data",
                    subtitle = "Wipe playlists, favorites, history, overrides, and settings (keeps files on storage)",
                    modifier = Modifier.testTag("advanced_clear_data_row"),
                    onClick = { onRequestClearAction(ConfirmClearAction.CLEAR_ALL_DATA) }
                )
            }
        }
    }
}
