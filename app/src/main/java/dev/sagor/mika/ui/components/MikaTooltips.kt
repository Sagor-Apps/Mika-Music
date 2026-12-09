package dev.sagor.mika.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Wraps any icon or icon-only interactive control so long-pressing reveals
 * a clean Material 3 tooltip showing its description.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MikaIconTooltip(
    description: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val label = description?.trim().orEmpty()
    if (label.isEmpty()) {
        Box(modifier = modifier) { content() }
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(spacingBetweenTooltipAndAnchor = 6.dp),
        tooltip = {
            PlainTooltip(
                shape = RoundedCornerShape(10.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 4.dp
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        },
        state = rememberTooltipState(),
        focusable = false,
        enableUserInput = true,
        modifier = modifier
    ) {
        content()
    }
}

@Composable
fun MikaTooltipIconButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit
) {
    MikaIconTooltip(description = description) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            colors = colors,
            modifier = modifier,
            content = content
        )
    }
}
