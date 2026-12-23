package dev.sagor.mika.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.mika.ui.theme.LocalMikaColors

/**
 * Draws soft clay-morphism outer depth (ambient lower-right shadow + subtle top-left highlight lift)
 * behind a rounded container. Adapts smoothly to both Light and Dark Material 3 themes.
 */
fun Modifier.mikaClayElevation(
    cornerRadius: Dp = 24.dp,
    isDark: Boolean,
    tintColor: Color? = null,
    elevationDp: Dp = 8.dp
): Modifier = this.drawBehind {
    val r = cornerRadius.toPx()
    val shift = (elevationDp.toPx() * 0.42f).coerceAtLeast(2f)
    val darkShadowBase = tintColor?.let { lerp(Color.Black, it, if (isDark) 0.14f else 0.18f) } ?: Color.Black
    val lightHighlight = if (isDark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.78f)

    // Soft outer lower-right drop shadow (2 passes for pillowy falloff)
    drawClayShadowPass(
        offset = Offset(shift * 0.65f, shift * 0.85f),
        expandPx = 1.5f,
        cornerRadiusPx = r + 1.5f,
        color = darkShadowBase.copy(alpha = if (isDark) 0.34f else 0.11f)
    )
    drawClayShadowPass(
        offset = Offset(shift * 1.15f, shift * 1.45f),
        expandPx = 4f,
        cornerRadiusPx = r + 4f,
        color = darkShadowBase.copy(alpha = if (isDark) 0.22f else 0.06f)
    )

    // Subtle upper-left clay lift highlight
    drawClayShadowPass(
        offset = Offset(-shift * 0.45f, -shift * 0.45f),
        expandPx = 1.0f,
        cornerRadiusPx = r + 1.0f,
        color = lightHighlight
    )
}

private fun DrawScope.drawClayShadowPass(
    offset: Offset,
    expandPx: Float,
    cornerRadiusPx: Float,
    color: Color
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(offset.x - expandPx, offset.y - expandPx),
        size = androidx.compose.ui.geometry.Size(
            width = size.width + expandPx * 2f,
            height = size.height + expandPx * 2f
        ),
        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
    )
}

/**
 * Reusable soft clay-morphic surface container with pillowy rounded corners, diagonal matte fill,
 * dual outer depth shadows, and a delicate top-left specular bevel border.
 */
@Composable
fun MikaClaySurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tintColor: Color? = null,
    tintStrength: Float = 0.08f,
    elevationDp: Dp = 7.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val isDark = mikaColors.isDark
    val shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        lerp(MaterialTheme.colorScheme.surface, Color.White, 0.55f)
    }
    val effectiveTint = tintColor ?: MaterialTheme.colorScheme.primary
    val topLeftFill = lerp(
        lerp(baseFill, Color.White, if (isDark) 0.045f else 0.35f),
        effectiveTint,
        (tintStrength * 0.72f).coerceIn(0f, 0.28f)
    )
    val bottomRightFill = lerp(
        lerp(baseFill, Color.Black, if (isDark) 0.08f else 0.03f),
        effectiveTint,
        (tintStrength * 1.15f).coerceIn(0f, 0.38f)
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f),
            effectiveTint.copy(alpha = if (isDark) 0.14f else 0.10f),
            if (isDark) Color.Black.copy(alpha = 0.26f) else effectiveTint.copy(alpha = 0.12f)
        )
    )

    Box(
        modifier = modifier
            .mikaClayElevation(
                cornerRadius = cornerRadius,
                isDark = isDark,
                tintColor = tintColor,
                elevationDp = elevationDp
            )
            .clip(shape)
            .background(Brush.linearGradient(listOf(topLeftFill, bottomRightFill)))
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}
