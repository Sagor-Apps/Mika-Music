package dev.sagor.mika.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.theme.LocalMikaColors

private val PartyPalette = listOf(
    Color(0xFFFF3D81),
    Color(0xFFFF9100),
    Color(0xFF00E5FF),
    Color(0xFF7C4DFF),
    Color(0xFF00E676),
    Color(0xFFFFEA00)
)

/**
 * Non-blocking, thin ambient edge glow overlay shown around all four screen edges
 * while Party Mode is enabled and playback is active. Thickness and intensity
 * pulse dynamically with real-time beat energy from [AudioSpectrumAnalyzer].
 */
@Composable
fun PartyModeEdgeOverlay(
    enabled: Boolean,
    edgeColorsSwitching: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled || !isPlaying) return

    val primary = MaterialTheme.colorScheme.primary
    val secondary = LocalMikaColors.current.accentSecondary
    val rawBeat by AudioSpectrumAnalyzer.beatEnergyFlow.collectAsStateWithLifecycle()
    val beatEnergy by animateFloatAsState(
        targetValue = rawBeat.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "party_beat_energy"
    )

    val infinite = rememberInfiniteTransition(label = "party_mode_edge")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = PartyPalette.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "party_hue_phase"
    )

    fun colorAt(offset: Float): Color {
        if (!edgeColorsSwitching) {
            val blend = ((offset % 2f) / 2f).coerceIn(0f, 1f)
            return lerp(primary, secondary, blend)
        }
        val size = PartyPalette.size
        val wrapped = ((phase + offset) % size + size) % size
        val i0 = wrapped.toInt() % size
        val i1 = (i0 + 1) % size
        val t = wrapped - wrapped.toInt()
        return lerp(PartyPalette[i0], PartyPalette[i1], t)
    }

    val topColor = colorAt(0f)
    val rightColor = colorAt(1.5f)
    val bottomColor = colorAt(3f)
    val leftColor = colorAt(4.5f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("party_mode_edge_overlay")
    ) {
        val edgeThickness = (4.dp.toPx() + beatEnergy * 12.dp.toPx())
            .coerceAtMost(minOf(size.width, size.height) * 0.08f)
        val alpha = (0.16f + beatEnergy * 0.62f).coerceIn(0.14f, 0.78f)

        // Top edge
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(topColor.copy(alpha = alpha), Color.Transparent),
                startY = 0f,
                endY = edgeThickness
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, edgeThickness)
        )
        // Bottom edge
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, bottomColor.copy(alpha = alpha)),
                startY = size.height - edgeThickness,
                endY = size.height
            ),
            topLeft = Offset(0f, size.height - edgeThickness),
            size = Size(size.width, edgeThickness)
        )
        // Left edge
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(leftColor.copy(alpha = alpha), Color.Transparent),
                startX = 0f,
                endX = edgeThickness
            ),
            topLeft = Offset.Zero,
            size = Size(edgeThickness, size.height)
        )
        // Right edge
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, rightColor.copy(alpha = alpha)),
                startX = size.width - edgeThickness,
                endX = size.width
            ),
            topLeft = Offset(size.width - edgeThickness, 0f),
            size = Size(edgeThickness, size.height)
        )
    }
}
