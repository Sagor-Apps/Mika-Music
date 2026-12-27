package dev.sagor.mika.ui.screens.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import dev.sagor.mika.ui.components.MikaSliderSettingDialog
import dev.sagor.mika.ui.components.MikaSliderSettingRow
import dev.sagor.mika.ui.components.SliderPresetOption

@Composable
internal fun SettingsSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    defaultValue: Float = valueRange.start,
    presets: List<SliderPresetOption> = emptyList(),
    formatValue: (Float) -> String = { v ->
        if (valueRange.endInclusive - valueRange.start <= 2.5f) {
            String.format(java.util.Locale.US, "%.2f", v)
        } else {
            v.toInt().toString()
        }
    },
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    MikaSliderSettingRow(
        title = title,
        valueText = valueLabel,
        icon = icon,
        accentColor = accentColor,
        onClick = { showDialog = true },
        modifier = modifier
    )

    if (showDialog) {
        MikaSliderSettingDialog(
            title = title,
            value = value,
            valueRange = valueRange,
            defaultValue = defaultValue,
            formatValue = formatValue,
            presets = presets,
            icon = icon,
            accentColor = accentColor,
            onConfirm = onValueChange,
            onDismiss = { showDialog = false },
            testTagPrefix = "settings_slider_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
        )
    }
}
