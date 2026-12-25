package dev.sagor.mika.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

internal fun resolvePartyPresetColors(
    preset: PartyModeColorPreset,
    primary: Color,
    secondary: Color
): List<Color> = when (preset) {
    PartyModeColorPreset.THEME -> listOf(primary, secondary, primary)
    PartyModeColorPreset.NEON_PINK -> listOf(Color(0xFFFF4D9D), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFFFF4D9D))
    PartyModeColorPreset.ELECTRIC_CYAN -> listOf(Color(0xFF00E5FF), Color(0xFF2979FF), Color(0xFF18FFFF), Color(0xFF00E5FF))
    PartyModeColorPreset.SUNSET_GOLD -> listOf(Color(0xFFFF9100), Color(0xFFFF3D57), Color(0xFFFFC400), Color(0xFFFF9100))
    PartyModeColorPreset.EMERALD -> listOf(Color(0xFF00E676), Color(0xFF00B8D4), Color(0xFF69F0AE), Color(0xFF00E676))
    PartyModeColorPreset.ROYAL_VIOLET -> listOf(Color(0xFF9C4DFF), Color(0xFF536DFE), Color(0xFFCE93D8), Color(0xFF9C4DFF))
    PartyModeColorPreset.CRIMSON -> listOf(Color(0xFFFF2D55), Color(0xFFFF6D00), Color(0xFFFF5252), Color(0xFFFF2D55))
    PartyModeColorPreset.ICE_BLUE -> listOf(Color(0xFF64D2FF), Color(0xFFB388FF), Color(0xFFE0F7FA), Color(0xFF64D2FF))
}

@Composable
fun PartyModeEdgeOverlay(
    enabled: Boolean,
    edgeColorsSwitching: Boolean,
    isPlaying: Boolean,
    colorPreset: PartyModeColorPreset = PartyModeColorPreset.THEME,
    pulseEnabled: Boolean = true,
    thicknessDp: Float = 3.5f,
    rotationEnabled: Boolean = true,
    rotationSpeed: Float = 1.0f,
    spectrumFlow: StateFlow<FloatArray> = AudioSpectrumAnalyzer.bandsFlow,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val mikaColors = LocalMikaColors.current
    val paletteColors = remember(colorPreset, mikaColors.playerAccent, mikaColors.playerAccentSecondary) {
        resolvePartyPresetColors(
            preset = colorPreset,
            primary = mikaColors.playerAccent,
            secondary = mikaColors.playerAccentSecondary
        )
    }

    val bars by spectrumFlow.collectAsStateWithLifecycle()
    val safeSpeed = rotationSpeed.coerceIn(0.25f, 3.0f)
    val shouldRotate = rotationEnabled && (isPlaying || edgeColorsSwitching)
    var angleDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldRotate, safeSpeed) {
        if (!shouldRotate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    angleDeg = (angleDeg + dtSec * 48f * safeSpeed) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("party_mode_edge_overlay")
    ) {
        val avgEnergy = if (pulseEnabled && isPlaying && bars.isNotEmpty()) {
            var sum = 0f
            val bassCount = minOf(8, bars.size)
            for (i in 0 until bassCount) sum += abs(bars[i])
            (sum / bassCount).coerceIn(0f, 1f)
        } else 0f

        val colors = if (edgeColorsSwitching && isPlaying && avgEnergy > 0.45f) {
            paletteColors.reversed()
        } else {
            paletteColors
        }

        val sweepBrush = Brush.sweepGradient(
            colors = colors,
            center = Offset(size.width / 2f, size.height / 2f)
        )

        val baseThick = thicknessDp.coerceIn(1.5f, 10f)
        val pulseBoost = if (pulseEnabled && isPlaying) avgEnergy * (baseThick * 0.65f) else 0f
        val outerWidthPx = (baseThick * 1.45f + pulseBoost).dp.toPx()
        val innerWidthPx = (baseThick * 0.58f + pulseBoost * 0.35f).dp.toPx()
        val haloWidthPx = (baseThick * 2.5f + pulseBoost * 0.9f).dp.toPx()

        val haloAlpha = if (pulseEnabled && isPlaying) (0.10f + avgEnergy * 0.14f).coerceIn(0.10f, 0.24f) else 0.10f
        val outerAlpha = if (pulseEnabled && isPlaying) (0.24f + avgEnergy * 0.28f).coerceIn(0.24f, 0.52f) else 0.28f
        val innerAlpha = if (pulseEnabled && isPlaying) (0.64f + avgEnergy * 0.28f).coerceIn(0.64f, 0.92f) else 0.72f

        val radiusPx = 34.dp.toPx()

        rotate(degrees = if (rotationEnabled) angleDeg else 0f, pivot = Offset(size.width / 2f, size.height / 2f)) {
            // Subtle soft ambient bleed kept tight near the screen edges
            val insetHalo = haloWidthPx / 2f
            drawRoundRect(
                brush = sweepBrush,
                topLeft = Offset(insetHalo, insetHalo),
                size = Size(
                    width = (size.width - insetHalo * 2f).coerceAtLeast(1f),
                    height = (size.height - insetHalo * 2f).coerceAtLeast(1f)
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = haloWidthPx),
                alpha = haloAlpha
            )
            val insetOuter = outerWidthPx / 2f
            drawRoundRect(
                brush = sweepBrush,
                topLeft = Offset(insetOuter, insetOuter),
                size = Size(
                    width = (size.width - insetOuter * 2f).coerceAtLeast(1f),
                    height = (size.height - insetOuter * 2f).coerceAtLeast(1f)
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = outerWidthPx),
                alpha = outerAlpha
            )
            val insetInner = innerWidthPx / 2f + 0.4.dp.toPx()
            drawRoundRect(
                brush = sweepBrush,
                topLeft = Offset(insetInner, insetInner),
                size = Size(
                    width = (size.width - insetInner * 2f).coerceAtLeast(1f),
                    height = (size.height - insetInner * 2f).coerceAtLeast(1f)
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = innerWidthPx),
                alpha = innerAlpha
            )
        }
    }
}
