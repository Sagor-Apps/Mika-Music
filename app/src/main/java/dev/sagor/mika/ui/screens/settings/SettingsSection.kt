package dev.sagor.mika.ui.screens.settings

import androidx.compose.ui.graphics.vector.ImageVector
import dev.sagor.mika.ui.screens.SettingsCategory

internal enum class SettingsHubGroup {
    MAIN,
    SYSTEM
}

internal data class SettingsHubEntry(
    val id: String,
    val group: SettingsHubGroup,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val category: SettingsCategory? = null,
    val actionKey: String? = null,
    val testTag: String
)
