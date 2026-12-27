package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlin.math.abs

data class SliderPresetOption(
    val label: String,
    val value: Float
)

/**
 * Reusable popup dialog for slider-based settings.
 * Displays the current value badge, slim slider, optional shortcut presets,
 * Reset button, and Cancel/Done actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MikaSliderSettingDialog(
    title: String,
    subtitle: String? = null,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    defaultValue: Float,
    formatValue: (Float) -> String,
    presets: List<SliderPresetOption> = emptyList(),
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onValueChangeLive: ((Float) -> Unit)? = null,
    onConfirm: (Float) -> Unit,
    onDismiss: () -> Unit,
    testTagPrefix: String = "slider_dialog"
) {
    var draftValue by remember(value) { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }
    val cornerDp = LocalMikaColors.current.cornerRadiusDp.coerceIn(4, 28).dp

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(cornerDp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape((cornerDp - 2.dp).coerceAtLeast(6.dp)))
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(mikaScaledIcon(19.dp))
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = formatValue(draftValue),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp
                            ),
                            color = accentColor,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .testTag("${testTagPrefix}_value")
                        )
                    }
                }

                // Slim Slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MikaSlimSlider(
                        value = draftValue,
                        onValueChange = { next ->
                            val raw = next.coerceIn(valueRange.start, valueRange.endInclusive)
                            val clamped = if (steps > 0) {
                                val span = valueRange.endInclusive - valueRange.start
                                val stepSize = span / (steps + 1)
                                (valueRange.start + kotlin.math.round((raw - valueRange.start) / stepSize) * stepSize)
                                    .coerceIn(valueRange.start, valueRange.endInclusive)
                            } else {
                                raw
                            }
                            draftValue = clamped
                            onValueChangeLive?.invoke(clamped)
                        },
                        valueRange = valueRange,
                        accentColor = accentColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatValue(valueRange.start),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatValue(valueRange.endInclusive),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Optional Preset Shortcut Chips
                if (presets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        presets.forEach { preset ->
                            val selected = abs(draftValue - preset.value) < 0.015f
                            Surface(
                                onClick = {
                                    val clamped = preset.value.coerceIn(valueRange.start, valueRange.endInclusive)
                                    draftValue = clamped
                                    onValueChangeLive?.invoke(clamped)
                                },
                                shape = RoundedCornerShape((cornerDp - 2.dp).coerceAtLeast(8.dp)),
                                color = if (selected) accentColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .testTag("${testTagPrefix}_preset_${preset.label.lowercase().replace(" ", "_")}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer: Reset on left, Cancel + Done on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val clamped = defaultValue.coerceIn(valueRange.start, valueRange.endInclusive)
                            draftValue = clamped
                            onValueChangeLive?.invoke(clamped)
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_reset")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Reset",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("${testTagPrefix}_cancel")
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                onConfirm(draftValue)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape((cornerDp - 2.dp).coerceAtLeast(8.dp)),
                            modifier = Modifier.testTag("${testTagPrefix}_done")
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean tappable row that summarizes a slider setting and opens MikaSliderSettingDialog.
 */
@Composable
fun MikaSliderSettingRow(
    title: String,
    valueText: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cornerDp = LocalMikaColors.current.cornerRadiusDp.coerceIn(4, 28).dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape((cornerDp - 2.dp).coerceAtLeast(6.dp)))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(mikaScaledIcon(20.dp))
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = accentColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
