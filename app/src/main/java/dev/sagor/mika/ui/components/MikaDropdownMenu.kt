package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.sagor.mika.ui.theme.LocalMikaColors

internal fun computeMikaDropdownMaxHeightDp(
    screenHeightDp: Int,
    fraction: Float = 0.80f
): Dp {
    val safeScreenHeight = screenHeightDp.coerceAtLeast(240)
    val scaled = (safeScreenHeight * fraction).toInt()
    val ceiling = (safeScreenHeight - 48).coerceAtLeast(160)
    return scaled.coerceIn(160, minOf(480, ceiling)).dp
}

private class MikaDropdownPositionProvider(
    private val contentOffsetPx: IntOffset,
    private val screenMarginPx: Int,
    private val alignEnd: Boolean
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val margin = screenMarginPx.coerceAtLeast(0)
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val desiredX = if (alignEnd) {
            anchorBounds.right - popupContentSize.width + contentOffsetPx.x
        } else {
            anchorBounds.left + contentOffsetPx.x
        }
        val x = desiredX.coerceIn(margin, maxX)

        val spaceBelow = windowSize.height - anchorBounds.bottom - margin - contentOffsetPx.y
        val spaceAbove = anchorBounds.top - margin - contentOffsetPx.y
        val showBelow = spaceBelow >= popupContentSize.height || spaceBelow >= spaceAbove

        val desiredY = if (showBelow) {
            anchorBounds.bottom + contentOffsetPx.y
        } else {
            anchorBounds.top - popupContentSize.height - contentOffsetPx.y
        }
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        val y = desiredY.coerceIn(margin, maxY)
        return IntOffset(x, y)
    }
}

@Composable
fun MikaDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    alignEnd: Boolean = true,
    minWidth: Dp = 156.dp,
    maxWidth: Dp = 304.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color? = null,
    border: BorderStroke? = null,
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(6.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val transitionState = remember { MutableTransitionState(false) }
    LaunchedEffect(expanded) {
        transitionState.targetState = expanded
    }

    if (transitionState.currentState || transitionState.targetState) {
        val mikaColors = LocalMikaColors.current
        val accent = MaterialTheme.colorScheme.primary
        val density = LocalDensity.current
        val configuration = LocalConfiguration.current

        val maxMenuHeight = computeMikaDropdownMaxHeightDp(configuration.screenHeightDp)
        val baseSurface = containerColor ?: when {
            mikaColors.isDark && mikaColors.usePitchBlack -> Color(0xFF0C0E15)
            mikaColors.isDark -> mikaColors.surfaceElevated
            else -> MaterialTheme.colorScheme.surface
        }
        val gradientBrush = mikaColors.surfaceBrush(
            baseColor = baseSurface,
            alphaScale = if (mikaColors.isDark && mikaColors.usePitchBlack) 0.42f else 0.72f
        )
        val borderStroke = border ?: BorderStroke(
            width = 1.dp,
            color = accent.copy(alpha = if (mikaColors.isDark) 0.42f else 0.30f)
        )

        val positionProvider = remember(offset, alignEnd, density) {
            MikaDropdownPositionProvider(
                contentOffsetPx = IntOffset(
                    x = with(density) { offset.x.roundToPx() },
                    y = with(density) { offset.y.roundToPx() }
                ),
                screenMarginPx = with(density) { 12.dp.roundToPx() },
                alignEnd = alignEnd
            )
        }

        Popup(
            popupPositionProvider = positionProvider,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            AnimatedVisibility(
                visibleState = transitionState,
                enter = fadeIn(tween(150)) + scaleIn(
                    animationSpec = tween(170),
                    initialScale = 0.92f,
                    transformOrigin = TransformOrigin(if (alignEnd) 0.92f else 0.08f, 0f)
                ),
                exit = fadeOut(tween(110)) + scaleOut(
                    animationSpec = tween(120),
                    targetScale = 0.95f,
                    transformOrigin = TransformOrigin(if (alignEnd) 0.92f else 0.08f, 0f)
                )
            ) {
                Box(
                    modifier = modifier
                        .width(IntrinsicSize.Max)
                        .widthIn(min = minWidth, max = maxWidth)
                        .heightIn(max = maxMenuHeight)
                        .shadow(
                            elevation = 14.dp,
                            shape = shape,
                            ambientColor = accent.copy(alpha = 0.24f),
                            spotColor = accent.copy(alpha = 0.24f)
                        )
                        .clip(shape)
                        .background(baseSurface)
                        .background(gradientBrush)
                        .border(borderStroke, shape)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(contentPadding),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun MikaDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val baseTextColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        selected -> accent
        else -> MaterialTheme.colorScheme.onSurface
    }
    val baseIconColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        selected -> accent
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    accent.copy(alpha = if (mikaColors.isDark) 0.20f else 0.13f)
                } else {
                    Color.Transparent
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides baseIconColor) {
                Box(contentAlignment = Alignment.Center) {
                    leadingIcon()
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            CompositionLocalProvider(LocalContentColor provides baseTextColor) {
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                ) {
                    text()
                }
            }
        }
        if (trailingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides baseIconColor) {
                Box(contentAlignment = Alignment.Center) {
                    trailingIcon()
                }
            }
        }
    }
}

@Composable
fun MikaDropdownDivider(modifier: Modifier = Modifier) {
    val mikaColors = LocalMikaColors.current
    HorizontalDivider(
        color = mikaColors.glassBorder.copy(alpha = 0.55f),
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
